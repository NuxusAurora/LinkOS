package dev.linkos.core

import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.Signature

@OptIn(ExperimentalCoroutinesApi::class)
class PeerPairingTest {
    private class Identity:PhoneIdentity {
        val pair=KeyPairGenerator.getInstance("EC").apply {initialize(256)}.generateKeyPair()
        override fun publicKey(requireExisting:Boolean)=pair.public.encoded
        override fun sign(bytes:ByteArray)=Signature.getInstance("SHA256withECDSA").run {initSign(pair.private);update(bytes);sign()}
    }
    private class Store:ComputerStore {
        val rows=linkedMapOf<String,TrustedComputer>();var fail=false
        override suspend fun list()=rows.values.toList()
        override suspend fun save(device:TrustedComputer){check(!fail);rows[device.deviceId]=device}
        override suspend fun remove(id:String){rows.remove(id)}
    }
    private class Pipe(override val serverPublicKey:ByteArray):SecureConnection {
        override val androidPeerV1=true
        override val nameSyncV1=true
        override val contentV1=true
        val messages=Channel<SessionFrame>(32)
        lateinit var other:Pipe
        override suspend fun receive()=(messages.receive() as SessionFrame.Text).value
        override suspend fun receiveFrame()=messages.receive()
        override fun send(text:String){check(other.messages.trySend(SessionFrame.Text(text)).isSuccess)}
        override fun sendBinary(bytes:ByteArray){check(other.messages.trySend(SessionFrame.Binary(bytes)).isSuccess)}
        override fun close(){messages.close();other.messages.close()}
    }
    @Test fun androidPeerKeepsWifiChatWhileBluetoothReadyIsStillQueued() = runTest {
        val keys = List(2) { Identity() }.sortedBy { PairingProtocol.fingerprint(it.publicKey(false)) }
        val ids = keys.map { PairingProtocol.fingerprint(it.publicKey(false)) }
        val wifi = listOf("wss://127.0.0.1:53317/linkos", "wss://127.0.0.2:53317/linkos")
        val bluetooth = listOf("bt://02:00:00:00:00:01/linkos-peer", "bt://02:00:00:00:00:02/linkos-peer")
        val devices = keys.indices.map { TrustedComputer(ids[it], "Android ${it + 1}",
            PairingProtocol.b64(keys[it].publicKey(false)), wifi[it], 100, bluetooth[it]) }
        val stores = keys.indices.map { index -> Store().apply { rows[ids[1 - index]] = devices[1 - index] } }
        val chats = List(2) { ChatController() }
        val dispatcher = StandardTestDispatcher(testScheduler)
        val releaseReady = CompletableDeferred<Unit>()
        val readyWasQueued = CompletableDeferred<Unit>()
        val persistBluetooth = CompletableDeferred<Unit>()
        var switching = false
        val dialerStore = object : ComputerStore by stores[1] {
            override suspend fun save(device: TrustedComputer) {
                if (switching) persistBluetooth.await()
                stores[1].save(device)
            }
        }
        val host = PairingController(stores[0], keys[0], object : PairingTransport {
            override suspend fun open(target: PairingTarget): SecureConnection = error("The host only accepts connections")
        }, backgroundScope, dispatcher, extension = chats[0])
        val dialer = PairingController(dialerStore, keys[1], object : PairingTransport {
            override suspend fun open(target: PairingTarget): SecureConnection {
                val client = Pipe(keys[0].publicKey(false))
                val server = Pipe(keys[1].publicKey(false))
                client.other = server
                server.other = client
                if (target.endpoint == bluetooth[0]) {
                    val queued = object : SecureConnection by server {
                        private var ready: String? = null
                        override fun send(text: String) {
                            if (PairingProtocol.fields(text)["type"] == "ready") {
                                ready = text
                                readyWasQueued.complete(Unit)
                            } else server.send(text)
                        }
                        override suspend fun flush() {
                            releaseReady.await()
                            ready?.let(server::send)
                        }
                    }
                    host.incomingBluetooth(queued, bluetooth[1])
                } else host.incoming(server, "127.0.0.2")
                return client
            }
        }, backgroundScope, dispatcher, extension = chats[1])
        host.setAutomaticActive(true)
        host.bluetoothListening(true)
        dialer.listening(wifi[1])
        runCurrent()

        assertTrue(dialer.switchTransport(devices[0], false))
        runCurrent()
        assertEquals(ids[1], host.state.value.connectedId)
        assertEquals(ids[0], dialer.state.value.connectedId)
        val online = MutableList(2) { mutableListOf<String?>() }
        listOf(host, dialer).forEachIndexed { index, owner ->
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                owner.state.collect { online[index].add(it.connectedId) }
            }
        }
        switching = true
        assertTrue(dialer.switchTransport(devices[0], true))
        runCurrent()
        assertTrue(readyWasQueued.isCompleted)
        assertEquals(wifi[1], host.state.value.activeEndpoint)
        assertEquals(wifi[0], dialer.state.value.activeEndpoint)
        chats[0].send("等待蓝牙就绪")
        runCurrent()
        assertEquals("delivered", chats[0].state.value.messages.last().status)

