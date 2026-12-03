package dev.linkos.core

import java.util.concurrent.ConcurrentHashMap

/** Volatile routes learned on authenticated mesh links. Never used for private device authorizations. */
internal class MeshGroupRoutes(private val clock:()->Long) {
    data class Route(val peer:TrustedComputer,val via:String,val remaining:Int,val role:Int,val at:Long,val learnedAt:Long)
    private val routes=ConcurrentHashMap<String,Route>()
    fun route(id:String)=routes[id]?.takeIf { clock()-it.at<20_000 }
    fun members()=routes.keys.filter { route(it)?.role in 1..2 }.toSet()
    fun removeLink(id:String){routes.entries.removeIf { it.value.via==id }}
    fun clear()=routes.clear()

    fun learn(frame:MeshRelayFrame,ingress:String):Boolean {
        val body=frame.payload
        if(body.size !in 5..360 || body[0]!=20.toByte())return false
        val role=body[1].toInt()
        val keySize=body[2].toInt() and 255
        if(role !in 0..2 || keySize !in 64..128 || 3+keySize>=body.size)return false
        if(frame.hops==8 && frame.source!=ingress || frame.hops<8 && route(ingress)?.via!=ingress)return false
        val key=body.copyOfRange(3,3+keySize)
        if(PairingProtocol.fingerprint(key)!=frame.source)return false
        val name=body.copyOfRange(3+keySize,body.size).toString(Charsets.UTF_8)
        if(!PairingProtocol.validName(name))return false
        val now=clock()
        routes.entries.removeIf { now-it.value.at>=20_000 }
        val old=route(frame.source)
        if(old==null && routes.size>=64 || old!=null && old.via!=ingress && old.remaining>frame.hops && now-old.at<8_000)return false
        routes[frame.source]=Route(TrustedComputer(frame.source,name,PairingProtocol.b64(key),"",0),
            ingress,frame.hops,role,now,old?.takeIf { it.via==ingress && it.role==role }?.learnedAt ?: now)
        return true
    }

    companion object {
        fun beacon(key:ByteArray,name:String,participant:Boolean)=byteArrayOf(20,if(participant) 1 else 0,key.size.toByte())+key+name.toByteArray()
    }
}
