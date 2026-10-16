package dev.linkos.core

import com.google.gson.JsonParser
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class ScreenControllerTest {
    private class Socket:SecureConnection {
        override val serverPublicKey=byteArrayOf();val texts=mutableListOf<String>();val frames=mutableListOf<ByteArray>()
        override suspend fun receive()=error("unused")
        override fun send(text:String){texts+=text}
        override fun sendBinary(bytes:ByteArray){frames+=bytes}
        override fun close(){}
    }
    private val target=PairingTarget("电脑","a".repeat(64),"wss://127.0.0.1:5/linkos")
    private fun state(id:String,phase:String)=SessionFrame.Text("""{"v":1,"type":"screen_state","id":"$id","phase":"$phase","detail":"状态"}""")
    @Test fun sharedVectors() {
        val j=JsonParser.parseString(javaClass.classLoader!!.getResource("screen-v1.json")!!.readText()).asJsonObject["vectors"].asJsonObject
        j["validControls"].asJsonArray.forEach {ScreenProtocol.parse(it.asString)}
        j["invalidControls"].asJsonArray.forEach {assertTrue(it.asString,runCatching {ScreenProtocol.parse(it.asString)}.isFailure)}
        j["packets"].asJsonArray.forEach {v->val p=v.asJsonObject;val payload=p["payload"].asString.chunked(2).map {it.toInt(16).toByte()}.toByteArray();val bytes=ScreenProtocol.packet(p["id"].asString,p["sequence"].asInt,p["timeUs"].asLong,p["width"].asInt,p["height"].asInt,payload);assertEquals(p["hex"].asString,bytes.joinToString("") {"%02x".format(it)})}
    }
    @Test fun consentAndOneFrameInFlightAreRequired()=runTest {
        val closed=mutableListOf<String>();val c=ScreenController({closed+=it});val socket=Socket();c.connected(target,socket)
        assertTrue(socket.texts.isEmpty());val id=c.prepare(target.serverId)
        assertFalse(c.media(id,byteArrayOf(1),1,1,1));assertTrue(socket.texts.isEmpty())
        c.activate(id);assertEquals("screen_start",ScreenProtocol.parse(socket.texts.single()).type)
        c.frame(state(id,"ready"));assertTrue(c.media(id,byteArrayOf(1),1,1,1));assertFalse(c.media(id,byteArrayOf(2),1,1,2))
        c.frame(SessionFrame.Text("""{"v":1,"type":"screen_ack","id":"$id","sequence":0}"""));assertEquals("streaming",c.state.value.phase)
        assertTrue(c.media(id,byteArrayOf(2),1,1,2));c.stop(id)
        assertFalse(c.media(id,byteArrayOf(3),1,1,3));assertEquals(listOf(id),closed)
        assertEquals("screen_stop",ScreenProtocol.parse(socket.texts.last()).type)
    }
    @Test fun lateConsentAndDisconnectCannotAffectReplacement() {
        val c=ScreenController({});val old=Socket();c.connected(target,old);val id=c.prepare(target.serverId)
        val current=Socket();c.connected(target,current);c.disconnected(old)
        assertTrue(runCatching {c.activate(id)}.isFailure);assertTrue(current.texts.isEmpty());assertEquals(target.serverId,c.state.value.peer)
        val next=c.prepare(target.serverId);c.stop(id);assertTrue(c.current(next));c.stop(next)
        c.connected(target.copy(endpoint="bt://02:03:04:05:06:07/linkos"),current)
        assertTrue(runCatching {c.prepare(target.serverId)}.isFailure)
    }
    @Test fun remoteStopAndTimeoutClearCapture()=runTest {
        var time=0L;val closed=mutableListOf<String>();val c=ScreenController({closed+=it},{time});val socket=Socket();c.connected(target,socket)
        val id=c.prepare(target.serverId);c.activate(id);c.frame(state(id,"stopped"));assertEquals(listOf(id),closed)
        val next=c.prepare(target.serverId);c.activate(next);time=10001;c.expire();assertEquals("failed",c.state.value.phase);assertEquals(listOf(id,next),closed)
        c.frame(state(id,"ready"));assertEquals("failed",c.state.value.phase)
    }
    @Test fun invalidDimensionsAndOversizeNeverReachSocket() {
        assertTrue(runCatching {ScreenProtocol.packet("a".repeat(32),0,1,721,721,byteArrayOf(1))}.isFailure)
        assertTrue(runCatching {ScreenProtocol.packet("a".repeat(32),0,1,1,1,ByteArray(64001))}.isFailure)
        assertTrue(runCatching {ScreenProtocol.packet("a".repeat(32),-1,1,1,1,byteArrayOf(1))}.isFailure)
    }
}
