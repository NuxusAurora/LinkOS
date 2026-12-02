package dev.linkos.app.transfer

import android.app.KeyguardManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.core.app.NotificationCompat
import dev.linkos.app.MainActivity
import dev.linkos.app.R
import dev.linkos.core.TransferState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Native presentation only. Transport and storage do not depend on navigation. */
class ReceivedFilePresentation(private val context:Context) {
    private val preferences=context.getSharedPreferences("linkos-chat",0)
    private val enabledMutable=MutableStateFlow(preferences.getBoolean("open-after-receive",true))
    val enabled=enabledMutable.asStateFlow()
    private var lastId=""
    fun setEnabled(value:Boolean) {
        preferences.edit().putBoolean("open-after-receive",value).apply()
        enabledMutable.value=value
        if(!value)context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION)
    }
    fun completed(state:TransferState,foreground:Boolean) {
        if(state.phase!="completed" || state.direction!="receive" || state.purpose in setOf("clipboard","benchmark") || state.id.isEmpty() || state.id==lastId)return
        lastId=state.id
        if(!enabled.value)return
        val intent=Intent(context,MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra("receivedFiles",true)
        val manager=context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel(CHANNEL,"收到的文件",NotificationManager.IMPORTANCE_DEFAULT))
        val pending=PendingIntent.getActivity(context,7302,intent,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        // Background launch restrictions vary by Android/OEM; notification remains a fallback.
        runCatching {manager.notify(NOTIFICATION,NotificationCompat.Builder(context,CHANNEL)
            .setSmallIcon(R.drawable.ic_linkos).setContentTitle("已收到文件")
            .setContentText("打开 LinkOS 查看收到的文件").setContentIntent(pending)
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE).setAutoCancel(true).build())}
        val locked=context.getSystemService(KeyguardManager::class.java).isKeyguardLocked
        if(!locked && (foreground || Settings.canDrawOverlays(context)))runCatching {context.startActivity(intent)}
    }
    fun opened(){context.getSystemService(NotificationManager::class.java).cancel(NOTIFICATION)}
    companion object {private const val CHANNEL="linkos-received-files";private const val NOTIFICATION=7302}
}
