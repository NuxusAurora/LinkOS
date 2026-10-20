package dev.linkos.core

import java.nio.ByteBuffer

data class MirrorAudioPacket(val id:String,val binding:String,val generation:Int,val sequence:Int,val timeUs:Long,val pcm:ByteArray)
object MirrorAudioProtocol {
    const val HEADER=56;const val MAX_PCM=7680
    private val prefix=byteArrayOf(76,80,83,65,1,2,0,0)
    fun encode(p:MirrorAudioPacket):ByteArray {
        val id=ScreenMediaProtocol.hex(p.id);val binding=ScreenMediaProtocol.hex(p.binding)
        require(id.size==16 && binding.size==16 && p.generation>0 && p.sequence>=0 && p.timeUs in 0..ScreenMediaProtocol.MAX_TIME_US && p.pcm.size in 4..MAX_PCM && p.pcm.size%4==0)
        return ByteBuffer.allocate(HEADER+p.pcm.size).put(prefix).put(id).put(binding).putInt(p.generation).putInt(p.sequence).putLong(p.timeUs).put(p.pcm).array()
    }
    fun decode(bytes:ByteArray):MirrorAudioPacket {
        require(bytes.size in HEADER+4..HEADER+MAX_PCM && (bytes.size-HEADER)%4==0 && bytes.copyOfRange(0,8).contentEquals(prefix))
        val b=ByteBuffer.wrap(bytes);b.position(8)
        fun id()=ByteArray(16).also {b.get(it)}.joinToString(""){"%02x".format(it)}
        val id=id();val binding=id();val g=b.int;val s=b.int;val t=b.long;val data=ByteArray(b.remaining()).also {b.get(it)}
        return MirrorAudioPacket(id,binding,g,s,t,data).also {encode(it)}
    }
}
