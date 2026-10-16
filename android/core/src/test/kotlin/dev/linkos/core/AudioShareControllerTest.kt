package dev.linkos.core
import com.google.gson.JsonParser
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test

class AudioShareControllerTest {
    private class Socket:SecureConnection {override val serverPublicKey=ByteArray(32);val texts=mutableListOf<String>();val packets=mutableListOf<ByteArray>();override suspend fun receive()="";override fun send(text:String){texts+=text};override fun sendBinary(bytes:ByteArray){packets+=bytes};override fun close(){}}
    private val target=PairingTarget("电脑","a".repeat(64),"wss://localhost/linkos")
    private val pcm=byteArrayOf(0,1,0,2)
    private fun state(id:String,phase:String="ready")="""{"v":1,"type":"audio_state","id":"$id","phase":"$phase","detail":"测试"}"""
    @Test fun sharedContractVectorsAndPacket() {
        val v=JsonParser.parseString(javaClass.classLoader!!.getResource("audio-v1.json")!!.readText()).asJsonObject
        v.getAsJsonArray("vectors").forEach {r->val row=r.asJsonObject;assertEquals(row.get("valid").asBoolean,runCatching {AudioShareProtocol.parse(row.get("text").asString)}.isSuccess)}
        val bytes=v.get("packetVector").asString.chunked(2).map {it.toInt(16).toByte()}.toByteArray();val p=AudioShareProtocol.packet(bytes)
        assertArrayEquals(bytes,AudioShareProtocol.packet(p.id,p.sequence,p.pcm))
        assertTrue(runCatching {AudioShareProtocol.packet(bytes+byteArrayOf(0))}.isFailure)
    }
    @Test fun fourPacketWindowRejectsForgedAckAndResumes()=runBlocking {
        val socket=Socket();val c=AudioShareController({}, {_,_->});c.connected(target,socket);val id=c.prepare("computer");c.activate(id);c.frame(SessionFrame.Text(state(id)))
        repeat(4){assertTrue(c.media(id,pcm))};assertFalse(c.media(id,pcm));assertEquals(4,socket.packets.size)
        assertTrue(runCatching {c.frame(SessionFrame.Text(AudioShareProtocol.control("audio_ack",id,sequence=4)))}.isFailure)
        c.frame(SessionFrame.Text(AudioShareProtocol.control("audio_ack",id,sequence=2)));assertTrue(c.media(id,pcm));Unit
    }
    @Test fun receiverRejectsDirectionAndDuplicatesAndOldCallbacks()=runBlocking {
        val played=mutableListOf<String>();val closed=mutableListOf<String>();val socket=Socket();val c=AudioShareController({closed+=it},{id,_->played+=id});c.connected(target,socket)
        val id=c.prepare("phone");c.activate(id);c.frame(SessionFrame.Text(state(id)));c.frame(SessionFrame.Binary(AudioShareProtocol.packet(id,0,pcm)))
        assertEquals(listOf(id),played);assertTrue(runCatching {c.frame(SessionFrame.Binary(AudioShareProtocol.packet(id,0,pcm)))}.isFailure)
        c.stop();val next=c.prepare("phone");c.activate(next);c.frame(SessionFrame.Text(state(next)));c.fail(id,"旧回调");c.frame(SessionFrame.Binary(AudioShareProtocol.packet(id,1,pcm)));assertTrue(c.current(next));assertEquals(1,played.size)
        c.disconnected(Socket());assertTrue(c.current(next));c.disconnected(socket);assertFalse(c.state.value.active);assertEquals(listOf(id,next),closed);Unit
    }
    @Test fun timeoutAndBluetoothNeverCapture() {
        var now=0L;val closed=mutableListOf<String>();val c=AudioShareController({closed+=it},{_,_->},{now});val socket=Socket();c.connected(target,socket)
        val id=c.prepare("computer");now=10000;c.expire();assertEquals("consent",c.state.value.phase);assertTrue(socket.texts.isEmpty());c.activate(id);now+=10000;c.expire();assertEquals("failed",c.state.value.phase);assertEquals(listOf(id),closed)
        c.connected(target.copy(endpoint="rfcomm://server"),Socket());assertTrue(runCatching {c.prepare("phone")}.isFailure)
    }
}
