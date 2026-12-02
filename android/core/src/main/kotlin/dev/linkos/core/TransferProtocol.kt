package dev.linkos.core

import com.google.gson.Gson
import com.google.gson.Strictness
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import java.io.StringReader
import java.nio.ByteBuffer

data class FileContent(val purpose:String,val mime:String) {
    fun valid(size:Long):Boolean {
        val media=mime in setOf("image/png","image/jpeg","image/webp","image/gif","image/bmp","video/mp4","video/webm","video/3gpp")
        return when(purpose) {
            "save"->size in 0..TransferProtocol.MAX_FILE && (media || mime=="application/octet-stream")
            "clipboard"->media && size in 1..if(mime.startsWith("image/"))32L*1024*1024 else 256L*1024*1024
            else->false
        }
    }
}
data class FileControl(val type: String, val id: String, val name: String = "", val size: Long = 0, val sha256: String = "", val offset: Long = 0, val code: String = "",val content:FileContent?=null, val resume:Boolean=false)
object TransferProtocol {
    fun handles(frame:SessionFrame)=frame is SessionFrame.Binary || SessionRouter.controlType(frame) in setOf("offer","accept","resume_accept","reject","ack","finish","complete","cancel","error")
    const val CHUNK = 65536
    const val RESUME_MIN_BYTES = 64L * 1024 * 1024
    const val RESUME_OFFER_HEADER = "X-LinkOS-File-Resume-Offer"
    fun resumeEligible(offer: FileControl) = offer.content == null && offer.size >= RESUME_MIN_BYTES
    const val WINDOW_BYTES = 16 * CHUNK
    const val ACK_BYTES = 4 * CHUNK
    fun validAck(offset:Long,confirmed:Long,sent:Long,size:Long,window:Boolean) =
        offset>confirmed && offset<=sent && (if(window) offset%CHUNK==0L || offset==size else offset==sent)
    const val HEADER = 40
    const val MAX_FILE = 100_000_000_000L
    const val MAX_FILE_LABEL = "100 GB"
    fun validId(id: String) = id.matches(Regex("[0-9a-f]{32}"))
    fun validName(name: String): Boolean {
        if (name.isEmpty() || name.toByteArray().size > 180 || name.trim() != name || name in listOf(".","..") || name.endsWith('.') || name.any { Character.isISOControl(it) || it in "\\/:<>\"|?*" }) return false
        val stem = name.substringBefore('.').uppercase(java.util.Locale.ROOT)
        return stem !in listOf("CON","PRN","AUX","NUL") && !stem.matches(Regex("(COM|LPT)[1-9]"))
    }
    fun encode(c: FileControl): String {
        val map = linkedMapOf<String,Any>("v" to 1,"type" to c.type,"id" to c.id)
        when(c.type) { "offer" -> { map["name"]=c.name; map["size"]=c.size; map["sha256"]=c.sha256 }; "ack","resume_accept" -> map["offset"]=c.offset; "error" -> map["code"]=c.code }
        c.content?.let {map["content"]=linkedMapOf("purpose" to it.purpose,"mime" to it.mime)}
        if (c.resume) map["resume"] = true
        return Gson().toJson(map).also { parse(it) }
    }
    fun parse(text: String): FileControl {
        require(text.toByteArray().size <= 4096)
        val fields = mutableMapOf<String,String>()
        var content:FileContent?=null
        JsonReader(StringReader(text)).use { r ->
            r.strictness=Strictness.STRICT; r.beginObject()
            while(r.hasNext()) {
                val key=r.nextName(); require(key !in fields)
                if(key=="content") {
                    val values=mutableMapOf<String,String>();r.beginObject()
                    while(r.hasNext()){val k=r.nextName();require(k !in values && r.peek()==JsonToken.STRING);values[k]=r.nextString()};r.endObject()
                    require(values.keys==setOf("purpose","mime"));content=FileContent(values.getValue("purpose"),values.getValue("mime"));fields[key]=""
                } else if (key == "resume") {
                    require(r.peek() == JsonToken.BOOLEAN && r.nextBoolean())
                    fields[key] = "true"
                } else {val token=r.peek(); require(token == if(key in setOf("v","size","offset")) JsonToken.NUMBER else JsonToken.STRING); fields[key]=r.nextString()}
            }
            r.endObject(); require(r.peek()==JsonToken.END_DOCUMENT)
        }
        require(fields["v"]=="1" && validId(fields.getValue("id")))
        val type=fields.getValue("type")
        val extra=when(type) { "offer" -> setOf("name","size","sha256"); "ack","resume_accept" -> setOf("offset"); "error" -> setOf("code"); "accept","reject","finish","complete","cancel" -> emptySet(); else -> error("不支持的文件消息") }
        require(fields.keys==setOf("v","type","id")+extra+(if(type=="offer" && content!=null)setOf("content")else emptySet())+(if(type=="offer" && "resume" in fields)setOf("resume")else emptySet()))
        fun number(key: String): Long = fields.getValue(key).also { require(it.matches(Regex("0|[1-9][0-9]*"))) }.toLong().also { require(it in 0..MAX_FILE) }
        return FileControl(type,fields.getValue("id"),fields["name"]?:"",if(type=="offer") number("size") else 0,fields["sha256"]?:"",if(type=="ack" || type=="resume_accept") number("offset") else 0,fields["code"]?:"",content, resume = "resume" in fields).also {
            if(type=="offer") require(validName(it.name) && PairingProtocol.validId(it.sha256) && (content?.valid(it.size)!=false))
            if(it.resume) require(resumeEligible(it))
            if(type=="error") require(it.code in setOf("busy","invalid","storage","checksum","timeout","source","disconnected"))
        }
    }
    fun chunk(id: String, offset: Long, payload: ByteArray): ByteArray {
        require(validId(id) && payload.size in 1..CHUNK && offset in 0..MAX_FILE-payload.size)
        return ByteBuffer.allocate(HEADER+payload.size).put(id.toByteArray(Charsets.US_ASCII)).putLong(offset).put(payload).array()
    }
    data class Chunk(val id: String,val offset: Long,val payload: ByteArray)
    fun decode(bytes: ByteArray): Chunk {
        require(bytes.size in HEADER+1..HEADER+CHUNK)
        val id=String(bytes,0,32,Charsets.US_ASCII); val offset=ByteBuffer.wrap(bytes,32,8).long
        require(validId(id) && offset in 0..MAX_FILE-(bytes.size-HEADER))
        return Chunk(id,offset,bytes.copyOfRange(HEADER,bytes.size))
    }
}
