package dev.linkos.app.screen

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.content.res.Configuration
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.*
import android.media.projection.*
import android.os.*
import android.view.Surface
import android.view.WindowManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dev.linkos.app.LinkApplication
import dev.linkos.app.R
import dev.linkos.app.pairing.PairingClient
import dev.linkos.core.*
import kotlinx.coroutines.*
import java.nio.ByteBuffer

/** One worker owns all platform resources. Only explicitly granted, current-ID sessions capture. */
class ScreenVideoCaptureService:Service() {
    private val runtime get()=(application as LinkApplication).runtime
    private val controller get()=(application as LinkApplication).runtime.screenVideo
    private val worker=HandlerThread("linkos-screen-avc")
    private lateinit var handler:Handler
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
    private var id=""
    private var projection:MediaProjection?=null
    private val audioLock=Any()
    private var mirrorAudio:dev.linkos.app.mirror.MirrorAudioSender?=null
    private var display:VirtualDisplay?=null
    private var encoder:MediaCodec?=null
    private var surface:Surface?=null
    private var width=0;private var height=0;private var lastPts=-1L
    private var contentWidth=0;private var contentHeight=0;private var encoderFps=0
    private var selected:ScreenMediaControl?=null
    @Volatile private var destroyed=false
    private val info=MediaCodec.BufferInfo()
    private val drain=object:Runnable {
        override fun run() {
            if(destroyed || !controller.current(id))return
            try {
                controller.takeAction(id)?.let {action->
                    val c=selected!!;val size=controller.dimensions(id,contentWidth,contentHeight)
                    if(action.restart || size!=(width to height) || encoderFps!=minOf(c.maxFps,action.quality.fps)) {
                        startEncoder(c);return
                    }
                    encoder?.setParameters(Bundle().apply{putInt(MediaCodec.PARAMETER_KEY_VIDEO_BITRATE,action.quality.bitrate)})
                }
                val codec=encoder?:return
                repeat(8) {
                    val index=codec.dequeueOutputBuffer(info,0)
                    if(index==MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                        val f=codec.outputFormat
                        controller.configure(id,width,height,bytes(f.getByteBuffer("csd-0")!!),bytes(f.getByteBuffer("csd-1")!!),rotation())
                        val bounds=getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds
                        runtime.mirror.geometry(id,controller.mediaGeneration(id),contentWidth,contentHeight,contentWidth==bounds.width() && contentHeight==bounds.height())
                        codec.setParameters(Bundle().apply{putInt(MediaCodec.PARAMETER_KEY_REQUEST_SYNC_FRAME,0)})
                    } else if(index>=0) {
                        try {
                            if(info.size>0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG==0) {
                                val output=codec.getOutputBuffer(index)!!;output.position(info.offset);output.limit(info.offset+info.size)
                                val data=accessUnit(bytes(output));val key=info.flags and MediaCodec.BUFFER_FLAG_KEY_FRAME!=0
                                val pts=maxOf(info.presentationTimeUs,lastPts+1)
                                if(data.isNotEmpty() && controller.unit(id,data,pts,key))lastPts=pts
                            }
                        } finally {codec.releaseOutputBuffer(index,false)}
                    }
                }
                handler.postDelayed(this,4)
            } catch(e:Exception){ScreenSessionDiagnostics.record(this@ScreenVideoCaptureService,"encoder_send_failed",error=e);android.util.Log.w("LinkOSVideo","Encoder/send failed",e);controller.fail(id,"视频发送或编码失败，请停止后重新开始");stopSelf()}
        }
    }
    private val receiver=object:BroadcastReceiver(){override fun onReceive(context:Context,intent:Intent){if(intent.action==Intent.ACTION_SCREEN_OFF){controller.stop(id,"手机已锁定，投屏结束");stopSelf()}else if(intent.getStringExtra("id")==id)stopSelf()}}
    override fun onCreate(){super.onCreate();worker.start();handler=Handler(worker.looper);ContextCompat.registerReceiver(this,receiver,IntentFilter(STOP).apply {addAction(Intent.ACTION_SCREEN_OFF)},ContextCompat.RECEIVER_NOT_EXPORTED)}
    override fun onBind(intent:Intent?)=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        val request=intent?.getStringExtra("id")?:""
        if(id.isNotEmpty()){if(request!=id)controller.fail(request,"已有投屏，请先停止");return START_NOT_STICKY}
        id=request
        try {
            check(controller.current(id) && controller.state.value.phase=="consent")
            @Suppress("DEPRECATION")
            val consent=if(Build.VERSION.SDK_INT>=33)intent?.getParcelableExtra("consent",Intent::class.java) else intent?.getParcelableExtra<Intent>("consent")
            checkNotNull(consent);check(intent?.getIntExtra("result",0)==Activity.RESULT_OK)
            val manager=getSystemService(NotificationManager::class.java);manager.createNotificationChannel(NotificationChannel("linkos-screen","屏幕投屏",NotificationManager.IMPORTANCE_LOW))
            val open=PendingIntent.getActivity(this,0,Intent(this,ScreenActivity::class.java),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            val stop=PendingIntent.getBroadcast(this,0,Intent(STOP).setPackage(packageName).putExtra("id",id),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            startForeground(7401,NotificationCompat.Builder(this,"linkos-screen").setSmallIcon(R.drawable.ic_linkos).setContentTitle("正在共享手机屏幕").setContentText("目标电脑：${controller.state.value.name}").setContentIntent(open).addAction(0,"停止投屏",stop).setOngoing(true).build(),ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
            projection=getSystemService(MediaProjectionManager::class.java).getMediaProjection(Activity.RESULT_OK,consent)
            projection!!.registerCallback(object:MediaProjection.Callback(){
                override fun onStop(){ScreenSessionDiagnostics.record(this@ScreenVideoCaptureService,"projection_stop");controller.stop(id,"系统已结束屏幕共享");stopSelf()}
                override fun onCapturedContentResize(w:Int,h:Int){resizeCapture(w,h)}
            },handler)
            controller.activate(id)
            runtime.mirror.offer()
            scope.launch {
                var connection:ScreenVideoConnection?=null
                try {
                    val selected=controller.awaitSelection(id)
                    connection=openVideo(PairingClient(this@ScreenVideoCaptureService,onFailure={error,local->ScreenSessionDiagnostics.record(this@ScreenVideoCaptureService,"media_transport_failed",error=error,locallyClosing=local)}),controller.target(id),selected)
                    controller.bind(id,connection)
                    ScreenSessionDiagnostics.record(this@ScreenVideoCaptureService,"media_bound")
                    scope.launch {
                        try {
                            val audio=dev.linkos.app.mirror.MirrorAudioSender.open(runtime,id,projection?:return@launch,selected)
                            synchronized(audioLock){if(destroyed)audio?.close() else mirrorAudio=audio}
                        }catch(_:Exception){if(!destroyed)runtime.mirror.audioFailed(id,"手机声音暂不可用")}
                    }
                    val socket=connection
                    handler.post {
                        if(destroyed || !controller.current(id))return@post
                        try {startEncoder(selected)}catch(e:Exception){android.util.Log.w("LinkOSVideo","Encoder start failed",e);controller.fail(id,"无法启动手机视频编码器，请重新开始");stopSelf()}
                    }
                    // Ping/Pong is handled by OkHttp. Any close/failure tears down this capture.
                    socket.receiveFrame();error("媒体连接收到非法控制")
                } catch(e:Exception){ScreenSessionDiagnostics.record(this@ScreenVideoCaptureService,"media_closed",error=e);if(controller.current(id)){android.util.Log.w("LinkOSVideo","Media connection failed",e);controller.fail(id,"视频连接已结束，请重新开始")};stopSelf()}
                finally {connection?.close()}
            }
        } catch(_:Exception){controller.fail(id,"投屏启动失败，请重新确认系统授权和电脑连接");stopSelf()}
        return START_NOT_STICKY
    }
    private fun startEncoder(c:ScreenMediaControl) {
        selected=c
        if(contentWidth==0){val bounds=getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds;contentWidth=bounds.width();contentHeight=bounds.height()}
        handler.removeCallbacks(drain)
        display?.surface=null
        runCatching{encoder?.stop()};encoder?.release();encoder=null;surface?.release();surface=null
        val size=controller.dimensions(id,contentWidth,contentHeight);width=size.first;height=size.second;lastPts=-1
        val quality=controller.quality(id);encoderFps=minOf(c.maxFps,quality.fps)
        val format=MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC,width,height).apply {
            setInteger(MediaFormat.KEY_COLOR_FORMAT,MediaCodecInfo.CodecCapabilities.COLOR_FormatSurface)
            setInteger(MediaFormat.KEY_BIT_RATE,quality.bitrate);setInteger(MediaFormat.KEY_FRAME_RATE,encoderFps)
            setFloat(MediaFormat.KEY_MAX_FPS_TO_ENCODER,encoderFps.toFloat());setInteger(MediaFormat.KEY_MAX_B_FRAMES,0)
            setInteger(MediaFormat.KEY_I_FRAME_INTERVAL,1);setInteger(MediaFormat.KEY_PROFILE,MediaCodecInfo.CodecProfileLevel.AVCProfileBaseline)
            setInteger(MediaFormat.KEY_LEVEL,MediaCodecInfo.CodecProfileLevel.AVCLevel31)
        }
        encoder=MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
        encoder!!.configure(format,null,null,MediaCodec.CONFIGURE_FLAG_ENCODE);surface=encoder!!.createInputSurface();encoder!!.start()
        if(display==null)display=projection!!.createVirtualDisplay("LinkOS video",width,height,resources.configuration.densityDpi,DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,surface,null,handler)
        else {display!!.resize(width,height,resources.configuration.densityDpi);display!!.surface=surface}
        handler.post(drain)
    }
    private fun resizeCapture(w:Int,h:Int) {
        if(destroyed || !controller.current(id) || w<=0 || h<=0)return
        runtime.mirror.pause(id)
        contentWidth=w;contentHeight=h
        val c=selected?:return
        if(display!=null && controller.dimensions(id,w,h)!=(width to height))try{startEncoder(c)}catch(e:Exception){controller.fail(id,"无法调整投屏尺寸，请重新开始");stopSelf()}
    }
    @Suppress("DEPRECATION") private fun rotation()=getSystemService(WindowManager::class.java).defaultDisplay.rotation*90
    override fun onConfigurationChanged(config:Configuration){super.onConfigurationChanged(config);if(Build.VERSION.SDK_INT<34)handler.post{val bounds=getSystemService(WindowManager::class.java).maximumWindowMetrics.bounds;resizeCapture(bounds.width(),bounds.height())}}
    override fun onDestroy() {
        ScreenSessionDiagnostics.record(this,"service_destroy",controller.state.value.phase,controller.state.value.detail)
        destroyed=true;scope.cancel();controller.stop(id)
        handler.post {handler.removeCallbacks(drain);synchronized(audioLock){mirrorAudio?.close();mirrorAudio=null};display?.release();display=null;runCatching{encoder?.stop()};encoder?.release();encoder=null;surface?.release();surface=null;projection?.stop();projection=null;worker.quitSafely()}
        unregisterReceiver(receiver);stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy()
    }
    companion object {
        private const val STOP="dev.linkos.app.STOP_SCREEN_VIDEO"
        fun stop(context:Context,id:String){context.sendBroadcast(Intent(STOP).setPackage(context.packageName).putExtra("id",id))}
        private fun bytes(buffer:ByteBuffer)=ByteArray(buffer.remaining()).also{buffer.duplicate().get(it)}
        internal fun accessUnit(data:ByteArray):ByteArray {
            val starts=mutableListOf<Pair<Int,Int>>();var i=0
            while(i+3<=data.size) {
                val size=if(data[i]==0.toByte() && data[i+1]==0.toByte() && data[i+2]==1.toByte())3 else if(i+4<=data.size && data[i]==0.toByte() && data[i+1]==0.toByte() && data[i+2]==0.toByte() && data[i+3]==1.toByte())4 else 0
                if(size>0){starts+=i to (i+size);i+=size}else i++
            }
            require(starts.firstOrNull()?.first==0 && starts.size<=256)
            val output=java.io.ByteArrayOutputStream(data.size)
            starts.forEachIndexed {n,(start,header)->val end=starts.getOrNull(n+1)?.first?:data.size;require(header<end);if((data[header].toInt() and 31) !in setOf(7,8))output.write(data,start,end-start)}
            return output.toByteArray()
        }
    }
}
