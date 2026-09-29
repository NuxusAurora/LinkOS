package dev.linkos.core

import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.test.*
import org.junit.Assert.*
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.Signature

@OptIn(ExperimentalCoroutinesApi::class)
class PairingControllerTest {
    private val pair = KeyPairGenerator.getInstance("EC").apply { initialize(256) }.generateKeyPair()
    private val serverId = PairingProtocol.fingerprint(pair.public.encoded)
    private fun qr() = """{"v":1,"name":"PC","server_id":"$serverId","endpoint":"wss://127.0.0.1:53317/linkos","token":"${PairingProtocol.b64(ByteArray(32))}","expires":220}"""
    private val bt = "bt://02:12:34:56:78:9A/linkos"
    private fun dualQr() = qr().dropLast(1) + ",\"alternate_endpoint\":\"$bt\"}"
    private val identity = object : PhoneIdentity {
        override fun publicKey(requireExisting: Boolean) = pair.public.encoded
        override fun sign(bytes: ByteArray) = Signature.getInstance("SHA256withECDSA").run { initSign(pair.private); update(bytes); sign() }
    }
    private class Store : ComputerStore {
        val data = mutableListOf<TrustedComputer>(); var fail = false
        override suspend fun list() = data.toList()
        override suspend fun save(device: TrustedComputer) { check(!fail); data.removeAll { it.deviceId == device.deviceId }; data.add(device) }
        override suspend fun remove(id: String) { data.removeAll { it.deviceId == id } }
    }
    private inner class Socket : SecureConnection {
        val incoming = Channel<String>(8); var closed = false; val sent = mutableListOf<String>()
        override val serverPublicKey = pair.public.encoded
        override suspend fun receive() = incoming.receive()
        override fun send(text: String) { sent.add(text) }
        override fun close() { closed = true; incoming.close() }
        fun challenge() { incoming.trySend("""{"v":1,"type":"challenge","server_id":"$serverId","challenge":"${PairingProtocol.b64(ByteArray(32, { 7 }))}"}""") }
        fun ready() { incoming.trySend("""{"v":1,"type":"ready","server_id":"$serverId","session_id":"${PairingProtocol.b64(ByteArray(32))}"}""") }
    }
    @Test fun readyIsRequiredBeforePersistingAndDisconnectClosesSocket() = runTest {
        val store = Store(); val socket = Socket()
        val controller = PairingController(store,identity,object : PairingTransport { override suspend fun open(target: PairingTarget) = socket },backgroundScope, StandardTestDispatcher(testScheduler)) { 100 }
        runCurrent(); controller.pair(qr()); socket.challenge()
        runCurrent(); assertEquals(1, socket.sent.size)
        assertTrue(store.data.isEmpty()); socket.ready()
        runCurrent(); assertEquals(serverId,controller.state.value.connectedId); assertEquals(1,store.data.size)
        controller.disconnect(); runCurrent(); assertTrue(socket.closed); assertNull(controller.state.value.connectedId)
    }
    @Test fun wrongIdentityNeverSendsCredentialsOrPersists() = runTest {
        val store = Store(); val socket = Socket()
        val controller = PairingController(store,identity,object : PairingTransport { override suspend fun open(target: PairingTarget) = socket },backgroundScope, StandardTestDispatcher(testScheduler)) { 100 }
        runCurrent(); controller.pair(qr().replace(serverId,"a".repeat(64)))
        runCurrent(); assertTrue(socket.closed)
        assertTrue(socket.sent.isEmpty()); assertTrue(store.data.isEmpty()); assertNull(controller.state.value.connectedId)
    }
    @Test fun invalidStoredIdentityBlocksConnections() = runTest {
        val store = Store(); store.data.add(TrustedComputer("a".repeat(64),"PC",PairingProtocol.b64(pair.public.encoded),"wss://127.0.0.1:53317/linkos",0))
        var opened = false
        val controller = PairingController(store,identity,object : PairingTransport { override suspend fun open(target: PairingTarget): SecureConnection { opened = true; error("must not open") } },backgroundScope) { 100 }
        runCurrent(); controller.pair(qr()); runCurrent()
        assertFalse(controller.state.value.loaded); assertFalse(opened)
    }
    @Test fun failedPersistenceNeverReportsConnected() = runTest {
        val store = Store().apply { fail = true }; val socket = Socket()
        val controller = PairingController(store,identity,object : PairingTransport { override suspend fun open(target: PairingTarget) = socket },backgroundScope, StandardTestDispatcher(testScheduler)) { 100 }
        runCurrent(); controller.pair(qr()); socket.challenge(); socket.ready(); runCurrent()
        assertTrue(socket.closed); assertTrue(store.data.isEmpty()); assertNull(controller.state.value.connectedId)
        assertFalse(controller.state.value.busy)
    }
    @Test fun timeoutEndsBusyStateAndExplainsFailure() = runTest {
        val socket = Socket()
        val controller = PairingController(Store(),identity,object : PairingTransport { override suspend fun open(target: PairingTarget) = socket },backgroundScope, StandardTestDispatcher(testScheduler)) { 100 }
        runCurrent(); controller.pair(qr()); runCurrent(); advanceTimeBy(15001); runCurrent()
        assertTrue(socket.closed); assertFalse(controller.state.value.busy)
        assertTrue(controller.state.value.message.contains("超时"))
    }
    @Test fun unavailableWifiFallsBackAndPersistsBothRoutes() = runTest {
        val store=Store(); val socket=Socket(); val attempts=mutableListOf<String>()
        val controller=PairingController(store,identity,object:PairingTransport {
            override suspend fun open(target:PairingTarget):SecureConnection {
                attempts.add(target.endpoint)
                if(!target.endpoint.startsWith("bt://")) throw TransportUnavailableException("offline")
                return socket
            }
        },backgroundScope,StandardTestDispatcher(testScheduler)) {100}
        runCurrent(); controller.pair(dualQr()); socket.challenge(); socket.ready(); runCurrent()
        assertEquals(listOf("wss://127.0.0.1:53317/linkos",bt),attempts)
        assertEquals(bt,controller.state.value.activeEndpoint)
        assertEquals(bt,store.data.single().alternateEndpoint)
        assertTrue(store.data.single().endpoint.startsWith("wss://"))
        controller.setPolicy(TransportPolicy(false,false)); runCurrent()
        assertTrue(socket.closed); assertNull(controller.state.value.connectedId)
        assertEquals(TransportPolicy(false,false),controller.state.value.policy)
    }
    @Test fun tlsRejectionDoesNotTryBluetooth() = runTest {
        var attempts=0
        val controller=PairingController(Store(),identity,object:PairingTransport {
            override suspend fun open(target:PairingTarget):SecureConnection {attempts++; throw SessionAuthenticationException("pin changed")}
        },backgroundScope,StandardTestDispatcher(testScheduler)) {100}
        runCurrent(); controller.pair(dualQr()); runCurrent()
        assertEquals(1,attempts); assertFalse(controller.state.value.busy); assertNull(controller.state.value.connectedId)
    }
    @Test fun authTimeoutNeverReusesPairTokenOnOtherRoute() = runTest {
        val socket=Socket(); var attempts=0
        val controller=PairingController(Store(),identity,object:PairingTransport {
            override suspend fun open(target:PairingTarget):SecureConnection {attempts++; return socket}
        },backgroundScope,StandardTestDispatcher(testScheduler)) {100}
        runCurrent(); controller.pair(dualQr()); socket.challenge(); runCurrent()
        advanceTimeBy(15001); runCurrent()
        assertEquals(1,socket.sent.size); assertEquals(1,attempts); assertTrue(socket.closed)
    }
    @Test fun protocolFailureAfterAuthenticationDoesNotTryAnotherRoute() = runTest {
        val socket=Socket(); var attempts=0
        val controller=PairingController(Store(),identity,object:PairingTransport {
            override suspend fun open(target:PairingTarget):SecureConnection {attempts++; return socket}
        },backgroundScope,StandardTestDispatcher(testScheduler)) {100}
        runCurrent(); controller.pair(dualQr()); socket.challenge(); socket.ready(); runCurrent()
        socket.incoming.close(java.net.ProtocolException("invalid frame")); runCurrent()
        assertEquals(1,attempts); assertTrue(socket.closed); assertNull(controller.state.value.connectedId)
        assertTrue(controller.state.value.message.contains("协议"))
    }
    @Test fun authenticatedDisconnectResumesOverBluetoothWithoutReplayingMessage() = runTest {
        val wifi=Socket(); val bluetooth=Socket(); val attempts=mutableListOf<PairingTarget>(); val store=Store()
        val controller=PairingController(store,identity,object:PairingTransport {
            override suspend fun open(target:PairingTarget):SecureConnection {attempts.add(target); return if(target.endpoint.startsWith("bt://")) bluetooth else wifi}
        },backgroundScope,StandardTestDispatcher(testScheduler)) {100}
        runCurrent(); controller.pair(dualQr()); wifi.challenge(); wifi.ready(); runCurrent()
        wifi.incoming.close(java.io.IOException("lost network")); bluetooth.challenge(); bluetooth.ready(); runCurrent()
        assertEquals(2,attempts.size); assertTrue(attempts[1].token.isEmpty()); assertTrue(wifi.closed)
        assertEquals(bt,controller.state.value.activeEndpoint); assertEquals(1,bluetooth.sent.size)
    }
    @Test fun closingUnusedTransportPreservesSessionAndClosingUsedTransportSwitches() = runTest {
        val wifi=Socket(); val bluetooth=Socket(); var attempts=0
        val controller=PairingController(Store(),identity,object:PairingTransport {
            override suspend fun open(target:PairingTarget):SecureConnection {attempts++; return if(target.endpoint.startsWith("bt://")) bluetooth else wifi}
        },backgroundScope,StandardTestDispatcher(testScheduler)) {100}
        runCurrent(); controller.pair(dualQr()); wifi.challenge(); wifi.ready(); runCurrent()
        controller.setPolicy(TransportPolicy(true,false)); runCurrent()
        assertEquals(1,attempts); assertFalse(wifi.closed)
        controller.setPolicy(TransportPolicy(false,true)); bluetooth.challenge(); bluetooth.ready(); runCurrent()
        assertTrue(wifi.closed); assertEquals(bt,controller.state.value.activeEndpoint)
    }
    @Test fun bothDisabledAndCancellationCannotOpenAnotherRoute() = runTest {
        var attempts=0
        val controller=PairingController(Store(),identity,object:PairingTransport {
            override suspend fun open(target:PairingTarget):SecureConnection {attempts++; awaitCancellation()}
        },backgroundScope,StandardTestDispatcher(testScheduler),initialPolicy=TransportPolicy(false,false)) {100}
        runCurrent(); controller.pair(dualQr()); runCurrent(); assertEquals(0,attempts)
        controller.setPolicy(TransportPolicy()); controller.pair(dualQr()); runCurrent(); assertEquals(1,attempts)
        controller.disconnect(); advanceTimeBy(30001); runCurrent(); assertEquals(1,attempts); assertFalse(controller.state.value.busy)
    }
}
