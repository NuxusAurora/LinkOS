package dev.linkos.core

import com.google.gson.JsonParser
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import javax.crypto.AEADBadTagException

class MeshCryptoTest {
    private fun newIdentity(): KeyPair = KeyPairGenerator.getInstance("EC").apply { initialize(256) }.generateKeyPair()
    private fun signAs(identity: KeyPair): (ByteArray) -> ByteArray = { bytes ->
        Signature.getInstance("SHA256withECDSA").run {
            initSign(identity.private)
            update(bytes)
            sign()
        }
    }

    @Test fun trustedEndpointsAgreeAndRejectReplaysAndForgery() {
        val source = newIdentity()
        val destination = newIdentity()
        val sourceId = PairingProtocol.fingerprint(source.public.encoded)
        val destinationId = PairingProtocol.fingerprint(destination.public.encoded)
        val pending = MeshCrypto.initiate(sourceId, destinationId, signAs(source))
        assertThrows(IllegalArgumentException::class.java) {
            MeshCrypto.accept(PairingProtocol.fingerprint(newIdentity().public.encoded), source.public, pending.hello, signAs(destination))
        }
        val accepted = MeshCrypto.accept(destinationId, source.public, pending.hello, signAs(destination))
        val initiator = pending.finish(destination.public, accepted.answer)
        assertEquals(initiator.sessionId, accepted.channel.sessionId)
        assertThrows(IllegalStateException::class.java) { pending.finish(destination.public, accepted.answer) }

        val bytes = ClipboardProtocol.encode(ClipboardControl(type = "clipboard_mode", enabled = "on")).toByteArray()
        val sealed = initiator.seal(bytes)
        val tampered = sealed.copyOf().also { it[it.lastIndex] = (it.last().toInt() xor 1).toByte() }
        assertThrows(AEADBadTagException::class.java) { accepted.channel.open(tampered) }
        assertThrows(AEADBadTagException::class.java) { initiator.open(sealed) }
        assertArrayEquals(bytes, accepted.channel.open(sealed))
        assertThrows(IllegalArgumentException::class.java) { accepted.channel.open(sealed) }

        val newer = MeshCrypto.initiate(sourceId, destinationId, signAs(source))
        assertThrows(IllegalArgumentException::class.java) { newer.finish(destination.public, accepted.answer) }
    }

