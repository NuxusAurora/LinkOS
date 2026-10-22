package dev.linkos.app.audio

import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.media.*
import android.os.*
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dev.linkos.app.LinkApplication
import dev.linkos.app.R
import java.util.concurrent.ArrayBlockingQueue
import java.util.concurrent.atomic.AtomicBoolean

/** Owns this generation's platform resources. No microphone, focus or default-route changes. */
class AudioShareService:Service() {
    private val runtime get()=(application as LinkApplication).runtime
    private val main=Handler(Looper.getMainLooper())
    private val running=AtomicBoolean(false)
    private val queue=ArrayBlockingQueue<ByteArray>(4)
    @Volatile private var id=""
    private var record:AudioRecord?=null
    private var track:AudioTrack?=null
    private var captureOwner:PlaybackCapture?=null
    private var muteLease:MediaMuteLease?=null
    private var worker:Thread?=null
    private var headphone=-1
    private val devices=object:AudioDeviceCallback(){override fun onAudioDevicesRemoved(removed:Array<out AudioDeviceInfo>){if(removed.any {it.id==headphone})failed("耳机已断开，声音共享已停止")}}
    private val receiver=object:BroadcastReceiver(){override fun onReceive(context:Context,intent:Intent){if(intent.getStringExtra("id")==id)stopSelf()}}
    override fun onCreate(){super.onCreate();instance=this;ContextCompat.registerReceiver(this,receiver,IntentFilter(STOP),ContextCompat.RECEIVER_NOT_EXPORTED)}
    override fun onBind(intent:Intent?)=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        val request=intent?.getStringExtra("id")?:return START_NOT_STICKY
        if(id.isNotEmpty()){if(request!=id)runtime.audio.fail(request,"已有声音共享，请先停止");return START_NOT_STICKY}
        id=request
        try {
            check(runtime.audio.current(id) && runtime.audio.state.value.phase=="consent")
            val capture=runtime.audio.state.value.anchor=="computer"
            if(capture)check(!runtime.screenVideo.state.value.active && !runtime.screen.state.value.active){"请先停止投屏再共享手机声音"}
            foreground(capture)
            if(capture) {
                @Suppress("DEPRECATION")
                val consent=if(Build.VERSION.SDK_INT>=33)intent.getParcelableExtra("consent",Intent::class.java) else intent.getParcelableExtra<Intent>("consent")
                check(intent.getIntExtra("result",Activity.RESULT_CANCELED)==Activity.RESULT_OK && consent!=null)
                val generationId=id
                captureOwner=PlaybackCapture.open(this,consent!!){if(id==generationId)failed("系统已结束声音共享")}
                val input=captureOwner!!.input;record=input
                muteLease=MediaMuteLease.acquire(this)
                runtime.audio.activate(id);running.set(true);val generation=id
                worker=Thread({val pcm=ByteArray(7680);try {while(running.get() && runtime.audio.current(generation)){val n=input.read(pcm,0,pcm.size,AudioRecord.READ_BLOCKING);check(n>0 && n%4==0);if(running.get())runtime.audio.media(generation,pcm.copyOf(n))}}catch(_:Exception){if(running.get())main.post {if(id==generation)failed("手机声音采集失败，请重新开始")}}},"LinkOS-media-capture").apply {start()}
            } else {
                headphone=intent.getIntExtra("headphone",-1)
                val manager=getSystemService(AudioManager::class.java)
                val device=headphones(this).firstOrNull {it.id==headphone}?:error("请连接并选择手机耳机")
                val output=AudioTrack.Builder().setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA).setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).setAllowedCapturePolicy(AudioAttributes.ALLOW_CAPTURE_BY_NONE).build())
                    .setAudioFormat(AudioFormat.Builder().setSampleRate(48000).setChannelMask(AudioFormat.CHANNEL_OUT_STEREO).setEncoding(AudioFormat.ENCODING_PCM_16BIT).build())
                    .setTransferMode(AudioTrack.MODE_STREAM).setBufferSizeInBytes(maxOf(15360,AudioTrack.getMinBufferSize(48000,AudioFormat.CHANNEL_OUT_STEREO,AudioFormat.ENCODING_PCM_16BIT))).build()
                track=output;check(output.state==AudioTrack.STATE_INITIALIZED && output.setPreferredDevice(device));output.setVolume(runtime.audio.state.value.volume/100f)
                output.addOnRoutingChangedListener(AudioRouting.OnRoutingChangedListener {routing->val actual=routing.routedDevice;if(running.get() && actual!=null && actual.id!=headphone)failed("耳机输出已变化，声音共享已停止")},main)
                manager.registerAudioDeviceCallback(devices,main)
                output.play();running.set(true);runtime.audio.activate(id);val generation=id
                worker=Thread({try {while(running.get() && runtime.audio.current(generation)){val pcm=queue.poll(100,java.util.concurrent.TimeUnit.MILLISECONDS)?:continue;if(!running.get())break;output.setVolume(runtime.audio.state.value.volume/100f);var offset=0;while(running.get() && offset<pcm.size){val n=output.write(pcm,offset,pcm.size-offset,AudioTrack.WRITE_BLOCKING);check(n>0);offset+=n}}}catch(_:Exception){if(running.get())main.post {if(id==generation)failed("耳机播放失败，请重新开始")}}},"LinkOS-media-playback").apply {start()}
            }
        } catch(_:Exception){failed("共享未开始，请检查耳机、权限及电脑连接后重试")}
        return START_NOT_STICKY
    }
    private fun foreground(capture:Boolean) {
        val manager=getSystemService(NotificationManager::class.java);manager.createNotificationChannel(NotificationChannel(CHANNEL,"共享耳机",NotificationManager.IMPORTANCE_LOW))
        val open=PendingIntent.getActivity(this,0,Intent(this,AudioShareActivity::class.java),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val stop=PendingIntent.getBroadcast(this,0,stopAction(this,id),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n=NotificationCompat.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_linkos).setContentTitle(if(capture)"手机声音 → 电脑耳机" else "电脑声音 → 手机耳机").setContentText("${runtime.audio.state.value.name} · 两端均可停止")
            .setContentIntent(open).setOngoing(true).addAction(0,"停止共享",stop).build()
        startForeground(7501,n,if(capture)ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION else ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
    }
    private fun failed(detail:String){runtime.audio.fail(id,detail);stopSelf()}
    override fun onDestroy() {
        if(instance===this)instance=null
        running.set(false);runCatching {record?.stop()};runCatching {track?.stop()};worker?.join(1000)
        runCatching {captureOwner?.close()};captureOwner=null;record=null
        runCatching {muteLease?.close()};muteLease=null
        track?.release();track=null;queue.clear();getSystemService(AudioManager::class.java).unregisterAudioDeviceCallback(devices)
        runtime.audio.stop(id);unregisterReceiver(receiver);stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy()
    }
    companion object {
        const val STOP="dev.linkos.audio.STOP"
        private const val CHANNEL="linkos-shared-audio"
        @Volatile private var instance:AudioShareService?=null
        internal fun stopAction(context:Context,id:String)=Intent(STOP).setPackage(context.packageName).setIdentifier(id).putExtra("id",id)
        fun stop(context:Context,id:String){context.sendBroadcast(stopAction(context,id))}
        fun enqueue(id:String,pcm:ByteArray){val service=instance?:error("耳机播放服务未就绪");check(service.id==id && service.running.get());if(!service.queue.offer(pcm)){service.queue.poll();service.queue.offer(pcm)}}
        fun headphones(context:Context):List<AudioDeviceInfo> =context.getSystemService(AudioManager::class.java).getDevices(AudioManager.GET_DEVICES_OUTPUTS).filter {it.type in setOf(AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,AudioDeviceInfo.TYPE_BLE_HEADSET,AudioDeviceInfo.TYPE_WIRED_HEADSET,AudioDeviceInfo.TYPE_WIRED_HEADPHONES,AudioDeviceInfo.TYPE_USB_HEADSET)}
    }
}
