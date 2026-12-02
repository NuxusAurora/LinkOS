package dev.linkos.app.chat

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import dev.linkos.core.SelectedFile
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/** The caller owns both possible outputs until the selected attachment has been handed to the senders. */
internal class ChatCamera(
    private val activity:ComponentActivity,
    private val send: (()->SelectedFile)->Unit,
    private val finished:(String?)->Unit
) {
    private var captureId:String?=null
    private val camera=activity.registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val id=captureId
        captureId=null
        val ext=result.data?.getStringExtra("format")
        if(id!=null && result.resultCode==android.app.Activity.RESULT_OK && ext in setOf("jpg","mp4")){
            val file=captureFile(activity,id,checkNotNull(ext))
            captureFile(activity,id,if(ext=="jpg")"mp4" else "jpg").delete()
            finished(dispatchChatCapture(file,true,send))
        } else {
            id?.let(::clean)
            finished(null)
        }
    }
    private val permission=activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if(granted)launch() else finished("需要相机权限才能拍摄")
    }
    fun start(){
        try {
            if(activity.checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)launch()
            else permission.launch(Manifest.permission.CAMERA)
        } catch(e:RuntimeException){discard();finished("无法打开相机")}
    }
    private fun launch(){
        try {
            val id=UUID.randomUUID().toString()
            captureId=id
            camera.launch(Intent(activity,ChatCaptureActivity::class.java).putExtra("capture",id))
        } catch(e:Exception){discard();finished("无法打开相机")}
    }
    private fun clean(id:String) {listOf("jpg","mp4").forEach {captureFile(activity,id,it).delete()} }
    fun discard(){captureId?.let(::clean);captureId=null}
    fun save(bundle:Bundle){bundle.putString("chatCaptureId",captureId)}
    fun restore(bundle:Bundle?){captureId=bundle?.getString("chatCaptureId")?.takeIf(::validCaptureId)}
}

internal fun validCaptureId(id:String)=runCatching {UUID.fromString(id).toString()==id}.getOrDefault(false)
internal fun captureFile(context:Context,id:String,ext:String):File {
    require(validCaptureId(id) && ext in setOf("jpg","mp4"))
    return File(context.cacheDir,"system-photo/chat/$id.$ext")
}

internal fun dispatchChatCapture(path:File,success:Boolean,send:(()->SelectedFile)->Unit):String? {
    // Release the creator's reference after the synchronous fan-out has obtained its own leases.
    val refs=AtomicInteger(1)
    fun release(){if(refs.decrementAndGet()==0)path.delete()}
    var error:String?=null
    try {
        if(success) {
            val video=path.extension=="mp4"
            if(video){
                MediaMetadataRetriever().use { metadata ->
                    metadata.setDataSource(path.path)
                    check(metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO)=="yes" &&
                        (metadata.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0)>0){"视频没有录制成功"}
                }
            } else {
                val bounds=BitmapFactory.Options().apply {inJustDecodeBounds=true}
                BitmapFactory.decodeFile(path.absolutePath,bounds)
                check(bounds.outWidth>0 && bounds.outHeight>0 && bounds.outMimeType=="image/jpeg"){"相机没有返回有效照片"}
            }
            send {
                refs.incrementAndGet()
                object:SelectedFile {
                    private val closed=AtomicBoolean(false)
                    override val name=(if(video)"视频-" else "照片-")+path.name
                    override fun open()=path.inputStream()
                    override fun release(){if(closed.compareAndSet(false,true) && refs.decrementAndGet()==0)path.delete()}
                }
            }
        }
    } catch(e:Exception){error=e.message?:"拍摄内容未发送"}
    finally{release()}
    return error
}