    @Test fun fourNodesCarryClipboardNotificationAndChatBetweenTrustedEndpoints() = runTest {
        val first = newIdentity()
        val last = newIdentity()
        val endpoint = "wss://192.168.1.2:53317/linkos"
        fun saved(key: KeyPair) = TrustedComputer(
            PairingProtocol.fingerprint(key.public.encoded), "Peer",
            PairingProtocol.b64(key.public.encoded), endpoint, 0
        )
        val firstPeer = saved(first)
        val lastPeer = saved(last)
        val a = firstPeer.deviceId
        val b = "b".repeat(64)
        val c = "c".repeat(64)
        val d = lastPeer.deviceId
        val graph = mapOf(a to setOf(b), b to setOf(a,c), c to setOf(b,d), d to setOf(c))
        var stillTrusted = true
        val trustAtFirst: (String) -> TrustedComputer? = { lastPeer.takeIf { peer -> peer.deviceId == it } }
        val trustAtLast: (String) -> TrustedComputer? = { firstPeer.takeIf { peer -> peer.deviceId == it && stillTrusted } }
        val pending = MeshControlSession.initiate(a, d, trustAtFirst, signAs(first))
        assertThrows(IllegalArgumentException::class.java) {
            MeshControlSession.accept(d, b, pending.hello, trustAtLast, signAs(last))
        }
        val response = MeshControlSession.accept(d, a, pending.hello, trustAtLast, signAs(last))
        val firstControl = pending.finish(response.answer)
        val lastControl = response.session
        val received = mutableListOf<String>()
        val transit = mutableListOf<ByteArray>()
        val routers = graph.keys.associateWith { id ->
            MeshForwarder(id, { 100 }) { from, bytes ->
                val endpointControl = when(id) {
                    a -> firstControl
                    d -> lastControl
                    else -> error("Transit cannot deliver endpoint content")
                }
                received += endpointControl.open(from, bytes).value
            }
        }
        graph.forEach { (id, peers) ->
            peers.forEach { peer ->
                routers.getValue(id).attach(peer) { record ->
                    if (peer == b || peer == c) transit += record.ciphertext
                    assertTrue(routers.getValue(peer).receive(id, record))
                }
            }
        }
        val clipboard = ClipboardProtocol.encode(ClipboardControl(type = "clipboard", id = "1".repeat(32),
            text = "clipboard through two relays", kind = "text"))
        val notice = NotificationProtocol.encode(NotificationControl(type = "notification_clear"))
        assertTrue(routers.getValue(a).originate(d, graph, firstControl.seal(clipboard)))
        assertTrue(routers.getValue(d).originate(a, graph, lastControl.seal(notice)))
        assertEquals(listOf(clipboard, notice), received)
        assertEquals(4, transit.size)
        transit.forEach {
            assertFalse(it.decodeToString().contains("clipboard through two relays"))
            assertFalse(it.decodeToString().contains("notification_clear"))
        }

        fun chatSocket(sendControl: (String) -> Unit) = object : SecureConnection {
            override val serverPublicKey = byteArrayOf()
            override suspend fun receive(): String = error("The endpoint dispatches received frames")
            override fun send(text: String) = sendControl(text)
            override fun close() {}
        }
        val sender = ChatController()
        val receiver = ChatController()
        val senderSocket = chatSocket { text ->
            assertTrue(routers.getValue(a).originate(d, graph, firstControl.seal(text)))
        }
        val receiverSocket = chatSocket { text ->
            assertTrue(routers.getValue(d).originate(a, graph, lastControl.seal(text)))
        }
        sender.connected(PairingTarget("Receiver", d, endpoint), senderSocket)
        receiver.connected(PairingTarget("Sender", a, endpoint), receiverSocket)
        sender.sendTo(d, "Message through two relays")
        val incoming = received.last()
        receiver.frame(SessionFrame.Text(incoming))
        sender.frame(SessionFrame.Text(received.last()))
        assertEquals("delivered", sender.state.value.messages.single().status)
        assertEquals(a, receiver.state.value.messages.single().peerId)

        // A duplicate can arrive in a fresh encrypted record following a path change.
        senderSocket.send(incoming)
        receiver.frame(SessionFrame.Text(received.last()))
        assertEquals("Message through two relays", receiver.state.value.messages.single().text)
        assertEquals("chat_ack", ChatProtocol.parse(received.last()).type)
        val count = received.size

        assertThrows(IllegalStateException::class.java) { firstControl.seal("""{"type":"revoke"}""") }
        val revoked = firstControl.seal(clipboard)
        stillTrusted = false
        assertThrows(IllegalArgumentException::class.java) { lastControl.open(a, revoked) }
        assertEquals(count, received.size)
    }

    @Test fun sharedVectorMatchesSignaturesAndBothDirections() {
        val fixture = javaClass.getResourceAsStream("/mesh-crypto-v1.json")!!.bufferedReader().use {
            JsonParser.parseReader(it).asJsonObject.getAsJsonObject("vector")
        }
        fun value(name: String) = fixture.get(name).asString
        val source = PairingProtocol.publicKey(value("initiator_identity"))
        val destination = PairingProtocol.publicKey(value("responder_identity"))
        val destinationId = PairingProtocol.fingerprint(destination.encoded)
        val offer = "LinkOS/mesh/offer/v1\n${PairingProtocol.fingerprint(source.encoded)}\n$destinationId\n${value("initiator_point")}\n"
        val transcript = "LinkOS/mesh/answer/v1\n$offer${value("responder_point")}\n".toByteArray()
        Signature.getInstance("SHA256withECDSA").run {
            initVerify(destination)
            update(transcript)
            assertTrue(verify(PairingProtocol.decode(value("answer_signature"))))
        }
        val hello = MeshCrypto.Handshake(value("initiator_point"), value("offer_signature"))
        MeshCrypto.accept(destinationId, source, hello, signAs(newIdentity()))

        val secret = PairingProtocol.decode(value("ecdh_secret"))
        val initiator = MeshCrypto.fromSecret(secret, transcript, true)
        val responder = MeshCrypto.fromSecret(secret, transcript, false)
        assertEquals(value("session_id"), initiator.sessionId)
        assertEquals(value("i2r_record"), PairingProtocol.b64(initiator.seal(value("i2r_message").toByteArray())))
        assertEquals(value("r2i_record"), PairingProtocol.b64(responder.seal(value("r2i_message").toByteArray())))
        assertEquals(value("i2r_message"), responder.open(PairingProtocol.decode(value("i2r_record"))).decodeToString())
        assertEquals(value("r2i_message"), initiator.open(PairingProtocol.decode(value("r2i_record"))).decodeToString())
    }
}
