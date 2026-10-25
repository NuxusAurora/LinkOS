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

@RunWith(AndroidJUnit4::class)
class AlbumThumbnailBridgeDeviceTest {
    @Test fun realPinnedTlsThumbnailsPreserveImageAndVideoWithoutStartingTransfers()=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val runtime=(context.applicationContext as LinkApplication).runtime
        val input=java.io.File(context.filesDir,"album-thumbnail-qr.json");val qr=input.readText();input.delete()
        val target=PairingProtocol.parseQr(qr,System.currentTimeMillis()/1000)
        AlbumThumbnailFixtures(context).use {fixtures->
            try {
                withTimeout(10000){runtime.controller.state.first {it.loaded}}
                check(runtime.controller.state.value.devices.isEmpty()) {"Use an isolated unpaired AVD"}
                context.getSharedPreferences("linkos-permission-setup",0).edit().putBoolean("offered",true).commit()
                context.startActivity(Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                withContext(Dispatchers.Main){runtime.controller.pair(qr)}
                withTimeout(20000){runtime.controller.state.first {it.connectedId==target.serverId}}
                withTimeout(90000){runtime.chat.state.first {s->s.messages.any {it.text=="album-thumbnail-done"}}}
                fixtures.preserved();assertTrue(runtime.files.state.value.id.isEmpty())
                withContext(Dispatchers.Main){runtime.chat.send("album-thumbnail-originals-preserved")}
                delay(800)
            } finally {
                withContext(Dispatchers.Main){if(runtime.controller.state.value.connectedId==target.serverId)runtime.controller.disconnect();if(runtime.controller.state.value.devices.any {it.deviceId==target.serverId})runtime.controller.remove(target.serverId)}
            }
        }
    }
}
