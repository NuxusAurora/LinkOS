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

data class PeripheralRequest(val id:String,val op:String,val entry:String="",val offset:Int=0) {
    val cameraFlip:Boolean get()=op=="camera" && entry.isNotEmpty()
}
data class PeripheralEntry(val id:String,val name:String,val directory:Boolean,val size:Long,val mime:String,val modified:Long)
data class PeripheralState(val connectedId:String?=null,val deviceName:String="",val requests:List<PeripheralRequest> = emptyList(),val camera:Boolean=false,val microphone:Boolean=false,val detail:String="连接电脑后可使用手机外设")
interface PeripheralAccess {
    fun request(request:PeripheralRequest)
    fun close()
    fun removed(peer:String) {}
}
object PeripheralProtocol {
    const val HEADER=36
    const val MAX_PAYLOAD=64000
    const val MAX_TEXT_BYTES=4096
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
    val operations=setOf("camera","microphone","photo","roots","list","fetch","stop")
    fun id()=ByteArray(16).also {SecureRandom().nextBytes(it)}.joinToString("") {"%02x".format(it)}
    fun validId(value:String)=value.matches(Regex("[0-9a-f]{32}"))
    fun handles(frame:SessionFrame)=frame is SessionFrame.Text && runCatching {JsonParser.parseString(frame.value).asJsonObject.get("type")?.asString?.startsWith("peripheral_")==true}.getOrDefault(false)
    fun parse(text:String):PeripheralRequest {
        require(text.toByteArray().size<=4096)
        val values=mutableMapOf<String,String>()
        JsonReader(StringReader(text)).use {reader->
            reader.strictness=Strictness.STRICT;reader.beginObject()
            while(reader.hasNext()){
                val key=reader.nextName();require(key in setOf("v","type","id","op","entry","offset") && !values.containsKey(key))
                if(key in setOf("v","offset")){require(reader.peek()==JsonToken.NUMBER);val n=reader.nextString();require(n.matches(Regex("0|[1-9][0-9]*")) && n.toIntOrNull()!=null);values[key]=n}
                else {require(reader.peek()==JsonToken.STRING);values[key]=reader.nextString()}
            }
            reader.endObject();require(reader.peek()==JsonToken.END_DOCUMENT)
        }
        require(values["v"]=="1" && values["type"]=="peripheral_request")
        val r=PeripheralRequest(values["id"]?:error("缺少请求 ID"),values["op"]?:error("缺少操作"),values["entry"]?:"",values["offset"]?.toInt()?:0)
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

class PeripheralController(private val access:PeripheralAccess):SessionExtension {
    private val mutable=MutableStateFlow(PeripheralState());val state=mutable.asStateFlow()
    private val lock=Any()
    private var socket:SecureConnection?=null
    private val requests=linkedMapOf<String,PeripheralRequest>()
    private val sequences=mutableMapOf<String,Int>()
    private val seen=linkedSetOf<String>()
    override fun renamed(peerId:String,name:String)=synchronized(lock) {if(state.value.connectedId==peerId) mutable.value=state.value.copy(deviceName=name)}
    override fun connected(target:PairingTarget,connection:SecureConnection)=synchronized(lock) {
        socket?.let {disconnected(it)};socket=connection
        mutable.value=PeripheralState(target.serverId,target.name,detail="电脑可请求拍照；采集需要在手机确认")
        connection.send("{\"v\":1,\"type\":\"peripheral_hello\",\"features\":[\"camera\",\"microphone\",\"photo\",\"folders\"]}")
    }
    override suspend fun frame(frame:SessionFrame) {
        val request=PeripheralProtocol.parse((frame as SessionFrame.Text).value)
        synchronized(lock) {
            check(socket!=null)
            if(request.op=="stop") {
                val old=requests.remove(request.entry)
                if(old!=null) {sequences.remove(old.id);cancelFlips(old.id);access.request(request);statusLocked(old,"stopped","已停止");publish("已停止")}
                return
            }
            if(!seen.add(request.id))return
            if(seen.size>512)seen.remove(seen.first())
            if(request.cameraFlip && (requests[request.entry]?.let {it.op=="camera" && !it.cameraFlip}!=true || !state.value.camera)) {
                statusLocked(request,"failed","请先在手机确认并开启摄像头");return
            }
            if(requests.size>=8 || requests.values.any {if(request.cameraFlip)it.cameraFlip else !it.cameraFlip && it.op==request.op && it.op in setOf("camera","microphone","photo","fetch")}) {
                statusLocked(request,"failed","已有任务，请完成或停止后重试");return
            }
            requests[request.id]=request;publish("等待手机处理")
        }
        try {access.request(request)} catch(e:Exception) {finish(request.id,"failed",e.message?:"请求失败")}
    }
    override fun disconnected(connection:SecureConnection)=synchronized(lock) {
        if(socket!==connection)return
        socket=null;requests.clear();sequences.clear();seen.clear();access.close();mutable.value=PeripheralState(detail="连接已断开，采集已停止")
    }
    override fun removed(peerId:String) {access.removed(peerId)}
    fun current(id:String)=synchronized(lock){requests[id]}
    private fun emit(j:JsonObject)=synchronized(lock) {check(j["id"]==null || requests.containsKey(j["id"].asString));socket?.send(j.toString())?:error("电脑已断开")}
    fun listing(id:String,entries:List<PeripheralEntry>,next:Int?) {
        require(PeripheralProtocol.listingFits(entries)) {"目录响应超出会话限制"}
        emit(JsonParser.parseString(PeripheralProtocol.listingJson(id,entries,next)).asJsonObject)
    }
    fun delivery(id:String,transfer:String)=emit(JsonObject().apply {addProperty("v",1);addProperty("type","peripheral_delivery");addProperty("id",id);addProperty("transfer",transfer)})
    fun status(id:String,phase:String,detail:String)=synchronized(lock) {requests[id]?.let {statusLocked(it,phase,detail);publish(detail)}}
    fun finish(id:String,phase:String,detail:String)=synchronized(lock) {requests.remove(id)?.let {statusLocked(it,phase,detail);sequences.remove(id);cancelFlips(id);publish(detail)}}
    private fun cancelFlips(target:String) {requests.values.filter {it.cameraFlip && it.entry==target}.toList().forEach {requests.remove(it.id);statusLocked(it,"failed","摄像头已停止")}}
    fun active(id:String)=synchronized(lock) {requests.containsKey(id) && socket!=null}
    fun media(id:String,kind:Int,payload:ByteArray,timeUs:Long)=synchronized(lock) {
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
