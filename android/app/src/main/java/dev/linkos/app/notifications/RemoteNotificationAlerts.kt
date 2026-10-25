package dev.linkos.app.notifications

import android.app.*
import android.content.*
import android.graphics.drawable.Icon
import android.net.Uri
import dev.linkos.app.LinkApplication
import dev.linkos.app.R
import dev.linkos.core.*
import kotlinx.coroutines.*

/** Optional system presentation only. Domain state and action validation stay in core. */
class RemoteNotificationAlerts(private val context:Context,private val scope:CoroutineScope,private val open:()->PendingIntent) {
    private val manager=context.getSystemService(NotificationManager::class.java)
    private var latest=RemoteNotificationState()
    private var pump:Job?=null
    private val posted=linkedMapOf<String,RemoteNotice>()
    init {
        manager.createNotificationChannel(NotificationChannel(CHANNEL,"对端通知",NotificationManager.IMPORTANCE_DEFAULT))
        // A previous process has no surviving authenticated action state.
        runCatching {manager.activeNotifications.filter {it.tag?.startsWith("$TAG:")==true}.forEach {manager.cancel(it.tag,it.id)}}
    }
    fun render(state:RemoteNotificationState) {
        if(latest.epoch!=state.epoch)clear()
        latest=state
        if(!state.ready || !manager.areNotificationsEnabled()){clear();return}
        val wanted=state.items.take(10).map {it.notice.id!!}.toSet()
        posted.keys.filter {it !in wanted}.toList().forEach {manager.cancel(tag(it),0);posted.remove(it)}
        if(pump?.isActive==true)return
        pump=scope.launch {
            while(isActive && latest.ready && manager.areNotificationsEnabled()) {
                val row=latest.items.take(10).firstOrNull {posted[it.notice.id]!=it}?:break
                val stateNow=latest
                if(runCatching {manager.notify(tag(row.notice.id!!),0,build(stateNow,row))}.isFailure)break
                posted[row.notice.id!!]=row
                delay(250)
            }
        }
    }
    private fun tag(id:String)="$TAG:${latest.epoch}:$id"
    fun clear(){pump?.cancel();pump=null;posted.keys.forEach {manager.cancel(tag(it),0)};posted.clear()}
    private fun build(state:RemoteNotificationState,row:RemoteNotice):Notification {
        val c=row.notice
        val builder=Notification.Builder(context,CHANNEL).setSmallIcon(R.drawable.ic_linkos)
            .setContentTitle("${state.deviceName} · ${c.app}").setContentText(listOf(c.title,c.text).filterNot {it.isNullOrEmpty()}.joinToString("\n"))
            .setStyle(Notification.BigTextStyle().bigText(listOf(c.title,c.text).filterNot {it.isNullOrEmpty()}.joinToString("\n")))
            .setSubText(noticeResult(row.result)).setOnlyAlertOnce(true).setAutoCancel(false).setVisibility(Notification.VISIBILITY_PRIVATE)
            .setContentIntent(open())
            .setPublicVersion(Notification.Builder(context,CHANNEL).setSmallIcon(R.drawable.ic_linkos).setContentTitle("${state.deviceName} · 新通知").build())
        if(!row.used)for(action in c.actions()) {
            val intent=Intent(context,RemoteNotificationActionReceiver::class.java).setData(Uri.Builder().scheme("linkos").authority("peer-notification")
                .appendPath(state.epoch).appendPath(c.id).appendPath(c.revision).appendPath(action.id).build())
                .putExtra("peer",state.deviceId).putExtra("epoch",state.epoch).putExtra("id",c.id).putExtra("revision",c.revision).putExtra("action",action.id)
            val reply=action.kind=="reply"
            val pending=PendingIntent.getBroadcast(context,0,intent,PendingIntent.FLAG_UPDATE_CURRENT or if(reply)PendingIntent.FLAG_MUTABLE else PendingIntent.FLAG_IMMUTABLE)
            val button=Notification.Action.Builder(Icon.createWithResource(context,R.drawable.ic_linkos),action.label,pending).setAuthenticationRequired(true).setAllowGeneratedReplies(false)
            if(reply)button.addRemoteInput(RemoteInput.Builder(REPLY).setLabel(action.label).build())
            builder.addAction(button.build())
        }
        return builder.build()
    }
    companion object {const val TAG="linkos-peer-notification";const val CHANNEL="linkos-peer-notifications";const val REPLY="peer-reply"}
}

/** Explicit, unexported local callback; a stale/cold-start callback has no matching memory session. */
class RemoteNotificationActionReceiver:BroadcastReceiver() {
    override fun onReceive(context:Context,intent:Intent) {
        if(context.getSystemService(KeyguardManager::class.java).isDeviceLocked)return
        val inbox=(context.applicationContext as LinkApplication).runtime.remoteNotifications
        val peer=intent.getStringExtra("peer")?:return
        val epoch=intent.getStringExtra("epoch")?:return
        val id=intent.getStringExtra("id")?:return
        val revision=intent.getStringExtra("revision")?:return
        val action=intent.getStringExtra("action")?:return
        val text=RemoteInput.getResultsFromIntent(intent)?.getCharSequence(RemoteNotificationAlerts.REPLY)?.toString().orEmpty()
        runCatching {inbox.action(peer,epoch,id,revision,action,text)}
    }
}
