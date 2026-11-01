package dev.linkos.core
import com.google.gson.JsonParser
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import java.nio.ByteBuffer

class ReverseDesktopControllerTest {
    private class Socket(override val reverseDesktopV1:Boolean=true,override val androidPeerV1:Boolean=false,override val reverseDesktopHdV1:Boolean=false):SecureConnection {
        override val serverPublicKey=ByteArray(32);val sent=mutableListOf<String>();override suspend fun receive()="";override fun send(text:String){sent+=text};override fun close(){}
    }
    private val target=PairingTarget("电脑","a".repeat(64),"wss://127.0.0.1:53317/linkos")
    private fun state(id:String,phase:String="ready")=SessionFrame.Text("""{"v":1,"type":"desktop_state","id":"$id","phase":"$phase","detail":"测试","mode":"phone","selected":"${"b".repeat(32)}","windows":"[]","view":"2"}""")
    private fun frame(id:String,sequence:Int=1,view:Int=2):SessionFrame.Binary {val b=ByteBuffer.allocate(52);b.put("LRD1".toByteArray()).put(id.toByteArray()).putInt(sequence).putInt(view).putShort(2).putShort(2).put(byteArrayOf(-1,-40,-1,-39));return SessionFrame.Binary(b.array())}
    @Test fun sharedContractVectors(){
        val root=JsonParser.parseString(javaClass.classLoader!!.getResource("reverse-desktop-v1.json")!!.readText()).asJsonObject
        root.getAsJsonArray("vectors").forEach{val row=it.asJsonObject;assertEquals(row.get("text").asString,row.get("valid").asBoolean,runCatching{ReverseDesktopProtocol.validateOutbound(row.get("text").asString)}.isSuccess)}
    }
    @Test fun oldPeersBluetoothAndAndroidPeersCannotStart(){for(socket in listOf(Socket(false),Socket(true,true))){val c=ReverseDesktopController();c.connected(target,socket);assertTrue(runCatching{c.start()}.isFailure);assertTrue(socket.sent.isEmpty())};val c=ReverseDesktopController();val s=Socket();c.connected(target.copy(endpoint="bt://test"),s);assertTrue(runCatching{c.start()}.isFailure)}
    @Test fun frameAckInputAndStaleLeaseCannotRevive()=runBlocking{
        val c=ReverseDesktopController();val s=Socket();c.connected(target,s);c.start();val first=c.state.value.id
        c.frame(state(first));c.frame(frame(first));assertTrue(c.state.value.canInput);assertTrue(s.sent.last().contains("desktop_ack"))
        c.click(5000,5000,"left",2);assertTrue(s.sent.last().contains("desktop_click"))
        assertTrue(runCatching{c.click(0,0,"left",1)}.isFailure)
        c.stop();assertEquals("stopping",c.state.value.phase);assertTrue(runCatching{c.start()}.isFailure)
        c.frame(state(first));assertEquals("A late ready cannot revive a stopping lease","stopping",c.state.value.phase)
        c.frame(state(first,"stopped"));c.start();val next=c.state.value.id;assertNotEquals(first,next);c.frame(state(first));c.frame(frame(first,2));assertFalse(c.state.value.canInput)
        c.frame(state(next));c.frame(frame(next));c.disconnected(Socket());assertTrue(c.state.value.active);c.disconnected(s);assertFalse(c.state.value.active);assertNull(c.state.value.frame)
    }
    @Test fun timeoutAndModeClearInputAndDoNotAutoRestart()=runBlocking{
        var time=0L;val c=ReverseDesktopController{time};val s=Socket();c.connected(target,s);c.start();val id=c.state.value.id;c.frame(state(id));c.frame(frame(id))
        c.mode("traditional");assertNull(c.state.value.frame);assertTrue(runCatching{c.text("abc")}.isFailure)
        c.frame(frame(id,2));assertNull("An in-flight frame cannot end a pending mode switch",c.state.value.frame)
        time=6000;c.expire();assertFalse(c.state.value.active);assertTrue(s.sent.last().contains("desktop_stop"));c.frame(frame(id,2));assertNull(c.state.value.frame)
    }
    @Test fun boundsDuplicatesAndWrongTypesAreRejected(){
        assertTrue(runCatching{ReverseDesktopProtocol.windows("""[{"token":"${"a".repeat(32)}","title":"x","title":"y"}]""")}.isFailure)
        for(bytes in listOf(ByteArray(60049),frame("a".repeat(32)).value.also{it[44]=0x7f})){assertTrue(runCatching{ReverseDesktopProtocol.frame(bytes)}.isFailure)}
    }
    @Test fun missingStopAcknowledgementRequiresReconnect(){
        var time=0L;val c=ReverseDesktopController{time};val s=Socket();c.connected(target,s);c.start();c.stop();time=6000;c.expire()
        assertEquals("failed",c.state.value.phase);assertFalse(c.state.value.supported);assertTrue(runCatching{c.start()}.isFailure)
    }
    private fun chunk(id:String,total:Int,offset:Int,count:Int,sequence:Int=1,view:Int=2):SessionFrame.Binary{
        val b=ByteBuffer.allocate(56+count);b.put("LRD2".toByteArray()).put(id.toByteArray()).putInt(sequence).putInt(view).putShort(1920).putShort(1200).putInt(total).putInt(offset)
        repeat(count){i->b.put(when(offset+i){0,total-2->(-1).toByte();1->(-40).toByte();total-1->(-39).toByte();else->0})};return SessionFrame.Binary(b.array())
    }
    @Test fun negotiatedHdReassemblesOneBoundedImageAndAcknowledgesOnlyCompletion()=runBlocking{
        val c=ReverseDesktopController();val s=Socket(reverseDesktopHdV1=true);c.connected(target,s);c.start();val id=c.state.value.id;c.frame(state(id));val before=s.sent.size
        c.frame(chunk(id,90000,0,60000));assertNull(c.state.value.frame);assertEquals(before,s.sent.size)
        c.frame(chunk(id,90000,60000,30000));assertEquals(1920,c.state.value.frame?.width);assertEquals(90000,c.state.value.frame?.jpeg?.size);assertTrue(s.sent.last().contains("desktop_ack"))
        c.frame(chunk(id,90000,0,60000,2));c.mode("traditional");c.frame(chunk(id,90000,60000,30000,2));assertNull("An old HD frame drains without painting a pending mode",c.state.value.frame)
        c.stop();assertNull(c.state.value.frame)
    }
    @Test fun hdRejectsUnnegotiatedReorderedMixedAndOversizedChunks(){
        val id="a".repeat(32)
        assertTrue(runCatching{DesktopFrameAssembler().accept(chunk(id,90000,0,60000).value,false)}.isFailure)
        assertTrue(runCatching{DesktopFrameAssembler().accept(chunk(id,90000,60000,30000).value,true)}.isFailure)
        assertTrue(runCatching{DesktopFrameAssembler().accept(chunk(id,768001,0,1).value,true)}.isFailure)
        val a=DesktopFrameAssembler();a.accept(chunk(id,90000,0,60000).value,true)
        assertTrue(runCatching{a.accept(chunk(id,90000,60000,30000,view=3).value,true)}.isFailure)
        a.reset();assertTrue(runCatching{a.accept(chunk(id,90000,60000,30000).value,true)}.isFailure)
    }
}
