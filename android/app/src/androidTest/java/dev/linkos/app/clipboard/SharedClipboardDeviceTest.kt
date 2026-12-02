package dev.linkos.app.clipboard

import android.content.ClipboardManager
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.LinkApplication
import dev.linkos.app.MainActivity
import dev.linkos.core.PairingProtocol
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Uses the actual EXE QR, app identity, authenticated session, native clipboards and system SMS broadcast. */
@RunWith(AndroidJUnit4::class)
class SharedClipboardDeviceTest {
    @Test fun realSessionClipboardAndNewSms()=runBlocking {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val context=instrumentation.targetContext
        val runtime=(context.applicationContext as LinkApplication).runtime
        val qrFile=File(context.filesDir,"clipboard-qr.json")
        val qr=qrFile.readText();qrFile.delete()
        val target=PairingProtocol.parseQr(qr,System.currentTimeMillis()/1000)
        val report=File(context.filesDir,"clipboard-report.json")
        val enabled=runtime.clipboard.state.value.enabled;val otp=runtime.otpEnabled.value
        val background=runtime.backgroundEnabled.value
        fun phase(value:String){report.writeText("""{"phase":"$value"}""")}
        suspend fun clipboardEquals(text:String)=withContext(Dispatchers.Main){runtime.clipboardAccess.read()==text}
        try {
            withTimeout(5000){runtime.controller.state.first {it.loaded}}
            check(runtime.controller.state.value.devices.none {it.deviceId==target.serverId}){"Test EXE must have a fresh identity"}
            withContext(Dispatchers.Main){runtime.stopBackground();runtime.controller.disconnect();runtime.setClipboard(true);runtime.setOtp(false)}
            context.startActivity(Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("chat",true))
            delay(1000)
            withContext(Dispatchers.Main){runtime.controller.pair(qr)}
            withTimeout(25000){runtime.controller.state.first {it.connectedId==target.serverId}}
            phase("paired")
            delay(3000)
            assertFalse("Disable emulator host clipboard sharing before testing LinkOS",clipboardEquals("LinkOS host-only preflight"))
            phase("clipboard_independent")
            withTimeout(45000){runtime.clipboard.state.first {it.enabled && it.peerEnabled && it.connected}}
            withContext(Dispatchers.Main){context.getSystemService(ClipboardManager::class.java).setPrimaryClip(android.content.ClipData.newPlainText("Local copy","phone clipboard 文本"))}
            withTimeout(10000){runtime.clipboard.state.first {it.detail in setOf("已同步到电脑","已同步到组网设备")}}
            phase("await_pc")
            withTimeout(30000){while(!clipboardEquals("desktop clipboard 文本"))delay(100)}
            if(InstrumentationRegistry.getArguments().getString("island")=="true")
                IslandClipboardScenario.verify(runtime,::phase)
            withContext(Dispatchers.Main){runtime.setOtp(true)}
            phase("await_sms")
            withTimeout(30000){while(!clipboardEquals("012345"))delay(100)}
            withTimeout(10000){runtime.clipboard.state.first {it.detail=="已同步到电脑"}}
            withContext(Dispatchers.Main){runtime.setOtp(false)}
            phase("await_disabled_sms")
            delay(5000)
            assertTrue(clipboardEquals("012345"))
            withContext(Dispatchers.Main){runtime.setClipboard(false)}
            phase("await_disabled_pc")
            delay(5000)
            assertTrue(clipboardEquals("012345"))
            phase("passed")
        } finally {
            withContext(Dispatchers.Main){
                runtime.setClipboard(false);runtime.setOtp(false)
                runtime.controller.remove(target.serverId)
            }
            withTimeoutOrNull(5000){runtime.controller.state.first {it.devices.none {d->d.deviceId==target.serverId}}}
            withContext(Dispatchers.Main){
                runtime.controller.disconnect();runtime.setClipboard(enabled);runtime.setOtp(otp);runtime.setBackgroundEnabled(background)
                context.getSystemService(ClipboardManager::class.java).clearPrimaryClip()
            }
        }
    }
}
