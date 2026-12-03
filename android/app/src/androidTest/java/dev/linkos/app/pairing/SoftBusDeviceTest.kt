package dev.linkos.app.pairing

import dev.linkos.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import java.security.KeyPairGenerator

/** Native-runtime scheduling test; no simulated device is added to production state or UI. */
class SoftBusDeviceTest {
    @Test fun onlyManualSelectionConnectsAndLifecycleCancelsPendingOpen() = runBlocking {
        val pair=KeyPairGenerator.getInstance("EC").apply {initialize(256)}.generateKeyPair()
        val peer=PairingProtocol.fingerprint(pair.public.encoded)
        val saved=TrustedComputer(peer,"Test",PairingProtocol.b64(pair.public.encoded),"wss://127.0.0.1:53317/linkos",0)
        val store=object:ComputerStore {
            override suspend fun list()=listOf(saved)
            override suspend fun save(device:TrustedComputer){error("No authentication expected")}
            override suspend fun remove(id:String){}
        }
        val identity=object:PhoneIdentity {
            override fun publicKey(requireExisting:Boolean)=pair.public.encoded
            override fun sign(bytes:ByteArray):ByteArray=error("No authentication expected")
        }
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
        val first=CompletableDeferred<Unit>();val second=CompletableDeferred<Unit>();val cancelled=CompletableDeferred<Unit>()
        var attempts=0
        val controller=PairingController(store,identity,object:PairingTransport {
            override suspend fun open(target:PairingTarget):SecureConnection {
                attempts++
                if(attempts==1){first.complete(Unit);throw TransportUnavailableException("offline")}
                second.complete(Unit)
                try {awaitCancellation()} finally {cancelled.complete(Unit)}
            }
        },scope)
        try {
            withContext(Dispatchers.Main) {controller.setAutomaticActive(true)}
            withTimeout(3_000){controller.state.first { it.loaded }}
            withContext(Dispatchers.Main){controller.networkAvailable();assertEquals(0,attempts);controller.resume(saved)}
            withTimeout(3_000){first.await()}
            withContext(Dispatchers.Main) {assertFalse(controller.state.value.busy);controller.networkAvailable()}
            delay(250)
            withContext(Dispatchers.Main){assertEquals(1,attempts);controller.resume(saved)}
            withTimeout(3_000){second.await()}
            withContext(Dispatchers.Main) {controller.setAutomaticActive(false)}
            withTimeout(3_000){cancelled.await()}
            withContext(Dispatchers.Main) {
                controller.disconnect();controller.networkAvailable();controller.setAutomaticActive(true)
            }
            delay(250)
            withContext(Dispatchers.Main) {assertEquals(2,attempts);assertTrue(controller.state.value.automaticPaused);assertFalse(controller.state.value.busy)}
        } finally {withContext(Dispatchers.Main){controller.setAutomaticActive(false)};scope.cancel()}
    }
}
