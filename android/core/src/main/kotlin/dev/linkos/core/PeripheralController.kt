package dev.linkos.core

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import java.security.SecureRandom
import com.google.gson.Gson
import com.google.gson.Strictness
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import java.io.StringReader

data class PeripheralRequest(val id:String,val op:String,val entry:String="",val offset:Int=0,val local:Boolean=false,val sha256:String="") {
    val cameraFlip:Boolean get()=op=="camera" && entry.isNotEmpty()
}
data class PeripheralEntry(val id:String,val name:String,val directory:Boolean,val size:Long,val mime:String,val modified:Long)
data class PeripheralAudio(val id:Long,val name:String)
data class PeripheralState(val connectedId:String?=null,val deviceName:String="",val requests:List<PeripheralRequest> = emptyList(),val camera:Boolean=false,val microphone:Boolean=false,val detail:String="连接电脑后可使用手机外设",val audioChoices:List<PeripheralAudio> = emptyList())
interface PeripheralAccess {
    fun request(request:PeripheralRequest)
    fun close()
    fun removed(peer:String) {}
}
object PeripheralProtocol {
    const val HEADER=36
    const val MAX_PAYLOAD=64000
    const val MAX_TEXT_BYTES=4096
    const val THUMBNAIL_BYTES=32768
    const val THUMBNAIL_EDGE=160
    fun listingJson(id:String,entries:List<PeripheralEntry>,next:Int?):String=JsonObject().apply {
        addProperty("v",1);addProperty("type","peripheral_listing");addProperty("id",id)
        add("entries",Gson().toJsonTree(entries));if(next!=null)addProperty("next",next)
    }.toString()
    // Reserve the largest continuation envelope, using exactly the serializer sent on the wire.
    fun listingFits(entries:List<PeripheralEntry>)=entries.size<=50 && listingJson("0".repeat(32),entries,20000).toByteArray(Charsets.UTF_8).size<=MAX_TEXT_BYTES
    fun listingPage(entries:List<PeripheralEntry>,offset:Int):Pair<List<PeripheralEntry>,Int?> {
        require(offset in 0..20000)
        val rows=mutableListOf<PeripheralEntry>();var index=offset
        while(index<entries.size && listingFits(rows+entries[index]))rows+=entries[index++]
        check(index>offset || index>=entries.size) {"单个目录条目超出会话限制"}
        return rows to if(index<entries.size)index else null
    }
    val operations=setOf("camera","microphone","photo","roots","list","fetch","stop","album","album_fetch","album_verify","album_delete","album_commit","album_thumbnail")
    fun id()=ByteArray(16).also {SecureRandom().nextBytes(it)}.joinToString("") {"%02x".format(it)}
    fun validId(value:String)=value.matches(Regex("[0-9a-f]{32}"))
    fun parseStart(text:String):PeripheralRequest {
        require(text.toByteArray().size<=MAX_TEXT_BYTES)
        val f=mutableMapOf<String,String>()
        JsonReader(StringReader(text)).use {r->
            r.strictness=Strictness.STRICT;r.beginObject()
            while(r.hasNext()){val k=r.nextName();require(k in setOf("v","type","id","op","audio") && k !in f);require(r.peek()==if(k in setOf("v","audio"))JsonToken.NUMBER else JsonToken.STRING);f[k]=r.nextString()}
            r.endObject();require(r.peek()==JsonToken.END_DOCUMENT)
        }
        require(f.keys.containsAll(setOf("v","type","id","op")) && f["v"]=="1" && f["type"]=="peripheral_start")
        require(validId(f.getValue("id")) && f["op"] in setOf("camera","microphone","photo"))
        f["audio"]?.let {require(f["op"]=="microphone" && it.matches(Regex("0|[1-9][0-9]*")) && it.toLongOrNull() in 0L..4294967295L)}
        return PeripheralRequest(f.getValue("id"),f.getValue("op"))
    }
    fun audioChoices(text:String):Pair<String,List<PeripheralAudio>> {
        require(text.toByteArray().size<=MAX_TEXT_BYTES)
        var id="";val devices=mutableListOf<PeripheralAudio>();val keys=mutableSetOf<String>()
        JsonReader(StringReader(text)).use {r->
            r.strictness=Strictness.STRICT;r.beginObject()
            while(r.hasNext()) {val k=r.nextName();require(keys.add(k));when(k){
                "v"->{require(r.peek()==JsonToken.NUMBER && r.nextString()=="1")}
                "type"->{require(r.peek()==JsonToken.STRING && r.nextString()=="peripheral_audio_choices")}
                "id"->{require(r.peek()==JsonToken.STRING);id=r.nextString();require(validId(id))}
                "devices"->{r.beginArray();while(r.hasNext()) {
                    require(devices.size<8);r.beginObject();val fields=mutableMapOf<String,String>()
                    while(r.hasNext()){val f=r.nextName();require(f in setOf("id","name") && f !in fields);require(r.peek()==if(f=="id")JsonToken.NUMBER else JsonToken.STRING);fields[f]=r.nextString()};r.endObject()
                    val n=fields["id"]?:error("缺少设备编号");val name=fields["name"]?:error("缺少设备名称")
                    require(n.matches(Regex("0|[1-9][0-9]*")) && n.toLongOrNull() in 0L..4294967295L && name.isNotBlank() && name.toByteArray().size<=256)
                    require(devices.none {it.id==n.toLong()});devices+=PeripheralAudio(n.toLong(),name)
                };r.endArray()}
                else->error("未知音频字段")
            }};r.endObject();require(r.peek()==JsonToken.END_DOCUMENT)
        }
        require(keys==setOf("v","type","id","devices") && devices.isNotEmpty());return id to devices
    }
    fun handles(frame:SessionFrame)=frame is SessionFrame.Text && runCatching {JsonParser.parseString(frame.value).asJsonObject.get("type")?.asString?.startsWith("peripheral_")==true}.getOrDefault(false)
    fun parse(text:String):PeripheralRequest {
        require(text.toByteArray().size<=4096)
        val values=mutableMapOf<String,String>()
        JsonReader(StringReader(text)).use {reader->
            reader.strictness=Strictness.STRICT;reader.beginObject()
            while(reader.hasNext()){
                val key=reader.nextName();require(key in setOf("v","type","id","op","entry","offset","sha256") && !values.containsKey(key))
                if(key in setOf("v","offset")){require(reader.peek()==JsonToken.NUMBER);val n=reader.nextString();require(n.matches(Regex("0|[1-9][0-9]*")) && n.toIntOrNull()!=null);values[key]=n}
                else {require(reader.peek()==JsonToken.STRING);values[key]=reader.nextString()}
            }
            reader.endObject();require(reader.peek()==JsonToken.END_DOCUMENT)
        }
        require(values["v"]=="1" && values["type"]=="peripheral_request")
        val r=PeripheralRequest(values["id"]?:error("缺少请求 ID"),values["op"]?:error("缺少操作"),values["entry"]?:"",values["offset"]?.toInt()?:0,sha256=values["sha256"]?:"")
        require(if(r.op in setOf("album_verify","album_delete","album_commit"))r.sha256.matches(Regex("[0-9a-f]{64}")) else "sha256" !in values)
        require(r.op !in setOf("album_fetch","album_verify","album_delete","album_commit","album_thumbnail") || (validId(r.entry) && r.offset==0))
        require(r.op!="album" || r.entry.isEmpty())
        require(validId(r.id) && r.op in operations && (r.entry.isEmpty() || validId(r.entry)) && r.offset in 0..20000)
        require(r.op !in setOf("list","fetch","stop") || validId(r.entry))
        require(!r.cameraFlip || r.offset==0)
        return r
    }
    fun packet(kind:Int,id:String,sequence:Int,timeUs:Long,payload:ByteArray):ByteArray {
        require(kind in 1..2 && validId(id) && sequence>=0 && timeUs>=0 && payload.isNotEmpty() && payload.size<=MAX_PAYLOAD)
        require(kind!=2 || (payload.size<=8192 && payload.size%2==0))
        val b=ByteBuffer.allocate(HEADER+payload.size)
        b.put(byteArrayOf(76,80,65,86,1,kind.toByte(),0,0))
        for(i in 0 until 16)b.put(id.substring(i*2,i*2+2).toInt(16).toByte())
        b.putInt(sequence);b.putLong(timeUs);b.put(payload);return b.array()
    }
}

