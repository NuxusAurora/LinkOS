package dev.linkos.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NoticeAction(val id:String,val label:String,val kind:String)
fun NotificationControl.actions():List<NoticeAction> = listOf(Triple(a0,l0,k0),Triple(a1,l1,k1),Triple(a2,l2,k2))
    .filter { !it.first.isNullOrEmpty() }.map {NoticeAction(it.first!!,it.second!!,it.third!!)}
data class RemoteNotice(val notice:NotificationControl,val at:Long,val used:Boolean=false,val result:String="idle")
data class RemoteNotificationState(val deviceId:String?=null,val deviceName:String="",val epoch:String="",val supported:Boolean=false,
    val enabled:Boolean=true,val peerEnabled:Boolean=false,val ready:Boolean=false,val items:List<RemoteNotice> = emptyList(),val detail:String="等待连接设备")

/** Main-dispatcher only. Receives text snapshots; never owns an Android Intent or persists content. */
class RemoteNotifications(private val enabled:()->Boolean={true},private val now:()->Long={System.nanoTime()/1_000_000}) {
    private val mutable=MutableStateFlow(RemoteNotificationState(enabled=enabled()));val state=mutable.asStateFlow()
    private var socket:SecureConnection?=null
    private val rows=linkedMapOf<String,RemoteNotice>()
    private data class Pending(val id:String,val revision:String,val at:Long)
    private val pending=linkedMapOf<String,Pending>()
    fun connected(target:PairingTarget,connection:SecureConnection) {
        socket=connection;rows.clear();pending.clear()
        mutable.value=RemoteNotificationState(target.serverId,target.name,NotificationProtocol.id(),connection.androidPeerV1 && connection.peerNotificationsV1,enabled())
        publish()
    }
    fun disconnected(connection:SecureConnection){if(socket!==connection)return;socket=null;rows.clear();pending.clear();mutable.value=RemoteNotificationState(enabled=enabled())}
    fun renamed(peer:String,name:String){if(state.value.deviceId==peer){mutable.value=state.value.copy(deviceName=name)}}
    fun removed(peer:String){if(state.value.deviceId==peer)socket?.let(::disconnected)}
    fun refreshConsent(){if(state.value.enabled!=enabled()){if(!enabled()){rows.clear();pending.clear()};publish()}}
    private fun ready()=socket!=null && state.value.supported && enabled() && state.value.peerEnabled
    private fun fresh(row:RemoteNotice)=now()-row.at<if(row.notice.call in setOf("ongoing","unknown"))86_400_000 else 600_000
    private fun publish(detail:String?=null) {
        val s=state.value
        mutable.value=s.copy(enabled=enabled(),ready=ready(),items=rows.values.sortedWith(compareBy<RemoteNotice> {when(it.notice.call){"ringing"->0;"ongoing","unknown"->1;else->2}}.thenByDescending {it.at}),detail=detail?:when {
            !enabled()->"通知同步已关闭";socket==null->"等待连接设备";!s.supported->"请更新对端以支持通知协同";!s.peerEnabled->"等待对端开启通知同步";else->"通知同步中"
        })
    }
    fun expire() {
        var changed=false
        pending.filterValues {now()-it.at>=10_000}.keys.toList().forEach {request->
            val p=pending.remove(request)!!;rows[p.id]?.takeIf {it.notice.revision==p.revision}?.let {rows[p.id]=it.copy(used=true,result="unknown");changed=true}
        }
        rows.toMap().forEach {(id,row)->if(!row.used && !fresh(row)){rows[id]=row.copy(used=true,result="expired");changed=true}}
        if(changed)publish()
        refreshConsent()
    }
    fun accept(c:NotificationControl) {
        require(socket!=null && state.value.supported){"通知协同未协商"}
        expire()
        when(c.type) {
            "notification_mode"->{if(c.enabled!="on"){rows.clear();pending.clear()};mutable.value=state.value.copy(peerEnabled=c.enabled=="on");publish()}
            "notification_clear"->{rows.clear();pending.clear();publish()}
            "notification_remove"->{rows.remove(c.id);pending.entries.removeAll {it.value.id==c.id};publish()}
            "notification_upsert"->{
                require(ready()){"通知同步未开启"};require(c.call==null || socket?.callNotificationsV1==true){"电话通知未协商"}
                val old=rows[c.id]
                if(old!=null && old.notice.revision==c.revision){require(old.notice==c){"通知版本内容冲突"};return}
                require(rows.size<100 || c.id in rows){"通知数量超限"}
                pending.entries.removeAll {it.value.id==c.id}
                rows[c.id!!]=RemoteNotice(c,now());publish()
            }
            "notification_result"->{
                val p=pending.remove(c.request)?:return
                rows[p.id]?.takeIf {it.notice.revision==p.revision}?.let {rows[p.id]=it.copy(used=c.status !in setOf("locked","disabled"),result=c.status!!);publish()}
            }
            else->error("通知接收方向无效")
        }
    }
    fun action(peer:String,epoch:String,id:String,revision:String,action:String,text:String):String {
        expire();require(ready() && state.value.deviceId==peer && state.value.epoch==epoch){"通知连接已变化"}
        val row=rows[id]?.takeIf {it.notice.revision==revision && !it.used && fresh(it)}?:error("通知已更新或过期")
        require(pending.size<20){"通知操作尚未完成"}
        if(action=="dismiss")require(row.notice.dismiss=="yes" && text.isEmpty()){"通知不可关闭"}
        else {val original=row.notice.actions().firstOrNull {it.id==action}?:error("原通知操作已失效")
            if(original.kind=="reply") {
                if(text.isBlank() || !NotificationProtocol.validText(text,1024)) {
                    rows[id]=row.copy(result="invalid");publish()
                    error("回复内容无效，最多1024字节")
                }
            } else require(text.isEmpty()){"原通知操作不接受回复内容"}}
        val request=NotificationProtocol.id()
        val message=NotificationProtocol.encode(NotificationControl(type="notification_action",request=request,id=id,revision=revision,action=action,text=text))
        try {socket!!.send(message)}catch(error:Exception){socket?.let {it.close();disconnected(it)};throw error}
        rows[id]=row.copy(used=true,result="pending");pending[request]=Pending(id,revision,now());publish();return request
    }
}

