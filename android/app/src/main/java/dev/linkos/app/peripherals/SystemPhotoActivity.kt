package dev.linkos.app.peripherals

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.graphics.BitmapFactory
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.lifecycle.lifecycleScope
import dev.linkos.app.LinkApplication
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import java.io.File
import java.util.UUID

/** Owns one external camera grant; delivery ownership remains in PhonePeripherals. */
class SystemPhotoActivity:ComponentActivity() {
    private val runtime get()=(application as LinkApplication).runtime
    private var requestId:String?=null
    private var peer:String?=null
    private var photo:File?=null
    private var handedOff=false
    private var resultReceived=false
    private var pendingResult:Boolean?=null
    private val picture=registerForActivityResult(object:ActivityResultContracts.TakePicture(){
        override fun createIntent(context:Context,input:Uri)=super.createIntent(context,input).apply {
            addFlags(Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData=ClipData.newRawUri("photo",input)
        }
    }) {success->resultReceived=true;pendingResult=success;receive(success)}

    override fun onCreate(savedInstanceState:Bundle?) {
        super.onCreate(savedInstanceState)
        runtime.foregroundStarted(this,true)
        requestId=savedInstanceState?.getString("request")?:intent.getStringExtra("id")
        peer=savedInstanceState?.getString("peer")?:runtime.peripherals.state.value.connectedId
        photo=savedInstanceState?.getString("file")?.takeIf {validPhotoName(it)}?.let {File(File(cacheDir,"system-photo"),it)}
        if(savedInstanceState?.containsKey("result")==true) {
            resultReceived=true;pendingResult=savedInstanceState.getBoolean("result");receive(pendingResult!!)
        } else if(savedInstanceState==null)launchCamera()
        lifecycleScope.launch {
            runtime.controller.state.first {it.loaded}
            runtime.peripherals.state.collect {state->
                val id=requestId
                if(!handedOff && !resultReceived && (state.connectedId!=peer || id==null || !runtime.peripherals.active(id))) {
                    cleanup();finish()
                }
            }
        }
    }
    private fun launchCamera() {
        val id=requestId
        if(id==null || peer==null || runtime.peripherals.state.value.connectedId!=peer || runtime.peripherals.current(id)?.op!="photo") {finish();return}
        // A hardware stream must be stopped explicitly before another app owns the camera.
        if(CaptureService.preview.value.camera) {fail("请先停止共享摄像头，再请求拍照");return}
        try {
            val directory=File(cacheDir,"system-photo");check(directory.isDirectory || directory.mkdirs())
            val file=File(directory,"LinkOS_${UUID.randomUUID()}_${id.take(6)}.jpg");check(file.createNewFile());photo=file
            runtime.peripherals.status(id,"starting","请在系统相机拍照并确认")
            picture.launch(uri(file))
        }catch(e:Exception){fail("无法打开系统相机，请检查相机权限和可用相机应用")}
    }
    private fun receive(success:Boolean) {
        lifecycleScope.launch {
            try {
                withTimeout(5000){runtime.controller.state.first {it.loaded}}
                val id=requestId;val file=photo
                if(!success) {fail("手机已取消拍照",true);return@launch}
                if(id==null || file==null || runtime.peripherals.state.value.connectedId!=peer || runtime.peripherals.current(id)?.op!="photo") {cleanup();finish();return@launch}
                val valid=withContext(Dispatchers.IO){validJpeg(file)}
                check(valid){"系统相机未返回有效照片"}
                revoke(file)
                runtime.peripheralAccess.deliver(id,runtime.fileAccess.selected(Uri.fromFile(file))){file.delete()}
                handedOff=true;photo=null;finish()
            }catch(e:TimeoutCancellationException){fail("连接尚未恢复，请重新请求拍照")}
            catch(e:CancellationException){throw e}
            catch(e:Exception){fail("系统照片读取或发送失败，请重试")}
        }
    }
    private fun uri(file:File)=FileProvider.getUriForFile(this,"$packageName.photo",file)
    private fun revoke(file:File){runCatching {revokeUriPermission(uri(file),Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_READ_URI_PERMISSION)}}
    private fun cleanup(){photo?.let {revoke(it);it.delete()};photo=null}
    private fun fail(detail:String,cancelled:Boolean=false) {
        requestId?.let {id->if(runtime.peripherals.state.value.connectedId==peer && runtime.peripherals.active(id))runCatching {runtime.peripherals.finish(id,if(cancelled)"stopped" else "failed",detail)}}
        cleanup();finish()
    }
    override fun onSaveInstanceState(outState:Bundle) {
        outState.putString("request",requestId);outState.putString("peer",peer);outState.putString("file",photo?.name)
        pendingResult?.let {outState.putBoolean("result",it)}
        super.onSaveInstanceState(outState)
    }
    override fun onDestroy() {
        if(!isChangingConfigurations && !handedOff)cleanup()
        runtime.foregroundStarted(this,false)
        super.onDestroy()
    }
    companion object {
        internal fun validPhotoName(name:String)=Regex("LinkOS_[0-9a-f-]{36}_[0-9a-f]{6}\\.jpg").matches(name)
        internal fun validJpeg(file:File):Boolean {
            if(!file.isFile || file.length() !in 4..134217728)return false
            val header=ByteArray(3)
            java.io.DataInputStream(file.inputStream()).use {it.readFully(header)}
            if(!header.contentEquals(byteArrayOf(0xff.toByte(),0xd8.toByte(),0xff.toByte())))return false
            val bounds=BitmapFactory.Options().apply {inJustDecodeBounds=true}
            BitmapFactory.decodeFile(file.path,bounds)
            return bounds.outWidth>0 && bounds.outHeight>0 && bounds.outMimeType=="image/jpeg"
        }
    }
}
