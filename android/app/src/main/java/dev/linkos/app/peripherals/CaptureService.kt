package dev.linkos.app.peripherals

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.graphics.*
import android.hardware.camera2.*
import android.media.*
import android.os.*
import android.provider.MediaStore
import android.util.Range
import androidx.core.app.NotificationCompat
import dev.linkos.app.LinkApplication
import dev.linkos.core.PeripheralProtocol
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicBoolean

data class CapturePreview(val bitmap:Bitmap?=null,val camera:Boolean=false,val microphone:Boolean=false,val detail:String="尚未采集",val photoBusy:Boolean=false)
class CaptureService:Service() {
    companion object {
        private val mutable=MutableStateFlow(CapturePreview());val preview=mutable.asStateFlow()
        private const val CHANNEL="linkos-capture"
    }
    private val runtime get()=(application as LinkApplication).runtime
    private val cameraRequests=java.util.concurrent.CopyOnWriteArraySet<String>()
    private val destroyed=AtomicBoolean(false)
    private var audioId:String?=null
    private var camera:CameraDevice?=null
    private var session:CameraCaptureSession?=null
    private var video:ImageReader?=null
    private var photo:ImageReader?=null
    @Volatile private var shotId:String?=null
    private var photoTimeout:Runnable?=null
    private var previewRequest:CaptureRequest?=null
    private var record:AudioRecord?=null
    private var audioThread:Thread?=null
    private val audioRunning=AtomicBoolean(false)
    private lateinit var thread:HandlerThread
    private lateinit var handler:Handler
    private val main=Handler(Looper.getMainLooper())
    private var orientation=0
    private var frontCamera=false
    private var lastFrame=0L
    private val cameraGeneration=java.util.concurrent.atomic.AtomicInteger(0)
    override fun onBind(intent:Intent?)=null
    override fun onCreate(){super.onCreate();thread=HandlerThread("LinkOS-camera").apply {start()};handler=Handler(thread.looper);getSystemService(NotificationManager::class.java).createNotificationChannel(NotificationChannel(CHANNEL,"手机摄像头与麦克风",NotificationManager.IMPORTANCE_LOW))}
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        if(intent?.getBooleanExtra("stopAll",false)==true){stopSelf();return START_NOT_STICKY}
        intent?.getStringExtra("stopId")?.let {stop(it);return START_NOT_STICKY}
        if(intent?.getBooleanExtra("shutter",false)==true){intent.getStringExtra("id")?.let {id->if(runtime.peripherals.current(id)?.op=="photo")cameraRequests.add(id)};shutter();return START_NOT_STICKY}
        val id=intent?.getStringExtra("id")?:run {stopSelf();return START_NOT_STICKY}
        val r=runtime.peripherals.current(id)?:run {stopSelf();return START_NOT_STICKY}
        try {
            check(r.op in setOf("camera","microphone","photo"))
            val permission=if(r.op=="microphone")Manifest.permission.RECORD_AUDIO else Manifest.permission.CAMERA
            check(checkSelfPermission(permission)==PackageManager.PERMISSION_GRANTED) {"系统权限未开启"}
            if(r.op=="microphone")audioId=id else cameraRequests.add(id)
            foreground()
            runtime.captureStarted(this,true)
            if(r.op=="microphone")startAudio(id) else {ensureCamera();if(r.op=="photo" && mutable.value.camera)runtime.peripherals.status(id,"ready","摄像头已打开，手机可以拍照")}
        } catch(e:Exception){runtime.peripherals.finish(id,"failed",e.message?:"采集无法启动");stop(id)}
        return START_NOT_STICKY
    }
    private fun foreground() {
        val open=runtime.peripheralAccess.open()
        val stop=PendingIntent.getService(this,0,Intent(this,CaptureService::class.java).putExtra("stopAll",true),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val label=if(cameraRequests.isNotEmpty() && audioId!=null)"摄像头和麦克风使用中" else if(audioId!=null)"麦克风使用中" else "摄像头使用中"
        val n=NotificationCompat.Builder(this,CHANNEL).setSmallIcon(dev.linkos.app.R.drawable.ic_linkos).setContentTitle("LinkOS · $label").setContentText("连接：${runtime.peripherals.state.value.deviceName} · 点此查看或停止").setContentIntent(open).setOngoing(true).addAction(0,"停止采集",stop).build()
        var types=0
        if(cameraRequests.isNotEmpty())types=types or ServiceInfo.FOREGROUND_SERVICE_TYPE_CAMERA
        if(audioId!=null)types=types or ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE
        startForeground(7302,n,types)
    }
    @Suppress("MissingPermission","DEPRECATION")
    private fun ensureCamera() {
        if(camera!=null || video!=null)return
        val generation=cameraGeneration.incrementAndGet()
        val manager=getSystemService(CameraManager::class.java)
        val cameraId=manager.cameraIdList.firstOrNull {manager.getCameraCharacteristics(it)[CameraCharacteristics.LENS_FACING]==CameraCharacteristics.LENS_FACING_BACK}?:manager.cameraIdList.firstOrNull()?:error("没有可用摄像头")
        val characteristics=manager.getCameraCharacteristics(cameraId)
        orientation=characteristics[CameraCharacteristics.SENSOR_ORIENTATION]?:0
        frontCamera=characteristics[CameraCharacteristics.LENS_FACING]==CameraCharacteristics.LENS_FACING_FRONT
        val sizes=characteristics[CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP]?.getOutputSizes(ImageFormat.JPEG)?:error("摄像头不支持 JPEG")
        val previews=characteristics[CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP]?.getOutputSizes(ImageFormat.YUV_420_888)?:error("摄像头不支持预览")
        val previewSize=previews.filter {it.width*it.height<=640*480}.maxByOrNull {it.width*it.height}?:previews.minBy {it.width*it.height}
        val photoSize=sizes.filter {it.width.toLong()*it.height<=12_500_000}.maxByOrNull {it.width*it.height}?:previewSize
        video=ImageReader.newInstance(previewSize.width,previewSize.height,ImageFormat.YUV_420_888,2).apply {setOnImageAvailableListener({reader->runCatching {reader.acquireLatestImage()}.getOrNull()?.use {image->
            val now=SystemClock.elapsedRealtimeNanos()/1000
            if(now-lastFrame<66_000)return@use
            lastFrame=now
            try {
                if(destroyed.get() || generation!=cameraGeneration.get() || cameraRequests.isEmpty())return@use
                val nv21=ByteArray(image.width*image.height*3/2)
                val y=image.planes[0];val u=image.planes[1];val v=image.planes[2]
                for(row in 0 until image.height)for(col in 0 until image.width)nv21[row*image.width+col]=y.buffer.get(row*y.rowStride+col*y.pixelStride)
                var index=image.width*image.height
                for(row in 0 until image.height/2)for(col in 0 until image.width/2){nv21[index++]=v.buffer.get(row*v.rowStride+col*v.pixelStride);nv21[index++]=u.buffer.get(row*u.rowStride+col*u.pixelStride)}
                val jpeg=ByteArrayOutputStream();YuvImage(nv21,ImageFormat.NV21,image.width,image.height,null).compressToJpeg(Rect(0,0,image.width,image.height),70,jpeg)
                val raw=jpeg.toByteArray()
                val decoded=BitmapFactory.decodeByteArray(raw,0,raw.size)?:return@use
                val rotated=Bitmap.createBitmap(decoded,0,0,decoded.width,decoded.height,Matrix().apply {postRotate(displayOrientation().toFloat())},true)
                val output=ByteArrayOutputStream();var quality=65
                do {output.reset();rotated.compress(Bitmap.CompressFormat.JPEG,quality,output);quality-=10}while(output.size()>PeripheralProtocol.MAX_PAYLOAD && quality>=15)
                mutable.value=mutable.value.copy(bitmap=rotated,camera=true,detail="摄像头已就绪")
                cameraRequests.toList().forEach {id->if(runtime.peripherals.current(id)?.op=="camera" && output.size()<=PeripheralProtocol.MAX_PAYLOAD){if(!runtime.peripherals.state.value.camera)runtime.peripherals.status(id,"streaming","摄像头正在使用");runtime.peripherals.media(id,1,output.toByteArray(),now)}}
            } catch(e:Exception){main.post {if(generation==cameraGeneration.get())failCamera(e.message?:"摄像头帧处理失败")}}
        }} ,handler)}
        photo=ImageReader.newInstance(photoSize.width,photoSize.height,ImageFormat.JPEG,2).apply {setOnImageAvailableListener({reader->runCatching {reader.acquireLatestImage()}.getOrNull()?.use {image->
            if(destroyed.get() || generation!=cameraGeneration.get())return@use
            val id=shotId?:return@use;shotId=null
            photoTimeout?.let {main.removeCallbacks(it)};photoTimeout=null
            val bytes=ByteArray(image.planes[0].buffer.remaining()).also {image.planes[0].buffer.get(it)}
            try {
                check(runtime.peripherals.active(id)) {"拍照请求已取消"}
                val name="LinkOS_${System.currentTimeMillis()}_${id.take(6)}.jpg"
                val file=java.io.File(cacheDir,name)
                try {file.outputStream().use {it.write(bytes)}}catch(e:Exception){file.delete();throw e}
                // The OEM gallery provider must not gate delivery of the captured JPEG.
                runCatching {
                    val values=ContentValues().apply {put(MediaStore.Images.Media.DISPLAY_NAME,name);put(MediaStore.Images.Media.MIME_TYPE,"image/jpeg");put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/LinkOS");put(MediaStore.Images.Media.IS_PENDING,1)}
                    val uri=contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values)?:error("照片保存失败")
                    try {
                        contentResolver.openOutputStream(uri)?.use {it.write(bytes)}?:error("照片保存失败")
                        check(contentResolver.update(uri,ContentValues().apply {put(MediaStore.Images.Media.IS_PENDING,0)},null,null)==1)
                    }catch(e:Exception){contentResolver.delete(uri,null,null);throw e}
                }.onFailure {android.util.Log.w("LinkOS-photo","相册保存失败，继续发送电脑")}
                main.post {try {runtime.peripheralAccess.deliver(id,runtime.fileAccess.selected(android.net.Uri.fromFile(file))){file.delete()};stop(id)}catch(e:Exception){file.delete();runtime.peripherals.finish(id,"failed",e.message?:"照片发送失败");stop(id)}}
            } catch(e:Exception){main.post {runtime.peripherals.finish(id,"failed",e.message?:"拍照失败");stop(id)}}
            mutable.value=mutable.value.copy(photoBusy=false)
        }},handler)}
        manager.openCamera(cameraId,object:CameraDevice.StateCallback() {
            override fun onOpened(device:CameraDevice) {
                if(destroyed.get() || generation!=cameraGeneration.get() || cameraRequests.isEmpty()){device.close();return}
                camera=device
                device.createCaptureSession(listOf(video!!.surface,photo!!.surface),object:CameraCaptureSession.StateCallback(){
                    override fun onConfigured(s:CameraCaptureSession){
                        if(destroyed.get() || generation!=cameraGeneration.get() || cameraRequests.isEmpty()){s.close();return}
                        session=s
                        try {val r=device.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {addTarget(video!!.surface);set(CaptureRequest.CONTROL_AF_MODE,CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_VIDEO);set(CaptureRequest.JPEG_QUALITY,55.toByte());val ranges=characteristics[CameraCharacteristics.CONTROL_AE_AVAILABLE_TARGET_FPS_RANGES];ranges?.filter {it.lower<=15 && it.upper>=15}?.minByOrNull {it.upper-it.lower}?.let {set(CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,it)}}.build();previewRequest=r;s.setRepeatingRequest(r,null,handler);cameraRequests.toList().forEach {runtime.peripherals.status(it,if(runtime.peripherals.current(it)?.op=="photo")"ready" else "starting","摄像头已打开，手机可以拍照")}}catch(e:Exception){main.post {if(generation==cameraGeneration.get())failCamera(e.message?:"预览失败")}}
                    }
                    override fun onConfigureFailed(s:CameraCaptureSession){main.post {if(generation==cameraGeneration.get())failCamera("摄像头配置失败")}}
                },handler)
            }
            override fun onDisconnected(device:CameraDevice){device.close();main.post {if(generation==cameraGeneration.get())failCamera("摄像头已断开")}}
            override fun onError(device:CameraDevice,error:Int){device.close();main.post {if(generation==cameraGeneration.get())failCamera("摄像头被占用或发生错误 ($error)")}}
        },handler)
    }
    @Suppress("DEPRECATION") private fun displayOrientation():Int {
        val rotation=getSystemService(android.view.WindowManager::class.java).defaultDisplay.rotation*90
        return (orientation + (if(frontCamera)rotation else -rotation) + 360)%360
    }
    private fun shutter() {
        val id=cameraRequests.firstOrNull {runtime.peripherals.current(it)?.op=="photo"}?:return
        if(shotId!=null)return
        try {
            val device=camera?:error("摄像头尚未就绪");val target=photo?:error("摄像头尚未就绪")
            val s=session?:error("摄像头尚未就绪");shotId=id;mutable.value=mutable.value.copy(photoBusy=true)
            val generation=cameraGeneration.get()
            photoTimeout=Runnable {if(generation==cameraGeneration.get() && shotId==id)photoFailed(id,"相机未返回照片，请重新请求拍照")}.also {main.postDelayed(it,15000)}
            runtime.peripherals.status(id,"starting","正在拍照，等待相机返回照片")
            s.stopRepeating()
            s.capture(device.createCaptureRequest(CameraDevice.TEMPLATE_STILL_CAPTURE).apply {addTarget(target.surface);set(CaptureRequest.CONTROL_MODE,CaptureRequest.CONTROL_MODE_AUTO);set(CaptureRequest.CONTROL_AF_MODE,CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE);set(CaptureRequest.JPEG_QUALITY,95.toByte());set(CaptureRequest.JPEG_ORIENTATION,displayOrientation())}.build(),object:CameraCaptureSession.CaptureCallback(){
                override fun onCaptureCompleted(session:CameraCaptureSession,request:CaptureRequest,result:TotalCaptureResult){
                    if(generation==cameraGeneration.get() && !destroyed.get())runCatching {previewRequest?.let {session.setRepeatingRequest(it,null,handler)}}
                }
                override fun onCaptureFailed(session:CameraCaptureSession,request:CaptureRequest,failure:CaptureFailure){main.post {if(generation==cameraGeneration.get() && shotId==id)photoFailed(id,"拍照失败，请重新请求拍照")}}
                override fun onCaptureSequenceAborted(session:CameraCaptureSession,sequenceId:Int){main.post {if(generation==cameraGeneration.get() && shotId==id)photoFailed(id,"拍照被相机中止，请重新请求拍照")}}
            },handler)
        }catch(e:Exception){shotId=null;mutable.value=mutable.value.copy(photoBusy=false);runtime.peripherals.finish(id,"failed",e.message?:"拍照失败");stop(id)}
    }
    private fun photoFailed(id:String,detail:String){shotId=null;photoTimeout?.let {main.removeCallbacks(it)};photoTimeout=null;mutable.value=mutable.value.copy(photoBusy=false,detail=detail);runtime.peripherals.finish(id,"failed",detail);cameraRequests.remove(id);closeCamera();if(cameraRequests.isNotEmpty())runCatching {ensureCamera()}.onFailure {failCamera("相机恢复失败，请重试")};if(audioId==null && cameraRequests.isEmpty())stopSelf()}
    @Suppress("MissingPermission") private fun startAudio(id:String) {
        if(audioRunning.get())return
        val minimum=AudioRecord.getMinBufferSize(48000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT)
        check(minimum>0) {"麦克风不支持 48 kHz 录音"}
        val r=AudioRecord(MediaRecorder.AudioSource.VOICE_COMMUNICATION,48000,AudioFormat.CHANNEL_IN_MONO,AudioFormat.ENCODING_PCM_16BIT,minimum.coerceAtLeast(7680))
        check(r.state==AudioRecord.STATE_INITIALIZED){r.release();"麦克风无法初始化"}
        record=r;r.startRecording();check(r.recordingState==AudioRecord.RECORDSTATE_RECORDING)
        audioRunning.set(true);mutable.value=mutable.value.copy(microphone=true,detail="麦克风正在使用");runtime.peripherals.status(id,"streaming","麦克风正在使用")
        audioThread=Thread({val bytes=ByteArray(1920);try {while(audioRunning.get() && runtime.peripherals.active(id)) {val n=r.read(bytes,0,bytes.size,AudioRecord.READ_BLOCKING);check(n>0 && n%2==0) {"麦克风读取失败"};if(audioRunning.get())runtime.peripherals.media(id,2,bytes.copyOf(n),SystemClock.elapsedRealtimeNanos()/1000)}}catch(e:Exception){if(audioRunning.get())main.post {runtime.peripherals.finish(id,"failed",e.message?:"麦克风读取失败");stop(id)}}},"LinkOS-microphone").apply {start()}
    }
    private fun failCamera(detail:String){cameraRequests.toList().forEach {runtime.peripherals.finish(it,"failed",detail)};cameraRequests.clear();closeCamera();if(audioId==null)stopSelf()}
    private fun closeCamera(){cameraGeneration.incrementAndGet();photoTimeout?.let {main.removeCallbacks(it)};photoTimeout=null;previewRequest=null;session?.close();session=null;camera?.close();camera=null;video?.close();video=null;photo?.close();photo=null;shotId=null;mutable.value=mutable.value.copy(bitmap=null,camera=false,photoBusy=false)}
    private fun stop(id:String) {
        if(audioId==id){audioRunning.set(false);runCatching {record?.stop()};audioThread?.join(1000);audioThread=null;record?.release();record=null;audioId=null;mutable.value=mutable.value.copy(microphone=false)}
        cameraRequests.remove(id);if(cameraRequests.isEmpty())closeCamera()
        if(cameraRequests.isEmpty() && audioId==null)stopSelf() else foreground()
    }
    override fun onDestroy(){
        destroyed.set(true)
        runtime.captureStarted(this,false)
        cameraRequests.toList().forEach {runtime.peripherals.finish(it,"stopped","手机已停止摄像头")};audioId?.let {runtime.peripherals.finish(it,"stopped","手机已停止麦克风")}
        audioRunning.set(false);runCatching {record?.stop()};audioThread?.join(1000);record?.release();record=null;closeCamera();thread.quitSafely();mutable.value=CapturePreview(detail="采集已停止");super.onDestroy()
    }
}