/** Only this negotiated Android route composes publisher and inbox; desktop behavior stays separate. */
class PeerNotificationSession(private val local:NotificationController,private val remote:RemoteNotifications,private val now:()->Long={System.nanoTime()/1_000_000}):SessionExtension {
    private var current:SecureConnection?=null
    private var at=0L;private var count=0
    override fun connected(target:PairingTarget,connection:SecureConnection) {
        current?.let(::disconnected);current=connection;at=now();count=0;remote.connected(target,connection)
        if(connection.peerNotificationsV1)local.connected(target,connection)
    }
    override fun disconnected(connection:SecureConnection){if(current!==connection)return;current=null;local.disconnected(connection);remote.disconnected(connection)}
    override suspend fun frame(frame:SessionFrame) {
        require(current?.peerNotificationsV1==true){"通知协同未协商"}
        if(now()-at>=1000){at=now();count=0};require(++count<=20){"通知过于频繁"}
        val c=NotificationProtocol.parse((frame as SessionFrame.Text).value)
        when(c.type){"notification_mode"->{remote.accept(c);local.frame(frame)};"notification_action"->local.frame(frame);else->remote.accept(c)}
    }
    override fun removed(peerId:String){remote.removed(peerId)}
    override fun renamed(peerId:String,name:String){remote.renamed(peerId,name)}
}

fun noticeResult(result:String)=when(result){
    "pending"->"等待对端确认";"submitted"->"已提交给对端应用";"dismissed"->"已请求关闭通知";"unknown"->"结果未知，请在对端核对";"locked"->"请先解锁对端";"disabled"->"对端通知同步已关闭";"expired"->"通知已更新或过期";"failed"->"对端未能执行操作";"invalid"->"回复内容无效，最多1024字节";else->""
}