        releaseReady.complete(Unit)
        runCurrent()
        assertEquals(bluetooth[1], host.state.value.activeEndpoint)
        assertEquals(wifi[0], dialer.state.value.activeEndpoint)
        persistBluetooth.complete(Unit)
        runCurrent()
        assertEquals(bluetooth[0], dialer.state.value.activeEndpoint)
        assertTrue(online[0].isNotEmpty() && online[0].all { it == ids[1] })
        assertTrue(online[1].isNotEmpty() && online[1].all { it == ids[0] })
        chats[1].send("蓝牙聊天")
        runCurrent()
        assertEquals("蓝牙聊天", chats[0].state.value.messages.last().text)
        assertEquals("delivered", chats[1].state.value.messages.last().status)
        dialer.disconnect()
        host.disconnect()
        runCurrent()
    }
    @Test fun ticketUsesMonotonicExpiryOneUseAndEndpointSource() {
        var time=0L;val ticket=PeerPairingTicket {time}
        val id="a".repeat(64)
        val qr=PairingProtocol.parseQr(ticket.create("平板",id,"wss://192.168.1.2:53317/linkos",100),100)
        assertFalse(ticket.consume(PairingProtocol.b64(ByteArray(32))))
        assertTrue(ticket.consume(qr.token));assertFalse(ticket.consume(qr.token))
        ticket.create("平板",id,"wss://192.168.1.2:53317/linkos",100);time=120_000_000_000L
        assertFalse(ticket.valid())
        val endpoint=PeerPairingTicket.encodeEndpoint("wss://192.168.1.2:53317/linkos")
        assertEquals("wss://192.168.1.2:53317/linkos",PeerPairingTicket.endpoint(endpoint,"192.168.1.2"))
        assertTrue(runCatching {PeerPairingTicket.endpoint(endpoint,"192.168.1.3")}.isFailure)
        assertTrue(runCatching {PeerPairingTicket.endpoint(endpoint.dropLast(1)+",\"endpoint\":\"x\"}","192.168.1.2")}.isFailure)
    }
    @Test fun bluetoothInvitationIsOnlyATransientBluetoothRoute() {
        val ticket = PeerPairingTicket()
        val address = PairingProtocol.ANDROID_PEER_BLUETOOTH_INVITE
        val qr = ticket.create("平板", "a".repeat(64), address, 100)
        val target = PairingProtocol.parseQr(qr, 100)
        assertEquals(address, target.endpoint)
        assertEquals(listOf(target), TransportPolicy(wifi = false).candidates(target))
        assertTrue(TransportPolicy(bluetooth = false).candidates(target).isEmpty())
        assertTrue(TransportPolicy().candidates(target.copy(token = "")).isEmpty())
        assertTrue(runCatching { TransportPolicy.endpoints(address) }.isFailure)
        assertTrue(runCatching {
            PairingProtocol.parseQr(qr.dropLast(1) + ""","alternate_endpoint":"wss://192.168.1.2:53317/linkos"}""", 100)
        }.isFailure)
        assertEquals(listOf("bt://AA:01:02:03:04:05/linkos-peer"),
            TransportPolicy.endpoints("bt://AA:01:02:03:04:05/linkos-peer"))
    }

    @Test fun bluetoothInvitationShowsOfflineRotatesAndClosesOnDismiss() = runTest {
        val owner = PairingController(Store(), Identity(), object : PairingTransport {
            override suspend fun open(target: PairingTarget): SecureConnection = error("unused")
        },
            backgroundScope, StandardTestDispatcher(testScheduler),
            initialPolicy = TransportPolicy(wifi = false, bluetooth = false),
            peerTicket = PeerPairingTicket { testScheduler.currentTime * 1_000_000 })
        runCurrent()
        owner.showBluetoothPairing()
        runCurrent()
        val qr = owner.state.value.pairingQr
        assertTrue(qr.isNotEmpty())
        owner.listening("wss://192.168.1.2:53317/linkos")
        owner.setPolicy(TransportPolicy(wifi = false))
        owner.bluetoothListening(true)
        assertEquals(qr, owner.state.value.pairingQr)
        owner.bluetoothListening(false)
        runCurrent()
        val offlineQr = owner.state.value.pairingQr
        assertTrue(offlineQr.isNotEmpty() && offlineQr != qr)
        testScheduler.advanceTimeBy(120_001L)
        owner.expirePairing()
        runCurrent()
        assertTrue(owner.state.value.pairingQr.isNotEmpty() && owner.state.value.pairingQr != offlineQr)
        owner.cancelPairing()
        owner.expirePairing()
        runCurrent()
        assertEquals("", owner.state.value.pairingQr)
        assertFalse(owner.state.value.automaticPaused)
        assertFalse(owner.state.value.bluetoothPairingQr)
    }

    @Test fun certificateRetainsIdentityAndNumericSan() {
        val key=Identity();val cert=PeerTlsCertificate.create(key,key.publicKey(false),listOf("127.0.0.1","192.168.1.2"))
        cert.checkValidity();cert.verify(key.pair.public)
        assertArrayEquals(key.publicKey(false),cert.publicKey.encoded)
        assertTrue(cert.subjectAlternativeNames.any {it[0]==7 && it[1]=="192.168.1.2"})
        assertTrue(runCatching {PeerTlsCertificate.create(key,key.publicKey(false),listOf("example.com"))}.isFailure)
    }
    @Test fun delegatedTlsKeyCannotChangePinnedIdentityOrAcceptForgedExpiredOrIncompleteChain() {
        val key=Identity();val temporary=Identity();val other=Identity()
        val chain=PeerTlsCertificate.chain(key,key.publicKey(false),temporary.publicKey(false),listOf("127.0.0.1"))
        val pin=PairingProtocol.fingerprint(key.publicKey(false))
        assertArrayEquals(key.publicKey(false),PeerTlsCertificate.identity(chain.toList(),pin))
        assertFalse(chain.first().publicKey.encoded.contentEquals(key.publicKey(false)))
        assertTrue(chain.first().subjectAlternativeNames.any {it[0]==7 && it[1]=="127.0.0.1"})
        val forged=PeerTlsCertificate.chain(other,other.publicKey(false),temporary.publicKey(false),listOf("127.0.0.1"))
        val expired=PeerTlsCertificate.chain(key,key.publicKey(false),temporary.publicKey(false),listOf("127.0.0.1"),System.currentTimeMillis()-172_800_000L)
        for(invalid in listOf(listOf(chain[0]),listOf(chain[0],chain[1],chain[1]),listOf(forged[0],chain[1]),forged.toList(),expired.toList(),chain.reversed())) {
            assertTrue(runCatching {PeerTlsCertificate.identity(invalid,pin)}.isFailure)
        }
        assertTrue(runCatching {PeerTlsCertificate.identity(chain.toList(),PairingProtocol.fingerprint(other.publicKey(false)))}.isFailure)
    }
    @Test fun realSignaturesPairBidirectionalChatClipboardResumeAndRevoke()=runTest {
        val keys=listOf(Identity(),Identity());val stores=listOf(Store(),Store())
        val chats=listOf(ChatController(),ChatController())
        val writes=listOf(mutableListOf<String>(),mutableListOf<String>())
        val clips=listOf(ClipboardController(ClipboardPort {s,_->writes[0].add(s)}),ClipboardController(ClipboardPort {s,_->writes[1].add(s)}))
        val owners=arrayOfNulls<PairingController>(2)
        repeat(2){index->
            owners[index]=PairingController(stores[index],keys[index],object:PairingTransport {
                override suspend fun open(target:PairingTarget):SecureConnection {
                    val client=Pipe(keys[1-index].publicKey(false));val server=Pipe(byteArrayOf())
                    client.other=server;server.other=client
                    owners[1-index]!!.incoming(server,"127.0.0.${index+1}")
                    return client
                }
            },backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime},extension=SessionRouter(listOf(ChatProtocol::handles to chats[index],ClipboardProtocol::handles to clips[index])),deviceName={if(index==0)"小米" else "vivo 平板"})
        }
        runCurrent()
        repeat(2){owners[it]!!.listening("wss://127.0.0.${it+1}:53317/linkos");owners[it]!!.setAutomaticActive(true)}
        owners[0]!!.showPairing();runCurrent()
        val qr=owners[0]!!.state.value.pairingQr;assertTrue(qr.isNotEmpty())
        owners[1]!!.pair(qr);runCurrent()
        repeat(2){assertNotNull(owners[it]!!.state.value.connectedId);assertEquals(1,stores[it].rows.size);assertTrue(owners[it]!!.state.value.androidPeer)}
        assertEquals("",owners[0]!!.state.value.pairingQr)
        chats[0].send("手机到平板");chats[1].send("平板到手机");runCurrent()
        assertTrue(chats.all {it.state.value.messages.any {m->m.outgoing && m.status=="delivered"}})
        clips[0].setEnabled(true);runCurrent();assertTrue(clips.all {it.ready()})
        assertTrue(clips[0].capture("双向复制A"));runCurrent();assertEquals(listOf("双向复制A"),writes[1])
        assertTrue(clips[1].capture("双向复制B"));runCurrent();assertEquals(listOf("双向复制B"),writes[0])
        owners[1]!!.disconnect();runCurrent();assertTrue(owners.all {it!!.state.value.connectedId==null})
        owners[0]!!.allowAutomatic();owners[1]!!.resume(stores[1].rows.values.single());runCurrent()
        assertTrue(owners.all {it!!.state.value.connectedId!=null})
        owners[1]!!.remove(stores[1].rows.keys.single());runCurrent()
        assertTrue(stores.all {it.rows.isEmpty()});assertTrue(owners.all {it!!.state.value.connectedId==null})
    }
    @Test fun unauthenticatedPeerCannotWriteTrustOrAttachAndPauseRejectsLateAuth()=runTest {
        val key=Identity();val store=Store();var attached=false
        val owner=PairingController(store,key,object:PairingTransport {override suspend fun open(target:PairingTarget):SecureConnection=error("unused")},backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime},extension=object:SessionExtension {
            override fun connected(target:PairingTarget,connection:SecureConnection){attached=true}
            override suspend fun frame(frame:SessionFrame){}
            override fun disconnected(connection:SecureConnection){}
        })
        runCurrent();owner.setAutomaticActive(true);owner.listening("wss://127.0.0.1:53317/linkos")
        owner.showPairing();runCurrent();val qr=PairingProtocol.parseQr(owner.state.value.pairingQr,System.currentTimeMillis()/1000)
        val peer=Identity();val server=Pipe(byteArrayOf());val client=Pipe(key.publicKey(false));server.other=client;client.other=server
        owner.incoming(server,"127.0.0.2");runCurrent()
        val challenge=PairingProtocol.fields(client.receive()).getValue("challenge")
        val auth=AuthMessage(mode="pair",public_key=PairingProtocol.b64(peer.publicKey(false)),name="伪造",token=qr.token)
        client.send(PairingProtocol.encode(auth.copy(signature=PairingProtocol.b64(peer.sign("wrong transcript".toByteArray())))))
        runCurrent();assertFalse(attached);assertTrue(store.rows.isEmpty())
        val server2=Pipe(byteArrayOf());val client2=Pipe(key.publicKey(false));server2.other=client2;client2.other=server2
        owner.incoming(server2,"127.0.0.2");runCurrent()
        val nonce=PairingProtocol.fields(client2.receive()).getValue("challenge");assertNotEquals(challenge,nonce)
        owner.disconnect()
        client2.send(PairingProtocol.encode(auth.copy(signature=PairingProtocol.b64(peer.sign(PairingProtocol.transcript(qr.serverId,nonce,auth))))))
        client2.send(PeerPairingTicket.encodeEndpoint("wss://127.0.0.2:53317/linkos"));runCurrent()
        assertFalse(attached);assertTrue(store.rows.isEmpty())
    }
    @Test fun cancellingInvitationDuringKeyReadCannotPublishLateCredentials()=runTest {
        val key=Identity();val store=Store()
        val crypto=StandardTestDispatcher(testScheduler)
        val owner=PairingController(store,key,object:PairingTransport {override suspend fun open(target:PairingTarget):SecureConnection=error("unused")},backgroundScope,crypto)
        runCurrent();owner.listening("wss://127.0.0.1:53317/linkos")
        owner.showPairing();owner.cancelPairing();runCurrent()
        assertEquals("",owner.state.value.pairingQr)
        assertFalse(owner.state.value.automaticPaused)
    }
    @Test fun offlineRevokeWaitsForPendingNonCancellableWriteAndPreventsTrustResurrection()=runTest {
        val host=Identity();val peer=Identity();val backing=Store()
        val peerId=PairingProtocol.fingerprint(peer.publicKey(false))
        backing.rows[peerId]=TrustedComputer(peerId,"平板",PairingProtocol.b64(peer.publicKey(false)),"wss://127.0.0.2:53317/linkos",1)
        val entered=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
        var blocking=false;var removed=0;var attached=false
        val store=object:ComputerStore {
            override suspend fun list()=backing.list()
            override suspend fun save(device:TrustedComputer){if(blocking)withContext(NonCancellable){entered.complete(Unit);release.await();backing.save(device)}else backing.save(device)}
            override suspend fun remove(id:String){removed++;backing.remove(id)}
        }
        val owner=PairingController(store,host,object:PairingTransport {override suspend fun open(target:PairingTarget):SecureConnection=throw TransportUnavailableException("offline")},backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime},extension=object:SessionExtension {
            override fun connected(target:PairingTarget,connection:SecureConnection){attached=true}
            override suspend fun frame(frame:SessionFrame){}
            override fun disconnected(connection:SecureConnection){}
        })
        runCurrent();owner.setAutomaticActive(true);runCurrent()
        owner.listening("wss://127.0.0.1:53317/linkos")
        val server=Pipe(byteArrayOf());val client=Pipe(host.publicKey(false));server.other=client;client.other=server
        owner.incoming(server,"127.0.0.2");runCurrent()
        val nonce=PairingProtocol.fields(client.receive()).getValue("challenge")
        val ownId=PairingProtocol.fingerprint(host.publicKey(false))
        val auth=AuthMessage(mode="resume",public_key=PairingProtocol.b64(peer.publicKey(false)),name="平板",token="")
        blocking=true
        client.send(PairingProtocol.encode(auth.copy(signature=PairingProtocol.b64(peer.sign(PairingProtocol.transcript(ownId,nonce,auth))))))
        client.send(PeerPairingTicket.encodeEndpoint("wss://127.0.0.2:53317/linkos"));runCurrent()
        assertTrue(entered.isCompleted)
        owner.remove(peerId);runCurrent();assertEquals(0,removed)
        release.complete(Unit);runCurrent()
        assertEquals(1,removed);assertTrue(backing.rows.isEmpty());assertTrue(owner.state.value.devices.isEmpty())
        assertNull(owner.state.value.connectedId);assertFalse(attached);assertNull(client.messages.tryReceive().getOrNull())
    }
    @Test fun preferredAuthenticatedIncomingSurvivesSamePeerExplicitDialStartingDuringAuthentication()=runTest {
        val keys=listOf(Identity(),Identity()).sortedBy {PairingProtocol.fingerprint(it.publicKey(false))}
        val peer=keys.first();val host=keys.last();val id=PairingProtocol.fingerprint(peer.publicKey(false))
        val store=Store().apply {rows[id]=TrustedComputer(id,"平板",PairingProtocol.b64(peer.publicKey(false)),"wss://127.0.0.2:53317/linkos",1)}
        val owner=PairingController(store,host,object:PairingTransport {override suspend fun open(target:PairingTarget):SecureConnection=awaitCancellation()},backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime})
        runCurrent();owner.listening("wss://127.0.0.1:53317/linkos")
        val server=Pipe(byteArrayOf());val client=Pipe(host.publicKey(false));server.other=client;client.other=server
        owner.incoming(server,"127.0.0.2");owner.setAutomaticActive(true);owner.resume(store.rows.getValue(id));runCurrent()
        assertTrue(owner.state.value.busy)
        val nonce=PairingProtocol.fields(client.receive()).getValue("challenge")
        val own=PairingProtocol.fingerprint(host.publicKey(false))
        val auth=AuthMessage(mode="resume",public_key=PairingProtocol.b64(peer.publicKey(false)),name="平板",token="")
        client.send(PairingProtocol.encode(auth.copy(signature=PairingProtocol.b64(peer.sign(PairingProtocol.transcript(own,nonce,auth))))))
        client.send(PeerPairingTicket.encodeEndpoint("wss://127.0.0.2:53317/linkos"));runCurrent()
        assertEquals(id,owner.state.value.connectedId);assertFalse(owner.state.value.busy)
        assertEquals("ready",PairingProtocol.fields(client.receive())["type"])
    }
}
