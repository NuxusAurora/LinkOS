package dev.linkos.core

import com.google.gson.JsonObject
import com.google.gson.Strictness
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import kotlinx.coroutines.*
import java.io.StringReader

data class MeshAudioPresence(val mode:String, val sink:String, val name:String, val platform:String)

/** Each source owns one bounded PCM window on a dedicated authenticated socket. */
class MeshAudioChannel(private val scope:CoroutineScope, private val self:()->String,
                       private val presence:()->MeshAudioPresence,
                       private val changed:(String,MeshAudioPresence?)->Unit,
                       private val play:(String,ByteArray)->Unit,
                       private val stalled:(String)->Unit) {
    private class Link(val socket:SecureConnection) {
        var presence:MeshAudioPresence?=null
        var next=0
        var acknowledged=-1
        var received=-1
        var lastProgress=0L
    }
    private val links=mutableMapOf<String,Link>()
    private val streamId="0".repeat(32)

    fun accept(peer:String,socket:SecureConnection) {
        val entry=Link(socket)
        links.put(peer,entry)?.let { it.socket.close(); changed(peer,null) }
        scope.launch {
            try {
                sendState(entry)
                while(links[peer]===entry) {
                    when(val frame=socket.receiveFrame()) {
                        is SessionFrame.Text -> control(peer,entry,frame.value)
                        is SessionFrame.Binary -> receive(peer,entry,frame.value)
                    }
                }
            } catch(e:CancellationException){throw e}
            catch(_:Exception){ /* The loss is scoped to this audio peer. */ }
            finally {
                if(links[peer]===entry){links.remove(peer);changed(peer,null)}
                socket.close()
            }
        }
    }

    private fun control(peer:String,entry:Link,text:String) {
        require(text.length<=1024)
        val fields=mutableMapOf<String,String>()
        JsonReader(StringReader(text)).use { reader ->
            reader.strictness=Strictness.STRICT
            reader.beginObject()
            while(reader.hasNext()) {
                val key=reader.nextName()
                require(key !in fields && fields.size<6)
                require(reader.peek()==if(key in setOf("v","sequence"))JsonToken.NUMBER else JsonToken.STRING)
                fields[key]=reader.nextString()
            }
            reader.endObject()
            require(reader.peek()==JsonToken.END_DOCUMENT)
        }
        require(fields["v"]=="1")
        when(fields["type"]){
            "mesh_audio_state" -> {
                require(fields.keys==setOf("v","type","mode","sink","name","platform"))
                val next=MeshAudioPresence(fields.getValue("mode"),fields.getValue("sink"),fields.getValue("name"),fields.getValue("platform"))
                require(PairingProtocol.validName(next.name) && next.platform in setOf("phone","computer"))
                require(when(next.mode) {
                    "off" -> next.sink.isEmpty()
                    "sink" -> next.sink==peer
                    "source" -> PairingProtocol.validId(next.sink) && next.sink!=peer
                    else -> false
                })
                if(next!=entry.presence){
                    if(next.mode!=entry.presence?.mode || next.sink!=entry.presence?.sink)entry.received=-1
                    entry.presence=next
                    changed(peer,next)
                }
            }
            "mesh_audio_ack" -> {
                require(fields.keys==setOf("v","type","id","sequence") && fields["id"]==streamId)
                val sequence=fields.getValue("sequence").toInt()
                if(sequence in (entry.acknowledged+1) until entry.next){
                    entry.acknowledged=sequence
                    entry.lastProgress=now()
                }
            }
            else -> error("不支持的组网耳机消息")
        }
    }

    private fun receive(peer:String,entry:Link,bytes:ByteArray){
        val remote=entry.presence
        val local=presence()
        if(local.mode!="sink" || remote?.mode!="source" || remote.sink!=self())return
        val packet=AudioShareProtocol.packet(bytes)
        require(packet.id==streamId && packet.sequence==entry.received+1)
        entry.received=packet.sequence
        play(peer,packet.pcm)
        entry.socket.send(JsonObject().apply {
            addProperty("v",1);addProperty("type","mesh_audio_ack");addProperty("id",streamId)
            addProperty("sequence",packet.sequence)
        }.toString())
    }

    private fun sendState(entry:Link){
        val local=presence()
        entry.socket.send(JsonObject().apply {
            addProperty("v",1);addProperty("type","mesh_audio_state");addProperty("mode",local.mode)
            addProperty("sink",local.sink);addProperty("name",local.name);addProperty("platform",local.platform)
        }.toString())
    }

    fun announce(resetWindow:Boolean=true){
        links.values.toList().forEach { entry ->
            if(resetWindow){entry.next=0;entry.acknowledged=-1}
            runCatching { sendState(entry) }.onFailure { entry.socket.close() }
        }
    }

    fun sendPcm(target:String,pcm:ByteArray){
        val entry=links[target] ?: return
        if(entry.presence?.mode!="sink")return
        if(entry.next-entry.acknowledged>4){
            if(now()-entry.lastProgress>=3000)stalled(target)
            return
        }
        try {
            if(entry.next==entry.acknowledged+1)entry.lastProgress=now()
            entry.socket.sendBinary(AudioShareProtocol.packet(streamId,entry.next,pcm))
            entry.next++
        } catch(_:Exception){ entry.socket.close();stalled(target) }
    }
    private fun now()=System.nanoTime()/1_000_000
}
