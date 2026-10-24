package dev.linkos.core

import com.google.gson.Gson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.security.SecureRandom

data class ClipboardControl(val v:Int=1,val type:String,val enabled:String?=null,val id:String?=null,val text:String?=null,val kind:String?=null,val status:String?=null)
object ClipboardProtocol {
    fun parse(text:String):ClipboardControl {
        val f=PairingProtocol.fields(text)
        require(f["v"]=="1")
        when(f["type"]) {
            "clipboard_mode", "clipboard_set" -> require(f.keys==setOf("v","type","enabled") && f["enabled"] in setOf("on","off"))
            "clipboard" -> require(f.keys==setOf("v","type","id","text","kind") && validId(f["id"]) && validText(f.getValue("text")) && f["kind"] in setOf("text","otp"))
            "clipboard_ack" -> require(f.keys==setOf("v","type","id","status") && validId(f["id"]) && f["status"] in setOf("applied","disabled","failed"))
            else -> error("不支持的剪贴板消息")
        }
        return ClipboardControl(type=f.getValue("type"),enabled=f["enabled"],id=f["id"],text=f["text"],kind=f["kind"],status=f["status"])
    }
    private fun validId(id:String?)=id?.matches(Regex("[0-9a-f]{32}"))==true
    fun validText(text:String)=ChatProtocol.validText(text)
    fun encode(c:ClipboardControl)=Gson().toJson(c).also {parse(it)}
    fun handles(frame:SessionFrame)=SessionRouter.controlType(frame) in setOf("clipboard_mode","clipboard_set","clipboard","clipboard_ack")
}
fun interface ClipboardPort { fun write(text:String,sensitive:Boolean) }
data class ClipboardState(val enabled:Boolean=false,val connected:Boolean=false,val peerEnabled:Boolean=false,val detail:String="共享剪贴板已关闭")

