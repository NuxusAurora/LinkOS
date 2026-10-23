package dev.linkos.app.notifications

import android.Manifest
import android.app.Notification
import android.app.PendingIntent
import android.app.Person
import android.content.Context
import android.content.pm.PackageManager
import android.telecom.TelecomManager

/** Presentation is not authority. Locked control additionally verifies the local
 * phone package and the exact PendingIntent supplied by Android CallStyle. */
internal object PhoneCallNotice {
    private val controls=listOf("android.answerIntent","android.declineIntent","android.hangUpIntent")
    fun state(n:Notification,context:Context?=null,pkg:String=""):String? {
        val ongoing=n.flags and Notification.FLAG_ONGOING_EVENT!=0
        if(n.category!=Notification.CATEGORY_CALL){
            // Older system dialers omit CATEGORY_CALL on the ongoing notice.
            // Classification is presentation only; it grants no locked action.
            return if(ongoing && n.extras.getBoolean(Notification.EXTRA_SHOW_CHRONOMETER) && context!=null && phonePackage(context,pkg))"unknown" else null
        }
        return when(n.extras.getInt("android.callType",0)){1->"ringing";2->"ongoing";3->"unknown";else->if(ongoing)"unknown" else null}
    }
    private fun phonePackage(context:Context,pkg:String):Boolean =
        pkg==context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage || context.packageManager.checkPermission(Manifest.permission.MODIFY_PHONE_STATE,pkg)==PackageManager.PERMISSION_GRANTED
    fun title(n:Notification):CharSequence? {
        val title=n.extras.getCharSequence(Notification.EXTRA_TITLE)
        if(!title.isNullOrBlank() || state(n)==null)return title
        return runCatching {@Suppress("DEPRECATION") n.extras.getParcelable<Person>("android.callPerson")?.name}.getOrNull()
    }
    private fun intent(n:Notification,key:String):PendingIntent? = runCatching {
        @Suppress("DEPRECATION")
        n.extras.getParcelable<PendingIntent>(key)
    }.getOrNull()
    fun isControl(n:Notification,action:PendingIntent)=state(n)!=null && controls.any {intent(n,it)==action}
    fun allowsLocked(context:Context,pkg:String,n:Notification,action:Notification.Action):Boolean {
        if(!action.remoteInputs.isNullOrEmpty() || !isControl(n,action.actionIntent))return false
        if(n.extras.getString("android.template")!="android.app.Notification\$CallStyle")return false
        val pm=context.packageManager
        if(!phonePackage(context,pkg))return false
        return runCatching {action.actionIntent.creatorUid==pm.getApplicationInfo(pkg,0).uid}.getOrDefault(false)
    }
}
