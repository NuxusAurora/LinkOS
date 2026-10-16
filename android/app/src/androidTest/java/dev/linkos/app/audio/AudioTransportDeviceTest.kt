package dev.linkos.app.audio

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.pairing.*
import dev.linkos.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.security.KeyStore

/** Actual pinned TLS and authenticated session. Platform substitute stays in this test only. */
@RunWith(AndroidJUnit4::class)
class AudioTransportDeviceTest {
    @Test fun shortStereoPacketsBothDirectionsAndExplicitStop() = runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val qrFile=java.io.File(context.filesDir,"audio-qr.json")
        val qr=qrFile.readText();qrFile.delete()
        val target=PairingProtocol.parseQr(qr,System.currentTimeMillis()/1000)
        val alias="linkos.audio.instrumentation.${System.nanoTime()}"
        val databaseName="audio-instrumentation.db"
        val db=Room.databaseBuilder(context,TrustDatabase::class.java,databaseName).openHelperFactory(PreserveTrustOnCorruption()).build()
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main)
        val played=CompletableDeferred<ByteArray>()
        var closes=0
        val audio=AudioShareController({closes++},{_,pcm->played.complete(pcm)})
        val controller=PairingController(RoomComputerStore(db.computers()),PhoneKey(alias),PairingClient(),scope,extension=audio)
        try {
            withTimeout(5000){controller.state.first {it.loaded}}
            withContext(Dispatchers.Main){controller.pair(qr)}
            withTimeout(15000){controller.state.first {it.connectedId==target.serverId}}
            assertFalse(audio.state.value.active)
            val receiver=audio.prepare("phone");audio.activate(receiver)
            assertArrayEquals(byteArrayOf(1,2,3,4),withTimeout(10000){played.await()})
            withTimeout(5000){audio.state.first {it.phase=="streaming"}}
            audio.stop();assertFalse(audio.state.value.active)
            val sender=audio.prepare("computer");audio.activate(sender)
            withTimeout(10000){audio.state.first {it.phase=="ready"}}
            assertTrue(audio.media(sender,byteArrayOf(1,2,3,4)))
            withTimeout(5000){audio.state.first {it.phase=="streaming"}}
            audio.stop();assertEquals(2,closes)
            withContext(Dispatchers.Main){controller.disconnect()}
            assertFalse(audio.state.value.active)
        } finally {
            withContext(Dispatchers.Main){controller.disconnect()};scope.cancel();db.close();context.deleteDatabase(databaseName)
            KeyStore.getInstance("AndroidKeyStore").apply {load(null);deleteEntry(alias)}
        }
    }
}
