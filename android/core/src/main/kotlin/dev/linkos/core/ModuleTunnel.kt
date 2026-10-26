package dev.linkos.core

import com.google.gson.Gson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.SecureRandom

data class ModuleState(val connected:Boolean=false,val available:Boolean=false,val id:String="",val phase:String="idle",val detail:String="未连接电脑",val reply:String="")
object ModuleProtocol {
    fun validateOutbound(text:String){
        val f=PairingProtocol.fields(text);val type=f["type"];val required=setOf("v","type","module","id")
        require(f["v"]=="1" && f["module"]=="gamepad" && f["id"]?.matches(Regex("[0-9a-f]{32}"))==true)
        require(type in setOf("module_open","module_input","module_close") && (f.keys==required || f.keys==required+"payload"))
        val payload=f["payload"].orEmpty();require((type=="module_input")==payload.isNotEmpty() && payload.toByteArray().size<=1024 && payload.none{it in "\n\r\u0000"})
    }
}
/** A bounded opaque tunnel. Gamepad implementation and its state live in the optional APK. */
class ModuleTunnel:SessionExtension {
    private val mutable=MutableStateFlow(ModuleState());val state=mutable.asStateFlow()
    private var socket:SecureConnection?=null
    private val gson=Gson()
    companion object {fun handles(f:SessionFrame)=SessionRouter.controlType(f) in setOf("module_hello","module_state","module_reply")}
    @Synchronized override fun connected(target:PairingTarget,connection:SecureConnection){socket=connection;mutable.value=ModuleState(connected=connection.optionalModulesV1,detail=if(connection.optionalModulesV1)"等待电脑组件状态" else "电脑版本不支持可选手柄")}
    @Synchronized override fun disconnected(connection:SecureConnection){if(socket!==connection)return;socket=null;mutable.value=ModuleState()}
    override suspend fun frame(frame:SessionFrame)=receive(frame)
    @Synchronized private fun receive(frame:SessionFrame){
        val f=PairingProtocol.fields((frame as SessionFrame.Text).value)
        require(f["v"]=="1" && f["module"]=="gamepad")
        if(f["type"]=="module_hello"){
            require(f.keys==setOf("v","type","module","available") && f["available"] in setOf("true","false"))
            mutable.value=state.value.copy(available=f["available"]=="true",detail=if(f["available"]=="true")"电脑手柄组件已安装" else "请先在电脑安装手柄组件")
        }else if(f["type"]=="module_reply"){
            require(f.keys==setOf("v","type","module","id","payload") && f.getValue("payload").toByteArray().size<=1024)
            if(f["id"]==state.value.id)mutable.value=state.value.copy(reply=f.getValue("payload"))
        }else{
            require(f.keys==setOf("v","type","module","id","phase","detail") && f["id"]?.matches(Regex("[0-9a-f]{32}"))==true)
            require(f["phase"] in setOf("ready","failed","stopped") && f.getValue("detail").toByteArray().size<=600)
            if(f["id"]==state.value.id)mutable.value=state.value.copy(phase=f.getValue("phase"),detail=f.getValue("detail"))
        }
    }
    @Synchronized fun open():String {
        check(state.value.connected && state.value.available){state.value.detail}
        close()
        val id=ByteArray(16).also{SecureRandom().nextBytes(it)}.joinToString(""){"%02x".format(it)}
        emit("module_open",id,"");mutable.value=state.value.copy(id=id,phase="starting",detail="正在连接手柄",reply="");return id
    }
    @Synchronized fun input(id:String,payload:String){
        check(state.value.id==id && state.value.phase=="ready"){"手柄未就绪"}
        require(payload.toByteArray().size in 1..1024 && '\u0000' !in payload && '\n' !in payload && '\r' !in payload)
        emit("module_input",id,payload)
    }
    @Synchronized fun close(){val id=state.value.id;if(id.isEmpty())return;runCatching{emit("module_close",id,"")};mutable.value=state.value.copy(id="",phase="idle",detail="手柄已停止")}
    private fun emit(type:String,id:String,payload:String){
        val value=linkedMapOf<String,Any>("v" to 1,"type" to type,"module" to "gamepad","id" to id)
        if(type=="module_input")value["payload"]=payload
        val text=gson.toJson(value);ModuleProtocol.validateOutbound(text)
        val connection=checkNotNull(socket){"连接已断开"};check(type!="module_input" || connection.queuedBytes<=4096){"手柄通道拥堵，请重新开始"};connection.send(text)
    }
}
