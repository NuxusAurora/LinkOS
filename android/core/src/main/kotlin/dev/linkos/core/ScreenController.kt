package dev.linkos.core

import com.google.gson.JsonObject
import com.google.gson.Strictness
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.StringReader
import java.nio.ByteBuffer
import java.security.SecureRandom

data class ScreenState(val peer:String?=null,val name:String="",val wifi:Boolean=false,val id:String="",val phase:String="idle",val detail:String="选择已绑定电脑后开始投屏") {
    val active get()=phase in setOf("consent","starting","ready","streaming")
}
data class ScreenControl(val type:String,val id:String,val phase:String="",val detail:String="",val sequence:Int=-1)
object ScreenProtocol {
    const val HEADER=40
    const val MAX_PAYLOAD=64000
    fun validId(id:String)=id.matches(Regex("[0-9a-f]{32}"))
    fun newId()=ByteArray(16).also {SecureRandom().nextBytes(it)}.joinToString("") {"%02x".format(it)}
    fun handles(frame:SessionFrame)=SessionRouter.controlType(frame)?.startsWith("screen_")==true
    fun dimensions(width:Int,height:Int)=width in 1..1280 && height in 1..1280 && minOf(width,height)<=720
    fun parse(text:String):ScreenControl {
        require(text.toByteArray(Charsets.UTF_8).size<=4096)
        val fields=mutableMapOf<String,String>()
        JsonReader(StringReader(text)).use {r->
            r.strictness=Strictness.STRICT;r.beginObject()
            while(r.hasNext()) {
                val k=r.nextName();require(k in setOf("v","type","id","phase","detail","sequence") && !fields.containsKey(k))
                val numeric=k in setOf("v","sequence")
                require(r.peek()==if(numeric)JsonToken.NUMBER else JsonToken.STRING)
                val value=r.nextString();if(numeric)require(value.matches(Regex("0|[1-9][0-9]*")) && value.toIntOrNull()!=null)
                fields[k]=value
            }
            r.endObject();require(r.peek()==JsonToken.END_DOCUMENT)
        }
        val type=fields["type"]?:error("缺少投屏消息类型")
        val keys=when(type){"screen_start","screen_stop"->setOf("v","type","id");"screen_state"->setOf("v","type","id","phase","detail");"screen_ack"->setOf("v","type","id","sequence");else->error("投屏消息类型无效")}
        require(fields.keys==keys && fields["v"]=="1" && validId(fields["id"]?:""))
        val c=ScreenControl(type,fields.getValue("id"),fields["phase"]?:"",fields["detail"]?:"",fields["sequence"]?.toInt()?:-1)
        if(type=="screen_state")require(c.phase in setOf("ready","failed","stopped") && c.detail.toByteArray(Charsets.UTF_8).size<=600)
        return c
    }
    fun packet(id:String,sequence:Int,timeUs:Long,width:Int,height:Int,jpeg:ByteArray):ByteArray {
        require(validId(id) && sequence>=0 && timeUs>=0 && dimensions(width,height) && jpeg.size in 1..MAX_PAYLOAD)
        return ByteBuffer.allocate(HEADER+jpeg.size).apply {
            put(byteArrayOf(76,80,83,67,1,1,0,0))
            id.chunked(2).forEach {put(it.toInt(16).toByte())}
            putInt(sequence);putLong(timeUs);putShort(width.toShort());putShort(height.toShort());put(jpeg)
        }.array()
    }
}

