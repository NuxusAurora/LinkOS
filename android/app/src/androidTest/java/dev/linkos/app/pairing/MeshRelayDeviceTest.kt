package dev.linkos.app.pairing

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.security.KeyStore
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class MeshRelayDeviceTest {
    @Test fun twoKeystorePeersUseRealWebSocketsAndRelayOnlyLinks() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val prefix = "mesh-relay-${UUID.randomUUID()}"
        val aliases = (0..2).map { "$prefix-$it" }
        val identities = aliases.map(::PhoneKey)
        val publicKeys = identities.map { it.publicKey(false) }
        val ids = publicKeys.map(PairingProtocol::fingerprint)
        val store = object : ComputerStore {
            // Saved addresses intentionally have no route in the test's Wi-Fi-only policy.
            private val peers = java.util.concurrent.ConcurrentHashMap((1..2).associate { index ->
                ids[index] to TrustedComputer(ids[index], "Phone $index", PairingProtocol.b64(publicKeys[index]),
                    "bt://02:12:34:56:78:9A/linkos-peer", 0)
            })
            override suspend fun list() = peers.values.toList()
            override suspend fun save(device: TrustedComputer) { peers[device.deviceId] = device }
            override suspend fun remove(id: String) { peers.remove(id) }
        }
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
        val client = PairingClient(context)
        val owner = PairingController(store, identities[0], client, scope,
            initialPolicy = TransportPolicy(wifi = true, bluetooth = false), meshEnabled = true)
        val listener = AndroidPeerListener(context, owner, identities[0], scope,
            routes = { listOf("127.0.0.3") }, discoveryEnabled = false)
        val sockets = mutableListOf<SecureConnection>()

        suspend fun connect(index: Int): SecureConnection = withTimeout(15_000) {
            val socket = client.open(PairingTarget("Relay", ids[0], "wss://127.0.0.3:53317/linkos"))
            sockets += socket
            assertTrue(socket.meshV1)
            val offer = PairingProtocol.fields(socket.receive())
            assertEquals("challenge", offer["type"])
            val proof = AuthMessage(mode = "mesh_resume", public_key = PairingProtocol.b64(publicKeys[index]), name = "Phone $index", token = "")
            val signature = PairingProtocol.b64(identities[index].sign(PairingProtocol.transcript(ids[0], offer.getValue("challenge"), proof)))
            socket.send(PairingProtocol.encode(proof.copy(signature = signature)))
            assertEquals("ready", PairingProtocol.fields(socket.receive())["type"])
            socket
        }

        try {
            withContext(Dispatchers.Main) { owner.setAutomaticActive(true); listener.active(true) }
            withTimeout(20_000) { owner.state.first { it.localEndpoint.isNotEmpty() } }
            val left = connect(1)
            val right = connect(2)
            assertNull(owner.state.value.connectedId)
            val frame = "LMR1x${ids[1]}${ids[2]}${"b".repeat(32)}".toByteArray() + byteArrayOf(9, 0, 12)
            frame[4] = 8
            left.sendBinary(frame)
            val relayed = withTimeout(3_000) { right.receiveFrame() } as SessionFrame.Binary
            assertArrayEquals(frame.copyOf().also { it[4] = 7 }, relayed.value)
            left.sendBinary(frame)
            assertNull(withTimeoutOrNull(150) { right.receiveFrame() })

            withContext(Dispatchers.Main) { owner.remove(ids[2]) }
            withTimeout(3_000) { owner.state.first { it.devices.size == 1 } }
            val error = runCatching { withTimeout(5_000) { right.receiveFrame() } }.exceptionOrNull()
            assertTrue("Revoking an authenticated relay must terminate its WebSocket. Result: $error",
                error != null && error !is TimeoutCancellationException)
        } finally {
            sockets.forEach { it.close() }
            withContext(Dispatchers.Main) { listener.active(false); owner.setAutomaticActive(false) }
            scope.cancel()
            val keys = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            aliases.forEach(keys::deleteEntry)
        }
    }
}
