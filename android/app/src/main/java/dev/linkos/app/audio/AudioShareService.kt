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
    private var output:HeadphoneOutput?=null
    private var captureOwner:PlaybackCapture?=null
    private var muteLease:MediaMuteLease?=null
    private var worker:Thread?=null
    private val receiver=object:BroadcastReceiver(){override fun onReceive(context:Context,intent:Intent){if(intent.getStringExtra("id")==id){running.set(false);output?.silence();stopSelf()}}}
    override fun onCreate(){super.onCreate();instance=this;ContextCompat.registerReceiver(this,receiver,IntentFilter(STOP),ContextCompat.RECEIVER_NOT_EXPORTED)}
    override fun onBind(intent:Intent?)=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        val request=intent?.getStringExtra("id")?:return START_NOT_STICKY
        if(id.isNotEmpty()){if(request!=id)runtime.audio.fail(request,"已有声音共享，请先停止");return START_NOT_STICKY}
        id=request
        try {
            check(runtime.audio.current(id) && runtime.audio.state.value.phase=="consent")
            check(!GroupAudioService.inUse()){"请先停止组网共享耳机"}
            val capture=runtime.audio.state.value.anchor=="computer"
            if(capture)check(!runtime.screenVideo.state.value.active && !runtime.screen.state.value.active){"请先停止投屏再共享手机声音"}
            foreground(capture)
            if(capture) {
                @Suppress("DEPRECATION")
                val consent=if(Build.VERSION.SDK_INT>=33)intent.getParcelableExtra("consent",Intent::class.java) else intent.getParcelableExtra<Intent>("consent")
                check(intent.getIntExtra("result",Activity.RESULT_CANCELED)==Activity.RESULT_OK && consent!=null)
                val generationId=id
                muteLease=MediaMuteLease.acquire(this)
                captureOwner=PlaybackCapture.open(this,consent!!){if(id==generationId)failed("系统已结束声音共享")}
                val input=captureOwner!!.input;record=input
                runtime.audio.activate(id);running.set(true);val generation=id
                worker=Thread({val pcm=ByteArray(7680);try {while(running.get() && runtime.audio.current(generation)){val n=input.read(pcm,0,pcm.size,AudioRecord.READ_BLOCKING);check(n>0 && n%4==0);check(muteLease?.healthy()==true){"发送端静音已解除"};if(running.get())runtime.audio.media(generation,pcm.copyOf(n))}}catch(_:Exception){if(running.get())main.post {if(id==generation)failed("手机声音采集失败，请重新开始")}}},"LinkOS-media-capture").apply {start()}
            } else {
                val generation=id
                val speaker=HeadphoneOutput(this,intent.getIntExtra("headphone",-1)){reason->
                    main.post {if(id==generation)failed(reason)}
                }
                output=speaker;running.set(true)
                worker=Thread({
                    try {
                        speaker.prepare()
                        if(running.get() && runtime.audio.current(generation))runtime.audio.activate(generation)
                        while(running.get() && runtime.audio.current(generation)){
                            val pcm=queue.poll(100,java.util.concurrent.TimeUnit.MILLISECONDS)?:continue
                            val samples=ShortArray(pcm.size/2)
                            java.nio.ByteBuffer.wrap(pcm).order(java.nio.ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(samples)
                            speaker.gain(runtime.audio.state.value.volume);speaker.write(samples)
                        }
                    }catch(e:Exception){if(running.get())main.post{if(id==generation)failed(e.message?:"耳机输出已变化")}}
                },"LinkOS-media-playback").apply{start()}
            }
        } catch(_:Exception){failed("共享未开始，请检查耳机、权限及电脑连接后重试")}
        return START_NOT_STICKY
    }
    private fun foreground(capture:Boolean) {
        val manager=getSystemService(NotificationManager::class.java);manager.createNotificationChannel(NotificationChannel(CHANNEL,"共享耳机",NotificationManager.IMPORTANCE_LOW))
        val open=PendingIntent.getActivity(this,0,Intent(this,dev.linkos.app.MainActivity::class.java).putExtra("audioOptions",true).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val stop=PendingIntent.getBroadcast(this,0,stopAction(this,id),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val n=NotificationCompat.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_linkos).setContentTitle(if(capture)"手机声音 → 电脑耳机" else "电脑声音 → 手机耳机").setContentText("${runtime.audio.state.value.name} · 两端均可停止")
            .setContentIntent(open).setOngoing(true).addAction(0,"停止共享",stop).build()
        startForeground(7501,n,if(capture)ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION else ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
    }
    private fun failed(detail:String){running.set(false);output?.silence();runtime.audio.fail(id,detail);stopSelf()}
    override fun onDestroy() {
        if(instance===this)instance=null
        running.set(false);runCatching {record?.stop()};output?.silence();worker?.join(1000)
        runCatching {captureOwner?.close()};captureOwner=null;record=null
        runCatching {muteLease?.close()};muteLease=null
        output?.close();output=null;queue.clear()
        runtime.audio.stop(id);unregisterReceiver(receiver);stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy()
    }
    companion object {
        const val STOP="dev.linkos.audio.STOP"
        private const val CHANNEL="linkos-shared-audio"
        @Volatile private var instance:AudioShareService?=null
        internal fun stopAction(context:Context,id:String)=Intent(STOP).setPackage(context.packageName).setIdentifier(id).putExtra("id",id)
        fun stop(context:Context,id:String){context.sendBroadcast(stopAction(context,id))}
        fun enqueue(id:String,pcm:ByteArray){val service=instance?:error("耳机播放服务未就绪");check(service.id==id && service.running.get());if(!service.queue.offer(pcm)){service.queue.poll();service.queue.offer(pcm)}}
        fun headphones(context:Context)=HeadphoneOutput.headphones(context)
    }
}
