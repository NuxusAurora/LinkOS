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
    @Test fun startupNetworkHintsAndLifecycleNeverDialSavedDevices() = runTest {
        val store=trustedStore()
        var opens=0
        val controller=PairingController(store,identity,object:PairingTransport {
            override suspend fun open(target:PairingTarget):SecureConnection {
                opens++;throw TransportUnavailableException("offline")
            }
        },backgroundScope,StandardTestDispatcher(testScheduler),meshEnabled=true){100}
        controller.setAutomaticActive(true);runCurrent()
        repeat(3){controller.networkAvailable();advanceTimeBy(60_000);runCurrent()}
        assertEquals(0,opens)
        controller.resume(store.data.single());runCurrent();assertEquals(1,opens)
        controller.setAutomaticActive(false);controller.setAutomaticActive(true)
        controller.allowAutomatic();controller.networkAvailable();advanceTimeBy(120_000);runCurrent()
        assertEquals(1,opens)
    }

    @Test fun sharedNameVectors() {
        val contract=com.google.gson.JsonParser.parseString(javaClass.getResource("/pairing-v1.json")!!.readText()).asJsonObject
        for(v in contract.getAsJsonObject("name_sync").getAsJsonArray("vectors")) {
            val row=v.asJsonObject
            assertEquals(row.toString(),row.get("valid").asBoolean,runCatching {PairingProtocol.parseName(row.get("text").asString)}.isSuccess)
        }
    }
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
    private inner class Socket(override val nameSyncV1:Boolean=false, override val routeSwitchV1:Boolean=false) : SecureConnection {
        val incoming = Channel<String>(8); var closed = false; val sent = mutableListOf<String>()
        override val serverPublicKey = pair.public.encoded
        override suspend fun receive() = incoming.receive()
        override fun send(text: String) { sent.add(text) }
        override fun close() { closed = true; incoming.close() }
        fun challenge() { incoming.trySend("""{"v":1,"type":"challenge","server_id":"$serverId","challenge":"${PairingProtocol.b64(ByteArray(32, { 7 }))}"}""") }
        fun ready() { incoming.trySend("""{"v":1,"type":"ready","server_id":"$serverId","session_id":"${PairingProtocol.b64(ByteArray(32))}"}""") }
    }
    private fun trustedStore() = Store().apply {
        data.add(TrustedComputer(serverId,"PC",PairingProtocol.b64(pair.public.encoded),"wss://127.0.0.1:53317/linkos",100))
    }
    @Test fun masterSwitchClosesTrustSessionAndBlocksEveryPathUntilReenabled()=runTest {
        val store=trustedStore()
        val device=store.data.single()
        val opened=mutableListOf<Socket>()
        val controller=PairingController(store,identity,object:PairingTransport{
            override suspend fun open(target:PairingTarget):SecureConnection=Socket().also { opened+=it }
        },backgroundScope,StandardTestDispatcher(testScheduler)){100}
        runCurrent()
        controller.setAutomaticActive(true);runCurrent()
        assertTrue(opened.isEmpty());controller.resume(device);runCurrent()
        opened.single().challenge();opened.single().ready();runCurrent()
        assertEquals(device.deviceId,controller.state.value.connectedId)
        val policy=controller.state.value.policy
        controller.setConnectionEnabled(false);runCurrent()
        assertNull(controller.state.value.connectedId)
        assertTrue(controller.state.value.onlineIds.isEmpty())
        controller.setAutomaticActive(true);controller.allowAutomatic();controller.joinDevice(device)
        controller.resume(device);controller.pair(qr());controller.pairKey("12345")
        controller.showPairing();controller.networkAvailable()
        assertFalse(controller.switchTransport(device,true,bt))
        assertFalse(controller.switchUsb(device))
        advanceTimeBy(40_000);runCurrent()
        assertEquals(1,opened.size)
        assertFalse(controller.state.value.connectionEnabled)
        assertTrue(controller.state.value.pairingQr.isEmpty())
        assertEquals(policy,controller.state.value.policy)
        assertEquals(device.deviceId,store.data.single().deviceId)
        controller.setConnectionEnabled(true)
        controller.setAutomaticActive(true);runCurrent()
        assertEquals(1,opened.size);controller.resume(device);runCurrent()
        assertEquals(2,opened.size)
        opened.last().challenge();opened.last().ready();runCurrent()
        assertEquals(device.deviceId,controller.state.value.connectedId)
        controller.disconnect()
    }

    @Test fun usbSelectionRetainsBothRadioAddressesAndUsesOriginalIdentity() = runTest {
        val store=trustedStore();store.data[0]=store.data[0].copy(alternateEndpoint=bt)
        val original=store.data.single();val socket=Socket();val attempts=mutableListOf<String>()
        val controller=PairingController(store,identity,object:PairingTransport {
            override suspend fun open(target:PairingTarget):SecureConnection{attempts.add(target.endpoint);assertEquals(serverId,target.serverId);return socket}
        },backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime}){100}
        runCurrent();assertTrue(controller.switchUsb(original));runCurrent();socket.challenge();socket.ready();runCurrent()
        assertEquals(listOf(UsbTransport.ENDPOINT),attempts);assertEquals(UsbTransport.ENDPOINT,controller.state.value.activeEndpoint)
        assertEquals(original,store.data.single());assertTrue(socket.sent.any{it.contains("\"mode\":\"resume\"")})
        controller.disconnect();runCurrent();assertTrue(socket.closed);assertNull(controller.state.value.connectedId)
    }
    @Test fun usbAuthenticationFailureNeverFallsBackOrCreatesTrust() = runTest {
        val store=trustedStore();val original=store.data.single();val attempts=mutableListOf<String>()
        val controller=PairingController(store,identity,object:PairingTransport {
            override suspend fun open(target:PairingTarget):SecureConnection{attempts.add(target.endpoint);throw SessionAuthenticationException("pin mismatch")}
        },backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime}){100}
        runCurrent();controller.switchUsb(original);runCurrent();assertEquals(listOf(UsbTransport.ENDPOINT),attempts)
        assertNull(controller.state.value.connectedId);assertEquals(original,store.data.single())
    }
    @Test fun originalTrustAutomaticallyResumesAfterColdStartAndSeveralDaysWithoutPairingToken() = runTest {
        val store=trustedStore();val original=store.data.single();var clock=100L
        repeat(2) {
            val socket=Socket()
            val controller=PairingController(store,identity,object:PairingTransport {
                override suspend fun open(target:PairingTarget):SecureConnection {
                    assertEquals(original.deviceId,target.serverId);assertEquals("",target.token)
                    return socket
                }
            },backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime}){clock}
            runCurrent();controller.setAutomaticActive(true);controller.resume(original);runCurrent()
            socket.challenge();socket.ready();runCurrent()
            assertEquals(serverId,controller.state.value.connectedId)
            assertEquals(1,store.data.size);assertEquals(original.deviceId,store.data.single().deviceId)
            assertTrue(socket.sent.any {it.contains("\"mode\":\"resume\"")})
            controller.setAutomaticActive(false);runCurrent()
            clock+=3*24*60*60 // Far beyond the original 120-second QR lifetime.
        }
    }
    @Test fun negotiatedNamesPersistWithoutReconnectingAndRefreshOnResume() = runTest {
        val store=trustedStore();val original=store.data.single();var own="原手机";val socket=Socket(true)
        var attached=0;var renamed=""
        val extension=object:SessionExtension {
            override fun connected(target:PairingTarget,connection:SecureConnection){attached++}
            override suspend fun frame(frame:SessionFrame){error("metadata leaked to business")}
            override fun disconnected(connection:SecureConnection){}
            override fun renamed(peerId:String,name:String){assertEquals(serverId,peerId);renamed=name}
        }
        val controller=PairingController(store,identity,object:PairingTransport {override suspend fun open(target:PairingTarget)=socket},backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime},extension=extension,deviceName={own}){100}
        runCurrent();controller.resume(original);socket.challenge();socket.ready();runCurrent()
        assertEquals("原手机",PairingProtocol.parseName(socket.sent.last()))
        own="改名手机";controller.ownNameChanged();assertEquals(own,PairingProtocol.parseName(socket.sent.last()))
        socket.incoming.send(PairingProtocol.encodeName("最新电脑"));runCurrent()
        assertEquals("最新电脑",store.data.single().deviceName);assertEquals("最新电脑",renamed)
        assertEquals(original.copy(deviceName="最新电脑"),store.data.single());assertEquals(1,attached)
        assertEquals(serverId,controller.state.value.connectedId)
        controller.disconnect();controller.ownNameChanged();assertTrue(socket.closed)
    }
    @Test fun malformedOrUnnegotiatedNameCannotOverwriteTrustedData() = runTest {
        for((supported,text) in listOf(false to PairingProtocol.encodeName("不可写"),true to """{"v":1,"type":"device_name","name":""}""",true to """{"v":1,"type":"device_name","name":"a","name":"b"}""")) {
            val store=trustedStore();val original=store.data.single();val socket=Socket(supported)
            val controller=PairingController(store,identity,object:PairingTransport {override suspend fun open(target:PairingTarget)=socket},backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime}){100}
            runCurrent();controller.resume(original);socket.challenge();socket.ready();runCurrent()
            socket.incoming.send(text);runCurrent()
            assertEquals(original,store.data.single());assertNull(controller.state.value.connectedId);assertTrue(socket.closed)
        }
    }
    @Test fun trustedLookupUpdatesRouteOnlyAfterReadyAndKeepsIdentityAndCustomName() = runTest {
        val store=trustedStore();val original=store.data.single();val socket=Socket();var lookups=0
        val newAddress="wss://192.168.43.93:53317/linkos"
        store.rename(serverId,"工作站")
        val controller=PairingController(store,identity,object:PairingTransport {
            override suspend fun open(target:PairingTarget):SecureConnection {assertEquals(serverId,target.serverId);assertEquals(newAddress,target.endpoint);return socket}
        },backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime},trustedResolver=TrustedDeviceResolver {id->assertEquals(serverId,id);lookups++;listOf(newAddress)},deviceName={"我的华为"}) {100}
        runCurrent();controller.resume(controller.state.value.devices.single());socket.challenge();runCurrent()
        assertEquals(1,lookups);assertEquals(original.endpoint,store.data.single().endpoint)
        assertEquals("我的华为",PairingProtocol.fields(socket.sent.single())["name"])
        socket.ready();runCurrent();assertEquals(serverId,controller.state.value.connectedId)
        assertEquals(newAddress,store.data.single().endpoint);assertEquals(original.publicKey,store.data.single().publicKey);assertEquals("工作站",store.data.single().deviceName)
        controller.disconnect()
    }
    @Test fun trustedLookupCannotBypassPinOrTriggerBluetoothFallbackOnIdentityFailure() = runTest {
        val store=trustedStore();var attempts=0
        val controller=PairingController(store,identity,object:PairingTransport {
            override suspend fun open(target:PairingTarget):SecureConnection {attempts++;throw SessionAuthenticationException("bad pin")}
        },backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime},trustedResolver=TrustedDeviceResolver {listOf("wss://192.168.43.93:53317/linkos")}) {100}
        runCurrent();controller.resume(store.data.single());runCurrent()
        assertEquals(1,attempts);assertEquals("wss://127.0.0.1:53317/linkos",store.data.single().endpoint);assertNull(controller.state.value.connectedId)
    }
    @Test fun trustedLookupWithoutAnEnabledCachedRouteEndsBusyAndRetriesLater() = runTest {
        for(mode in listOf("empty","failure","timeout")) {
            var lookups=0;var opened=0;val store=trustedStore()
            store.data[0]=store.data.single().copy(endpoint=bt)
            val original=store.data.single()
            val controller=PairingController(store,identity,object:PairingTransport {
                override suspend fun open(target:PairingTarget):SecureConnection {opened++;error("no route")}
            },backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime},initialPolicy=TransportPolicy(true,false),trustedResolver=TrustedDeviceResolver {
                lookups++
                when(mode){"failure"->throw java.io.IOException("network away");"timeout"->delay(3000)}
                emptyList()
            }) {100}
            runCurrent();controller.setAutomaticActive(true);controller.resume(original);runCurrent();advanceTimeBy(2501);runCurrent()
            assertFalse(controller.state.value.busy);assertEquals(0,opened);assertEquals(original,store.data.single())
            assertEquals(1,lookups);assertTrue(controller.state.value.message.contains("暂未找到"))
            advanceTimeBy(5001);runCurrent();assertEquals(1,lookups)
            controller.setAutomaticActive(false);assertFalse(controller.state.value.busy)
        }
    }
    @Test fun trustedLookupCancellationAndDisabledWifiDoNotOpenDiscoveredSocket() = runTest {
        for(disabled in listOf(false,true)) {
            var lookups=0;var cancelled=false;var opened=0;val store=trustedStore()
            val controller=PairingController(store,identity,object:PairingTransport {override suspend fun open(target:PairingTarget):SecureConnection {opened++;throw TransportUnavailableException("away")}},
                backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime},initialPolicy=TransportPolicy(!disabled,false),trustedResolver=TrustedDeviceResolver {
                    lookups++;try {delay(1000);listOf("wss://192.168.43.93:53317/linkos")}finally {cancelled=true}
                }) {100}
            runCurrent();controller.resume(store.data.single());runCurrent();controller.disconnect();advanceTimeBy(2000);runCurrent()
            assertEquals(if(disabled)0 else 1,lookups);assertEquals(!disabled,cancelled);assertEquals(0,opened);assertFalse(controller.state.value.busy)
        }
    }
    @Test fun keyPairingUsesOriginalReadyAndPersistenceBoundary() = runTest {
        for(failSave in listOf(false,true)) {
            val store=Store().apply { fail=failSave }; val socket=Socket(); var lookups=0
            val controller=PairingController(store,identity,object:PairingTransport {
                override suspend fun open(target:PairingTarget):SecureConnection {return socket}
            },backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime},keyResolver=PairingKeyResolver { key, _ ->
                assertEquals("01234",key); lookups++; PairingProtocol.parseQr(qr(),100)
            }) {100}
            runCurrent(); controller.pairKey("01234"); socket.challenge(); runCurrent()
            assertEquals(1,lookups); assertTrue(store.data.isEmpty()); assertNull(controller.state.value.connectedId)
            assertTrue(socket.sent.single().contains("\"mode\":\"pair\""))
            socket.ready(); runCurrent()
            assertEquals(if(failSave) null else serverId,controller.state.value.connectedId)
            if(failSave) assertTrue(socket.closed) else assertEquals(1,store.data.size)
            controller.disconnect(); runCurrent()
        }
    }
    @Test fun keyLookupRejectsFormatExpiryAndCancelsOnPolicyOrLifecycleChange() = runTest {
        for(cancel in listOf("disconnect","policy","lifecycle","expired")) {
            var opened=0; var lookups=0; var at=100L
            val controller=PairingController(Store(),identity,object:PairingTransport {
                override suspend fun open(target:PairingTarget):SecureConnection {opened++;return Socket()}
            },backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime},keyResolver=PairingKeyResolver { _, _ ->
                lookups++; delay(1000); PairingProtocol.parseQr(qr(),100)
            }) {at}
            runCurrent(); controller.pairKey("1234"); runCurrent(); assertEquals(0,lookups)
            controller.pairKey("01234"); runCurrent(); assertTrue(controller.state.value.keySearching)
            when(cancel) {
                "disconnect" -> controller.disconnect()
                "policy" -> controller.setPolicy(TransportPolicy(false,true))
                "lifecycle" -> controller.setAutomaticActive(false)
                else -> at=220
            }
            advanceTimeBy(1001); runCurrent()
            assertEquals(0,opened); assertFalse(controller.state.value.busy); assertFalse(controller.state.value.keySearching)
        }
    }
    @Test fun automaticAuthenticationFailureRequiresExplicitRetry() = runTest {
        var attempts=0
        val store=trustedStore()
        val controller=PairingController(store,identity,object:PairingTransport {
            override suspend fun open(target:PairingTarget):SecureConnection {attempts++; throw SessionAuthenticationException("wrong pin")}
        },backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime}) {100}
        runCurrent();controller.setAutomaticActive(true);controller.resume(store.data.single()); runCurrent(); advanceTimeBy(20000); runCurrent()
        assertEquals(1,attempts); assertTrue(controller.state.value.message.contains("校验失败"))
        controller.resume(store.data.single()); runCurrent(); assertEquals(2,attempts)
    }
    @Test fun automaticDoesNotConnectUnknownRemovedOrDisabledDevices() = runTest {
        var attempts=0; val store=trustedStore()
        val controller=PairingController(store,identity,object:PairingTransport {
            override suspend fun open(target:PairingTarget):SecureConnection {attempts++; throw TransportUnavailableException("away")}
        },backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime},initialPolicy=TransportPolicy(false,false)) {100}
        controller.setAutomaticActive(true); runCurrent(); advanceTimeBy(10001); runCurrent(); assertEquals(0,attempts)
        controller.setPolicy(TransportPolicy());runCurrent();assertEquals(0,attempts)
        controller.resume(store.data.single());runCurrent();assertEquals(1,attempts)
        advanceTimeBy(5001); runCurrent(); assertEquals(1,attempts)
        controller.remove(serverId); runCurrent(); advanceTimeBy(15001); runCurrent(); assertEquals(1,attempts)
        assertTrue(controller.state.value.devices.isEmpty())
    }
    @Test fun automaticReconnectAfterConnectedNetworkLossDoesNotReplayBusiness() = runTest {
        val first=Socket(); val second=Socket(); var attempts=0
        val controller=PairingController(trustedStore(),identity,object:PairingTransport {
            override suspend fun open(target:PairingTarget):SecureConnection {attempts++; return if(attempts==1)first else second}
        },backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime}) {100}
        first.challenge(); first.ready(); controller.setAutomaticActive(true); runCurrent();controller.resume(controller.state.value.devices.single());runCurrent()
        assertEquals(serverId,controller.state.value.connectedId)
        first.incoming.close(java.io.IOException("away")); runCurrent()
        second.challenge(); second.ready(); advanceTimeBy(5001); runCurrent()
        assertTrue(first.closed);assertEquals(1,attempts);assertNull(controller.state.value.connectedId)
        controller.resume(controller.state.value.devices.single());runCurrent();assertEquals(2,attempts); assertEquals(1,second.sent.size)
        assertEquals(serverId,controller.state.value.connectedId)
    }
    @Test fun automaticRevocationDoesNotReconnect() = runTest {
        val socket=Socket(); var attempts=0
        val controller=PairingController(trustedStore(),identity,object:PairingTransport {
            override suspend fun open(target:PairingTarget):SecureConnection {attempts++; return socket}
        },backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime}) {100}
        socket.challenge(); socket.ready(); controller.setAutomaticActive(true); runCurrent();controller.resume(controller.state.value.devices.single());runCurrent()
        socket.incoming.trySend("{\"type\":\"revoked\"}"); runCurrent(); advanceTimeBy(20001); runCurrent()
        assertEquals(1,attempts); assertNull(controller.state.value.connectedId)
    }
    @Test fun unavailablePeerDoesNotInterruptTheCurrentSession() = runTest {
        val store=trustedStore()
        val first=store.data.single()
        val key=KeyPairGenerator.getInstance("EC").apply {initialize(256)}.generateKeyPair().public.encoded
        val away=TrustedComputer(PairingProtocol.fingerprint(key),"Offline",PairingProtocol.b64(key),"wss://127.0.0.2:53317/linkos",0)
        store.data.add(away)
        val socket=Socket().apply {challenge();ready()}
        val incoming=mutableListOf<String>()
        val service=object:SessionExtension {
            override fun connected(target:PairingTarget,connection:SecureConnection){}
            override fun disconnected(connection:SecureConnection){}
            override suspend fun frame(frame:SessionFrame){incoming.add((frame as SessionFrame.Text).value)}
        }
        val controller=PairingController(store,identity,object:PairingTransport {
            override suspend fun open(target:PairingTarget):SecureConnection {
                if(target.serverId==first.deviceId)return socket
                delay(1000);throw TransportUnavailableException("offline")
            }
        },backgroundScope,StandardTestDispatcher(testScheduler),extension=service){100}
        runCurrent();controller.resume(first);runCurrent()
        controller.resume(away);runCurrent()
        socket.incoming.trySend("during");runCurrent()
        advanceTimeBy(120_000);runCurrent()
        socket.incoming.trySend("after");runCurrent()
        assertEquals(listOf("during","after"),incoming)
        assertEquals(first.deviceId,controller.state.value.connectedId)
        assertFalse(controller.state.value.busy);assertFalse(socket.closed)
    }
    @Test fun automaticDoesNotRepeatUncertainAuthenticationOrFailedPersistence() = runTest {
        for(failSave in listOf(false,true)) {
            val store=trustedStore().apply {fail=failSave}; val socket=Socket(); var attempts=0
            val controller=PairingController(store,identity,object:PairingTransport {
                override suspend fun open(target:PairingTarget):SecureConnection {attempts++; return socket}
            },backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime}) {100}
            socket.challenge(); if(failSave)socket.ready()
            controller.setAutomaticActive(true);runCurrent();controller.resume(store.data.single());runCurrent(); advanceTimeBy(30001); runCurrent()
            assertEquals(1,attempts); assertNull(controller.state.value.connectedId)
            controller.setAutomaticActive(false)
        }
    }
    @Test fun readyIsRequiredBeforePersistingAndDisconnectClosesSocket() = runTest {
        val store = Store(); val socket = Socket()
        val controller = PairingController(store,identity,object : PairingTransport { override suspend fun open(target: PairingTarget) = socket },backgroundScope, StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime}) { 100 }
        runCurrent(); controller.pair(qr()); socket.challenge()
        runCurrent(); assertEquals(1, socket.sent.size)
        assertTrue(store.data.isEmpty()); socket.ready()
        runCurrent(); assertEquals(serverId,controller.state.value.connectedId); assertEquals(1,store.data.size)
        controller.disconnect(); runCurrent(); assertTrue(socket.closed); assertNull(controller.state.value.connectedId)
    }
    @Test fun wrongIdentityNeverSendsCredentialsOrPersists() = runTest {
        val store = Store(); val socket = Socket()
        val controller = PairingController(store,identity,object : PairingTransport { override suspend fun open(target: PairingTarget) = socket },backgroundScope, StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime}) { 100 }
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
        val controller = PairingController(store,identity,object : PairingTransport { override suspend fun open(target: PairingTarget) = socket },backgroundScope, StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime}) { 100 }
        runCurrent(); controller.pair(qr()); socket.challenge(); socket.ready(); runCurrent()
        assertTrue(socket.closed); assertTrue(store.data.isEmpty()); assertNull(controller.state.value.connectedId)
        assertFalse(controller.state.value.busy)
    }
    @Test fun timeoutEndsBusyStateAndExplainsFailure() = runTest {
        val socket = Socket()
        val controller = PairingController(Store(),identity,object : PairingTransport { override suspend fun open(target: PairingTarget) = socket },backgroundScope, StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime}) { 100 }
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
        },backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime}) {100}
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
        },backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime}) {100}
        runCurrent(); controller.pair(dualQr()); runCurrent()
        assertEquals(1,attempts); assertFalse(controller.state.value.busy); assertNull(controller.state.value.connectedId)
    }
    @Test fun authTimeoutNeverReusesPairTokenOnOtherRoute() = runTest {
        val socket=Socket(); var attempts=0
        val controller=PairingController(Store(),identity,object:PairingTransport {
            override suspend fun open(target:PairingTarget):SecureConnection {attempts++; return socket}
        },backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime}) {100}
        runCurrent(); controller.pair(dualQr()); socket.challenge(); runCurrent()
        advanceTimeBy(15001); runCurrent()
        assertEquals(1,socket.sent.size); assertEquals(2,attempts); assertTrue(socket.closed)
    }
    @Test fun protocolFailureAfterAuthenticationDoesNotTryAnotherRoute() = runTest {
        val socket=Socket(); var attempts=0
        val controller=PairingController(Store(),identity,object:PairingTransport {
            override suspend fun open(target:PairingTarget):SecureConnection {attempts++; return socket}
        },backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime}) {100}
        runCurrent(); controller.pair(dualQr()); socket.challenge(); socket.ready(); runCurrent()
        socket.incoming.close(java.net.ProtocolException("invalid frame")); runCurrent()
        assertEquals(2,attempts); assertTrue(socket.closed); assertNull(controller.state.value.connectedId)
        assertTrue(controller.state.value.message.contains("协议"))
    }
    @Test fun authenticatedDisconnectWaitsForExplicitResumeWithoutReplayingMessage() = runTest {
        val wifi=Socket(); val bluetooth=Socket(); val attempts=mutableListOf<PairingTarget>(); val store=Store()
        val controller=PairingController(store,identity,object:PairingTransport {
            override suspend fun open(target:PairingTarget):SecureConnection {attempts.add(target); return if (!target.endpoint.startsWith("bt://")) wifi else if (target.token.isEmpty()) bluetooth else Socket()}
        },backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime}) {100}
        runCurrent(); controller.pair(dualQr()); wifi.challenge(); wifi.ready(); runCurrent()
        wifi.incoming.close(java.io.IOException("lost network")); bluetooth.challenge(); bluetooth.ready(); runCurrent()
        assertEquals(2,attempts.size); assertNull(controller.state.value.connectedId); assertTrue(wifi.closed)
        controller.switchTransport(store.data.single(),true);runCurrent()
        assertEquals(3,attempts.size);assertTrue(attempts.last().token.isEmpty())
        assertEquals(bt,controller.state.value.activeEndpoint); assertEquals(1,bluetooth.sent.size)
    }
    @Test fun closingUsedTransportWaitsForExplicitSelection() = runTest {
        val wifi=Socket(); val bluetooth=Socket(); var attempts=0
        val controller=PairingController(Store(),identity,object:PairingTransport {
            override suspend fun open(target:PairingTarget):SecureConnection {attempts++; return if (!target.endpoint.startsWith("bt://")) wifi else if (target.token.isEmpty()) bluetooth else Socket()}
        },backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime}) {100}
        runCurrent(); controller.pair(dualQr()); wifi.challenge(); wifi.ready(); runCurrent()
        controller.setPolicy(TransportPolicy(true,false)); runCurrent()
        assertEquals(2,attempts); assertFalse(wifi.closed)
        controller.setPolicy(TransportPolicy(false,true)); bluetooth.challenge(); bluetooth.ready(); runCurrent()
        assertTrue(wifi.closed);assertEquals(2,attempts);assertNull(controller.state.value.connectedId)
        controller.switchTransport(controller.state.value.devices.single(),true);runCurrent()
        assertEquals(bt,controller.state.value.activeEndpoint)
    }
    @Test fun directSelectionReplacesSessionBothWaysAndNeverReusesPairToken() = runTest {
        val store=Store();val sockets=mutableListOf<Socket>();val attempts=mutableListOf<PairingTarget>();var detached=0
        val controller=PairingController(store,identity,object:PairingTransport {
            override suspend fun open(target:PairingTarget):SecureConnection {attempts.add(target);return Socket().also{sockets.add(it);it.challenge();it.ready()}}
        },backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime},extension=object:SessionExtension {
            override fun connected(target:PairingTarget,connection:SecureConnection){}
            override suspend fun frame(frame:SessionFrame){}
            override fun disconnected(connection:SecureConnection){detached++}
        }) {100}
        runCurrent();controller.pair(dualQr());runCurrent()
        val device=store.data.single()
        assertTrue(controller.switchTransport(device,true));runCurrent()
        assertTrue(sockets[0].closed);assertEquals(bt,controller.state.value.activeEndpoint)
        assertTrue(detached>=1);assertTrue(attempts[2].token.isEmpty())
        assertEquals(TransportPolicy(true,true),controller.state.value.policy)
        assertTrue(controller.switchTransport(device,true));runCurrent();assertEquals(3,attempts.size)
        assertTrue(controller.switchTransport(device,false));runCurrent()
        assertTrue(sockets[2].closed);assertEquals(TransportPolicy(true,true),controller.state.value.policy)
        assertTrue(controller.state.value.activeEndpoint.startsWith("wss://"));assertEquals(4,attempts.size)
        assertEquals(device.deviceId,store.data.single().deviceId);assertEquals(device.publicKey,store.data.single().publicKey)
        controller.disconnect();runCurrent();assertNull(controller.state.value.connectedId)
    }
    @Test fun missingBluetoothAddressPreservesCurrentSessionAndPolicy() = runTest {
        val socket=Socket();val store=Store()
        val controller=PairingController(store,identity,object:PairingTransport {override suspend fun open(target:PairingTarget)=socket},backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime}){100}
        runCurrent();controller.pair(qr());socket.challenge();socket.ready();runCurrent()
        assertFalse(controller.switchTransport(store.data.single(),true));runCurrent()
        assertFalse(socket.closed);assertEquals(serverId,controller.state.value.connectedId);assertEquals(TransportPolicy(),controller.state.value.policy)
    }
    @Test fun failedSwitchKeepsOriginalSocketAndChat() = runTest {
        val store=Store();val socket=Socket();val attempts=mutableListOf<String>()
        val chat=ChatController()
        val controller=PairingController(store,identity,object:PairingTransport {
            override suspend fun open(target:PairingTarget):SecureConnection {attempts.add(target.endpoint);if(target.endpoint==bt)throw TransportUnavailableException("off");return socket}
        },backgroundScope,StandardTestDispatcher(testScheduler),extension=chat,softBus=SoftBusCore{testScheduler.currentTime}){100}
        runCurrent();controller.pair(dualQr());socket.challenge();socket.ready();runCurrent()
        assertTrue(controller.switchTransport(store.data.single(),true));runCurrent()
        assertFalse(socket.closed);assertEquals(serverId,controller.state.value.connectedId);assertFalse(controller.state.value.busy)
        assertEquals(listOf("wss://127.0.0.1:53317/linkos",bt,bt),attempts);assertEquals(1,store.data.size)
        chat.send("仍走原连接")
        assertEquals("仍走原连接", ChatProtocol.parse(socket.sent.last()).text)
    }

    @Test fun switchingBothWaysKeepsOnlineAndMovesChatOnlyAfterReady() = runTest {
        val store = trustedStore().apply { data[0] = data.single().copy(alternateEndpoint = bt) }
        val device = store.data.single()
        val sockets = ArrayDeque(listOf(Socket(), Socket(), Socket()))
        val wifi = sockets[0]; val bluetooth = sockets[1]; val nextWifi = sockets[2]
        val chat = ChatController()
        val router = SessionRouter(listOf(ChatProtocol::handles to chat))
        val controller = PairingController(store, identity, object : PairingTransport {
            override suspend fun open(target: PairingTarget): SecureConnection = sockets.removeFirst()
        }, backgroundScope, StandardTestDispatcher(testScheduler), extension = PeerSessionRouter(router, router)) { 100 }
        runCurrent()
        controller.switchTransport(device, false)
        wifi.challenge(); wifi.ready(); runCurrent()
        val pairingIds = mutableListOf<String?>()
        val chatIds = mutableListOf<String?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { controller.state.collect { pairingIds.add(it.connectedId) } }
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { chat.state.collect { chatIds.add(it.connectedId) } }

        for ((old, target, useBluetooth) in listOf(Triple(wifi, bluetooth, true), Triple(bluetooth, nextWifi, false))) {
            assertTrue(controller.switchTransport(device, useBluetooth))
            target.challenge(); runCurrent()
            assertFalse(old.closed)
            assertEquals(serverId, controller.state.value.connectedId)
            assertEquals(if (useBluetooth) device.endpoint else bt, controller.state.value.activeEndpoint)
            chat.send("换路验证期间")
            val pending = ChatProtocol.parse(old.sent.last())
            old.incoming.send(ChatProtocol.encode(ChatControl(type = "chat_ack", id = pending.id)))
            runCurrent()
            assertEquals("delivered", chat.state.value.messages.last().status)

            target.ready(); runCurrent()
            assertTrue(old.closed)
            assertEquals(if (useBluetooth) bt else device.endpoint, controller.state.value.activeEndpoint)
            chat.send("新通道")
            val sent = ChatProtocol.parse(target.sent.last())
            target.incoming.send(ChatProtocol.encode(ChatControl(type = "chat_ack", id = sent.id)))
            val replyId = (if (useBluetooth) "c" else "d").repeat(32)
            target.incoming.send(ChatProtocol.encode(ChatControl(type = "chat", id = replyId, text = "对端回复")))
            runCurrent()
            assertEquals("delivered", chat.state.value.messages.first { it.id == sent.id }.status)
            assertEquals("对端回复", chat.state.value.messages.last().text)
            assertEquals("chat_ack", ChatProtocol.parse(target.sent.last()).type)
        }
        assertTrue(pairingIds.isNotEmpty() && pairingIds.all { it == serverId })
        assertTrue(chatIds.isNotEmpty() && chatIds.all { it == serverId })
        controller.disconnect(); runCurrent()
        assertNull(controller.state.value.connectedId)
        assertNull(chat.state.value.connectedId)
    }
    @Test fun authenticatedRemoteSwitchPreservesEnabledRoutesAndTriesRequestedFirst() = runTest {
        val store=trustedStore().apply { data[0]=data.single().copy(alternateEndpoint=bt) }
        val wifi=Socket(routeSwitchV1=true);val bluetooth=Socket(routeSwitchV1=true);val attempts=mutableListOf<String>()
        val controller=PairingController(store,identity,object:PairingTransport {
            override suspend fun open(target:PairingTarget):SecureConnection { attempts.add(target.endpoint);return if(target.endpoint==bt) bluetooth else wifi }
        },backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime}){100}
        wifi.challenge();wifi.ready();bluetooth.challenge();bluetooth.ready()
        controller.setAutomaticActive(true);runCurrent();controller.switchTransport(store.data.single(),false);runCurrent()
        wifi.incoming.send("{\"type\":\"route_switch\",\"transport\":\"bluetooth\"}");runCurrent()
        assertEquals(listOf(store.data.single().endpoint,bt),attempts)
        assertEquals(bt,controller.state.value.activeEndpoint)
        assertEquals(TransportPolicy(),controller.state.value.policy)
    }
    @Test fun remoteSwitchCannotEnableExplicitlyDisabledRoute() = runTest {
        val store=trustedStore().apply { data[0]=data.single().copy(alternateEndpoint=bt) }
        val wifi=Socket(routeSwitchV1=true);var opens=0
        val controller=PairingController(store,identity,object:PairingTransport {
            override suspend fun open(target:PairingTarget):SecureConnection { opens++;return wifi }
        },backgroundScope,StandardTestDispatcher(testScheduler),initialPolicy=TransportPolicy(true,false),softBus=SoftBusCore{testScheduler.currentTime}){100}
        wifi.challenge();wifi.ready();controller.setAutomaticActive(true);runCurrent();controller.resume(store.data.single());runCurrent()
        wifi.incoming.send("{\"type\":\"route_switch\",\"transport\":\"bluetooth\"}");runCurrent()
        assertEquals(1,opens);assertEquals(TransportPolicy(true,false),controller.state.value.policy)
        assertFalse(wifi.closed);assertEquals(serverId,controller.state.value.connectedId)
    }
    @Test fun bluetoothCanWinWhileWifiIsStillOpening() = runTest {
        val bluetooth = Socket()
        var wifiCancelled = false
        val transport = object : PairingTransport {
            override suspend fun open(target: PairingTarget): SecureConnection {
                if (target.endpoint == bt) return bluetooth
                try { awaitCancellation() } finally { wifiCancelled = true }
            }
        }
        val controller = PairingController(Store(), identity, transport, backgroundScope,
            StandardTestDispatcher(testScheduler), softBus = SoftBusCore { testScheduler.currentTime }) { 100 }
        runCurrent()
        controller.pair(dualQr())
        bluetooth.challenge()
        bluetooth.ready()
        runCurrent()
        assertTrue(wifiCancelled)
        assertEquals(bt, controller.state.value.activeEndpoint)
        assertEquals(1, bluetooth.sent.size)
    }

    @Test fun trustedBluetoothDoesNotWaitForWifiDiscoveryOrUpgradeLater() = runTest {
        val store = trustedStore().apply { data[0] = data.single().copy(endpoint = bt) }
        val bluetooth = Socket()
        var lookupCancelled = false
        val attempts = mutableListOf<String>()
        val controller = PairingController(store, identity, object : PairingTransport {
            override suspend fun open(target: PairingTarget): SecureConnection {
                attempts.add(target.endpoint)
                assertEquals(bt, target.endpoint)
                return bluetooth
            }
        }, backgroundScope, StandardTestDispatcher(testScheduler), trustedResolver = TrustedDeviceResolver {
            try { awaitCancellation() } finally { lookupCancelled = true }
        }) { 100 }
        runCurrent()
        controller.resume(store.data.single())
        bluetooth.challenge(); bluetooth.ready(); runCurrent()
        assertEquals(bt, controller.state.value.activeEndpoint)
        assertTrue(lookupCancelled)
        controller.networkAvailable()
        controller.resume(store.data.single())
        advanceTimeBy(20_000); runCurrent()
        assertEquals(listOf(bt), attempts)
        assertEquals(serverId, controller.state.value.connectedId)
    }
    @Test fun bothDisabledAndCancellationCannotOpenAnotherRoute() = runTest {
        var attempts=0
        val controller=PairingController(Store(),identity,object:PairingTransport {
            override suspend fun open(target:PairingTarget):SecureConnection {attempts++; awaitCancellation()}
        },backgroundScope,StandardTestDispatcher(testScheduler),softBus=SoftBusCore{testScheduler.currentTime},initialPolicy=TransportPolicy(false,false)) {100}
        runCurrent(); controller.pair(dualQr()); runCurrent(); assertEquals(0,attempts)
        controller.setPolicy(TransportPolicy()); controller.pair(dualQr()); runCurrent(); assertEquals(2,attempts)
        controller.disconnect(); advanceTimeBy(30001); runCurrent(); assertEquals(2,attempts); assertFalse(controller.state.value.busy)
    }
}
