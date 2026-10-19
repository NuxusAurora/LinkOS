package dev.linkos.app.peripherals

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

/** Actual pinned TLS and Camera2 back -> front -> back. Isolated, unpaired API36 only. */
@RunWith(AndroidJUnit4::class)
class CameraFlipBridgeDeviceTest {
    @Test fun confirmedCameraFlipsTwiceWithoutReplacingTheRequest():Unit=runBlocking {
        val instrumentation=InstrumentationRegistry.getInstrumentation()
        val context=instrumentation.targetContext
        val runtime=(context.applicationContext as LinkApplication).runtime
        val input=java.io.File(context.filesDir,"camera-flip-qr.json")
        val qr=input.readText();input.delete();val target=PairingProtocol.parseQr(qr,System.currentTimeMillis()/1000)
        withTimeout(5000){runtime.controller.state.first {it.loaded}}
        check(runtime.controller.state.value.devices.isEmpty()) {"Use an isolated unpaired emulator"}
        val prefs=context.getSharedPreferences("linkos-permission-setup",0)
        val offered=prefs.getBoolean("offered",false);val background=runtime.backgroundEnabled.value
        try {
            prefs.edit().putBoolean("offered",true).commit()
            withContext(Dispatchers.Main){runtime.stopBackground()}
            context.startActivity(Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            instrumentation.uiAutomation.waitForIdle(500,3000)
            withContext(Dispatchers.Main){runtime.controller.pair(qr)}
            withTimeout(20000){runtime.controller.state.first {it.connectedId==target.serverId}}
            val request=withTimeout(15000){runtime.peripherals.state.first {it.requests.any {r->r.op=="camera"}}}.requests.single {it.op=="camera"}
            assertFalse("Remote request must wait for phone confirmation",CaptureService.preview.value.camera)
            context.startActivity(Intent(context,PeripheralActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            instrumentation.uiAutomation.waitForIdle(300,3000)
            // Explicit test consent after the actual authenticated request; permission is granted by the test runner.
            context.startForegroundService(Intent(context,CaptureService::class.java).putExtra("id",request.id))
            withTimeout(20000){CaptureService.preview.first {it.camera && !it.front}}
            val back=CaptureService.preview.value.output
            withTimeout(30000){CaptureService.preview.first {it.camera && it.front}}
            assertTrue(runtime.peripherals.active(request.id))
            withTimeout(5000){while(back!=null && !back.texture.isReleased)delay(50)}
            val front=CaptureService.preview.value.output
            withTimeout(30000){CaptureService.preview.first {it.camera && !it.front}}
            assertTrue(runtime.peripherals.active(request.id))
            withTimeout(5000){while(front!=null && !front.texture.isReleased)delay(50)}
            withTimeout(20000){runtime.peripherals.state.first {it.requests.none {r->r.id==request.id}}}
            withTimeout(10000){CaptureService.preview.first {!it.camera && it.output==null}}
            assertFalse(CaptureService.preview.value.microphone)
            context.startActivity(Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } finally {
            context.stopService(Intent(context,CaptureService::class.java))
            withContext(Dispatchers.Main){if(runtime.controller.state.value.devices.any {it.deviceId==target.serverId})runtime.controller.remove(target.serverId)}
            withTimeout(10000){runtime.controller.state.first {it.devices.none {device->device.deviceId==target.serverId}}}
            withContext(Dispatchers.Main){runtime.setBackgroundEnabled(background)}
            prefs.edit().putBoolean("offered",offered).commit()
        }
    }
}
