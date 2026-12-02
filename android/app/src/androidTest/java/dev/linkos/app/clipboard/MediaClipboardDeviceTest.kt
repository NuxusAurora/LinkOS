package dev.linkos.app.clipboard

import android.content.*
import android.net.Uri
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import com.google.zxing.*
import com.google.zxing.common.HybridBinarizer
import dev.linkos.app.LinkApplication
import dev.linkos.app.MainActivity
import dev.linkos.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.security.MessageDigest

/** Actual release EXE QR, real pinned TLS, real native clipboards and independent paste UID. */
@RunWith(AndroidJUnit4::class)
class MediaClipboardDeviceTest {
    private val i=InstrumentationRegistry.getInstrumentation()
    private val context=i.targetContext
    private val manager get()=context.getSystemService(ClipboardManager::class.java)
    private fun sha(bytes:ByteArray)=MessageDigest.getInstance("SHA-256").digest(bytes).joinToString(""){"%02x".format(it)}
    private fun read(uri:Uri)=context.contentResolver.openInputStream(uri)!!.use{it.readBytes()}
    private fun texts(node:android.view.accessibility.AccessibilityNodeInfo?):List<String> = if(node==null)emptyList()else listOfNotNull(node.text?.toString())+(0 until node.childCount).flatMap{texts(node.getChild(it))}
    private suspend fun front(){context.startActivity(Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP));withTimeout(10000){while(i.uiAutomation.rootInActiveWindow?.packageName?.toString()!=context.packageName)delay(100)};delay(500)}
    private suspend fun externalPaste(mime:String,hash:String){
        context.startActivity(Intent().setClassName(i.context.packageName,ClipboardPasteActivity::class.java.name).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        withTimeout(12000){while("media-paste:$mime:$hash" !in texts(i.uiAutomation.rootInActiveWindow)) {check(texts(i.uiAutomation.rootInActiveWindow).none{it.startsWith("media-paste-failed:")}){"Independent URI paste failed"};delay(100)}}
        front()
    }
    @Test fun groupImagePastesFromNativeClipboardAndRevokedLeaseCannotReplaceIt()=runBlocking {
        front()
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main)
        val native=AndroidClipboard(context)
        val clips=ClipboardController(native).apply { restore(true) }
        val id=java.util.UUID.randomUUID().toString()
        val root=File(context.filesDir,"clipboard/incoming/group-test-$id")
        val media=AndroidMediaClipboard(context,dev.linkos.app.transfer.AndroidFileAccess(context),native,clips,scope,root)
        val peer="b".repeat(64)
        val destination=media.groupDestination(peer)
        val route=clips.groupSession(peer,TransferController(destination,scope))
        val socket=object:SecureConnection {
            override val serverPublicKey=byteArrayOf()
            override val contentV1=true
            override suspend fun receive()=error("unused")
            override fun send(text:String){}
            override fun close(){}
        }
        suspend fun mode(enabled:Boolean)=withContext(Dispatchers.Main){
            route.frame(SessionFrame.Text(ClipboardProtocol.encode(ClipboardControl(type="clipboard_mode",
                enabled=if(enabled)"on" else "off"))))
        }
        val image=android.graphics.Bitmap.createBitmap(3,2,android.graphics.Bitmap.Config.ARGB_8888)
        val bytes=java.io.ByteArrayOutputStream().also{image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}.toByteArray()
        image.recycle()
        fun offer()=FileControl("offer",java.util.UUID.randomUUID().toString().replace("-",""),
            name="shared.png",size=bytes.size.toLong(),sha256=sha(bytes),content=FileContent("clipboard","image/png"))
        try{
            withContext(Dispatchers.Main){native.connect(clips);route.connected(PairingTarget("Leaf",peer,""),socket)}
            mode(true)
            val first=destination.create(offer())
            try {first.stream.write(bytes);first.commit()}finally{first.discard()}
            val uri=withContext(Dispatchers.Main){requireNotNull(manager.primaryClip).getItemAt(0).uri!!}
            assertEquals(sha(bytes),sha(read(uri)))
            externalPaste("image/png",sha(bytes))
            val stale=destination.create(offer())
            try {
                stale.stream.write(bytes)
                mode(false);mode(true)
                assertTrue(runCatching { stale.commit() }.isFailure)
                assertEquals(uri,withContext(Dispatchers.Main){manager.primaryClip?.getItemAt(0)?.uri})
            }finally{stale.abort()}
            // Copying a sensitive file remains local and invalidates an older incoming offer.
            val incoming=destination.create(offer())
            try {
                incoming.stream.write(bytes)
                withContext(Dispatchers.Main){
                    val local=ClipData("Private file",arrayOf("application/pdf"),ClipData.Item(uri))
                    local.description.extras=android.os.PersistableBundle().apply{putBoolean("android.content.extra.IS_SENSITIVE",true)}
                    val before=native.revision
                    manager.setPrimaryClip(local)
                    assertFalse(native.captureFromFocusedWindow(true));assertTrue(native.revision>before)
                }
                assertTrue(runCatching { incoming.commit() }.isFailure)
                assertEquals("Private file",withContext(Dispatchers.Main){manager.primaryClip?.description?.label})
            }finally{incoming.abort()}
            withContext(Dispatchers.Main){clips.setEnabled(false)}
            assertTrue(runCatching{destination.create(offer())}.isFailure)
        }finally{
            withContext(Dispatchers.Main){route.disconnected(socket);native.close();manager.clearPrimaryClip()}
            scope.cancel();root.deleteRecursively()
        }
    }

    @Test fun realMediaBothDirectionsAndAlbumFileRouting()=runBlocking {
        val runtime=(context.applicationContext as LinkApplication).runtime
        val fixtures=JSONObject(File(context.filesDir,"media-fixtures.json").readText())
        val report=File(context.filesDir,"media-report.json");val ack=File(context.filesDir,"media-host-ack")
        fun phase(value:String,hash:String=""){report.writeText("""{"phase":"$value","hash":"$hash"}""")}
        suspend fun host(value:String){withTimeout(30000){while(!ack.exists() || ack.readText()!=value)delay(100)}}
        val bitmap=android.graphics.BitmapFactory.decodeFile(File(context.filesDir,"media-qr.png").absolutePath)
        val pixels=IntArray(bitmap.width*bitmap.height);bitmap.getPixels(pixels,0,bitmap.width,0,0,bitmap.width,bitmap.height)
        val qr=com.google.zxing.qrcode.QRCodeReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(bitmap.width,bitmap.height,pixels)))).text
        bitmap.recycle();File(context.filesDir,"media-qr.png").delete()
        val target=PairingProtocol.parseQr(qr,System.currentTimeMillis()/1000)
        val oldEnabled=runtime.clipboard.state.value.enabled;val oldBackground=runtime.backgroundEnabled.value
        val sources=mutableListOf<Uri>();val privateFiles=mutableListOf<File>()
        var ownPeer=false
        val testOwner=Any()
        fun source(name:String,mime:String,data:ByteArray):Uri {
            val uri=context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI,ContentValues().apply{put(MediaStore.Downloads.DISPLAY_NAME,name);put(MediaStore.Downloads.MIME_TYPE,mime);put(MediaStore.Downloads.RELATIVE_PATH,"Download/LinkOS/MediaTest/");put(MediaStore.Downloads.IS_PENDING,1)})!!
            sources+=uri;context.contentResolver.openOutputStream(uri)!!.use{it.write(data)};context.contentResolver.update(uri,ContentValues().apply{put(MediaStore.Downloads.IS_PENDING,0)},null,null);return uri
        }
        suspend fun copied(uri:Uri,mime:String){front();withContext(Dispatchers.Main){manager.setPrimaryClip(ClipData("Test media",arrayOf(mime),ClipData.Item(uri)))}}
        fun saved(name:String,path:String,collection:Uri):Int = context.contentResolver.query(collection,arrayOf(MediaStore.MediaColumns._ID),"${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=? AND ${MediaStore.MediaColumns.OWNER_PACKAGE_NAME}=?",arrayOf(name,path,context.packageName),null)!!.use{it.count}
        try {
            withTimeout(5000){runtime.controller.state.first{it.loaded}}
            check(runtime.controller.state.value.devices.none{it.deviceId==target.serverId}){"Use fresh EXE identity"}
            ownPeer=true
            withContext(Dispatchers.Main){runtime.stopBackground();runtime.controller.disconnect();runtime.setClipboard(false)}
            front();withContext(Dispatchers.Main){runtime.controller.pair(qr)}
            withTimeout(30000){runtime.controller.state.first{it.connectedId==target.serverId}}
            // Keep only the test connection scheduled during the independent paste
            // Activity. Clipboard reads still need the actual focused window.
            withContext(Dispatchers.Main){runtime.foregroundStarted(testOwner,true)}
            phase("paired");delay(2000)
            assertNotEquals("Disable emulator host clipboard sharing before acceptance","LinkOS media preflight",withContext(Dispatchers.Main){runtime.clipboardAccess.read()})
            phase("clipboard_independent")
            withContext(Dispatchers.Main){runtime.setClipboard(true)}
            withTimeout(30000){runtime.clipboard.state.first{it.enabled&&it.peerEnabled&&it.connected}}
            assertTrue(runtime.clipboard.mediaSupported)
            val cacheRoot=File(context.filesDir,"clipboard");val uid=java.util.UUID.randomUUID().toString().replace("-","")
            val abandoned=File(cacheRoot,"outgoing/$uid.png");val partial=File(cacheRoot,"incoming/$uid.partial");val backing=File(cacheRoot,"incoming/$uid.png")
            for(f in listOf(abandoned,partial,backing)){f.parentFile!!.mkdirs();f.writeBytes(byteArrayOf(1))}
            val cleanupScope=CoroutineScope(SupervisorJob()+Dispatchers.Main)
            try{withContext(Dispatchers.IO){AndroidMediaClipboard(context,runtime.fileAccess,runtime.clipboardAccess,runtime.clipboard,cleanupScope).cleanAbandoned()};assertFalse(abandoned.exists());assertFalse(partial.exists());assertTrue(backing.exists())}finally{backing.delete();cleanupScope.cancel()}
            // Destination component check inside the real connected fixture:
            // a synchronous local text write must invalidate old media even
            // before Android dispatches its asynchronous clipboard callback.
            val sample=android.graphics.Bitmap.createBitmap(2,2,android.graphics.Bitmap.Config.ARGB_8888)
            val sampleBytes=java.io.ByteArrayOutputStream().also{sample.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}.toByteArray();sample.recycle()
            val stale=runtime.mediaClipboard.create(FileControl("offer",java.util.UUID.randomUUID().toString().replace("-",""),name="stale.png",size=sampleBytes.size.toLong(),sha256=sha(sampleBytes),content=FileContent("clipboard","image/png")))
            try {
                stale.stream.write(sampleBytes)
                withContext(Dispatchers.Main){val before=runtime.clipboardAccess.revision;manager.setPrimaryClip(ClipData.newPlainText("local","media-generation-preserved"));runtime.clipboardAccess.capture();assertTrue(runtime.clipboardAccess.revision>before)}
                assertTrue(withContext(Dispatchers.IO){runCatching{stale.commit()}.isFailure})
                assertEquals("media-generation-preserved",withContext(Dispatchers.Main){runtime.clipboardAccess.read()})
            }finally{stale.abort()}
            withTimeout(10000){runtime.clipboard.state.first{it.detail in setOf("已同步到电脑","已同步到组网设备")}}
            val cleared=runtime.mediaClipboard.create(FileControl("offer",java.util.UUID.randomUUID().toString().replace("-",""),name="cleared.png",size=sampleBytes.size.toLong(),sha256=sha(sampleBytes),content=FileContent("clipboard","image/png")))
            try {
                cleared.stream.write(sampleBytes)
                withContext(Dispatchers.Main){val before=runtime.clipboardAccess.revision;manager.clearPrimaryClip();runtime.clipboardAccess.capture();assertTrue(runtime.clipboardAccess.revision>before)}
                assertTrue(withContext(Dispatchers.IO){runCatching{cleared.commit()}.isFailure})
            }finally{cleared.abort()}
            val count=runtime.fileAccess.received().size
            for((mime,key,phaseName) in listOf(Triple("image/png","image_hash","await_image"),Triple("video/mp4","video_hash","await_video"))) {
                phase(phaseName)
                withTimeout(45000){while(withContext(Dispatchers.Main){manager.primaryClip?.description?.hasMimeType(mime)!=true})delay(100)}
                val clip=withContext(Dispatchers.Main){manager.primaryClip!!}
                assertTrue(clip.description.hasMimeType(mime));val uri=clip.getItemAt(0).uri!!
                assertEquals("${context.packageName}.clipboard",uri.authority)
                val hash=sha(read(uri));assertEquals(fixtures.getString(key),hash)
                privateFiles+=File(context.filesDir,"clipboard/incoming/${uri.lastPathSegment}")
                externalPaste(mime,hash)
                assertEquals("Clipboard must not publish album/download copies",count,runtime.fileAccess.received().size)
            }
            val image=android.graphics.Bitmap.createBitmap(9,7,android.graphics.Bitmap.Config.ARGB_8888).apply{eraseColor(android.graphics.Color.rgb(12,45,210))}
            val imageBytes=java.io.ByteArrayOutputStream().also{image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}.toByteArray();image.recycle()
            copied(source("phone-media.png","image/png",imageBytes),"image/png")
            withTimeout(30000){runtime.clipboard.state.first{it.detail in setOf("已同步到电脑，可以粘贴","已同步到对端，可以粘贴")}};phase("phone_image",sha(imageBytes));host("image")
            // Re-copying an earlier text after media must produce a new native
            // text delivery rather than be suppressed by the old text baseline.
            withContext(Dispatchers.Main){manager.setPrimaryClip(ClipData.newPlainText("local","media-generation-preserved"))}
            withTimeout(10000){runtime.clipboard.state.first{it.detail in setOf("已同步到电脑","已同步到组网设备")}}
            val videoBytes=File(context.filesDir,"media-source.mp4").readBytes()
            copied(source("phone-media.mp4","video/mp4",videoBytes),"video/mp4")
            withTimeout(30000){runtime.clipboard.state.first{it.detail in setOf("已同步到电脑，可以粘贴","已同步到对端，可以粘贴")}};phase("phone_video",sha(videoBytes));host("video")
            phase("await_save")
            val expected=listOf(Triple("image_name","Pictures/LinkOS/",MediaStore.Images.Media.EXTERNAL_CONTENT_URI),Triple("video_name","Movies/LinkOS/",MediaStore.Video.Media.EXTERNAL_CONTENT_URI),Triple("file_name","Download/LinkOS/",MediaStore.Downloads.EXTERNAL_CONTENT_URI))
            withTimeout(45000){while(expected.any{(key,path,collection)->saved(fixtures.getString(key),path,collection)!=1})delay(150)}
            phase("await_bad_save");host("bad")
            withTimeout(5000){while(saved(fixtures.getString("bad_name"),"Pictures/LinkOS/",MediaStore.Images.Media.EXTERNAL_CONTENT_URI)!=0)delay(50)}
            withContext(Dispatchers.Main){runtime.setClipboard(false);runtime.clipboardAccess.write("media-disabled-preserved",false)}
            val previous=runtime.files.state.value.id;phase("await_disabled");host("disabled");delay(1500)
            assertEquals(previous,runtime.files.state.value.id);assertEquals("media-disabled-preserved",withContext(Dispatchers.Main){runtime.clipboardAccess.read()})
            phase("passed")
        }finally{
            withContext(Dispatchers.Main){runtime.setClipboard(false);if(ownPeer)runtime.controller.remove(target.serverId);manager.clearPrimaryClip()}
            withTimeoutOrNull(5000){runtime.controller.state.first{it.devices.none{d->d.deviceId==target.serverId}}}
            withContext(Dispatchers.Main){runtime.controller.disconnect();runtime.foregroundStarted(testOwner,false);runtime.setClipboard(oldEnabled);runtime.setBackgroundEnabled(oldBackground)}
            sources.forEach{context.contentResolver.delete(it,null,null)};privateFiles.forEach{it.delete()}
            for((key,path,collection) in listOf(Triple("image_name","Pictures/LinkOS/",MediaStore.Images.Media.EXTERNAL_CONTENT_URI),Triple("video_name","Movies/LinkOS/",MediaStore.Video.Media.EXTERNAL_CONTENT_URI),Triple("file_name","Download/LinkOS/",MediaStore.Downloads.EXTERNAL_CONTENT_URI),Triple("bad_name","Pictures/LinkOS/",MediaStore.Images.Media.EXTERNAL_CONTENT_URI))){
                context.contentResolver.delete(collection,"${MediaStore.MediaColumns.DISPLAY_NAME}=? AND ${MediaStore.MediaColumns.RELATIVE_PATH}=? AND ${MediaStore.MediaColumns.OWNER_PACKAGE_NAME}=?",arrayOf(fixtures.getString(key),path,context.packageName))
            }
        }
    }
}
