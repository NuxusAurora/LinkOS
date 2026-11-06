package dev.linkos.core

import com.google.gson.Gson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.SecureRandom

data class NotificationControl(val v:Int=1,val type:String,val enabled:String?=null,val id:String?=null,val revision:String?=null,
    val app:String?=null,val title:String?=null,val text:String?=null,val dismiss:String?=null,
    val a0:String?=null,val l0:String?=null,val k0:String?=null,val a1:String?=null,val l1:String?=null,val k1:String?=null,val a2:String?=null,val l2:String?=null,val k2:String?=null,
    val request:String?=null,val action:String?=null,val status:String?=null,val call:String?=null)
object NotificationProtocol {
    fun id()=ByteArray(16).also {SecureRandom().nextBytes(it)}.joinToString(""){"%02x".format(it)}
    fun validId(s:String?)=s?.matches(Regex("[0-9a-f]{32}"))==true
    fun validText(s:String,max:Int)=s.toByteArray().size<=max && s.toByteArray().toString(Charsets.UTF_8)==s && s.none {it.isISOControl() && it!='\n' && it!='\t'}
    fun parse(text:String):NotificationControl {
        val f=PairingProtocol.fields(text);require(f["v"]=="1")
        val base=setOf("v","type")
        when(f["type"]) {
            "notification_mode"->require(f.keys==base+"enabled" && f["enabled"] in setOf("on","off"))
            "notification_clear"->require(f.keys==base)
            "notification_remove"->require(f.keys==base+"id" && validId(f["id"]))
            "notification_result"->require(f.keys==base+setOf("request","status") && validId(f["request"]) && f["status"] in statuses)
            "notification_action"->{
                require(f.keys==base+setOf("request","id","revision","action","text"))
                require(validId(f["request"]) && validId(f["id"]) && validId(f["revision"]))
                require(f["action"]=="dismiss" || validId(f["action"]))
                require(validText(f.getValue("text"),1024))
            }
            "notification_upsert"->{
                val fields=base+setOf("id","revision","app","title","text","dismiss","a0","l0","k0","a1","l1","k1","a2","l2","k2")
                require(f.keys==fields || f.keys==fields+"call" && f["call"] in setOf("ringing","ongoing","unknown"))
                require(validId(f["id"]) && validId(f["revision"]) && f["dismiss"] in setOf("yes","no"))
                require(f.getValue("app").isNotBlank() && validText(f.getValue("app"),128) && validText(f.getValue("title"),256) && validText(f.getValue("text"),1024))
                val ids=mutableSetOf<String>();for(i in 0..2){val a=f.getValue("a$i");val l=f.getValue("l$i");val k=f.getValue("k$i")
                    require(if(a.isEmpty())l.isEmpty() && k.isEmpty() else validId(a) && ids.add(a) && l.isNotBlank() && validText(l,80) && k in setOf("button","reply"))}
            }
            else->error("不支持的通知消息")
        }
        return Gson().fromJson(text,NotificationControl::class.java)
    }
    val statuses=setOf("submitted","dismissed","expired","disabled","locked","failed")
    fun encode(c:NotificationControl)=Gson().toJson(c).also {parse(it)}
    fun handles(f:SessionFrame)=SessionRouter.controlType(f) in setOf("notification_mode","notification_clear","notification_upsert","notification_remove","notification_action","notification_result")
}
interface NotificationPort {
    fun reset()
    fun sync()
    fun act(command:NotificationControl):String
}
data class NotificationState(val enabled:Boolean=false,val available:Boolean=false,val connected:Boolean=false,val peerEnabled:Boolean=false,val detail:String="通知同步已关闭")
/** Main-dispatcher only. Platform callbacks never retain a socket. */
class NotificationController(private val port:NotificationPort,private val now:()->Long=System::currentTimeMillis):SessionExtension {
    private val mutable=MutableStateFlow(NotificationState());val state=mutable.asStateFlow()
    private var socket:SecureConnection?=null
    private var peerId:String?=null
    private var requiresExperience=false
    private var peerSpoke=false
    private var rateAt=0L;private var rate=0
    private val results=linkedMapOf<String,Pair<NotificationControl,String>>()
    private fun negotiated()=socket?.experienceV1==true || socket?.peerNotificationsV1==true
    private fun mode()=if(state.value.enabled && (state.value.available || socket?.peerNotificationsV1==true))"on" else "off"
    fun ready()=state.value.enabled && state.value.available && state.value.connected && state.value.peerEnabled && (!requiresExperience || peerSpoke || negotiated())
    fun peer()=peerId.takeIf {ready()}
    fun configure(enabled:Boolean,available:Boolean,requireExperience:Boolean=false){
        requiresExperience=requireExperience
        val before=ready();val old=state.value;mutable.value=old.copy(enabled=enabled,available=available)
        if(old.enabled==enabled && old.available==available)return
        results.clear();port.reset()
        if(socket?.peerNotificationsV1==true && before && !ready())send(NotificationControl(type="notification_clear"))
        if(enabled || old.enabled)send(NotificationControl(type="notification_mode",enabled=mode()))
        describe();if(!before && ready())port.sync()
    }
    override fun connected(target:PairingTarget,connection:SecureConnection){
        socket=connection;peerId=target.serverId;peerSpoke=false;results.clear();port.reset();rateAt=now();rate=0
        mutable.value=state.value.copy(connected=true,peerEnabled=false)
        if(state.value.enabled)send(NotificationControl(type="notification_mode",enabled=mode()));describe()
    }
    override fun disconnected(connection:SecureConnection){if(socket!==connection)return;socket=null;port.reset();results.clear();mutable.value=state.value.copy(connected=false,peerEnabled=false);describe()}
    private fun send(c:NotificationControl):Boolean{if(requiresExperience && !peerSpoke && !negotiated())return false; return try{socket?.send(NotificationProtocol.encode(c))?:return false;true}catch(_:Exception){
        socket?.close();socket=null;port.reset();mutable.value=state.value.copy(connected=false,peerEnabled=false,detail="通知连接已中断");false
    }}
    fun callNotifications()=socket?.callNotificationsV1==true
    fun publish(c:NotificationControl):Boolean=ready() && send(if(callNotifications())c else c.copy(call=null))
    fun failClosed(){socket?.close();socket=null;port.reset();results.clear();mutable.value=state.value.copy(connected=false,peerEnabled=false,detail="通知过多，请重新连接")}
    override suspend fun frame(frame:SessionFrame){
        val c=NotificationProtocol.parse((frame as SessionFrame.Text).value)
        if(now()-rateAt>=1000){rateAt=now();rate=0};require(++rate<=20){"通知操作过于频繁"}
        when(c.type){
            "notification_mode"->{val before=ready();peerSpoke=true;val changed=state.value.peerEnabled!=(c.enabled=="on");mutable.value=state.value.copy(peerEnabled=c.enabled=="on")
                if(changed){results.clear();port.reset();send(NotificationControl(type="notification_mode",enabled=mode()))}
                describe();if(!before && ready())port.sync()}
            "notification_action"->{
                val old=results[c.request];require(old==null || old.first==c){"通知操作标识冲突"}
                val status=old?.second ?: if(!ready())"disabled" else runCatching {port.act(c)}.getOrDefault("failed")
                results[c.request!!]=c to status;while(results.size>64)results.remove(results.keys.first())
                send(NotificationControl(type="notification_result",request=c.request,status=status))
            }
            else->error("通知方向无效")
        }
    }
    private fun describe(){mutable.value=state.value.copy(detail=when{!state.value.enabled->"通知同步已关闭";!state.value.available->"通知访问未就绪";!state.value.connected->"等待连接设备";!state.value.peerEnabled->"请在对端开启通知同步";else->"通知同步中"})}
}
