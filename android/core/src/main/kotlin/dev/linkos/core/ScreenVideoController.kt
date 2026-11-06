package dev.linkos.core

import com.google.gson.JsonObject
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeout

/** Independent control owner. A media socket is accepted only while its original control handle lives. */
interface ScreenVideoConnection : SecureConnection { override val queuedBytes: Long }
data class ScreenVideoAction(val quality:ScreenVideoQuality,val restart:Boolean)
class ScreenVideoController(private val closeCapture: (String) -> Unit, private val now: () -> Long = {System.nanoTime()/1_000_000}, private val onEnded:(String,String)->Unit={_,_->},private val onStopped:(String)->Unit={}) : SessionExtension {
    private val lock=Any()
    private val mutable=MutableStateFlow(ScreenState()); val state=mutable.asStateFlow()
    private var control:SecureConnection?=null
    private var target:PairingTarget?=null
    private var offer:ScreenMediaControl?=null
    private var selected:ScreenMediaControl?=null
    private var selection=CompletableDeferred<ScreenMediaControl>()
    private var media:ScreenVideoConnection?=null
    private var sequence=0
    private var generation=0
    private var deadline=0L
    private var lastPts=-1L
    private var adaptation=ScreenVideoAdaptation()
    private var receiverAge=0;private var feedbackAt=-10000L
    private var recovery=false;private var recoveryIssued=false;private var recoveryDeadline=0L
    private var waitingKey=true;private var keyDeadline=0L
    private val recoveries=java.util.ArrayDeque<Long>()
    fun target(id:String)=synchronized(lock) {check(current(id));target!!.copy(token="",expires=0)}
    fun binding(id:String)=synchronized(lock){check(current(id));offer!!.binding}
    fun mediaGeneration(id:String)=synchronized(lock){check(current(id));generation}
    override fun connected(target:PairingTarget,connection:SecureConnection)=synchronized(lock) {
        control?.let {disconnected(it)};control=connection;this.target=target
        mutable.value=ScreenState(target.serverId,target.name,(target.endpoint.startsWith("wss://") || UsbTransport.isUsb(target.endpoint)),detail="选择电脑后开始投屏")
    }
    fun prepare(peer:String)=synchronized(lock) {
        val s=state.value;check(s.peer==peer && s.wifi && control!=null && !s.active)
        val id=ScreenProtocol.newId();mutable.value=s.copy(id=id,phase="consent",detail="等待系统屏幕共享确认")
        offer=ScreenMediaControl("video_offer",id,ScreenProtocol.newId(),maxAu=ScreenMediaProtocol.MAX_AU,maxChunk=ScreenMediaProtocol.MAX_CHUNK,longEdge=1280,shortEdge=720,maxFps=30)
        selected=null;selection=CompletableDeferred();sequence=0;generation=0;lastPts=-1
        adaptation=ScreenVideoAdaptation();receiverAge=0;feedbackAt=-10000;recovery=false;recoveryIssued=false;waitingKey=true;recoveries.clear();id
    }
    fun activate(id:String)=synchronized(lock) {
        check(current(id) && state.value.phase=="consent")
        mutable.value=state.value.copy(phase="starting",detail="正在准备电脑视频窗口");deadline=now()+15000
        control!!.send(encode(offer!!))
    }
    suspend fun awaitSelection(id:String):ScreenMediaControl {
        val pending=synchronized(lock){check(current(id));selection}
        val result=withTimeout(15000){pending.await()}
        synchronized(lock){check(current(id) && selected==result)};return result
    }
    fun bind(id:String,connection:ScreenVideoConnection)=synchronized(lock) {
        check(current(id) && selected!=null && media==null && state.value.phase=="starting")
        media=connection;mutable.value=state.value.copy(phase="ready",detail="视频连接已就绪");deadline=now()+10000
    }
    fun configure(id:String,width:Int,height:Int,sps:ByteArray,pps:ByteArray,rotation:Int=0)=synchronized(lock) {
        check(current(id) && media!=null && generation<Int.MAX_VALUE)
        val c=selected!!.copy(type="video_config",generation=generation+1,width=width,height=height,sps=sps.hex(),pps=pps.hex(),rotation=rotation)
        ScreenMediaProtocol.validate(c);require(maxOf(width,height)<=selected!!.longEdge && minOf(width,height)<=selected!!.shortEdge)
        media!!.send(encode(c));generation++;sequence=0;lastPts=-1;waitingKey=true;keyDeadline=now()+5000;recovery=false;recoveryIssued=false
    }
    fun quality(id:String)=synchronized(lock){check(current(id));adaptation.quality}
    fun dimensions(id:String,width:Int,height:Int)=synchronized(lock){check(current(id));adaptation.dimensions(width,height,selected!!)}
    /** Platform drain polls commands; protocol handlers never acquire platform resources. */
    fun takeAction(id:String):ScreenVideoAction?=synchronized(lock) {
        check(current(id));val socket=media?:return@synchronized null
        val changed=adaptation.sample(now(),socket.queuedBytes,if(now()-feedbackAt<=3000)receiverAge else 0)
        if(recovery && !recoveryIssued && socket.queuedBytes<65_536){recoveryIssued=true;return@synchronized ScreenVideoAction(adaptation.quality,true)}
        changed?.let{ScreenVideoAction(it,false)}
    }
    private fun recover(id:String) {
        if(recovery || generation==0)return
        val time=now();while(recoveries.isNotEmpty() && time-recoveries.first>=10000)recoveries.removeFirst()
        if(recoveries.size>=3){end(id,"failed","视频恢复次数过多，请检查网络后重新开始",true);return}
        recoveries.addLast(time);recovery=true;recoveryIssued=false;recoveryDeadline=time+5000
        mutable.value=state.value.copy(detail="正在恢复手机画面")
    }
    fun unit(id:String,bytes:ByteArray,timeUs:Long,key:Boolean)=synchronized(lock) {
        check(current(id) && media!=null && generation>0)
        if(recovery || (waitingKey && !key))return@synchronized false
        val c=selected!!;require(bytes.size in 1..c.maxAu && timeUs>lastPts && sequence<Int.MAX_VALUE && (sequence!=0 || key))
        val types=ScreenMediaProtocol.nals(bytes);require(types.all{it in setOf(1,5,6,9,12)} && key==(5 in types))
        // OkHttp owns the writer queue. Bound the entire AU before enqueueing any of its chunks.
        if(media!!.queuedBytes+bytes.size+((bytes.size+c.maxChunk-1)/c.maxChunk)*ScreenMediaProtocol.HEADER>4_194_304){recover(id);return@synchronized false}
        var offset=0
        while(offset<bytes.size) {
            val chunk=bytes.copyOfRange(offset,minOf(bytes.size,offset+c.maxChunk))
            media!!.sendBinary(ScreenMediaProtocol.encodePacket(c,ScreenMediaPacket(id,c.binding,generation,sequence,timeUs,key,bytes.size,offset,chunk)));offset+=chunk.size
        }
        sequence++;lastPts=timeUs;waitingKey=false;mutable.value=state.value.copy(phase="streaming",detail="正在投屏到 ${state.value.name}");true
    }
    override suspend fun frame(frame:SessionFrame)=synchronized(lock) {
        val c=ScreenMediaProtocol.parse((frame as SessionFrame.Text).value)
        val o=offer?:return@synchronized
        if(c.id!=state.value.id || !state.value.active)return@synchronized
        require(c.binding==o.binding)
        when(c.type) {
            "video_accept"->{check(state.value.phase=="starting" && selected==null);selected=ScreenMediaProtocol.negotiate(o,c);selection.complete(c)}
            "video_stop"->end(c.id,"stopped","电脑已停止投屏",false)
            "video_keyframe"->{require(c.generation<=generation);if(c.generation==generation)recover(c.id)}
            "video_feedback"->{require(c.generation<=generation);if(c.generation==generation){receiverAge=c.queueMs;feedbackAt=now()}}
            else->error("视频控制方向无效")
        }
    }
    fun current(id:String)=synchronized(lock){state.value.id==id && state.value.active && control!=null}
    fun stop(id:String=state.value.id,detail:String="投屏已停止")=synchronized(lock){end(id,"stopped",detail,true)}
    fun fail(id:String,detail:String)=synchronized(lock){end(id,"failed",detail,true)}
    fun expire()=synchronized(lock){if((state.value.phase in setOf("starting","ready") && now()>=deadline) || (recovery && now()>=recoveryDeadline) || (waitingKey && generation>0 && now()>=keyDeadline))end(state.value.id,"failed","视频连接或恢复超时，请重新开始",true)}
    override fun disconnected(connection:SecureConnection)=synchronized(lock) {
        if(control!==connection)return@synchronized
        val id=state.value.id;end(id,"failed","电脑连接已断开，投屏已停止",false);control=null;target=null;mutable.value=ScreenState(detail="电脑连接已断开")
    }
    private fun end(id:String,phase:String,detail:String,notify:Boolean) {
        if(state.value.id!=id || !state.value.active)return
        val started=state.value.phase!="consent"
        // Optional adapter diagnostics must never change authorization or failure cleanup.
        runCatching{onEnded(phase,detail)}
        mutable.value=state.value.copy(phase=phase,detail=detail)
        runCatching {onStopped(id)}
        selection.cancel();media?.close();media=null
        if(notify && started)runCatching{control?.send(encode(offer!!.copy(type="video_stop",generation=maxOf(1,generation))))}
        closeCapture(id)
    }
    companion object {
        fun handles(frame:SessionFrame)=SessionRouter.controlType(frame)?.startsWith("video_")==true
        fun encode(c:ScreenMediaControl):String {
            ScreenMediaProtocol.validate(c)
            return JsonObject().apply {
                addProperty("v",1);addProperty("type",c.type);addProperty("id",c.id);addProperty("binding",c.binding)
                when(c.type) {
                    "video_offer","video_accept"->{addProperty("codec",c.codec);addProperty("max_au",c.maxAu);addProperty("max_chunk",c.maxChunk);addProperty("long_edge",c.longEdge);addProperty("short_edge",c.shortEdge);addProperty("max_fps",c.maxFps)}
                    "video_config"->{addProperty("codec",c.codec);addProperty("generation",c.generation);addProperty("width",c.width);addProperty("height",c.height);addProperty("rotation",c.rotation);addProperty("sps",c.sps);addProperty("pps",c.pps);addProperty("max_b_frames",0)}
                    "video_feedback"->{addProperty("generation",c.generation);addProperty("queue_ms",c.queueMs)}
                    else->addProperty("generation",c.generation)
                }
            }.toString()
        }
        private fun ByteArray.hex()=joinToString(""){"%02x".format(it)}
    }
}
