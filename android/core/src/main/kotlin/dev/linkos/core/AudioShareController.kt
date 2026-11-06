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

data class AudioShareState(val peer:String?=null,val name:String="",val wifi:Boolean=false,val id:String="",val anchor:String="computer",val phase:String="idle",val detail:String="选择耳机所在端后开始",val volume:Int=70,val automatic:Boolean=false,val route:String="",val computerHeadphones:Boolean=false,val computerCapture:Boolean=false) {
    val active get()=phase in setOf("consent","starting","ready","streaming")
}
data class AudioControl(val type:String,val id:String,val anchor:String="",val phase:String="",val detail:String="",val sequence:Int=-1,val headphones:String="",val capture:String="")
data class AudioPacket(val id:String,val sequence:Int,val pcm:ByteArray)
object AudioShareProtocol {
    const val HEADER=28
    const val MAX_PAYLOAD=7680
    fun validId(id:String)=id.matches(Regex("[0-9a-f]{32}"))
    fun newId()=ByteArray(16).also {SecureRandom().nextBytes(it)}.joinToString(""){"%02x".format(it)}
    fun handles(frame:SessionFrame)=when(frame){is SessionFrame.Text->SessionRouter.controlType(frame)?.startsWith("audio_")==true;is SessionFrame.Binary->frame.value.take(4)==listOf<Byte>(76,80,65,85)}
    fun parse(text:String):AudioControl {
        require(text.toByteArray(Charsets.UTF_8).size<=4096)
        val f=mutableMapOf<String,String>()
        JsonReader(StringReader(text)).use {r->
            r.strictness=Strictness.STRICT;r.beginObject()
            while(r.hasNext()) {
                val k=r.nextName();require(k in setOf("v","type","id","anchor","phase","detail","sequence","headphones","capture") && k !in f)
                val numeric=k in setOf("v","sequence");require(r.peek()==if(numeric)JsonToken.NUMBER else JsonToken.STRING)
                val value=r.nextString();if(numeric)require(value.matches(Regex("0|[1-9][0-9]*")) && value.toIntOrNull()!=null)
                f[k]=value
            };r.endObject();require(r.peek()==JsonToken.END_DOCUMENT)
        }
        val type=f["type"]?:error("缺少声音消息类型")
        val keys=when(type){"audio_environment"->setOf("v","type","id","headphones","capture");"audio_start"->setOf("v","type","id","anchor");"audio_stop"->setOf("v","type","id");"audio_state"->setOf("v","type","id","phase","detail");"audio_ack"->setOf("v","type","id","sequence");else->error("声音消息类型无效")}
        require(f.keys==keys && f["v"]=="1" && validId(f["id"]?:""))
        val c=AudioControl(type,f.getValue("id"),f["anchor"]?:"",f["phase"]?:"",f["detail"]?:"",f["sequence"]?.toInt()?:-1,f["headphones"]?:"",f["capture"]?:"")
        if(type=="audio_environment")require(c.headphones in setOf("yes","no") && c.capture in setOf("yes","no"))
        if(type=="audio_start")require(c.anchor in setOf("phone","computer"))
        if(type=="audio_state")require(c.phase in setOf("ready","failed","stopped") && c.detail.toByteArray(Charsets.UTF_8).size<=600)
        return c
    }
    fun control(type:String,id:String,anchor:String="",sequence:Int=-1)=JsonObject().apply {
        addProperty("v",1);addProperty("type",type);addProperty("id",id)
        if(type=="audio_start")addProperty("anchor",anchor)
        if(type=="audio_ack")addProperty("sequence",sequence)
    }.toString()
    fun packet(id:String,sequence:Int,pcm:ByteArray):ByteArray {
        require(validId(id) && sequence>=0 && pcm.size in 4..MAX_PAYLOAD && pcm.size%4==0)
        return ByteBuffer.allocate(HEADER+pcm.size).apply {put(byteArrayOf(76,80,65,85,1,2,0,0));id.chunked(2).forEach {put(it.toInt(16).toByte())};putInt(sequence);put(pcm)}.array()
    }
    fun packet(bytes:ByteArray):AudioPacket {
        require(bytes.size in HEADER+4..HEADER+MAX_PAYLOAD && (bytes.size-HEADER)%4==0 && bytes.take(8)==listOf<Byte>(76,80,65,85,1,2,0,0))
        val id=bytes.sliceArray(8..23).joinToString(""){"%02x".format(it)};val seq=ByteBuffer.wrap(bytes,24,4).int;require(seq>=0)
        return AudioPacket(id,seq,bytes.copyOfRange(HEADER,bytes.size))
    }
}

