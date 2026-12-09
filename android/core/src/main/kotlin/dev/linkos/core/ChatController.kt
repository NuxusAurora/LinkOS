package dev.linkos.core

import com.google.gson.Gson
import com.google.gson.Strictness
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import java.io.StringReader
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.SecureRandom

data class ChatControl(val v:Int=1,val type:String,val id:String,val text:String?=null)
object ChatProtocol {
    fun parse(text:String):ChatControl {
        val f=PairingProtocol.fields(text)
        require(f["v"]=="1" && f["id"]?.matches(Regex("[0-9a-f]{32}"))==true)
        val type=f["type"]
        require((type=="chat" && f.keys==setOf("v","type","id","text") && validText(f.getValue("text"))) || (type=="chat_ack" && f.keys==setOf("v","type","id")))
        return ChatControl(type=type!!,id=f.getValue("id"),text=f["text"])
    }
    fun validText(text:String)=text.isNotBlank() && text.toByteArray().size<=2048 && Charsets.UTF_8.newEncoder().canEncode(text) && text.none {it=='\u0000' || (Character.isISOControl(it) && it!='\n' && it!='\t')}
    fun encode(c:ChatControl):String=Gson().toJson(c).also {parse(it)}
    fun handles(frame:SessionFrame)=SessionRouter.controlType(frame) in setOf("chat","chat_ack")
}
data class ChatMessage(val id:String,val peerId:String,val text:String,val outgoing:Boolean,val status:String,val receivedAt:Long)
data class ChatState(val connectedId:String?=null,val messages:List<ChatMessage> = emptyList(),val detail:String="连接设备后开始聊天")
class ChatController(private val now:()->Long=System::currentTimeMillis):SessionExtension {
    private val mutable=MutableStateFlow(ChatState());val state=mutable.asStateFlow()
    private var connection:SecureConnection?=null
    private var rateAt=0L;private var rate=0
    @Synchronized override fun connected(target:PairingTarget,connection:SecureConnection) {
        this.connection?.let {disconnected(it)};this.connection=connection;rate=0;rateAt=now()
        mutable.value=state.value.copy(connectedId=target.serverId,detail="安全连接已就绪")
    }
    @Synchronized override fun replaced(target: PairingTarget, previous: SecureConnection, connection: SecureConnection) {
        if (this.connection !== previous || state.value.connectedId != target.serverId) {
            super.replaced(target, previous, connection)
            return
        }
        this.connection = connection
        rate = 0
        rateAt = now()
        mutable.value = state.value.copy(messages = failPending(), detail = "安全连接已就绪")
    }
    @Synchronized override fun disconnected(connection:SecureConnection) {
        if(this.connection!==connection)return
        this.connection=null;mutable.value=state.value.copy(connectedId=null,messages=failPending(),detail="连接已断开")
    }
    private fun failPending() = state.value.messages.map { if (it.status == "sending") it.copy(status = "failed") else it }
    @Synchronized fun sendTo(peerId:String,text:String):String {check(state.value.connectedId==peerId){"接收电脑已变化，请重新选择"};send(text);return state.value.messages.last().id}
    @Synchronized fun send(text:String) {
        require(ChatProtocol.validText(text)) {"消息需为 1–2048 字节"}
        val peer=state.value.connectedId?:error("请先连接设备");val socket=connection?:error("连接已断开")
        val id=ByteArray(16).also {SecureRandom().nextBytes(it)}.joinToString("") {"%02x".format(it)}
        socket.send(ChatProtocol.encode(ChatControl(type="chat",id=id,text=text)))
        append(ChatMessage(id,peer,text,true,"sending",now()))
    }
    @Synchronized fun expire() {
        val at=now();val updated=state.value.messages.map {if(it.outgoing && it.status=="sending" && at-it.receivedAt>=30000)it.copy(status="failed")else it}
        if(updated!=state.value.messages)mutable.value=state.value.copy(messages=updated)
    }
    @Synchronized override fun removed(peerId:String) {mutable.value=state.value.copy(messages=state.value.messages.filter {it.peerId!=peerId})}
    override suspend fun frame(frame:SessionFrame) {receive(ChatProtocol.parse((frame as SessionFrame.Text).value))}
    @Synchronized private fun receive(c:ChatControl) {
        val peer=state.value.connectedId?:error("未认证的消息");val socket=connection?:error("连接已断开")
        if(c.type=="chat") {
            val at=now();if(at-rateAt>=1000){rateAt=at;rate=0};require(++rate<=20) {"消息过于频繁"}
            val previous=state.value.messages.find {it.peerId==peer && it.id==c.id}
            require(previous==null || (!previous.outgoing && previous.text==c.text)) {"消息标识冲突"}
            if(previous==null)append(ChatMessage(c.id,peer,c.text!!,false,"received",at))
            socket.send(ChatProtocol.encode(ChatControl(type="chat_ack",id=c.id)))
        } else mutable.value=state.value.copy(messages=state.value.messages.map {if(it.peerId==peer && it.id==c.id && it.outgoing && it.status=="sending")it.copy(status="delivered")else it})
    }
    private fun append(message:ChatMessage) {
        val messages=state.value.messages+message
        mutable.value=state.value.copy(messages=messages.filter {it.peerId!=message.peerId}+messages.filter {it.peerId==message.peerId}.takeLast(200))
    }
}

class SessionRouter(private val routes:List<Pair<(SessionFrame)->Boolean,SessionExtension>>):SessionExtension {
    companion object {
        // Routing only owns the discriminator; each business protocol validates its own fields.
        fun controlType(frame:SessionFrame):String? {
            if(frame !is SessionFrame.Text)return null
            require(frame.value.toByteArray(Charsets.UTF_8).size<=4096) {"消息过大"}
            val names=mutableSetOf<String>();var type:String?=null
            JsonReader(StringReader(frame.value)).use {reader->
                reader.strictness=Strictness.STRICT;reader.beginObject()
                while(reader.hasNext()) {
                    val name=reader.nextName();require(names.add(name)) {"重复字段"}
                    if(name=="type") {require(reader.peek()==JsonToken.STRING) {"消息类型无效"};type=reader.nextString()}
                    else reader.skipValue()
                }
                reader.endObject();require(reader.peek()==JsonToken.END_DOCUMENT)
            }
            require(type!=null) {"缺少消息类型"}
            return type
        }
    }
    override fun connected(target:PairingTarget,connection:SecureConnection) {routes.forEach {it.second.connected(target,connection)}}
    override fun replaced(target: PairingTarget, previous: SecureConnection, connection: SecureConnection) {
        routes.forEach { it.second.replaced(target, previous, connection) }
    }
    override suspend fun frame(frame:SessionFrame) {val route=routes.firstOrNull {it.first(frame)}?:error("不支持的消息");route.second.frame(frame)}
    override fun disconnected(connection:SecureConnection) {routes.forEach {it.second.disconnected(connection)}}
    override fun removed(peerId:String) {routes.forEach {it.second.removed(peerId)}}
    override fun renamed(peerId:String,name:String) {routes.forEach {it.second.renamed(peerId,name)}}
}