class PeripheralController(private val access:PeripheralAccess,private val now:()->Long=System::currentTimeMillis):SessionExtension {
    private val mutable=MutableStateFlow(PeripheralState());val state=mutable.asStateFlow()
    private val lock=Any()
    private var socket:SecureConnection?=null
    private val requests=linkedMapOf<String,PeripheralRequest>()
    private val sequences=mutableMapOf<String,Int>()
    private val seen=linkedSetOf<String>()
    private val pendingStarts=linkedMapOf<String,Long>()
    private var selectedAudio:Long?=null

    override fun renamed(peerId:String,name:String)=synchronized(lock) {if(state.value.connectedId==peerId) mutable.value=state.value.copy(deviceName=name)}
    override fun connected(target:PairingTarget,connection:SecureConnection)=synchronized(lock) {
        socket?.let {disconnected(it)};socket=connection
        mutable.value=PeripheralState(target.serverId,target.name,detail="可在任一端开始使用")
        connection.send("{\"v\":1,\"type\":\"peripheral_hello\",\"features\":[\"camera\",\"microphone\",\"photo\",\"folders\",\"album_backup\"]}")
    }
    override suspend fun frame(frame:SessionFrame) {
        val text=(frame as SessionFrame.Text).value
        if(SessionRouter.controlType(frame)=="peripheral_audio_choices") {
            val (id,devices)=PeripheralProtocol.audioChoices(text)
            synchronized(lock) {if(id in pendingStarts && requests[id]?.op=="microphone") {
                pendingStarts.remove(id);requests.remove(id);seen.add(id);selectedAudio=null
                mutable.value=state.value.copy(audioChoices=devices);publish("选择接收设备")
            }}
            return
        }
        if(SessionRouter.controlType(frame)=="peripheral_state") {
            val fields=PairingProtocol.fields(text)
            require(fields.keys==setOf("v","type","id","op","phase","detail") && fields["v"]=="1" && fields["phase"]=="failed" && fields.getValue("detail").toByteArray().size<=1024)
            synchronized(lock) {
                val id=fields.getValue("id");require(PeripheralProtocol.validId(id))
                val r=requests[id]
                if(id in pendingStarts && r?.op==fields["op"]) {
                    pendingStarts.remove(id);requests.remove(id);seen.add(id);publish(fields.getValue("detail"))
                }
            }
            return
        }
        val request=PeripheralProtocol.parse(text)
        var accepted=request
        synchronized(lock) {
            check(socket!=null)
            if(request.op=="stop") {
                val old=requests.remove(request.entry)
                if(old!=null) {pendingStarts.remove(old.id);seen.add(old.id);sequences.remove(old.id);cancelFlips(old.id);access.request(request);statusLocked(old,"stopped","已停止");publish("已停止")}
                return
            }
            if(!seen.add(request.id))return
            if(seen.size>512)seen.remove(seen.first())
            val local=pendingStarts.remove(request.id)!=null
            if(local) {
                val pending=requests[request.id]
                require(pending?.op==request.op && request.entry.isEmpty() && request.offset==0)
                requests.remove(request.id)
                accepted=request.copy(local=true)
            }
            if(request.cameraFlip && (requests[request.entry]?.let {it.op=="camera" && !it.cameraFlip}!=true || !state.value.camera)) {
                statusLocked(request,"failed","请先在手机确认并开启摄像头");return
            }
            if(requests.size>=8 || requests.values.any {if(request.cameraFlip)it.cameraFlip else !it.cameraFlip && it.op==request.op && it.op in setOf("camera","microphone","photo","fetch")}) {
                statusLocked(request,"failed","已有任务，请完成或停止后重试");return
            }
            requests[request.id]=accepted;publish(if(request.op=="album_thumbnail")state.value.detail else "等待手机处理")
        }
        try {access.request(accepted)} catch(e:Exception) {finish(request.id,"failed",e.message?:"请求失败")}
    }
    override fun disconnected(connection:SecureConnection)=synchronized(lock) {
        if(socket!==connection)return
        socket=null;requests.clear();pendingStarts.clear();selectedAudio=null;sequences.clear();seen.clear();access.close();mutable.value=PeripheralState(detail="连接已断开，采集已停止")
    }
    override fun removed(peerId:String) {access.removed(peerId)}
    /** User action on this phone; the desktop reserves its receiver before echoing the ID. */
    fun startLocal(op:String):String=synchronized(lock) {
        require(op in setOf("camera","microphone","photo"))
        val output=socket?:error("请先连接电脑")
        check(requests.size<8 && requests.values.none {it.op==op}) {"已有同类任务"}
        val id=PeripheralProtocol.id();requests[id]=PeripheralRequest(id,op);pendingStarts[id]=now()+15000
        try {output.send(JsonObject().apply {addProperty("v",1);addProperty("type","peripheral_start");addProperty("id",id);addProperty("op",op);if(op=="microphone")selectedAudio?.let {addProperty("audio",it)}}.toString())}
        catch(e:Exception){requests.remove(id);pendingStarts.remove(id);publish("请求未发送");throw e}
        publish("正在连接电脑接收端");id
    }
    fun selectAudio(id:Long):String=synchronized(lock) {
        check(state.value.audioChoices.any {it.id==id}) {"接收设备已失效"}
        selectedAudio=id
        val request=startLocal("microphone")
        mutable.value=state.value.copy(audioChoices=emptyList());request
    }
    fun expire()=synchronized(lock) {pendingStarts.filterValues {now()>=it}.keys.toList().forEach {finish(it,"failed","电脑未响应，请确认两端均已更新后重试")}}
    fun current(id:String)=synchronized(lock){requests[id]}
    private fun emit(j:JsonObject)=synchronized(lock) {check(j["id"]==null || requests.containsKey(j["id"].asString));socket?.send(j.toString())?:error("电脑已断开")}
    fun listing(id:String,entries:List<PeripheralEntry>,next:Int?) {
        require(PeripheralProtocol.listingFits(entries)) {"目录响应超出会话限制"}
        emit(JsonParser.parseString(PeripheralProtocol.listingJson(id,entries,next)).asJsonObject)
    }
    fun delivery(id:String,transfer:String)=emit(JsonObject().apply {addProperty("v",1);addProperty("type","peripheral_delivery");addProperty("id",id);addProperty("transfer",transfer)})
    fun status(id:String,phase:String,detail:String)=synchronized(lock) {requests[id]?.let {statusLocked(it,phase,detail);publish(if(it.op=="album_thumbnail")state.value.detail else detail)}}
    fun finish(id:String,phase:String,detail:String)=synchronized(lock) {requests.remove(id)?.let {if(pendingStarts.remove(id)!=null)seen.add(id);statusLocked(it,phase,detail);sequences.remove(id);cancelFlips(id);publish(if(it.op=="album_thumbnail")state.value.detail else detail)}}
    private fun cancelFlips(target:String) {requests.values.filter {it.cameraFlip && it.entry==target}.toList().forEach {requests.remove(it.id);statusLocked(it,"failed","摄像头已停止")}}
    fun active(id:String)=synchronized(lock) {requests.containsKey(id) && id !in pendingStarts && socket!=null}
    fun thumbnail(id:String,payload:ByteArray)=synchronized(lock) {
        check(requests[id]?.op=="album_thumbnail" && id !in pendingStarts && socket!=null)
        require(payload.size in 4..PeripheralProtocol.THUMBNAIL_BYTES && payload[0]==0xff.toByte() && payload[1]==0xd8.toByte() && payload[payload.size-2]==0xff.toByte() && payload.last()==0xd9.toByte())
        socket!!.sendBinary(PeripheralProtocol.packet(1,id,0,0,payload))
    }
    fun media(id:String,kind:Int,payload:ByteArray,timeUs:Long)=synchronized(lock) {
        if(id in pendingStarts)return
        val r=requests[id]?:return
        check(!r.cameraFlip)
        check((kind==1 && r.op=="camera") || (kind==2 && r.op=="microphone"))
        val n=sequences[id]?:0;check(n<Int.MAX_VALUE);socket?.sendBinary(PeripheralProtocol.packet(kind,id,n,timeUs,payload));sequences[id]=n+1
    }
    private fun statusLocked(r:PeripheralRequest,phase:String,detail:String) {
        val j=JsonObject().apply {addProperty("v",1);addProperty("type","peripheral_state");addProperty("id",r.id);addProperty("op",r.op);addProperty("phase",phase);addProperty("detail",detail.take(200))}
        socket?.send(j.toString())
        if(!r.cameraFlip && phase=="streaming")mutable.value=state.value.copy(camera=state.value.camera || r.op=="camera",microphone=state.value.microphone || r.op=="microphone")
        if(!r.cameraFlip && phase in setOf("failed","stopped","completed"))mutable.value=state.value.copy(camera=state.value.camera && r.op!="camera",microphone=state.value.microphone && r.op!="microphone")
    }
    private fun publish(detail:String) {mutable.value=state.value.copy(requests=requests.values.toList(),detail=detail)}
}
