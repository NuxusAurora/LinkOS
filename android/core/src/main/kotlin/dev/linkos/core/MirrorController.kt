package dev.linkos.core

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class MirrorState(val supported:Boolean=false,val id:String="",val binding:String="",val control:Boolean=false,val audio:Boolean=false,val active:Boolean=false,val accepted:Boolean=false,val generation:Int=0,val width:Int=0,val height:Int=0,val detail:String="")
/** Owns authorization, replay/rate limits and cancellation. Input adapters cannot grant a session. */
class MirrorController(private val input:MirrorInputAccess,private val delivery:(MirrorMessage)->Unit={},private val now:()->Long={System.nanoTime()/1_000_000},private val onStopped:(String)->Unit={},private val cancelDelivery:(String)->Unit={}):SessionExtension {
    private val lock=Any();private var socket:SecureConnection?=null
    private val mutable=MutableStateFlow(MirrorState());val state=mutable.asStateFlow()
    private var sequence=0;private var pending=0;private var budget=0;private var window=0L
    private var geometryKnown=false
    private val deliveries=mutableSetOf<String>()
    private val cancelled=linkedSetOf<String>()
    private fun short(text:String):String {val points=text.codePoints().filter {it !in 0xd800..0xdfff}.limit(60).toArray();return String(points,0,points.size)}
    override fun connected(target:PairingTarget,connection:SecureConnection)=synchronized(lock){socket?.let(::disconnected);socket=connection;mutable.value=MirrorState(supported=connection.mirrorV1 && (target.endpoint.startsWith("wss://") || UsbTransport.isUsb(target.endpoint)))}
    fun prepare(id:String,binding:String,control:Boolean,audio:Boolean)=synchronized(lock){
        check(!state.value.active);sequence=0;pending=0;budget=0;window=now();geometryKnown=false;deliveries.clear();cancelled.clear()
        mutable.value=MirrorState(state.value.supported,id,binding,control,audio,active=state.value.supported)
    }
    fun offer()=synchronized(lock){val s=state.value;if(s.active)send(MirrorMessage("mirror_offer",s.id,s.binding,control=s.control,audio=s.audio))}
    fun pause(id:String)=synchronized(lock){if(state.value.id==id){geometryKnown=false;input.release();refresh()}}
    fun geometry(id:String,generation:Int,width:Int,height:Int,fullDisplay:Boolean=true)=synchronized(lock){
        val s=state.value;if(!s.active || s.id!=id)return@synchronized
        input.release();geometryKnown=fullDisplay;mutable.value=s.copy(generation=generation,width=width,height=height)
        if(s.accepted){send(MirrorMessage("mirror_geometry",id,s.binding,generation=generation,width=width,height=height));refresh()}
    }
    fun refresh()=synchronized(lock){val s=state.value;if(s.active && s.accepted){val c=input.capabilities();send(MirrorMessage("mirror_state",s.id,s.binding,pointer=s.control&&geometryKnown&&c.pointer,keyboard=s.control&&geometryKnown&&c.keyboard,content=s.control&&geometryKnown&&c.content,editor=if(s.control)c.editor else 0,phase="ready",detail=if(s.control&&!c.pointer)"请在手机开启控制权限" else ""))}}
    fun share(transferId:String)=synchronized(lock){val s=state.value;check(s.active&&s.accepted);send(MirrorMessage("mirror_share",s.id,s.binding,transferId=transferId))}
    fun current(id:String)=synchronized(lock){state.value.active && state.value.accepted && state.value.id==id && socket!=null}
    fun canEdit(id:String,editor:Int)=synchronized(lock){current(id)&&geometryKnown&&state.value.control&&input.capabilities().content&&input.capabilities().editor==editor}
    override suspend fun frame(frame:SessionFrame)=synchronized(lock){
        val c=MirrorProtocol.parse((frame as SessionFrame.Text).value);val s=state.value
        if(!s.active || c.id!=s.id)return@synchronized
        require(c.binding==s.binding)
        when(c.type){
            "mirror_accept"->{check(!s.accepted);mutable.value=s.copy(accepted=true);if(s.generation>0)send(MirrorMessage("mirror_geometry",s.id,s.binding,generation=s.generation,width=s.width,height=s.height));refresh()}
            "mirror_release"->input.release()
            "mirror_stop"->stop(s.id,false)
            "mirror_cancel_batch"->{check(s.accepted);if(cancelled.size>=512)cancelled.remove(cancelled.first());cancelled.add(c.batch);deliveries.remove(c.batch);cancelDelivery(c.batch)}
            "mirror_deliver","mirror_batch"->{check(s.accepted);if(now()-window>=1000){budget=0;window=now()};val key=c.batch;if(++budget>90 || key in cancelled || deliveries.size>=20 || !deliveries.add(key)){send(c.copy(type=if(c.type=="mirror_batch")"mirror_batch_result" else "mirror_delivery_result",ok=false,detail="文件交付已结束或暂时繁忙"));return@synchronized};delivery(c)}
            "mirror_input"->{
                check(s.accepted)
                require(c.sequence>sequence);sequence=c.sequence
                if(now()-window>=1000){budget=0;window=now()}
                if(!s.control || !geometryKnown || c.generation!=s.generation || ++budget>90 || pending>=16){result(c,false,"控制已暂停，请等待当前画面");return@synchronized}
                val snapshot=input.capabilities();val available=when(c.op){"text","key"->snapshot.keyboard;else->snapshot.pointer}
                if(!available || (c.op in setOf("text","key") && c.editor!=snapshot.editor)){result(c,false,"输入框或控制权限已变化");return@synchronized}
                pending++
                input.execute(c,{synchronized(lock){val n=state.value;n.active&&n.accepted&&n.id==c.id&&n.binding==c.binding&&n.generation==c.generation&&n.control&&geometryKnown&&(c.op !in setOf("text","key") || input.capabilities().editor==c.editor)}},
                    {ok,detail->synchronized(lock){if(state.value.id==c.id){pending=(pending-1).coerceAtLeast(0);if(state.value.active)result(c,ok,detail)}}})
            }
            else->error("镜像控制方向错误")
        }
    }
    fun deliveryResult(c:MirrorMessage,ok:Boolean,detail:String)=synchronized(lock){if(current(c.id) && deliveries.remove(c.batch)){send(c.copy(type=if(c.type=="mirror_batch")"mirror_batch_result" else "mirror_delivery_result",ok=ok,detail=short(detail)))}}
    private fun result(c:MirrorMessage,ok:Boolean,detail:String){send(c.copy(type="mirror_result",ok=ok,detail=short(detail)))}
    fun audioFailed(id:String,detail:String)=synchronized(lock){val s=state.value;if(s.id==id&&s.active)send(MirrorMessage("mirror_sound",s.id,s.binding,phase="failed",detail=short(detail)))}
    private fun send(c:MirrorMessage){try {socket?.send(MirrorProtocol.encode(c))}catch(_:Exception){input.release();val id=state.value.id;mutable.value=state.value.copy(active=false,accepted=false,detail="镜像控制连接已结束");runCatching {onStopped(id)}}}
    fun stop(id:String,notify:Boolean=true)=synchronized(lock){val s=state.value;if(s.id!=id || !s.active)return@synchronized;input.release();mutable.value=s.copy(active=false,accepted=false);pending=0;runCatching {onStopped(id)};if(notify)runCatching {send(MirrorMessage("mirror_stop",s.id,s.binding))}}
    override fun disconnected(connection:SecureConnection)=synchronized(lock){if(socket!==connection)return@synchronized;stop(state.value.id,false);socket=null;mutable.value=MirrorState()}
}
