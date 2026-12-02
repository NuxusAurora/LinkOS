package dev.linkos.app.chat

import android.Manifest
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import dev.linkos.core.SelectedFile
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicInteger

/** Owns one launch, its URI grant and the temporary original until all senders release it. */
internal class ChatCamera(
    private val activity:ComponentActivity,
    private val send: (()->SelectedFile)->Unit,
    private val finished:(String?)->Unit
) {
    private val directory get()=File(activity.cacheDir,"system-photo/chat")
    private var output:File?=null
    private val grants=Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    private val camera=activity.registerForActivityResult(object:ActivityResultContracts.TakePicture(){
        override fun createIntent(context:Context,input:Uri)=super.createIntent(context,input).apply {
            addFlags(grants)
            clipData=ClipData.newRawUri("photo",input)
        }
    }) {success->result(success)}
    private val permission=activity.registerForActivityResult(ActivityResultContracts.RequestPermission()) {granted->
        if(granted)launch() else finished("需要相机权限才能拍照")
    }

    fun start(){
        try {
            if(activity.checkSelfPermission(Manifest.permission.CAMERA)==PackageManager.PERMISSION_GRANTED)launch()
            else permission.launch(Manifest.permission.CAMERA)
        } catch(e:RuntimeException){discard();finished("无法打开系统相机")}
    }

    private fun uri(path:File)=FileProvider.getUriForFile(activity,"${activity.packageName}.photo",path)
    private fun launch(){
        try {
            check(directory.isDirectory || directory.mkdirs())
            val path=File(directory,"${UUID.randomUUID()}.jpg")
            check(path.createNewFile())
            output=path
            camera.launch(uri(path))
        } catch(e:Exception){discard();finished("无法打开系统相机")}
    }
    private fun result(success:Boolean){
        val path=output
        output=null
        if(path==null){finished(if(success)"照片已失效，请重新拍摄" else null);return}
        revoke(path)
        finished(dispatchChatPhoto(path,success,send))
    }

    private fun revoke(path:File){runCatching {activity.revokeUriPermission(uri(path),grants)}}
    fun discard(){output?.let {revoke(it);it.delete()};output=null}
    fun save(bundle:Bundle){output?.let{bundle.putString("chatCameraOutput",it.name)}}
    fun restore(bundle:Bundle?){
        val name=bundle?.getString("chatCameraOutput") ?: return
        if(name.matches(Regex("[0-9a-f-]{36}\\.jpg")))output=File(directory,name)
    }
}

internal fun dispatchChatPhoto(path:File,success:Boolean,send:(()->SelectedFile)->Unit):String? {
    // Release the creator's reference after the synchronous fan-out has obtained its own leases.
    val refs=AtomicInteger(1)
    fun release(){if(refs.decrementAndGet()==0)path.delete()}
    var error:String?=null
    try {
        if(success) {
            val bounds=BitmapFactory.Options().apply {inJustDecodeBounds=true}
            BitmapFactory.decodeFile(path.absolutePath,bounds)
            check(bounds.outWidth>0 && bounds.outHeight>0 && bounds.outMimeType=="image/jpeg"){"相机没有返回有效照片"}
            send {
                refs.incrementAndGet()
                object:SelectedFile {
                    private val closed=AtomicBoolean(false)
                    override val name="照片-${path.name}"
                    override fun open()=path.inputStream()
                    override fun release(){if(closed.compareAndSet(false,true) && refs.decrementAndGet()==0)path.delete()}
                }
            }
        }
    } catch(e:Exception){error=e.message?:"照片未发送"}
    finally{release()}
    return error
}