/** Platform resources are supplied by the composition layer. UI reads snapshots only. */
class AudioShareController(private val close:(String)->Unit,private val play:(String,ByteArray)->Unit,private val now:()->Long={System.nanoTime()/1_000_000}):SessionExtension {
    private val lock=Any();private val mutable=MutableStateFlow(AudioShareState());val state=mutable.asStateFlow()
    private var socket:SecureConnection?=null;private var sent=0;private var acknowledged=-1;private var received=-1;private var deadline=0L
    override fun connected(target:PairingTarget,connection:SecureConnection)=synchronized(lock){socket?.let {disconnected(it)};socket=connection;mutable.value=AudioShareState(target.serverId,target.name,(target.endpoint.startsWith("wss://") || UsbTransport.isUsb(target.endpoint)),automatic=connection.experienceV1)}
    fun prepare(anchor:String):String=synchronized(lock) {
        val s=state.value;check(socket!=null && s.wifi && !s.active && anchor in setOf("phone","computer")){"请先通过 Wi-Fi 连接电脑并停止旧共享"}
        val id=AudioShareProtocol.newId();sent=0;acknowledged=-1;received=-1;deadline=now()+10000
        mutable.value=s.copy(id=id,anchor=anchor,phase="consent",detail=if(anchor=="computer")"等待系统声音共享确认" else "正在准备手机耳机");id
    }
    fun activate(id:String)=synchronized(lock) {
        check(state.value.id==id && state.value.phase=="consent" && socket!=null)
        mutable.value=state.value.copy(phase="starting",detail="正在连接声音通道");deadline=now()+10000
        try {socket!!.send(AudioShareProtocol.control("audio_start",id,state.value.anchor))}catch(e:Exception){end(id,"failed","声音通道无法启动",false);throw e}
    }
    fun current(id:String)=synchronized(lock){state.value.id==id && state.value.active && socket!=null}
    fun volume(value:Int)=synchronized(lock){require(value in 0..100);mutable.value=state.value.copy(volume=value)}
    fun media(id:String,pcm:ByteArray):Boolean=synchronized(lock) {
        val s=state.value;if(s.id!=id || s.anchor!="computer" || s.phase !in setOf("ready","streaming") || sent-acknowledged-1>=4)return false
        check(sent<Int.MAX_VALUE);val packet=AudioShareProtocol.packet(id,sent,pcm)
        try {socket!!.sendBinary(packet);sent++;true}catch(e:Exception){end(id,"failed","声音发送失败",true);throw e}
    }
    override suspend fun frame(frame:SessionFrame)=synchronized(lock) {
        val s=state.value
        if(frame is SessionFrame.Binary) {
            val p=AudioShareProtocol.packet(frame.value)
            if(p.id!=s.id || !s.active)return@synchronized
            require(s.anchor=="phone" && s.phase in setOf("ready","streaming") && p.sequence==received+1)
            play(p.id,p.pcm);received=p.sequence;deadline=now()+3000
            socket!!.send(AudioShareProtocol.control("audio_ack",p.id,sequence=p.sequence))
            if(s.phase!="streaming")mutable.value=s.copy(phase="streaming",detail="电脑声音正在手机耳机中混播")
        } else {
            val c=AudioShareProtocol.parse((frame as SessionFrame.Text).value)
            if(c.type=="audio_environment") {require(s.automatic && s.wifi);mutable.value=s.copy(route=c.id,computerHeadphones=c.headphones=="yes",computerCapture=c.capture=="yes");return@synchronized}
            require(c.type in setOf("audio_state","audio_ack","audio_stop"))
            if(c.id!=s.id || !s.active)return@synchronized
            when(c.type) {
                "audio_stop"->end(c.id,"stopped","电脑已停止声音共享",false)
                "audio_ack"->{require(s.anchor=="computer" && c.sequence>acknowledged && c.sequence<sent);acknowledged=c.sequence;deadline=now()+3000;if(s.phase!="streaming")mutable.value=s.copy(phase="streaming",detail="手机声音正在电脑耳机中混播")}
                "audio_state"->if(c.phase=="ready"){require(s.phase=="starting");deadline=now()+3000;mutable.value=s.copy(phase="ready",detail="声音通道已就绪")}else end(c.id,c.phase,c.detail,false)
            }
        }
    }
    fun stop(id:String=state.value.id)=synchronized(lock){end(id,"stopped","声音共享已停止",true)}
    fun fail(id:String,detail:String)=synchronized(lock){end(id,"failed",detail,true)}
    fun expire()=synchronized(lock){if(state.value.phase in setOf("starting","ready","streaming") && now()>=deadline)end(state.value.id,"failed","声音通道超时，请重新开始",true)}
    override fun disconnected(connection:SecureConnection)=synchronized(lock){if(socket!==connection)return@synchronized;val id=state.value.id;val active=state.value.active;socket=null;mutable.value=AudioShareState(detail="连接已断开，声音共享已停止");if(active)close(id)}
    private fun end(id:String,phase:String,detail:String,notify:Boolean) {
        val s=state.value;if(id!=s.id || !s.active)return
        mutable.value=s.copy(phase=phase,detail=detail)
        if(notify && s.phase!="consent")runCatching {socket?.send(AudioShareProtocol.control("audio_stop",id))}
        close(id)
    }
}
