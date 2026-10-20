package dev.linkos.core

import com.google.gson.JsonObject
import com.google.gson.Strictness
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import java.io.StringReader

/** Capability-negotiated mirror commands. No Android, filesystem or transport dependency. */
data class MirrorMessage(val type:String,val id:String,val binding:String,val generation:Int=0,val sequence:Int=0,
    val op:String="",val x:Int=0,val y:Int=0,val dx:Int=0,val dy:Int=0,val text:String="",val key:String="",
    val control:Boolean=false,val audio:Boolean=false,val pointer:Boolean=false,val keyboard:Boolean=false,val content:Boolean=false,
    val width:Int=0,val height:Int=0,val phase:String="",val detail:String="",val ok:Boolean=false,val transferId:String="",val mode:String="",val editor:Int=0,val batch:String="",val transfers:String="")
data class MirrorCapabilities(val pointer:Boolean=false,val keyboard:Boolean=false,val content:Boolean=false,val editor:Int=0)
interface MirrorInputAccess {
    fun capabilities():MirrorCapabilities
    fun execute(message:MirrorMessage,live:()->Boolean,done:(Boolean,String)->Unit)
    fun release()
}
object MirrorProtocol {
    private val ids=Regex("[0-9a-f]{32}")
    private val numbers=Regex("0|-?[1-9][0-9]*")
    private val strings=setOf("type","id","binding","op","text","key","phase","detail","transfer_id","mode","batch","transfer_ids")
    private val booleans=setOf("control","audio","pointer","keyboard","content","ok")
    private val integers=setOf("v","generation","sequence","x","y","dx","dy","width","height","editor")
    val keys=setOf("ArrowUp","ArrowDown","ArrowLeft","ArrowRight","Backspace","Delete","Enter","Tab","Home","End","selectAll","copy","cut")
    private fun unicode(s:String):Boolean {var i=0;while(i<s.length){val c=s[i++];if(c.isHighSurrogate()){if(i==s.length || !s[i++].isLowSurrogate())return false}else if(c.isLowSurrogate())return false};return true}
    fun handles(frame:SessionFrame)=SessionRouter.controlType(frame)?.startsWith("mirror_")==true
    private fun extra(type:String,op:String):Set<String> = when(type) {
        "mirror_offer"->setOf("control","audio")
        "mirror_accept","mirror_stop","mirror_release","mirror_audio_join"->emptySet()
        "mirror_geometry"->setOf("generation","width","height")
        "mirror_state"->setOf("pointer","keyboard","content","phase","detail","editor")
        "mirror_sound"->setOf("phase","detail")
        "mirror_result"->setOf("sequence","ok","detail")
        "mirror_share"->setOf("transfer_id")
        "mirror_deliver"->setOf("transfer_id","mode","editor","batch")
        "mirror_cancel_batch"->setOf("batch")
        "mirror_delivery_result"->setOf("transfer_id","ok","detail","batch")
        "mirror_batch"->setOf("batch","transfer_ids")
        "mirror_batch_result"->setOf("batch","ok","detail")
        "mirror_input"->setOf("generation","sequence","op")+when(op) {
            "down","move","up"->setOf("x","y")
            "scroll"->setOf("x","y","dx","dy")
            "text"->setOf("text","editor")
            "key"->setOf("key","editor")
            "navigate"->setOf("key")
            else->error("无效输入操作")
        }
        else->error("无效镜像消息")
    }
    fun parse(text:String):MirrorMessage {
        require(text.toByteArray().size<=4096)
        val fields=mutableMapOf<String,String>()
        JsonReader(StringReader(text)).use {r->
            r.strictness=Strictness.STRICT;r.beginObject()
            while(r.hasNext()) {
                val name=r.nextName();require(name in strings+booleans+integers && name !in fields)
                val value=when(name) {
                    in strings->{require(r.peek()==JsonToken.STRING);r.nextString().also {require(unicode(it))}}
                    in booleans->{require(r.peek()==JsonToken.BOOLEAN);r.nextBoolean().toString()}
                    else->{require(r.peek()==JsonToken.NUMBER);r.nextString().also {require(numbers.matches(it) && it.toIntOrNull()!=null)}}
                };fields[name]=value
            };r.endObject();require(r.peek()==JsonToken.END_DOCUMENT)
        }
        val type=fields.getValue("type");require(fields.keys==setOf("v","type","id","binding")+extra(type,fields["op"]?:""));require(fields["v"]=="1")
        fun s(k:String)=fields[k]?:""
        fun n(k:String)=fields[k]?.toInt()?:0
        fun b(k:String)=fields[k]=="true"
        return MirrorMessage(type,s("id"),s("binding"),n("generation"),n("sequence"),s("op"),n("x"),n("y"),n("dx"),n("dy"),s("text"),s("key"),b("control"),b("audio"),b("pointer"),b("keyboard"),b("content"),n("width"),n("height"),s("phase"),s("detail"),b("ok"),s("transfer_id"),s("mode"),n("editor"),s("batch"),s("transfer_ids")).also(::validate)
    }
    fun validate(c:MirrorMessage) {
        require(ids.matches(c.id) && ids.matches(c.binding))
        when(c.type) {
            "mirror_input"->{require(c.generation>0 && c.sequence>0);extra(c.type,c.op)
                if(c.op in setOf("down","move","up","scroll"))require(c.x in 0..1_000_000 && c.y in 0..1_000_000)
                if(c.op=="scroll")require(c.dx in -1_000_000..1_000_000 && c.dy in -1_000_000..1_000_000 && (c.dx!=0 || c.dy!=0))
                if(c.op=="text")require(c.text.isNotEmpty() && c.text.toByteArray().size<=2048 && '\u0000' !in c.text)
                if(c.op=="key")require(c.key in keys)
                if(c.op in setOf("text","key"))require(c.editor>0)
                if(c.op=="navigate")require(c.key in setOf("back","home","recents"))
            }
            "mirror_geometry"->require(c.generation>0 && c.width in 1..16384 && c.height in 1..16384)
            "mirror_state"->require(c.phase in setOf("ready","stopped") && c.detail.toByteArray().size<=256 && c.editor>=0)
            "mirror_sound"->require(c.phase in setOf("failed","stopped") && c.detail.toByteArray().size<=256)
            "mirror_result"->require(c.sequence>0 && c.detail.toByteArray().size<=256)
            "mirror_share"->require(ids.matches(c.transferId))
            "mirror_deliver"->require(ids.matches(c.batch) && ids.matches(c.transferId) && c.mode in setOf("content","share","save") && (if(c.mode=="content")c.editor>0 else c.editor==0))
            "mirror_cancel_batch"->require(ids.matches(c.batch))
            "mirror_delivery_result"->require(ids.matches(c.batch) && ids.matches(c.transferId) && c.detail.toByteArray().size<=256)
            "mirror_batch"->{val values=c.transfers.split(',');require(ids.matches(c.batch)&&values.size in 1..20&&values.distinct().size==values.size&&values.all(ids::matches))}
            "mirror_batch_result"->require(ids.matches(c.batch)&&c.detail.toByteArray().size<=256)
            else->extra(c.type,c.op)
        }
    }
    fun encode(c:MirrorMessage):String {
        validate(c)
        val values=mapOf<String,Any>("generation" to c.generation,"sequence" to c.sequence,"op" to c.op,"x" to c.x,"y" to c.y,"dx" to c.dx,"dy" to c.dy,"text" to c.text,"key" to c.key,"control" to c.control,"audio" to c.audio,"pointer" to c.pointer,"keyboard" to c.keyboard,"content" to c.content,"width" to c.width,"height" to c.height,"phase" to c.phase,"detail" to c.detail,"ok" to c.ok,"transfer_id" to c.transferId,"mode" to c.mode,"editor" to c.editor,"batch" to c.batch,"transfer_ids" to c.transfers)
        return JsonObject().apply {addProperty("v",1);addProperty("type",c.type);addProperty("id",c.id);addProperty("binding",c.binding)
            extra(c.type,c.op).forEach {k->when(val value=values.getValue(k)){is String->addProperty(k,value);is Boolean->addProperty(k,value);is Number->addProperty(k,value)}}
        }.toString().also {require(it.toByteArray().size<=4096)}
    }
}
