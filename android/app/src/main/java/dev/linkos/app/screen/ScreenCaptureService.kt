package dev.linkos.app.screen

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.ImageReader
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.os.*
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dev.linkos.app.LinkApplication
import dev.linkos.app.R
import dev.linkos.core.ScreenProtocol
import java.io.ByteArrayOutputStream

/** Only this service owns platform capture resources. Consent data is used once, never persisted. */
class ScreenCaptureService:Service() {
    private val controller get()=(application as LinkApplication).runtime.screen
    private val worker=HandlerThread("linkos-screen")
    private lateinit var handler:Handler
    private var id=""
    private var projection:MediaProjection?=null
    private var display:VirtualDisplay?=null
    private var reader:ImageReader?=null
    private var size=0 to 0
    private data class Encoded(val jpeg:ByteArray,val width:Int,val height:Int)
    private var latest:Encoded?=null
    private val pump=object:Runnable {
        override fun run() {
            if(!controller.current(id))return
            try {capture();latest?.let {controller.media(id,it.jpeg,it.width,it.height,SystemClock.elapsedRealtimeNanos()/1000)}}
            catch(e:Exception){controller.fail(id,"画面发送失败，请重新开始");stopSelf();return}
            handler.postDelayed(this,125)
        }
    }
    private val receiver=object:BroadcastReceiver(){override fun onReceive(context:Context,intent:Intent){if(intent.getStringExtra("id")==id)stopSelf()}}
    override fun onCreate() {
        super.onCreate();worker.start();handler=Handler(worker.looper)
        ContextCompat.registerReceiver(this,receiver,IntentFilter(STOP),ContextCompat.RECEIVER_NOT_EXPORTED)
    }
    override fun onBind(intent:Intent?)=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        val request=intent?.getStringExtra("id")?:""
        if(id.isNotEmpty()){if(request!=id)controller.fail(request,"已有投屏，请先停止");return START_NOT_STICKY}
        id=request
        try {
            check(controller.current(id) && controller.state.value.phase=="consent") {"投屏请求已失效，请重新开始"}
            @Suppress("DEPRECATION")
            val consent=if(Build.VERSION.SDK_INT>=33)intent?.getParcelableExtra("consent",Intent::class.java) else intent?.getParcelableExtra<Intent>("consent")
            checkNotNull(consent){"缺少系统授权"}
            check(intent?.getIntExtra("result",Activity.RESULT_CANCELED)==Activity.RESULT_OK)
            val manager=getSystemService(NotificationManager::class.java)
            manager.createNotificationChannel(NotificationChannel("linkos-screen","屏幕投屏",NotificationManager.IMPORTANCE_LOW))
            val open=PendingIntent.getActivity(this,0,Intent(this,ScreenActivity::class.java),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val stop=PendingIntent.getBroadcast(this,0,Intent(STOP).setPackage(packageName).putExtra("id",id),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val notification=NotificationCompat.Builder(this,"linkos-screen").setSmallIcon(R.drawable.ic_linkos)
                .setContentTitle("正在共享手机屏幕").setContentText("目标电脑：${controller.state.value.name}")
                .setContentIntent(open).addAction(0,"停止投屏",stop).setOngoing(true).build()
            startForeground(7401,notification,ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
            projection=getSystemService(MediaProjectionManager::class.java).getMediaProjection(Activity.RESULT_OK,consent)
            projection!!.registerCallback(object:MediaProjection.Callback(){
                override fun onStop(){controller.stop(id,"系统已结束屏幕共享");stopSelf()}
                override fun onCapturedContentResize(width:Int,height:Int){if(Build.VERSION.SDK_INT>=34 && display!=null)resize(width,height)}
            },handler)
            controller.activate(id)
            val bounds=getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
            val dims=fit(bounds.width(),bounds.height());size=dims
            reader=createReader(dims.first,dims.second)
            display=projection!!.createVirtualDisplay("LinkOS screen",dims.first,dims.second,resources.configuration.densityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,reader!!.surface,null,handler)
            handler.post(pump)
        }catch(e:Exception){controller.fail(id,"投屏启动失败，请重新确认系统授权和电脑连接");stopSelf()}
        return START_NOT_STICKY
    }
    private fun createReader(width:Int,height:Int)=ImageReader.newInstance(width,height,PixelFormat.RGBA_8888,2)
    private fun capture() {
        // Poll the latest image at the output cadence. Do not consume/drop a final static update
        // in a throttled listener or while an earlier network packet is awaiting acknowledgement.
        val image=reader?.acquireLatestImage()?:return
        image.use {frame->
            val plane=frame.planes[0];check(plane.pixelStride==4)
            val padded=Bitmap.createBitmap(plane.rowStride/4,frame.height,Bitmap.Config.ARGB_8888)
            val bitmap=try {padded.copyPixelsFromBuffer(plane.buffer);Bitmap.createBitmap(padded,0,0,frame.width,frame.height)}catch(e:Exception){padded.recycle();throw e}
            if(bitmap!==padded)padded.recycle()
            try {encode(bitmap)}finally {bitmap.recycle()}
        }
    }
    private fun encode(original:Bitmap) {
        var bitmap=original
        try {
            repeat(4) {
                for(quality in intArrayOf(70,50,30)) {
                    val bytes=ByteArrayOutputStream().use {out->check(bitmap.compress(Bitmap.CompressFormat.JPEG,quality,out));out.toByteArray()}
                    if(bytes.size<=ScreenProtocol.MAX_PAYLOAD){latest=Encoded(bytes,bitmap.width,bitmap.height);return}
                }
                val smaller=Bitmap.createScaledBitmap(bitmap,maxOf(1,bitmap.width*3/4),maxOf(1,bitmap.height*3/4),true)
                if(bitmap!==original)bitmap.recycle();bitmap=smaller
            }
            // Skip highly detailed frames rather than exceeding the bounded wire packet.
        }finally {if(bitmap!==original)bitmap.recycle()}
    }
    private fun fit(width:Int,height:Int):Pair<Int,Int> {
        val scale=minOf(1.0,1280.0/maxOf(width,height),720.0/minOf(width,height))
        return maxOf(1,(width*scale).toInt()) to maxOf(1,(height*scale).toInt())
    }
    private fun resize(width:Int,height:Int) {
        if(width<=0 || height<=0)return
        val dims=fit(width,height);if(dims==size)return
        try {
            val old=reader;val next=createReader(dims.first,dims.second)
            reader=next // Own the replacement even if detaching the old surface fails.
            try {
                display?.surface=null;size=dims;latest=null
                display?.resize(dims.first,dims.second,resources.configuration.densityDpi);display?.surface=next.surface
            }finally {old?.close()}
        }catch(e:Exception){controller.fail(id,"屏幕尺寸变化后投屏已停止，请重新开始");stopSelf()}
    }
    override fun onConfigurationChanged(config:Configuration) {
        super.onConfigurationChanged(config)
        if(Build.VERSION.SDK_INT<34){val bounds=getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds;handler.post {resize(bounds.width(),bounds.height())}}
    }
    override fun onDestroy() {
        controller.stop(id)
        // Serialize teardown with frame conversion and resizing on the capture thread.
        handler.post {handler.removeCallbacks(pump);latest=null;display?.release();display=null;reader?.close();reader=null;projection?.stop();projection=null;worker.quitSafely()}
        unregisterReceiver(receiver);stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy()
    }
    companion object {
        private const val STOP="dev.linkos.app.STOP_SCREEN"
        fun stop(context:Context,id:String){context.sendBroadcast(Intent(STOP).setPackage(context.packageName).putExtra("id",id))}
    }
}
