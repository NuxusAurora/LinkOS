package dev.linkos.app.transfer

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
import java.io.File
import java.io.FileInputStream
import java.security.KeyStore

@RunWith(AndroidJUnit4::class)
class TransferDeviceTest {
    @Test fun realDoubleDirection100MiB()=runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val qrFile=File(context.filesDir,"transfer-qr.json");check(qrFile.exists());val qr=qrFile.readText();qrFile.delete();val target=PairingProtocol.parseQr(qr,System.currentTimeMillis()/1000)
        val source=File(context.filesDir,"benchmark.mp4");assertEquals(104857600L,source.length())
        val alias="linkos.transfer.test.${System.nanoTime()}";val name="linkos-transfer-test.db";val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main)
        val db=Room.databaseBuilder(context,TrustDatabase::class.java,name).openHelperFactory(PreserveTrustOnCorruption()).build()
        val access=AndroidFileAccess(context,"Download/LinkOS/TestReceived/");access.cleanAbandoned()
        var received:android.net.Uri?=null
        val files=TransferController(ReceiveDestination {fileName ->
            val delegate=access.create(fileName)
            object:PendingFile {
                override val stream=delegate.stream
                override fun commit():String {val location=delegate.commit();return location}
                override fun abort()=delegate.abort()
            }
        },scope)
        val transport=object:PairingTransport {
            override suspend fun open(target:PairingTarget)=PairingClient().open(target).also {assertTrue("Wi-Fi transfer window must be negotiated",it.transferWindowV1);assertTrue("Wi-Fi continuous stream must be negotiated",it.transferStreamV1)}
        }
        // The production connection also negotiates notifications, games and optional modules.
        val fileSession = object : SessionExtension by files {
            override suspend fun frame(frame: SessionFrame) {
                if (TransferProtocol.handles(frame)) files.frame(frame)
                else android.util.Log.d("LinkOSTransferTest", "Ignoring ${SessionRouter.controlType(frame)}")
            }
        }
        val controller=PairingController(RoomComputerStore(db.computers()),PhoneKey(alias),transport,scope,extension=fileSession)
        val failures = setOf("failed", "rejected", "cancelled")
        suspend fun awaitPhase(direction: String, phase: String, timeoutMs: Long): TransferState =
            withTimeout(timeoutMs) {
                files.state.first { it.direction == direction && (it.phase == phase || it.phase in failures) }
            }.also { assertEquals(it.detail, phase, it.phase) }
        val baseline=android.os.Debug.getPss()
        val peak=java.util.concurrent.atomic.AtomicLong(baseline)
        val sample=scope.launch(Dispatchers.IO) {while(isActive) {peak.updateAndGet {value -> maxOf(value,android.os.Debug.getPss())};delay(100)}}
        try {
            withTimeout(5000) {controller.state.first {it.loaded}};withContext(Dispatchers.Main) {controller.pair(qr)}
            withTimeout(25000) {controller.state.first {it.connectedId==target.serverId}}
            withContext(Dispatchers.Main) {files.send(object:SelectedFile {override val name="benchmark.mp4";override fun open()=FileInputStream(source)})}
            val sent=awaitPhase("send", "completed", 240_000)
            assertEquals(source.length(),sent.bytes)
            awaitPhase("receive", "offered", 30_000)
            withContext(Dispatchers.Main) {files.accept()}
            val done=awaitPhase("receive", "completed", 240_000)
            assertEquals(source.length(),done.bytes)
            val collection=android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI
            received=context.contentResolver.query(collection,arrayOf(android.provider.MediaStore.Downloads._ID),"${android.provider.MediaStore.Downloads.RELATIVE_PATH}=? AND ${android.provider.MediaStore.Downloads.OWNER_PACKAGE_NAME}=?",arrayOf("Download/LinkOS/TestReceived/",context.packageName),"${android.provider.MediaStore.Downloads._ID} DESC")!!.use {c->assertTrue(c.moveToFirst());android.content.ContentUris.withAppendedId(collection,c.getLong(0))}
            fun hash(stream:java.io.InputStream):String {val digest=java.security.MessageDigest.getInstance("SHA-256");stream.use {val buffer=ByteArray(65536);while(true) {val n=it.read(buffer);if(n<0)break;digest.update(buffer,0,n)}};return digest.digest().joinToString("") {"%02x".format(it)}}
            assertEquals(hash(FileInputStream(source)),hash(context.contentResolver.openInputStream(received!!)!!))
            val sendRate=100000.0/sent.elapsedMs.coerceAtLeast(1);val receiveRate=100000.0/done.elapsedMs.coerceAtLeast(1)
            File(context.filesDir,"transfer-benchmark.json").writeText("{\"phone_to_pc_ms\":${sent.elapsedMs},\"pc_to_phone_ms\":${done.elapsedMs},\"phone_to_pc_end_to_end_mib_s\":$sendRate,\"pc_to_phone_end_to_end_mib_s\":$receiveRate,\"bytes\":${done.bytes},\"baseline_pss_kib\":$baseline,\"peak_pss_kib\":${peak.get()}}")
        } finally {
            sample.cancel();withContext(Dispatchers.Main) {controller.disconnect()};scope.cancel();db.close();context.deleteDatabase(name);received?.let {context.contentResolver.delete(it,null,null)}
            // Only this test's own dedicated folder; includes a published file if an assertion failed before URI capture.
            val collection=android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI
            context.contentResolver.query(collection,arrayOf(android.provider.MediaStore.Downloads._ID),"${android.provider.MediaStore.Downloads.RELATIVE_PATH}=? AND ${android.provider.MediaStore.Downloads.OWNER_PACKAGE_NAME}=?",arrayOf("Download/LinkOS/TestReceived/",context.packageName),null)?.use {c->while(c.moveToNext())context.contentResolver.delete(android.content.ContentUris.withAppendedId(collection,c.getLong(0)),null,null)}
            KeyStore.getInstance("AndroidKeyStore").apply {load(null);deleteEntry(alias)}
        }
    }
}
