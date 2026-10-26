package dev.linkos.core

import com.google.gson.Gson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.SecureRandom

data class GameBridgeState(val connected:Boolean=false,val available:Boolean=false,val id:String="",val phase:String="idle",val detail:String="未连接电脑",val reply:String="")
object GameBridgeProtocol {
    fun validateOutbound(text:String){
        val f=PairingProtocol.fields(text);val type=f["type"];val required=setOf("v","type","game","id")
        require(f["v"]=="1" && f["game"]=="sky-island" && f["id"]?.matches(Regex("[0-9a-f]{32}"))==true)
        require(type in setOf("game_open","game_input","game_close") && (f.keys==required || f.keys==required+"payload"))
        val payload=f["payload"].orEmpty();require((type=="game_input")==payload.isNotEmpty() && payload.toByteArray().size<=1024 && payload.none{it in "\n\r\u0000"})
    }
}
/** A bounded opaque tunnel. Game implementation and its state live in the optional APK. */
class GameTunnel:SessionExtension {
    private val mutable=MutableStateFlow(GameBridgeState());val state=mutable.asStateFlow()
    private var socket:SecureConnection?=null
    private val gson=Gson()
    companion object {fun handles(f:SessionFrame)=SessionRouter.controlType(f) in setOf("game_hello","game_state","game_reply")}
    @Synchronized override fun connected(target:PairingTarget,connection:SecureConnection){socket=connection;mutable.value=GameBridgeState(connected=connection.gamesV1,detail=if(connection.gamesV1)"等待电脑游戏状态" else "电脑版本不支持可选游戏")}
    @Synchronized override fun disconnected(connection:SecureConnection){if(socket!==connection)return;socket=null;mutable.value=GameBridgeState()}
    override suspend fun frame(frame:SessionFrame)=receive(frame)
    @Synchronized private fun receive(frame:SessionFrame){
        val f=PairingProtocol.fields((frame as SessionFrame.Text).value)
        require(f["v"]=="1" && f["game"]=="sky-island")
        if(f["type"]=="game_hello"){
            require(f.keys==setOf("v","type","game","available") && f["available"] in setOf("true","false"))
            mutable.value=state.value.copy(available=f["available"]=="true",detail=if(f["available"]=="true")"电脑游戏已安装" else "请先在电脑安装游戏")
        }else if(f["type"]=="game_reply"){
            require(f.keys==setOf("v","type","game","id","payload") && f.getValue("payload").toByteArray().size<=1024)
            if(f["id"]==state.value.id)mutable.value=state.value.copy(reply=f.getValue("payload"))
        }else{
            require(f.keys==setOf("v","type","game","id","phase","detail") && f["id"]?.matches(Regex("[0-9a-f]{32}"))==true)
            require(f["phase"] in setOf("ready","failed","stopped") && f.getValue("detail").toByteArray().size<=600)
            if(f["id"]==state.value.id)mutable.value=state.value.copy(phase=f.getValue("phase"),detail=f.getValue("detail"))
        }
    }
    @Synchronized fun open():String {
        check(state.value.connected && state.value.available){state.value.detail}
        close()
        val id=ByteArray(16).also{SecureRandom().nextBytes(it)}.joinToString(""){"%02x".format(it)}
        emit("game_open",id,"");mutable.value=state.value.copy(id=id,phase="starting",detail="正在连接游戏",reply="");return id
    }
    @Synchronized fun input(id:String,payload:String){
        check(state.value.id==id && state.value.phase=="ready"){"游戏未就绪"}
        require(payload.toByteArray().size in 1..1024 && '\u0000' !in payload && '\n' !in payload && '\r' !in payload)
        emit("game_input",id,payload)
    }
    @Synchronized fun close(){val id=state.value.id;if(id.isEmpty())return;runCatching{emit("game_close",id,"")};mutable.value=state.value.copy(id="",phase="idle",detail="游戏已停止")}
    private fun emit(type:String,id:String,payload:String){
        val value=linkedMapOf<String,Any>("v" to 1,"type" to type,"game" to "sky-island","id" to id)
        if(type=="game_input")value["payload"]=payload
        val text=gson.toJson(value);GameBridgeProtocol.validateOutbound(text)
        val connection=checkNotNull(socket){"连接已断开"};check(type!="game_input" || connection.queuedBytes<=4096){"游戏通道拥堵，请重新开始"};connection.send(text)
    }
}
