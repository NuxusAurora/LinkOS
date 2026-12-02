package dev.linkos.app.audio

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioRecord
import android.os.Handler
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dev.linkos.app.LinkApplication
import dev.linkos.app.MainActivity
import dev.linkos.app.R
import dev.linkos.core.HeadphoneMixer
import java.util.UUID
import java.util.concurrent.atomic.AtomicBoolean

/** The coordinator owns membership. This adapter owns one output clock and one verified headphone route. */
class AndroidAudioSink(private val context:Context) {
    @Volatile private var job:GroupAudioJob?=null
    fun start(headphoneId:Int,onReady:()->Unit,onLost:(String)->Unit){
        val next=GroupAudioJob(headphoneId,null,onReady,onLost,{})
        check(job?.live?.get()!=true){"耳机正在使用"}
        job=next
        GroupAudioService.begin(context,next)
    }
    fun attach(peer:String,gain:Int){requireNotNull(job).mixer.attach(peer,gain)}
    fun offer(peer:String,pcm:ByteArray)=job?.takeIf{it.live.get()}?.mixer?.offer(peer,pcm)==true
    fun volume(peer:String,gain:Int){job?.mixer?.volume(peer,gain)}
    fun remove(peer:String){job?.mixer?.remove(peer)}
    fun localVolume(value:Int):Int=requireNotNull(job?.output){"耳机尚未就绪"}.endpointVolume(value)
    fun localVolume():Int=requireNotNull(job?.output){"耳机尚未就绪"}.endpointVolume()
    fun stop(){job?.let{GroupAudioService.end(context,it)};job=null}
}

/** A group source only captures system-approved playback. Its consent token is single-use. */
class AndroidAudioSource(private val context:Context) {
    @Volatile private var job:GroupAudioJob?=null
    fun start(consent:Intent,onPcm:(ByteArray)->Unit,onReady:()->Unit,onLost:(String)->Unit){
        check(job?.live?.get()!=true){"正在共享手机声音"}
        val next=GroupAudioJob(null,consent,onReady,onLost,onPcm)
        job=next;GroupAudioService.begin(context,next)
    }
    fun stop(){job?.let{GroupAudioService.end(context,it)};job=null}
}

internal class GroupAudioJob(val headphone:Int?,val consent:Intent?,val ready:()->Unit,
    val lost:(String)->Unit,val pcm:(ByteArray)->Unit){
    val token=UUID.randomUUID().toString()
    val mixer=HeadphoneMixer()
    val live=AtomicBoolean(true)
    @Volatile var output:HeadphoneOutput?=null
    fun quiet(){live.set(false);output?.silence();mixer.clear()}
}

