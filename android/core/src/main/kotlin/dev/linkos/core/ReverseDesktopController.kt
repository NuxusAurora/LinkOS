package dev.linkos.core

import com.google.gson.Gson
import com.google.gson.Strictness
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import java.io.StringReader
import java.nio.ByteBuffer
import java.security.SecureRandom
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

data class DesktopWindow(val token:String,val title:String)
data class DesktopFrame(val sequence:Long,val view:Long,val width:Int,val height:Int,val jpeg:ByteArray)
data class ReverseDesktopState(val supported:Boolean=false,val id:String="",val phase:String="idle",val detail:String="请连接支持此功能的电脑",val mode:String="phone",val windows:List<DesktopWindow> = emptyList(),val selected:String="",val frame:DesktopFrame?=null,val toolbar:Boolean=false) {
    val active get()=id.isNotEmpty() && phase in setOf("starting","ready")
    val canInput get()=active && phase=="ready" && frame!=null
}
object ReverseDesktopProtocol {
    val toolbarKeys=setOf("copy","paste","apps","desktop")
    val keys=setOf("enter","backspace","tab","escape","left","right","up","down","delete")+toolbarKeys
    fun id(value:String)=value.matches(Regex("[0-9a-f]{32}"))
    fun validateOutbound(text:String){
        require(text.toByteArray().size<=4096)
        val f=mutableMapOf<String,String>();val numbers=setOf("v","seq","frame","view","x","y","delta")
        JsonReader(StringReader(text)).use {r->r.strictness=Strictness.STRICT;r.beginObject();while(r.hasNext()){val k=r.nextName();require(!f.containsKey(k) && r.peek()==if(k in numbers)JsonToken.NUMBER else JsonToken.STRING);f[k]=r.nextString()};r.endObject();require(r.peek()==JsonToken.END_DOCUMENT)}
        require(f["v"]=="1" && id(f["id"].orEmpty()) && f["seq"]?.toLongOrNull() in 1L..9007199254740991L)
        val fields=when(f["type"]){
            "desktop_start","desktop_mode"->setOf("mode").also{require(f["mode"] in setOf("phone","traditional"))}
            "desktop_stop"->emptySet()
            "desktop_ack"->setOf("frame").also{require(f["frame"]?.toLongOrNull() in 0L..4294967295L)}
            "desktop_select"->setOf("window").also{require(id(f["window"].orEmpty()))}
            "desktop_click"->setOf("view","x","y","button").also{require(f["x"]?.toIntOrNull() in 0..10000 && f["y"]?.toIntOrNull() in 0..10000 && f["button"] in setOf("left","right","double"))}
            "desktop_scroll"->setOf("view","delta").also{require(f["delta"]?.toIntOrNull() in -1200..1200 && f["delta"]!="0")}
            "desktop_text"->setOf("view","text").also{val t=f["text"].orEmpty();require(t.isNotEmpty() && t.toByteArray().size<=1024 && t.none{c->c.isISOControl()})}
            "desktop_key"->setOf("view","key").also{require(f["key"] in keys)}
            else->error("电脑操作类型无效")
        }
        require(f.keys==setOf("v","type","id","seq")+fields)
        if("view" in fields)require(f["view"]?.toLongOrNull() in 1L..4294967295L)
    }
    fun handles(f:SessionFrame)=when(f){is SessionFrame.Text->SessionRouter.controlType(f)?.startsWith("desktop_")==true;is SessionFrame.Binary->f.value.size>=4 && f.value[0]==76.toByte() && f.value[1]==82.toByte() && f.value[2]==68.toByte() && f.value[3] in byteArrayOf(49,50)}
    fun windows(text:String):List<DesktopWindow>{
        require(text.toByteArray().size<=3000)
        val result=mutableListOf<DesktopWindow>()
        JsonReader(StringReader(text)).use {r->
            r.strictness=Strictness.STRICT;r.beginArray()
            while(r.hasNext()){
                require(result.size<12);r.beginObject();val fields=mutableMapOf<String,String>()
                while(r.hasNext()){val key=r.nextName();require(key in setOf("token","title") && !fields.containsKey(key) && r.peek()==JsonToken.STRING);fields[key]=r.nextString()}
                r.endObject();val token=fields["token"].orEmpty();val title=fields["title"].orEmpty()
                require(fields.size==2 && id(token) && title.isNotEmpty() && title.codePointCount(0,title.length)<=32 && title.none {it.isISOControl()} && result.none {it.token==token});result+=DesktopWindow(token,title)
            }
            r.endArray();require(r.peek()==JsonToken.END_DOCUMENT)
        };return result.toList()
    }
    fun frame(bytes:ByteArray):Pair<String,DesktopFrame>{
        require(bytes.size in 52..60048 && bytes.copyOfRange(0,4).contentEquals(byteArrayOf(76,82,68,49)))
        val id=String(bytes,4,32,Charsets.US_ASCII);require(ReverseDesktopProtocol.id(id))
        val b=ByteBuffer.wrap(bytes,36,12);val sequence=b.int.toLong() and 0xffffffffL;val view=b.int.toLong() and 0xffffffffL;val w=b.short.toInt() and 65535;val h=b.short.toInt() and 65535
        require(sequence>0 && view>0 && w in 1..1280 && h in 1..1280 && bytes[48]==0xff.toByte() && bytes[49]==0xd8.toByte() && bytes[bytes.size-2]==0xff.toByte() && bytes.last()==0xd9.toByte())
        return id to DesktopFrame(sequence,view,w,h,bytes.copyOfRange(48,bytes.size))
    }
}
/** One bounded, ordered HD image per lease; the socket keeps its original 64KB packet limit. */
internal class DesktopFrameAssembler {
    private data class Pending(val id:String,val sequence:Long,val view:Long,val width:Int,val height:Int,val bytes:ByteArray,var used:Int=0)
    private var pending:Pending?=null
    fun reset(){pending=null}
    fun accept(bytes:ByteArray,hd:Boolean):Pair<String,DesktopFrame>?{
        if(bytes.size>=4 && bytes[3]==49.toByte()){require(pending==null);return ReverseDesktopProtocol.frame(bytes)}
        require(hd && bytes.size in 57..60056 && bytes.copyOfRange(0,4).contentEquals(byteArrayOf(76,82,68,50)))
        val id=String(bytes,4,32,Charsets.US_ASCII);require(ReverseDesktopProtocol.id(id))
        val b=ByteBuffer.wrap(bytes,36,20);val sequence=b.int.toLong() and 0xffffffffL;val view=b.int.toLong() and 0xffffffffL
        val w=b.short.toInt() and 65535;val h=b.short.toInt() and 65535;val total=b.int;val offset=b.int;val count=bytes.size-56
        require(sequence>0 && view>0 && w in 1..1920 && h in 1..1920 && total in 4..768000 && offset>=0 && offset<=total-count)
        var p=pending
        if(p==null){require(offset==0);p=Pending(id,sequence,view,w,h,ByteArray(total));pending=p}
        require(p.id==id && p.sequence==sequence && p.view==view && p.width==w && p.height==h && p.bytes.size==total && offset==p.used)
        bytes.copyInto(p.bytes,offset,56);p.used+=count
        if(p.used!=total)return null
        pending=null;require(p.bytes[0]==(-1).toByte() && p.bytes[1]==(-40).toByte() && p.bytes[total-2]==(-1).toByte() && p.bytes.last()==(-39).toByte())
        return id to DesktopFrame(sequence,view,w,h,p.bytes)
    }
}
/** Only the authenticated desktop router owns this extension; UI receives immutable snapshots. */
class ReverseDesktopController(private val now:()->Long={System.nanoTime()/1_000_000}):SessionExtension {
    private val mutable=MutableStateFlow(ReverseDesktopState());val state=mutable.asStateFlow()
    private var connection:SecureConnection?=null
    private var sequence=0L;private var received=0L
    private var expectedView=0L;private var seenFrame=0L
    private val images=DesktopFrameAssembler()
    private val gson=Gson()
    @Synchronized override fun connected(target:PairingTarget,connection:SecureConnection){
        this.connection=connection
        expectedView=0;seenFrame=0
        images.reset()
        mutable.value=ReverseDesktopState(toolbar=connection.reverseDesktopToolbar,supported=connection.reverseDesktopV1 && !connection.androidPeerV1 && (target.endpoint.startsWith("wss://") || UsbTransport.isUsb(target.endpoint)),detail=if(connection.reverseDesktopV1)"尚未开始"else"电脑版本不支持，请更新电脑端")
    }
    @Synchronized override fun disconnected(connection:SecureConnection){if(this.connection!==connection)return;this.connection=null;images.reset();mutable.value=ReverseDesktopState(detail="电脑连接已断开")}
    override suspend fun frame(frame:SessionFrame)=receive(frame)
    @Synchronized private fun receive(frame:SessionFrame){
        if(frame is SessionFrame.Binary){
            require(frame.value.size>=36)
            if(!state.value.active || String(frame.value,4,32,Charsets.US_ASCII)!=state.value.id)return
            val (id,value)=images.accept(frame.value,connection?.reverseDesktopHdV1==true)?:return
            if(!state.value.active || id!=state.value.id || value.sequence<=seenFrame)return
            seenFrame=value.sequence;received=now();emit("ack",mapOf("frame" to value.sequence))
            if(expectedView==value.view)mutable.value=state.value.copy(phase="ready",frame=value)
            return
        }
        val fields=PairingProtocol.fields((frame as SessionFrame.Text).value)
        require(fields.keys==setOf("v","type","id","phase","detail","mode","windows","selected","view") && fields["v"]=="1" && fields["type"]=="desktop_state")
        val id=fields.getValue("id");require(ReverseDesktopProtocol.id(id))
        val phase=fields.getValue("phase");val mode=fields.getValue("mode");val detail=fields.getValue("detail");val selected=fields.getValue("selected")
        require(phase in setOf("ready","failed","stopped") && mode in setOf("phone","traditional") && detail.toByteArray().size<=600 && (selected.isEmpty() || ReverseDesktopProtocol.id(selected)))
        val windows=ReverseDesktopProtocol.windows(fields.getValue("windows"))
        val view=fields.getValue("view").toLong();require(view in 0L..4294967295L && (phase!="ready" || view>0))
        if(id!=state.value.id || (!state.value.active && state.value.phase!="stopping"))return
        if(state.value.phase=="stopping" && phase=="ready")return
        received=now();val active=phase=="ready"
        val keep=active && mode==state.value.mode && selected==state.value.selected && view==expectedView
        expectedView=view
        if(!active)images.reset()
        mutable.value=state.value.copy(phase=phase,detail=detail,mode=mode,windows=if(active)windows else emptyList(),selected=if(active)selected else "",frame=if(keep)state.value.frame else null)
    }
    @Synchronized fun start(mode:String=state.value.mode){
        check(state.value.supported && !state.value.active && state.value.phase!="stopping"){"请等待电脑停止，或重新连接电脑"};require(mode in setOf("phone","traditional"))
        val id=ByteArray(16).also {SecureRandom().nextBytes(it)}.joinToString(""){"%02x".format(it)}
        sequence=0;seenFrame=0;expectedView=0;images.reset();received=now();mutable.value=state.value.copy(id=id,mode=mode,phase="starting",detail="正在连接电脑",frame=null,windows=emptyList(),selected="")
        emit("start",mapOf("mode" to mode))
    }
    @Synchronized fun stop(detail:String="电脑控制已停止"){
        if(!state.value.active)return
        val sent=runCatching {emit("stop")}.isSuccess
        expectedView=0
        images.reset()
        received=now()
        mutable.value=state.value.copy(phase=if(sent)"stopping"else"stopped",detail=if(sent)"正在停止电脑控制"else detail,frame=null,windows=emptyList(),selected="")
    }
    @Synchronized fun expire(){if(now()-received>5000){if(state.value.active)stop("电脑画面超时，请重新开始")else if(state.value.phase=="stopping")mutable.value=state.value.copy(supported=false,phase="failed",detail="停止回执超时，请重新连接电脑")}}
    @Synchronized fun mode(mode:String){
        require(mode in setOf("phone","traditional"));if(state.value.active){expectedView=0;emit("mode",mapOf("mode" to mode));mutable.value=state.value.copy(frame=null,phase="starting",detail="正在切换模式")}
        else mutable.value=state.value.copy(mode=mode)
    }
    @Synchronized fun select(token:String){
        check(state.value.active && state.value.windows.any {it.token==token}){"应用窗口已失效"};expectedView=0;emit("select",mapOf("window" to token));mutable.value=state.value.copy(frame=null,phase="starting",detail="正在切换应用")
    }
    @Synchronized fun click(x:Int,y:Int,button:String="left",view:Long?=state.value.frame?.view){require(x in 0..10000 && y in 0..10000 && button in setOf("left","right","double"));input("click",mapOf("x" to x,"y" to y,"button" to button),view)}
    @Synchronized fun scroll(delta:Int,view:Long?=state.value.frame?.view){require(delta in -1200..1200 && delta!=0);input("scroll",mapOf("delta" to delta),view)}
    @Synchronized fun text(text:String){require(text.isNotEmpty() && text.toByteArray().size<=1024 && text.none {it.isISOControl()});input("text",mapOf("text" to text))}
    @Synchronized fun key(key:String){require(key in ReverseDesktopProtocol.keys);check(key !in ReverseDesktopProtocol.toolbarKeys || (state.value.toolbar && state.value.mode=="traditional")){"请更新电脑端后在传统模式使用"};input("key",mapOf("key" to key))}
    private fun input(type:String,fields:Map<String,Any>,view:Long?=state.value.frame?.view){check(state.value.canInput && view==state.value.frame?.view){"等待最新电脑画面"};emit(type,fields+mapOf("view" to checkNotNull(view)))}
    private fun emit(type:String,fields:Map<String,Any> = emptyMap()){
        val socket=checkNotNull(connection){"电脑已断开"}
        try {
            check(socket.reverseDesktopV1 && !socket.androidPeerV1 && socket.queuedBytes<=8192){"电脑通道繁忙，请重新开始"}
            val text=gson.toJson(mapOf("v" to 1,"type" to "desktop_$type","id" to state.value.id,"seq" to ++sequence)+fields)
            ReverseDesktopProtocol.validateOutbound(text);socket.send(text)
        }catch(error:Exception){mutable.value=state.value.copy(phase="failed",detail="电脑操作发送失败，请重新开始",frame=null,windows=emptyList());throw error}
    }
}
