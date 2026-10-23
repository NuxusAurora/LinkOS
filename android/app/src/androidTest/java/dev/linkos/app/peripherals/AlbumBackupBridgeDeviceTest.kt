package dev.linkos.app.peripherals

import android.content.ContentValues
import android.content.Intent
import android.graphics.Bitmap
import android.provider.MediaStore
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
import java.io.ByteArrayOutputStream

@RunWith(AndroidJUnit4::class)
class AlbumBackupBridgeDeviceTest {
    @Test fun realPinnedTlsBackupCopiesImageAndVideoAndPreservesBothPhoneOriginals()=runBlocking {
        val instrumentation=InstrumentationRegistry.getInstrumentation();val context=instrumentation.targetContext
        val runtime=(context.applicationContext as LinkApplication).runtime
        val input=java.io.File(context.filesDir,"album-qr.json");check(input.exists());val qr=input.readText();input.delete()
        val target=PairingProtocol.parseQr(qr,System.currentTimeMillis()/1000)
        val jpeg=ByteArrayOutputStream().also {out->Bitmap.createBitmap(12,10,Bitmap.Config.ARGB_8888).let{it.compress(Bitmap.CompressFormat.JPEG,95,out);it.recycle()}}.toByteArray()
        val video=byteArrayOf(0,0,0,24)+"ftypmp42".toByteArray()+ByteArray(20){it.toByte()}
        val fixtures=listOf(Triple(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,"LinkOSAlbumBridge-image.jpg",jpeg),Triple(MediaStore.Video.Media.EXTERNAL_CONTENT_URI,"LinkOSAlbumBridge-video.mp4",video))
        val uris=fixtures.mapIndexed {i,(collection,name,bytes)->
            val uri=context.contentResolver.insert(collection,ContentValues().apply{put("_display_name",name);put("mime_type",if(i==0)"image/jpeg" else "video/mp4");put("relative_path","DCIM/LinkOSAlbumBridge");put("is_pending",1)})!!
            context.contentResolver.openOutputStream(uri)!!.use{it.write(bytes)};context.contentResolver.update(uri,ContentValues().apply{put("is_pending",0)},null,null);uri
        }
        try {
            withTimeout(10000){runtime.controller.state.first {it.loaded}}
            check(runtime.controller.state.value.devices.isEmpty()) {"Use an isolated unpaired AVD profile"}
            context.getSharedPreferences("linkos-permission-setup",0).edit().putBoolean("offered",true).commit()
            context.startActivity(Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            withContext(Dispatchers.Main){runtime.controller.pair(qr)}
            withTimeout(20000){runtime.controller.state.first {it.connectedId==target.serverId}}
            withTimeout(120000){runtime.chat.state.first {s->s.messages.any {it.text=="album-default-preserved"}}}
            uris.forEachIndexed {i,uri->assertArrayEquals(fixtures[i].third,context.contentResolver.openInputStream(uri)!!.use{it.readBytes()})}
            withContext(Dispatchers.Main){runtime.chat.send("album-originals-checked")}
            // Only the two owned fixtures are deleted by this test host; pre-existing media aborts it.
            val ui=instrumentation.uiAutomation
            fun nodes(n:android.view.accessibility.AccessibilityNodeInfo?):List<android.view.accessibility.AccessibilityNodeInfo> = if(n==null)emptyList()else listOf(n)+(0 until n.childCount).flatMap {nodes(n.getChild(it))}
            withTimeout(90000){
                while(runtime.chat.state.value.messages.none {it.text=="album-test-done"}) {
                    if(android.os.Build.VERSION.SDK_INT>=34)ui.clearCache()
                    nodes(ui.rootInActiveWindow).firstOrNull {it.packageName?.toString()=="com.android.providers.media.module" && it.isEnabled && (it.text?.toString()?.equals("Allow",ignoreCase=true)==true || it.text?.toString()=="允许")}?.let {n->
                        var button=n;while(!button.isClickable && button.parent!=null)button=button.parent;button.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)
                    }
                    delay(150)
                }
            }
            uris.forEach {uri->context.contentResolver.query(uri,arrayOf("_id"),null,null,null)!!.use{assertEquals(0,it.count)}}
        }finally{
            uris.forEach {context.contentResolver.delete(it,null,null)}
            withContext(Dispatchers.Main){if(runtime.controller.state.value.connectedId==target.serverId)runtime.controller.disconnect();if(runtime.controller.state.value.devices.any {it.deviceId==target.serverId})runtime.controller.remove(target.serverId)}
        }
    }
}