class GroupAudioService:Service(){
    private val main=Handler(Looper.getMainLooper())
    private var current:GroupAudioJob?=null
    private var worker:Thread?=null
    private var capture:PlaybackCapture?=null
    private var mute:MediaMuteLease?=null
    private var lastStart=0
    override fun onBind(intent:Intent?)=null
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int{
        lastStart=startId
        val requested=intent?.getStringExtra("token")
        if(intent?.action==STOP){
            current?.takeIf{it.token==requested}?.let{finish(it,"声音共享已停止")}
            return START_NOT_STICKY
        }
        val job=synchronized(lock){pending?.takeIf{it.token==requested && it.live.get()}}
        if(job==null){if(current==null)stopSelfResult(startId);return START_NOT_STICKY}
        if(current===job)return START_NOT_STICKY
        current?.let{finish(it,null,stopService=false)}
        current=job
        try{
            val runtime=(application as LinkApplication).runtime
            check(!runtime.audio.state.value.active){"请先停止当前耳机共享"}
            val sink=job.headphone!=null
            if(!sink)check(!runtime.screen.state.value.active && !runtime.screenVideo.state.value.active){"请先停止投屏"}
            val notifications=getSystemService(NotificationManager::class.java)
            notifications.createNotificationChannel(NotificationChannel(CHANNEL,"共享耳机",NotificationManager.IMPORTANCE_LOW))
            val stop=PendingIntent.getService(this,0,Intent(this,GroupAudioService::class.java).setAction(STOP)
                .setIdentifier(job.token).putExtra("token",job.token),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val open=PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java).putExtra("audioOptions",true)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            val notice=NotificationCompat.Builder(this,CHANNEL).setSmallIcon(R.drawable.ic_linkos).setOngoing(true)
                .setContentTitle(if(sink)"组网声音正在手机耳机中播放" else "正在共享手机播放声音")
                .setContentIntent(open).addAction(0,"停止共享",stop).build()
            startForeground(7503,notice,if(sink)ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK else ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION)
            if(sink){
                val out=HeadphoneOutput(this,requireNotNull(job.headphone)){reason->main.post{finish(job,reason)}}
                job.output=out
                launch(job){
                    out.prepare();out.gain(100);ready(job)
                    val samples=ShortArray(1920);val sums=IntArray(samples.size)
                    while(job.live.get()){job.mixer.render(samples,sums);out.write(samples)}
                }
            }else{
                mute=MediaMuteLease.acquire(this)
                val owner=PlaybackCapture.open(this,requireNotNull(job.consent)){main.post{finish(job,"系统已结束音频捕获")}}
                capture=owner
                launch(job){
                    ready(job);val buffer=ByteArray(7680)
                    while(job.live.get()){
                        val n=owner.input.read(buffer,0,buffer.size,AudioRecord.READ_BLOCKING)
                        check(n>0 && n%4==0){"音频采集失败"}
                        check(mute?.healthy()==true){"手机媒体静音已解除"}
                        if(job.live.get())job.pcm(buffer.copyOf(n))
                    }
                }
            }
        }catch(e:Exception){finish(job,e.message?:"无法开始声音共享")}
        return START_NOT_STICKY
    }
    private fun ready(job:GroupAudioJob){main.post{if(current===job && job.live.get())job.ready()}}
    private fun launch(job:GroupAudioJob,run:()->Unit){
        worker=Thread({try{run()}catch(e:Exception){if(job.live.get())main.post{finish(job,e.message?:"声音设备已断开")}}},"LinkOS-group-audio").apply{start()}
    }
    private fun finish(job:GroupAudioJob,reason:String?,stopService:Boolean=true){
        if(current!==job)return
        val notify=reason!=null && job.live.get()
        job.quiet()
        runCatching{capture?.input?.stop()}
        worker?.join(1000);worker=null
        job.output?.close();job.output=null
        runCatching{capture?.close()};capture=null
        runCatching{mute?.close()};mute=null
        current=null
        synchronized(lock){if(pending===job)pending=null}
        if(stopService){stopForeground(STOP_FOREGROUND_REMOVE);stopSelfResult(lastStart)}
        if(notify)job.lost(requireNotNull(reason))
    }
    override fun onDestroy(){current?.let{finish(it,"系统已停止共享耳机",false)};super.onDestroy()}
    companion object{
        private const val STOP="dev.linkos.audio.GROUP_STOP"
        private const val CHANNEL="linkos-group-headphones"
        private val lock=Any()
        private var pending:GroupAudioJob?=null
        fun inUse()=synchronized(lock){pending?.live?.get()==true}
        internal fun begin(context:Context,job:GroupAudioJob)=synchronized(lock){
            if(pending?.live?.get()==true){job.quiet();error("已有共享耳机会话")}
            pending=job
            try{ContextCompat.startForegroundService(context,Intent(context,GroupAudioService::class.java).putExtra("token",job.token))}
            catch(e:Exception){pending=null;job.quiet();throw e}
            Unit
        }
        internal fun end(context:Context,job:GroupAudioJob)=synchronized(lock){
            if(pending!==job)return@synchronized
            job.quiet()
            context.stopService(Intent(context,GroupAudioService::class.java))
            pending=null
        }
    }
}
