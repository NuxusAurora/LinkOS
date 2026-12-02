package dev.linkos.app.audio

import android.app.Activity
import android.app.Application
import android.content.Intent
import dev.linkos.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.*

data class MeshAudioMember(val id:String,val name:String,val volume:Int,val local:Boolean)
data class MeshAudioState(val enabled:Boolean=false,val sinkId:String?=null,val sources:List<MeshAudioMember> = emptyList(),
                         val peers:Map<String,String> = emptyMap(),val sinks:Set<String> = emptySet(),val detail:String="",val ready:Boolean=false)

/** Coordinates explicit local consent, peer lifecycle and the single selected physical endpoint. */
class MeshAudioController(private val app:Application,private val scope:CoroutineScope,
                          private val identity:()->String?,private val name:()->String,private val stopLegacy:()->Unit){
    private val prefs=app.getSharedPreferences("group-audio-levels",0)
    private val output=AndroidAudioSink(app)
    private val capture=AndroidAudioSource(app)
    private val peers=linkedMapOf<String,MeshAudioPresence>()
    private var fingerprint:String?=null
    private var selected:String?=null
    private var session:String?=null
    private var ready=false
    private var headphoneLevel:Int?=null
    private var awaitingConsent=false
    private var detail=""
    private var outgoing:Channel<ByteArray>?=null
    private val mutable=MutableStateFlow(MeshAudioState())
    val state=mutable.asStateFlow()
    private val channel=MeshAudioChannel(scope,::localId,::presence,::peerChanged,
        {peer,pcm->output.offer(peer,pcm)}, {peer->if(selected==peer)end("声音传输超时")})

    init { publish() }

    fun localId()=fingerprint ?: "local"
    fun supports(id:String)=if(id==localId())peers.isNotEmpty() else id in peers
    fun accept(peer:String,socket:SecureConnection){
        if(fingerprint==null)fingerprint=identity()
        if(fingerprint==null){socket.close();return}
        channel.accept(peer,socket)
    }
    fun renamed(){publish();channel.announce(resetWindow=false)}
    private fun gain(peer:String)=prefs.getInt(if(peer==localId())"local" else peer,100)
    private fun presence()=MeshAudioPresence(when { !ready->"off";selected==localId()->"sink";else->"source" },
        if(ready)selected.orEmpty() else "",name(),"phone")
    private fun participating(row:MeshAudioPresence?)=row?.mode=="source" && row.sink==localId() && ready && selected==localId()
    private fun peerChanged(id:String,row:MeshAudioPresence?){
        val wasSource=participating(peers[id])
        if(row==null)peers.remove(id) else peers[id]=row
        if(selected==id && row?.mode!="sink"){end("耳机设备已停止共享");return}
        if(wasSource && !participating(row))output.remove(id)
        if(!wasSource && participating(row))output.attach(id,gain(id))
        publish()
    }
    private fun publish(){
        val own=localId()
        val members=mutableListOf(MeshAudioMember(own,name(),headphoneLevel ?: gain(own),true))
        peers.forEach { (id,row)->if(participating(row))members+=MeshAudioMember(id,row.name,gain(id),false) }
        mutable.value=MeshAudioState(session!=null,selected,members,peers.mapValues { it.value.name },
            peers.filterValues { it.mode=="sink" }.keys.toSet(),detail,ready)
    }

    fun start(sinkId:String,headphoneId:Int=-1){
        check(session==null && supports(sinkId)){"设备已断开或正在共享"}
        val here=sinkId==localId()
        if(here)check(AudioShareService.headphones(app).any { it.id==headphoneId }){"请先连接耳机"}
        else check(peers[sinkId]?.mode=="sink"){"对端尚未开启耳机"}
        stopLegacy()
        val token=AudioShareProtocol.newId()
        selected=sinkId;session=token;detail=if(here)"正在连接耳机" else "等待系统授权"
        try {
            if(here){
                output.start(headphoneId,{
                    if(session==token){
                        ready=true;detail=""
                        headphoneLevel=runCatching { output.localVolume() }.getOrNull()
                        peers.forEach { (id,row)->if(participating(row))output.attach(id,gain(id)) }
                        publish();channel.announce()
                    }
                },{reason->if(session==token)end(reason)})
            }else{
                awaitingConsent=true
                app.startActivity(AudioShareConsentActivity.meshIntent(app,token,sinkId).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            publish()
        }catch(e:Exception){end(e.message.orEmpty());throw e}
    }

    fun capturePending(token:String,sinkId:String)=awaitingConsent && session==token && selected==sinkId && peers[sinkId]?.mode=="sink"
    fun captureResult(token:String,sinkId:String,resultCode:Int,data:Intent?){
        if(!capturePending(token,sinkId))return
        awaitingConsent=false
        if(resultCode!=Activity.RESULT_OK || data==null){end("已取消共享");return}
        val queue=Channel<ByteArray>(4,BufferOverflow.DROP_OLDEST)
        outgoing=queue
        scope.launch {for(pcm in queue)if(session==token && ready)channel.sendPcm(sinkId,scale(pcm,gain(localId())))}
        try{
            capture.start(data,{queue.trySend(it)},{
                if(session==token){ready=true;detail="";publish();channel.announce()}
            },{reason->if(session==token)end(reason)})
        }catch(e:Exception){end(e.message?:"无法开始采集")}
    }

    fun volume(id:String,value:Int){
        require(value in 0..100)
        if(id!=localId() && state.value.sources.none{it.id==id})return
        val applied=if(id==localId() && ready && selected==id)output.localVolume(value) else value
        if(id!=localId())output.volume(id,applied)
        if(id==localId() && ready && selected==id)headphoneLevel=applied
        else prefs.edit().putInt(if(id==localId())"local" else id,applied).apply()
        publish()
    }

    fun stop()=end("")
    private fun end(reason:String){
        val active=session!=null
        selected=null;session=null;awaitingConsent=false;ready=false;headphoneLevel=null;detail=reason
        outgoing?.cancel();outgoing=null
        capture.stop();output.stop()
        publish()
        if(active)channel.announce()
    }

    private fun scale(bytes:ByteArray,level:Int):ByteArray{
        if(level==100)return bytes
        for(i in bytes.indices step 2){
            val sample=(((bytes[i].toInt() and 255) or (bytes[i+1].toInt() shl 8)).toShort().toInt()*level)/100
            bytes[i]=sample.toByte();bytes[i+1]=(sample shr 8).toByte()
        }
        return bytes
    }
}
