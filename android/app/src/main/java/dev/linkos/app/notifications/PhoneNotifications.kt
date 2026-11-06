package dev.linkos.app.notifications

import android.app.*
import android.content.*
import android.os.*
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import dev.linkos.app.LinkApplication
import dev.linkos.core.*
import kotlinx.coroutines.*

/** Owned by LinkRuntime; Android system service is only an attached adapter. */
class PhoneNotifications(private val app:Application,internal val mirrorPeer:()->String?={null},internal val sharing:(String,String)->Boolean={_,_->false},internal val presentOpen:(String)->Unit={},internal val clearOpen:()->Unit={}):NotificationPort {
    private val prefs=app.getSharedPreferences("linkos-notifications",0)
    private var defaultsReady=true
    init {
        // Adopt the user's new defaults once. Later explicit choices survive upgrades/reconnects.
        if(!prefs.getBoolean("automatic-defaults-v1",false)) {
            defaultsReady=prefs.edit().putBoolean("automatic-defaults-v1",true).putBoolean("enabled",true)
                .putBoolean("all-apps",true).putStringSet("excluded",emptySet()).commit()
        }
    }
    var service:PhoneNotificationListener?=null
    lateinit var controller:NotificationController
    fun enabled()=defaultsReady && prefs.getBoolean("enabled",false)
    fun isAllowed(pkg:String)=if(prefs.getBoolean("all-apps",false))pkg !in prefs.getStringSet("excluded",emptySet())!! else pkg in prefs.getStringSet("apps",emptySet())!!
    fun allowed()=if(prefs.getBoolean("all-apps",false))apps().map {it.first}.filter {isAllowed(it)}.toSet() else prefs.getStringSet("apps",emptySet())!!.toSet()
    fun available()=app.getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(ComponentName(app,PhoneNotificationListener::class.java)) && service!=null
    fun refresh(){
        if(enabled() && service==null && app.getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(ComponentName(app,PhoneNotificationListener::class.java))){
            runCatching {NotificationListenerService.requestRebind(ComponentName(app,PhoneNotificationListener::class.java))}
        }
        controller.configure(enabled(),available(),requireExperience=true)
    }
    fun configure(enabled:Boolean,apps:Set<String>){
        if(!prefs.edit().putBoolean("enabled",enabled).putBoolean("all-apps",false).putStringSet("apps",apps).commit())error("通知设置无法保存")
        reset();controller.publish(NotificationControl(type="notification_clear"));refresh();if(controller.ready())sync()
    }
    fun setEnabled(value:Boolean){
        check(prefs.edit().putBoolean("enabled",value).commit()) {"通知设置无法保存"}
        reset();controller.publish(NotificationControl(type="notification_clear"));refresh();if(controller.ready())sync()
    }
    fun setAllowed(pkg:String,value:Boolean){
        setAllowed(setOf(pkg),value)
    }
    /** One atomic preference write and one resync for the visible selection. */
    fun setAllowed(packages:Set<String>,value:Boolean){
        if(packages.isEmpty())return
        if(prefs.getBoolean("all-apps",false)){
            val excluded=prefs.getStringSet("excluded",emptySet())!!.toSet()
            check(prefs.edit().putStringSet("excluded",if(value)excluded-packages else excluded+packages).commit()) {"通知设置无法保存"}
            reset();controller.publish(NotificationControl(type="notification_clear"));refresh();if(controller.ready())sync()
        }else configure(enabled(),if(value)allowed()+packages else allowed()-packages)
    }
    override fun reset(){service?.reset()}
    override fun sync(){service?.sync()}
    override fun act(command:NotificationControl)=service?.act(command)?:"disabled"
    data class OpenInfo(val peer:String)
    fun opening(token:String)=service?.opening(token)
    fun finishOpening(token:String,projection:String,activity:Activity)=service?.finishOpening(token,projection,activity)?:"expired"
    fun cancelOpening(token:String){service?.cancelOpening(token)}
    fun apps():List<Pair<String,String>>{
        val pm=app.packageManager
        val intents=pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)
        val names=intents.associate {it.activityInfo.packageName to it.loadLabel(pm).toString()}.toMutableMap()
        // Enumerating the UI must not call allowed(): all-app mode derives allowed()
        // from this list. Read only persisted exceptions and currently active packages.
        val active=runCatching {service?.activeNotifications.orEmpty().map {it.packageName}}.getOrDefault(emptyList())
        val known=prefs.getStringSet("apps",emptySet())!!.toSet()+prefs.getStringSet("excluded",emptySet())!!.toSet()+active
        for(pkg in known)if(pkg !in names)names[pkg]=runCatching {pm.getApplicationLabel(pm.getApplicationInfo(pkg,0)).toString()}.getOrDefault(pkg)
        return names.filterKeys {it!=app.packageName}.map {it.key to it.value}.sortedBy {it.second.lowercase()}
    }
}
class PhoneNotificationListener:NotificationListenerService(){
    private val runtime get()=(application as LinkApplication).runtime
    private val access get()=runtime.notificationAccess
    private val controller get()=runtime.notifications
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private data class Entry(val key:String,val id:String,val revision:String,val signature:String,val actions:Map<String,PhoneNotificationActions.Choice>,val at:Long,val call:String?,var used:Boolean=false)
    private data class Opening(val token:String,val entry:Entry,val peer:String,val at:Long)
    private var opening:Opening?=null
    private val entries=linkedMapOf<String,Entry>()
    private val pending=linkedMapOf<String,StatusBarNotification?>()
    private var pump:Job?=null
    override fun onListenerConnected(){access.service=this;access.refresh();if(controller.ready())sync()}
    override fun onListenerDisconnected(){if(access.service===this){reset();access.service=null;access.refresh()}}
    override fun onDestroy(){onListenerDisconnected();scope.cancel();super.onDestroy()}
    fun reset(){pump?.cancel();pump=null;pending.clear();entries.clear();removed.clear();opening=null;access.clearOpen()}
    fun sync(){reset();if(!controller.ready())return;controller.publish(NotificationControl(type="notification_clear"));
        runCatching {activeNotifications.orEmpty().filter {eligible(it)}.takeLast(100).forEach {queue(it.key,it)}}.onFailure {controller.failClosed()}}
    override fun onNotificationPosted(sbn:StatusBarNotification){
        if(!controller.ready())return
        if(eligible(sbn))queue(sbn.key,sbn)else entries.remove(sbn.key)?.let {queueRemoval(sbn.key,it.id)}
    }
    override fun onNotificationRemoved(sbn:StatusBarNotification){
        if(!controller.ready())return
        entries.remove(sbn.key)?.let {queueRemoval(sbn.key,it.id)}
    }
    private fun queueRemoval(key:String,id:String){pending[key]=null;removed[key]=id;startPump()}
    private val removed=linkedMapOf<String,String>()
    private fun queue(key:String,sbn:StatusBarNotification){
        // Invalidate the previous version before the throttled publication.
        entries[key]?.used=true
        if(pending.size>=100 && key !in pending){controller.failClosed();return}
        pending[key]=sbn;startPump()
    }
    private fun startPump(){if(pump?.isActive==true)return;pump=scope.launch {
        while(pending.isNotEmpty() && controller.ready()){
            val key=pending.entries.firstOrNull {it.value?.let {sbn->PhoneCallNotice.state(sbn.notification,this@PhoneNotificationListener,sbn.packageName)}!=null}?.key?:pending.keys.first();val sbn=pending.remove(key)
            removed.remove(key)?.let {controller.publish(NotificationControl(type="notification_remove",id=it))}
            if(sbn!=null)publish(sbn)
            delay(125)
        }
    }}
    private fun clean(raw:CharSequence?,max:Int):String {
        val s=raw?.toString().orEmpty().toByteArray().toString(Charsets.UTF_8).filterNot {it.isISOControl() && it!='\n' && it!='\t'}
        val b=StringBuilder();for(cp in s.codePoints().toArray()){val part=String(Character.toChars(cp));if((b.toString()+part).toByteArray().size>max)break;b.append(part)};return b.toString()
    }
    private fun eligible(sbn:StatusBarNotification):Boolean{
        val n=sbn.notification
        if(sbn.user!=android.os.Process.myUserHandle() || !access.isAllowed(sbn.packageName) || sbn.packageName==packageName || n.visibility==Notification.VISIBILITY_SECRET || n.flags and Notification.FLAG_GROUP_SUMMARY!=0)return false
        val content="${PhoneCallNotice.title(n)?.toString().orEmpty()} ${n.extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()} ${n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()}"
        return OtpExtractor.extract(content)==null && !Regex("验证码|校验码|动态码|驗證碼|verification.?code|security.?code|one.time|\\botp\\b",RegexOption.IGNORE_CASE).containsMatchIn(content)
    }
    private fun signature(sbn:StatusBarNotification):String{
        val n=sbn.notification
        val raw="${sbn.postTime}|${n.`when`}|${n.flags}|${n.visibility}|${n.category}|${PhoneCallNotice.state(n,this,sbn.packageName)}|${PhoneCallNotice.title(n)}|${n.extras.getCharSequence(Notification.EXTRA_TEXT)}|${n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT)}|${PhoneNotificationActions.signature(n)}"
        return java.security.MessageDigest.getInstance("SHA-256").digest(raw.toByteArray()).joinToString(""){"%02x".format(it)}
    }
    private fun publish(sbn:StatusBarNotification){
        if(!eligible(sbn)){entries.remove(sbn.key)?.let {controller.publish(NotificationControl(type="notification_remove",id=it.id))};return}
        if(entries.size>=100 && sbn.key !in entries){val oldest=entries.keys.first();entries.remove(oldest)?.let {controller.publish(NotificationControl(type="notification_remove",id=it.id))}}
        val n=sbn.notification;val old=entries[sbn.key];val id=old?.id?:NotificationProtocol.id();val revision=NotificationProtocol.id()
        val actions=PhoneNotificationActions.select(n,access.mirrorPeer()!=null && PhoneCallNotice.state(n,this,sbn.packageName)==null).filter {clean(it.action.title,80).isNotBlank()}
        val mapped=actions.associateBy {NotificationProtocol.id()};val rows=mapped.entries.toList()
        fun aid(i:Int)=rows.getOrNull(i)?.key.orEmpty()
        fun label(i:Int)=rows.getOrNull(i)?.value?.let {clean(it.action.title,80)}.orEmpty()
        fun kind(i:Int)=rows.getOrNull(i)?.value?.let {if(it.reply)"reply" else "button"}.orEmpty()
        val name=runCatching {packageManager.getApplicationLabel(packageManager.getApplicationInfo(sbn.packageName,0)).toString()}.getOrDefault(sbn.packageName)
        val c=NotificationControl(type="notification_upsert",id=id,revision=revision,app=clean(name,128).ifBlank {"应用"},title=clean(PhoneCallNotice.title(n),256),
            text=clean(n.extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?:n.extras.getCharSequence(Notification.EXTRA_TEXT),1024),dismiss=if(sbn.isClearable)"yes" else "no",
            a0=aid(0),l0=label(0),k0=kind(0),a1=aid(1),l1=label(1),k1=kind(1),a2=aid(2),l2=label(2),k2=kind(2),call=if(controller.callNotifications())PhoneCallNotice.state(n,this,sbn.packageName) else null)
        entries[sbn.key]=Entry(sbn.key,id,revision,signature(sbn),mapped,SystemClock.elapsedRealtime(),c.call)
        if(!controller.publish(c))reset()
    }
    fun act(c:NotificationControl):String {
        if(!controller.ready() || !access.available())return "disabled"
        val entry=entries.values.find {it.id==c.id && it.revision==c.revision}?:return "expired"
        if(entry.used || SystemClock.elapsedRealtime()-entry.at>=if(entry.call in setOf("ongoing","unknown"))86400000 else 600000)return "expired"
        val sbn=runCatching {getActiveNotifications(arrayOf(entry.key))?.singleOrNull()}.getOrNull()?:return "expired"
        if(!eligible(sbn) || signature(sbn)!=entry.signature)return "expired"
        val locked=getSystemService(KeyguardManager::class.java).isDeviceLocked
        if(c.action=="dismiss"){
            if(locked)return "locked"
            if(!sbn.isClearable || !c.text.isNullOrEmpty())return "failed"
            entry.used=true;cancelNotification(entry.key);return "dismissed"
        }
        val choice=entry.actions[c.action]?:return "expired"
        if(choice.open){
            if(locked)return "locked"
            if(!c.text.isNullOrEmpty())return "failed"
            val peer=access.mirrorPeer()?:return "disabled"
            opening?.token?.let {cancelOpening(it)}
            val token=NotificationProtocol.id();opening=Opening(token,entry,peer,SystemClock.elapsedRealtime())
            return try {access.presentOpen(token);entry.used=true;"submitted"}catch(_:Exception){opening=null;"failed"}
        }
        val action=choice.action
        if(locked && (!c.text.isNullOrEmpty() || !PhoneCallNotice.allowsLocked(this,sbn.packageName,sbn.notification,action)))return "locked"
        val input=action.remoteInputs.orEmpty();val intent=Intent()
        if(input.isNotEmpty()){
            if(input.size!=1 || !input[0].allowFreeFormInput || c.text.isNullOrBlank())return "failed"
            RemoteInput.addResultsToIntent(input,intent,Bundle().apply {putCharSequence(input[0].resultKey,c.text)})
            RemoteInput.setResultsSource(intent,RemoteInput.SOURCE_FREE_FORM_INPUT)
        }else if(!c.text.isNullOrEmpty())return "failed"
        entry.used=true
        return try {action.actionIntent.send(this,0,intent);"submitted"}catch(_:PendingIntent.CanceledException){"expired"}catch(_:Exception){"failed"}
    }
    private fun validOpening(token:String):Pair<Opening,StatusBarNotification>? {
        val request=opening?.takeIf {it.token==token}?:return null
        val entry=request.entry
        if(!controller.ready() || !access.available() || access.mirrorPeer()!=request.peer ||
            SystemClock.elapsedRealtime()-request.at>=120000 || SystemClock.elapsedRealtime()-entry.at>=600000 ||
            entries[entry.key]!==entry || pending.containsKey(entry.key))return null
        val sbn=runCatching {getActiveNotifications(arrayOf(entry.key))?.singleOrNull()}.getOrNull()?:return null
        return if(eligible(sbn) && signature(sbn)==entry.signature)sbn.let {request to it} else null
    }
    fun opening(token:String)=validOpening(token)?.first?.let {PhoneNotifications.OpenInfo(it.peer)}
    fun cancelOpening(token:String){
        if(opening?.token!=token)return
        val current=validOpening(token)
        opening=null;access.clearOpen()
        // Cancellation never repeats an external action. Re-advertise a fresh
        // revision so a later, explicit user click can request consent again.
        current?.let {queue(it.first.entry.key,it.second)}
    }
    fun finishOpening(token:String,projection:String,activity:Activity):String {
        val request=validOpening(token)?:return "expired"
        if(!access.sharing(request.first.peer,projection))return "disabled"
        if(getSystemService(KeyguardManager::class.java).isDeviceLocked)return "locked"
        val original=request.second.notification.contentIntent?:return "expired"
        if(!original.isActivity)return "failed"
        // Consume before the external side effect; rotation or late callbacks
        // cannot reopen it. No reply text is supplied to the content Intent.
        opening=null;access.clearOpen()
        return try {
            val options=if(Build.VERSION.SDK_INT>=34)ActivityOptions.makeBasic().apply {
                setPendingIntentBackgroundActivityStartMode(if(Build.VERSION.SDK_INT>=36)ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOW_IF_VISIBLE else ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
            }.toBundle() else null
            original.send(activity,0,null,null,null,null,options);"submitted"
        }catch(_:PendingIntent.CanceledException){"expired"}catch(_:Exception){"failed"}
    }
}
