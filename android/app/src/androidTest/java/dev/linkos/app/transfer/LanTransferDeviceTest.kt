package dev.linkos.app.transfer

import android.net.Uri
import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.pairing.*
import dev.linkos.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.RandomAccessFile
import java.security.KeyStore
import java.util.concurrent.atomic.AtomicLong

@RunWith(AndroidJUnit4::class)
class LanTransferDeviceTest {
    @Test fun speedAndInterruptedUpload()=runBlocking<Unit> {
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val bridge=File(ctx.filesDir,"lan-transfer-bridge.json")
        val qr=JSONObject(bridge.readText()).getString("qr");bridge.delete()
        val alias="linkos.test.speed."+System.nanoTime()
        val peer=PairingProtocol.parseQr(qr,System.currentTimeMillis()/1000).serverId
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
        val db=Room.inMemoryDatabaseBuilder(ctx,TrustDatabase::class.java).build()
        val access=AndroidFileAccess(ctx,"Download/LinkOS/TestSpeed/")
        val files=TransferController(access,scope,autoReceive={true},resumeDir=ctx.cacheDir.resolve("test-resume"), resumeEnabled={true})
        val previousReceipts=access.received().map { it.uri }.toSet()
        val speed=LanSpeed(scope,files,ctx.cacheDir)
        val resumed=AtomicLong(0)
        val router=SessionRouter(listOf(LanSpeed::handles to speed,TransferProtocol::handles to files))
        val ext=object:SessionExtension by router {
            override suspend fun frame(frame:SessionFrame){
                if(SessionRouter.controlType(frame)=="resume_accept")resumed.set(TransferProtocol.parse((frame as SessionFrame.Text).value).offset)
                if(LanSpeed.handles(frame) || TransferProtocol.handles(frame))router.frame(frame)
            }
        }
        val prefs=ctx.getSharedPreferences("linkos-chat",0)
        val old=prefs.getBoolean("file-resume",false);prefs.edit().putBoolean("file-resume",true).commit()
        val restoredDown=AtomicLong(0)
        val transport=object:PairingTransport {
            override suspend fun open(target:PairingTarget):SecureConnection {
                val real=PairingClient(ctx).open(target)
                return object:SecureConnection by real {
                    override fun send(text:String){
                        if(text.contains("resume_accept"))restoredDown.set(TransferProtocol.parse(text).offset)
                        real.send(text)
                    }
                }
            }
        }
        val owner=PairingController(RoomComputerStore(db.computers()),PhoneKey(alias),transport,scope,extension=ext)
        val local=File(ctx.cacheDir,"retry-"+System.nanoTime()+".bin")
        try {
            withTimeout(12000){owner.state.first {it.loaded}}
            withContext(Dispatchers.Main){owner.pair(qr)}
            withTimeout(20000){owner.state.first {it.connectedId==peer}}
            withTimeout(10000){speed.state.first {it.running}}
            val result=withTimeout(150000){speed.state.first {!it.running && it.detail.isNotBlank()}}
            assertTrue(result.detail,result.detail.contains("手机下载") && result.detail.contains("手机上传"))
            assertEquals(previousReceipts,access.received().map { it.uri }.toSet())
            assertTrue(ctx.cacheDir.listFiles().orEmpty().none { it.name.startsWith("linkos-speed-") })
            RandomAccessFile(local,"rw").use {it.setLength(80L*1024*1024)}
            withContext(Dispatchers.Main){files.sendTo(peer,access.selected(Uri.fromFile(local)))}
            withTimeout(40000){files.state.first {it.name==local.name && it.bytes>=1048576 && it.active}}
            withContext(Dispatchers.Main){owner.disconnect()}
            val retry=withTimeout(10000){files.retries.first {it.any {r->r.name==local.name}}}.first {it.name==local.name}
            withContext(Dispatchers.Main){owner.resume(owner.state.value.devices.single {it.deviceId==peer})}
            withTimeout(20000){owner.state.first {it.connectedId==peer}}
            withContext(Dispatchers.Main){files.retry(peer,retry.id)}
            val done=withTimeout(90000){files.state.first {it.name==local.name && it.id!=retry.id && it.direction=="send" && !it.active}}
            assertEquals(done.detail,"completed",done.phase);assertTrue("从零重发",resumed.get()>0)
            withTimeout(60000){files.state.first {it.name=="pc-retry-test.bin" && it.direction=="receive" && it.bytes>=1048576 && it.active}}
            withContext(Dispatchers.Main){owner.disconnect()}
            delay(250)
            withContext(Dispatchers.Main){owner.resume(owner.state.value.devices.single {it.deviceId==peer})}
            val returned=withTimeout(90000){files.state.first {it.name=="pc-retry-test.bin" && it.direction=="receive" && it.phase=="completed"}}
            assertEquals(80L*1024*1024,returned.bytes);assertTrue("手机未恢复断点",restoredDown.get()>0)
            access.completed(returned.location)?.let {ctx.contentResolver.delete(it.uri,null,null)}
        } finally {
            withContext(Dispatchers.Main){owner.disconnect()};scope.cancel();db.close();local.delete()
            prefs.edit().putBoolean("file-resume",old).commit()
            KeyStore.getInstance("AndroidKeyStore").apply {load(null);deleteEntry(alias)}
        }
    }
}