/** Owns only authenticated session state. Capture cleanup is injected, never owned by UI. */
class ScreenController(private val closeCapture:(String)->Unit,private val now:()->Long={System.nanoTime()/1_000_000}):SessionExtension {
    private val lock=Any()
    private val mutable=MutableStateFlow(ScreenState());val state=mutable.asStateFlow()
    private var socket:SecureConnection?=null
    private var sequence=0
    private var pending:Int?=null
    private var deadline=0L
    override fun connected(target:PairingTarget,connection:SecureConnection)=synchronized(lock) {
        socket?.let {disconnected(it)};socket=connection
        mutable.value=ScreenState(target.serverId,target.name,(target.endpoint.startsWith("wss://") || UsbTransport.isUsb(target.endpoint)),detail="投屏需两端更新到支持投屏的版本")
    }
    fun prepare(peer:String):String=synchronized(lock) {
        val s=state.value;check(s.peer==peer && s.wifi && socket!=null && !s.active){"请先通过 Wi-Fi 连接所选电脑"}
        val id=ScreenProtocol.newId();mutable.value=s.copy(id=id,phase="consent",detail="等待系统屏幕共享确认");sequence=0;pending=null;id
    }
    fun activate(id:String)=synchronized(lock) {
        check(state.value.id==id && state.value.phase=="consent" && socket!=null){"电脑连接或投屏请求已变化，请重新开始"}
        socket!!.send(control("screen_start",id));deadline=now()+10000
        mutable.value=state.value.copy(phase="starting",detail="正在打开电脑画面窗口")
    }
    fun current(id:String)=synchronized(lock){state.value.id==id && state.value.active && socket!=null}
    fun media(id:String,jpeg:ByteArray,width:Int,height:Int,timeUs:Long):Boolean=synchronized(lock) {
        if(state.value.id!=id || state.value.phase !in setOf("ready","streaming") || pending!=null)return false
        check(sequence<Int.MAX_VALUE){"投屏序号已用尽，请重新开始"}
        val n=sequence++;pending=n;deadline=now()+10000
        try {socket!!.sendBinary(ScreenProtocol.packet(id,n,timeUs,width,height,jpeg))}catch(e:Exception){endLocked(id,"failed","画面发送失败，请重新开始",true);throw e}
        true
    }
    override suspend fun frame(frame:SessionFrame)=synchronized(lock) {
        val c=ScreenProtocol.parse((frame as SessionFrame.Text).value)
        require(c.type in setOf("screen_state","screen_ack"))
        if(c.id!=state.value.id || !state.value.active)return@synchronized
        when(c.type) {
            "screen_ack"->{require(pending==c.sequence){"投屏帧确认错误"};pending=null;deadline=now()+10000;mutable.value=state.value.copy(phase="streaming",detail="正在投屏到 ${state.value.name}")}
            "screen_state"->if(c.phase=="ready") {require(state.value.phase=="starting");mutable.value=state.value.copy(phase="ready",detail="电脑已就绪，正在发送画面")}
                else endLocked(c.id,c.phase,c.detail,false)
        }
    }
    fun stop(id:String=state.value.id,detail:String="投屏已停止")=synchronized(lock){endLocked(id,"stopped",detail,true)}
    fun fail(id:String,detail:String)=synchronized(lock){endLocked(id,"failed",detail,true)}
    fun expire()=synchronized(lock){if(state.value.phase in setOf("starting","ready","streaming") && now()>=deadline)endLocked(state.value.id,"failed","电脑长时间未确认画面，请重新开始",true)}
    override fun disconnected(connection:SecureConnection)=synchronized(lock) {
        if(socket!==connection)return@synchronized
        socket=null;val id=state.value.id;val active=state.value.active
        mutable.value=ScreenState(detail="连接已断开，投屏已停止");pending=null
        if(active)closeCapture(id)
    }
    private fun endLocked(id:String,phase:String,detail:String,notify:Boolean) {
        if(state.value.id!=id || !state.value.active)return
        val wasStarted=state.value.phase!="consent"
        mutable.value=state.value.copy(phase=phase,detail=detail);pending=null
        if(notify && wasStarted)runCatching {socket?.send(control("screen_stop",id))}
        closeCapture(id)
    }
    private fun control(type:String,id:String)=JsonObject().apply {addProperty("v",1);addProperty("type",type);addProperty("id",id)}.toString()
}
