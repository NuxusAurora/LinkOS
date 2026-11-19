package dev.linkos.app.peripherals

import android.os.Environment
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.transfer.AndroidFileAccess
import dev.linkos.core.*
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.CopyOnWriteArrayList

@RunWith(AndroidJUnit4::class)
class AlbumAccessDeviceTest {
    private val context=InstrumentationRegistry.getInstrumentation().targetContext
    private val peer="d".repeat(64)

    @Test fun disabledSharingReportsRecoveryThroughTheActualPeripheralRequest()=runBlocking {
        assertTrue("Run on the test AVD with all-files access allowed",Environment.isExternalStorageManager())
        val prefs=context.getSharedPreferences("linkos-folders",0)
        val key="all-$peer";val existed=prefs.contains(key);val previous=prefs.getBoolean(key,true)
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
        val sent=CopyOnWriteArrayList<String>()
        val socket=object:SecureConnection {
            override val serverPublicKey=byteArrayOf()
            override suspend fun receive():String=error("unused")
            override fun send(text:String){sent+=text}
            override fun sendBinary(bytes:ByteArray){error("No transfer may start")}
            override fun close(){}
        }
        val files=TransferController(ReceiveDestination {error("No destination may be created")},scope)
        val access=PhonePeripherals(context,files,AndroidFileAccess(context),scope,{error("No permission UI may open")},{error("No capture may start")})
        val controller=PeripheralController(access);access.controller=controller
        try {
            access.folders.setAll(peer,false)
            controller.connected(PairingTarget("Test PC",peer,"wss://127.0.0.1:5/linkos"),socket)
            val id="b".repeat(32)
            controller.frame(SessionFrame.Text("""{"v":1,"type":"peripheral_request","id":"$id","op":"album"}"""))
            withTimeout(5000){while(controller.active(id))delay(10)}
            val reply=sent.last()
            assertTrue(reply,reply.contains("\"phase\":\"failed\""))
            assertTrue(reply,reply.contains("共享存储已关闭，请在手机为这台电脑开启共享存储"))
            assertFalse(reply,reply.contains(dev.linkos.core.TransferProtocol.MAX_FILE_LABEL))
            assertFalse(sent.any {it.contains("peripheral_listing") || it.contains("peripheral_delivery")})
        } finally {
            controller.disconnected(socket)
            scope.cancel()
            assertTrue(prefs.edit().apply {if(existed)putBoolean(key,previous)else remove(key)}.commit())
        }
    }

    @Test fun missingAllFilesPermissionReportsTheSystemSetting() {
        assertFalse("Run separately with the test AVD all-files app-op denied",Environment.isExternalStorageManager())
        val failure=runCatching {AlbumMedia(context){true}.list(peer,0)}.exceptionOrNull()
        assertNotNull(failure)
        assertEquals("未允许所有文件访问，请在手机为 LinkOS 开启此权限",failure!!.message)
    }
}