/** Calls are serialized by the app's main dispatcher, like PairingController. */
class ClipboardController(private val port:ClipboardPort,private val now:()->Long=System::currentTimeMillis,private val persist:(Boolean,Boolean)->Unit={_,_->}):SessionExtension {
    @Volatile var epoch=0L;private set
    @Volatile var mediaSupported=false;private set
    private val mutable=MutableStateFlow(ClipboardState());val state=mutable.asStateFlow()
    private var socket:SecureConnection?=null
    private val received=linkedMapOf<String,String>()
    private val pending=linkedMapOf<String,Long>()
    private var lastText:String?=null
    private var lastSentId:String?=null
    private var rateAt=0L;private var rate=0
    private var pendingSetting:Boolean?=null
    fun restore(enabled:Boolean,pending:Boolean=false) {
        check(socket==null);pendingSetting=if(pending)enabled else null
        mutable.value=state.value.copy(enabled=enabled);describe()
    }
    fun setEnabled(enabled:Boolean) {
        if(state.value.enabled==enabled)return
        try {persist(enabled,true)} catch(e:Exception) {
            if(enabled)throw e
            pendingSetting=false;clear();mutable.value=state.value.copy(enabled=false,peerEnabled=false,detail="剪贴板已关闭，设置无法保存")
            runCatching {socket?.send(ClipboardProtocol.encode(ClipboardControl(type="clipboard_set",enabled="off")))}
            return
        }
        mutable.value=state.value.copy(enabled=enabled)
        pendingSetting=enabled
        clear()
        if(socket!=null) {
            mutable.value=state.value.copy(peerEnabled=false)
            try {socket?.send(ClipboardProtocol.encode(ClipboardControl(type="clipboard_set",enabled=if(enabled)"on" else "off")))}
            catch(_:Exception){mutable.value=state.value.copy(peerEnabled=false,detail="剪贴板设置未能发送，请重新连接");return}
        }
        describe()
    }
    override fun connected(target:PairingTarget,connection:SecureConnection) {
        mediaSupported=connection.contentV1
        socket=connection;clear();rateAt=now();rate=0
        mutable.value=state.value.copy(connected=true,peerEnabled=false)
        if(pendingSetting!=null)connection.send(ClipboardProtocol.encode(ClipboardControl(type="clipboard_set",enabled=if(pendingSetting==true)"on" else "off")))
        else if(state.value.enabled)connection.send(ClipboardProtocol.encode(ClipboardControl(type="clipboard_mode",enabled="on")))
        describe()
    }
    override fun disconnected(connection:SecureConnection) {
        if(socket!==connection)return
        socket=null;mediaSupported=false;clear();mutable.value=state.value.copy(connected=false,peerEnabled=false);describe()
    }
    private fun clear(){epoch++;received.clear();pending.clear();lastText=null;lastSentId=null}
    fun mediaStatus(detail:String){mutable.value=state.value.copy(detail=detail)}
    fun ready()=state.value.enabled && state.value.connected && state.value.peerEnabled
    fun baseline(text:String?){lastText=text;lastSentId=null}
    fun capture(text:String,kind:String="text"):Boolean {
        if(!ready() || !ClipboardProtocol.validText(text) || text==lastText)return false
        if(pending.size>=20){mutable.value=state.value.copy(detail="剪贴板确认尚未完成，请稍后复制");return false}
        val id=ByteArray(16).also {SecureRandom().nextBytes(it)}.joinToString("") {"%02x".format(it)}
        val frame=runCatching {ClipboardProtocol.encode(ClipboardControl(type="clipboard",id=id,text=text,kind=kind))}.getOrNull()?:return false
        return try {socket!!.send(frame);lastText=text;lastSentId=id;pending[id]=now();mutable.value=state.value.copy(detail="剪贴板同步中");true}
        catch(_:Exception){mutable.value=state.value.copy(detail="剪贴板未发送，请重新复制");false}
    }
    fun otp(body:String):Boolean {
        if(!ready())return false
        val code=OtpExtractor.extract(body)?:return false
        if(code==lastText)return false
        return try {
            // Mark the expected native callback before writing, so it cannot echo as plain text.
            val previous=lastText;lastText=code
            try {port.write(code,true)} catch(e:Exception){lastText=previous;throw e}
            lastText=previous;capture(code,"otp")
        } catch(_:Exception){mutable.value=state.value.copy(detail="验证码无法写入剪贴板");false}
    }
    fun expire(){
        val expired=pending.filterValues {now()-it>=10000}.keys
        if(expired.isEmpty())return
        if(lastSentId in expired){lastText=null;lastSentId=null}
        expired.forEach {pending.remove(it)}
        mutable.value=state.value.copy(detail="剪贴板同步未确认，请重新复制")
    }
    override suspend fun frame(frame:SessionFrame) {
        val c=ClipboardProtocol.parse((frame as SessionFrame.Text).value)
        val output=socket?:error("剪贴板会话已结束")
        if(now()-rateAt>=1000){rateAt=now();rate=0};require(++rate<=20) {"剪贴板消息过于频繁"}
        when(c.type) {
            "clipboard_set" -> {
                // The desktop serializes changes from either end. Apply its result once,
                // acknowledge with a mode, and never echo another setting command.
                val enabled=c.enabled=="on"
                try {
                    if(state.value.enabled!=enabled || pendingSetting!=null)persist(enabled,false)
                    pendingSetting=null
                    clear();mutable.value=state.value.copy(enabled=enabled,peerEnabled=enabled)
                    output.send(ClipboardProtocol.encode(ClipboardControl(type="clipboard_mode",enabled=if(enabled)"on" else "off")))
                    describe()
                } catch(_:Exception) {
                    if(!enabled){clear();pendingSetting=false}
                    mutable.value=state.value.copy(enabled=state.value.enabled && enabled,peerEnabled=false,detail="剪贴板设置无法保存")
                    output.send(ClipboardProtocol.encode(ClipboardControl(type="clipboard_mode",enabled="off")))
                }
            }
            "clipboard_mode" -> {
                val changed=state.value.peerEnabled!=(c.enabled=="on")
                mutable.value=state.value.copy(peerEnabled=c.enabled=="on")
                if(changed)clear()
                if(changed && c.enabled=="on")output.send(ClipboardProtocol.encode(ClipboardControl(type="clipboard_mode",enabled=if(state.value.enabled)"on" else "off")))
                describe()
            }
            "clipboard" -> {
                val digest=java.security.MessageDigest.getInstance("SHA-256").digest(ClipboardProtocol.encode(c).toByteArray()).joinToString("") {"%02x".format(it)}
                val old=received[c.id];require(old==null || old==digest) {"剪贴板标识冲突"}
                var status=if(ready())"applied" else "disabled"
                if(status=="applied" && old==null) {
                    val previous=lastText;lastText=c.text;lastSentId=null
                    try {port.write(c.text!!,c.kind=="otp");received[c.id!!]=digest;while(received.size>64)received.remove(received.keys.first())}
                    catch(_:Exception){lastText=previous;status="failed"}
                }
                output.send(ClipboardProtocol.encode(ClipboardControl(type="clipboard_ack",id=c.id,status=status)))
                mutable.value=state.value.copy(detail=when(status){"applied"->if(output.androidPeerV1)"已收到对端剪贴板" else "已收到电脑剪贴板";"disabled"->"共享剪贴板未开启";else->"系统剪贴板正忙，请重试"})
            }
            "clipboard_ack" -> if(pending.remove(c.id)!=null) {
                if(c.status!="applied" && lastSentId==c.id){lastText=null;lastSentId=null}
                val peer=if(output.androidPeerV1)"对端" else "电脑"
                mutable.value=state.value.copy(detail=when(c.status){"applied"->"已同步到$peer";"disabled"->"${peer}共享剪贴板未开启";else->"${peer}未能写入剪贴板，请重新复制"})
            }
        }
    }
    private fun describe(){mutable.value=state.value.copy(detail=when {
        !state.value.enabled->"共享剪贴板已关闭"
        !state.value.connected->"连接后同步新复制的文本"
        !state.value.peerEnabled->"正在同步剪贴板开关"
        else->"共享剪贴板已就绪"
    })}
}

object OtpExtractor {
    private val cue=Regex("验证码|校验码|动态码|驗證碼|認證碼|verification\\s+code|security\\s+code|one[ -]time(?:\\s+password|\\s+code)?|\\botp\\b|\\bcode\\b",RegexOption.IGNORE_CASE)
    // Chinese SMS commonly place digits directly beside Han text. Other letters
    // and all numeric characters still delimit an alphanumeric token/phone number.
    private val digits=Regex("(?<![\\p{L}\\p{N}&&[^\\p{IsHan}]])[0-9]{4,8}(?![\\p{L}\\p{N}&&[^\\p{IsHan}]])")
    fun extract(body:String):String? {
        if(body.length>4096)return null
        val cues=cue.findAll(body).toList()
        if(cues.isEmpty())return null
        val candidates=digits.findAll(body).filter {m->cues.any {c->
            val gap=if(m.range.first>c.range.last)m.range.first-c.range.last else c.range.first-m.range.last
            gap in -40..40
        }}.map {it.value}.distinct().toList()
        return candidates.singleOrNull()
    }
}
