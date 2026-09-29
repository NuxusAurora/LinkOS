package dev.linkos.core
import com.google.gson.JsonParser
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
class PeripheralControllerTest {
    private class Socket:SecureConnection{
        override val serverPublicKey=byteArrayOf();val text=mutableListOf<String>();val binary=mutableListOf<ByteArray>()
        override suspend fun receive()=error("unused");override fun send(text:String){this.text+=text};override fun sendBinary(bytes:ByteArray){binary+=bytes};override fun close(){}
    }
    private class Access:PeripheralAccess{val requests=mutableListOf<PeripheralRequest>();var closed=0;override fun request(request:PeripheralRequest){requests+=request};override fun close(){closed++}}
    private val target=PairingTarget("PC","a".repeat(64),"wss://127.0.0.1:5/linkos")
    private fun request(id:String,op:String,entry:String="")=SessionFrame.Text("""{"v":1,"type":"peripheral_request","id":"$id","op":"$op","entry":"$entry"}""")
    @Test fun sharedProtocolVectors(){
        val j=JsonParser.parseString(javaClass.classLoader!!.getResource("peripheral-v1.json")!!.readText()).asJsonObject
        val vectors=j["vectors"].asJsonObject
        vectors["validRequests"].asJsonArray.forEach {PeripheralProtocol.parse(it.asString)}
        vectors["invalidRequests"].asJsonArray.forEach {assertTrue(it.asString,runCatching {PeripheralProtocol.parse(it.asString)}.isFailure)}
        vectors["packets"].asJsonArray.forEach {val v=it.asJsonObject;val payload=v["payload"].asString.chunked(2).map {it.toInt(16).toByte()}.toByteArray();val actual=PeripheralProtocol.packet(v["kind"].asInt,v["id"].asString,v["sequence"].asInt,v["timeUs"].asLong,payload);assertEquals(v["hex"].asString,actual.joinToString("") {"%02x".format(it)})}
    }
    @Test fun connectionAnnouncesCapabilitiesWithoutStartingSensors() {
        val a=Access();val c=PeripheralController(a);val s=Socket();c.connected(target,s)
        assertTrue(s.text.single().contains("peripheral_hello"));assertTrue(a.requests.isEmpty());assertFalse(c.state.value.camera);assertFalse(c.state.value.microphone)
    }
    @Test fun dedupCancelAndLateFrameAreScoped()=runTest {
        val a=Access();val c=PeripheralController(a);val s=Socket();c.connected(target,s);val id="b".repeat(32)
        c.frame(request(id,"camera"));c.frame(request(id,"camera"));assertEquals(1,a.requests.size)
        c.status(id,"streaming","streaming");c.media(id,1,byteArrayOf(1,2),5);assertEquals(1,s.binary.size)
        c.frame(request("c".repeat(32),"stop",id));assertFalse(c.active(id));assertFalse(c.state.value.camera)
        c.media(id,1,byteArrayOf(1,2),6);assertEquals(1,s.binary.size);assertEquals("stop",a.requests.last().op)
    }
    @Test fun reconnectDiscardsCapabilitiesAndOldDisconnectCannotCloseNewConnection()=runTest {
        val a=Access();val c=PeripheralController(a);val old=Socket();c.connected(target,old);c.frame(request("d".repeat(32),"photo"));val current=Socket();c.connected(target,current)
        assertTrue(c.state.value.requests.isEmpty());val closes=a.closed;c.disconnected(old);assertEquals(closes,a.closed);assertEquals(target.serverId,c.state.value.connectedId)
        assertTrue(runCatching {c.delivery("d".repeat(32),"e".repeat(32))}.isFailure)
        c.disconnected(current);assertNull(c.state.value.connectedId);assertEquals(closes+1,a.closed)
    }
    @Test fun invalidAudioAndOversizeFramesAreRejected(){
        assertTrue(runCatching {PeripheralProtocol.packet(2,"0".repeat(32),0,1,byteArrayOf(1))}.isFailure)
        assertTrue(runCatching {PeripheralProtocol.packet(1,"0".repeat(32),0,1,ByteArray(64001))}.isFailure)
        assertTrue(runCatching {PeripheralProtocol.packet(3,"0".repeat(32),0,1,byteArrayOf(1,2))}.isFailure)
    }
    @Test fun listingBudgetIncludesJsonEscapingAndRootLabelsStayWithinFrame(){
        fun rows(count:Int,name:String)=List(count){PeripheralEntry("a".repeat(32),name,true,0,"vnd.android.document/directory",0)}
        assertTrue(PeripheralProtocol.listingFits(rows(32,"<".repeat(256))))
        assertTrue(PeripheralProtocol.listingFits(rows(1,"<".repeat(1024))))
        assertFalse(PeripheralProtocol.listingFits(rows(50,"<".repeat(1024))))
    }
}
