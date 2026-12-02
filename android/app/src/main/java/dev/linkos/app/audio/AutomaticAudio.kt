package dev.linkos.app.audio

import android.app.*
import android.content.*
import android.media.*
import android.os.*
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import dev.linkos.app.R
import dev.linkos.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

/** App-lifetime device subscription; all audio resources remain owned by AudioShareService. */
class AutomaticAudio(private val app:Application,private val audio:AudioShareController,scope:CoroutineScope,
    private val foreground:()->Boolean,private val captureBusy:()->Boolean,private val groupAvailable:()->Boolean={false}) {
    private val prefs=app.getSharedPreferences("linkos-audio",0)
    private val enabledMutable=MutableStateFlow(prefs.getBoolean("automatic",true))
    val enabled=enabledMutable.asStateFlow()
    private val policy=AutomaticAudioPolicy()
    private val revision=MutableStateFlow(0)
    private val manager=app.getSystemService(AudioManager::class.java)
    private val handler=Handler(Looper.getMainLooper())
    private val devices=object:AudioDeviceCallback(){
        override fun onAudioDevicesAdded(added:Array<out AudioDeviceInfo>){revision.value++}
        override fun onAudioDevicesRemoved(removed:Array<out AudioDeviceInfo>){revision.value++}
    }
    init {
        runCatching {manager.registerAudioDeviceCallback(devices,handler)}
        scope.launch {
            combine(audio.state,revision,enabled){state,_,on->state to on}.collect {(state,on)->
                val available=AudioShareService.headphones(app)
                val preferred=prefs.getInt("headphone",-1)
                val headphone=(available.firstOrNull {it.id==preferred}?:available.firstOrNull())?.id?:-1
                if(state.active || state.peer==null || !on)app.getSystemService(NotificationManager::class.java).cancel(NOTICE)
                if(groupAvailable()) { app.getSystemService(NotificationManager::class.java).cancel(NOTICE);return@collect }
                when(policy.decide(state,headphone,on,captureBusy())) {
                    AutomaticAudioPolicy.Action.PHONE_HEADPHONES->{
                        var id=""
                        try{id=audio.prepare("phone");ContextCompat.startForegroundService(app,Intent(app,AudioShareService::class.java).putExtra("id",id).putExtra("headphone",headphone))}
                        catch(_:Exception){audio.fail(id,"系统未允许后台启动，请打开共享耳机后重试");offer(state,false,headphone)}
                    }
                    AutomaticAudioPolicy.Action.COMPUTER_CONSENT->offer(state,true)
                    else->Unit
                }
            }
        }
    }
    fun setEnabled(value:Boolean){
        check(prefs.edit().putBoolean("automatic",value).commit()) {"耳机设置无法保存"}
        if(value)policy.reset()
        enabledMutable.value=value
    }
    fun rememberHeadphone(id:Int){prefs.edit().putInt("headphone",id).apply()}
    fun refresh(){revision.value++}
    private fun offer(state:AudioShareState,consent:Boolean,headphone:Int=-1){
        val peer=state.peer ?: return
        val intent=AudioShareConsentActivity.intent(app,peer).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        intent.putExtra("autoRoute",state.route).putExtra("autoAnchor",if(consent)"computer"else"phone").putExtra("autoHeadphone",headphone)
        if(foreground()){runCatching {app.startActivity(intent)}.onSuccess {return}}
        val notifications=app.getSystemService(NotificationManager::class.java)
        notifications.createNotificationChannel(NotificationChannel("linkos-auto-audio","共享耳机就绪",NotificationManager.IMPORTANCE_DEFAULT))
        val pending=PendingIntent.getActivity(app,NOTICE,intent.setIdentifier(state.route),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        runCatching {notifications.notify(NOTICE,NotificationCompat.Builder(app,"linkos-auto-audio").setSmallIcon(R.drawable.ic_linkos)
            .setContentTitle("耳机已连接").setContentText(if(consent)"点此确认共享手机声音" else "点此开启声音共享")
            .setContentIntent(pending).setAutoCancel(true).build())}
    }
    companion object {private const val NOTICE=7502}
}
