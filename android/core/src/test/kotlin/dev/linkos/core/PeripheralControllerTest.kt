package dev.linkos.core
import com.google.gson.JsonParser
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test
class PeripheralControllerTest {
    @Test fun albumThumbnailIsBoundedRequestScopedAndNeverChangesCaptureState()=runTest {
        val access=Access();val c=PeripheralController(access);val socket=Socket();c.connected(target,socket)
        val previous=c.state.value.detail
        val id="b".repeat(32);val entry="c".repeat(32)
        c.frame(request(id,"album_thumbnail",entry))
        val jpeg=byteArrayOf(255.toByte(),216.toByte(),255.toByte(),217.toByte())
        c.thumbnail(id,jpeg)
        assertEquals(1,socket.binary.size);assertArrayEquals(PeripheralProtocol.packet(1,id,0,0,jpeg),socket.binary.single())
        assertFalse(c.state.value.camera);assertFalse(c.state.value.microphone)
        assertEquals(previous,c.state.value.detail)
        assertTrue(runCatching{c.thumbnail(id,ByteArray(PeripheralProtocol.THUMBNAIL_BYTES+1))}.isFailure)
        c.frame(request("d".repeat(32),"stop",id));assertTrue(runCatching{c.thumbnail(id,jpeg)}.isFailure)
        assertEquals(1,socket.binary.size)
        c.disconnected(socket);assertTrue(runCatching{c.thumbnail(id,jpeg)}.isFailure)
    }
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
        vectors["validStarts"].asJsonArray.forEach {PeripheralProtocol.parseStart(it.asString)}
        vectors["invalidStarts"].asJsonArray.forEach {assertTrue(it.asString,runCatching {PeripheralProtocol.parseStart(it.asString)}.isFailure)}
        vectors["validAudioChoices"].asJsonArray.forEach {PeripheralProtocol.audioChoices(it.asString)}
        vectors["invalidAudioChoices"].asJsonArray.forEach {assertTrue(it.asString,runCatching {PeripheralProtocol.audioChoices(it.asString)}.isFailure)}
        vectors["validRequests"].asJsonArray.forEach {PeripheralProtocol.parse(it.asString)}
        vectors["invalidRequests"].asJsonArray.forEach {assertTrue(it.asString,runCatching {PeripheralProtocol.parse(it.asString)}.isFailure)}
        vectors["packets"].asJsonArray.forEach {val v=it.asJsonObject;val payload=v["payload"].asString.chunked(2).map {it.toInt(16).toByte()}.toByteArray();val actual=PeripheralProtocol.packet(v["kind"].asInt,v["id"].asString,v["sequence"].asInt,v["timeUs"].asLong,payload);assertEquals(v["hex"].asString,actual.joinToString("") {"%02x".format(it)})}
    }
    @Test fun connectionAnnouncesCapabilitiesWithoutStartingSensors() {
        val a=Access();val c=PeripheralController(a);val s=Socket();c.connected(target,s)
        assertTrue(s.text.single().contains("peripheral_hello"));assertTrue(a.requests.isEmpty());assertFalse(c.state.value.camera);assertFalse(c.state.value.microphone)
    }
    @Test fun audioChoicesAreBoundedBoundToPendingMicAndDiscardedOnDisconnect()=runTest {
        val a=Access();val c=PeripheralController(a);val s=Socket();c.connected(target,s)
        val id=c.startLocal("microphone")
        fun choices(request:String)="""{"v":1,"type":"peripheral_audio_choices","id":"$request","devices":[{"id":2,"name":"Virtual receiver"}]}"""
        c.frame(SessionFrame.Text(choices("a".repeat(32))));assertTrue(c.state.value.audioChoices.isEmpty())
        c.frame(SessionFrame.Text(choices(id)));assertFalse(c.active(id));assertTrue(c.state.value.requests.isEmpty());assertTrue(a.requests.isEmpty())
        c.renamed(target.serverId,"Renamed PC");assertEquals("Renamed PC",c.state.value.deviceName);assertEquals(1,c.state.value.audioChoices.size)
        c.frame(request(id,"microphone"));assertTrue(a.requests.isEmpty())
        assertTrue(runCatching {c.selectAudio(0)}.isFailure)
        val selected=c.selectAudio(2);assertTrue(s.text.last().contains("\"audio\":2"));assertTrue(c.state.value.audioChoices.isEmpty())
        c.frame(request(selected,"microphone"));assertTrue(a.requests.single().local)
        c.disconnected(s);assertTrue(c.state.value.audioChoices.isEmpty());c.connected(target,s);c.startLocal("microphone");assertFalse(s.text.last().contains("audio"))
        assertTrue(runCatching {PeripheralProtocol.audioChoices(choices(id).replace("\"id\":2","\"id\":-1"))}.isFailure)
        assertTrue(runCatching {PeripheralProtocol.audioChoices(choices(id).replace("\"name\":","\"extra\":0,\"name\":"))}.isFailure)
    }
    @Test fun phoneStartWaitsForExactReceiverEchoAndSharesTheOriginalController()=runTest {
        val access=Access();val c=PeripheralController(access);val socket=Socket();c.connected(target,socket)
        val id=c.startLocal("microphone")
        c.renamed(target.serverId,"Renamed PC");assertEquals("Renamed PC",c.state.value.deviceName);assertEquals(id,c.state.value.requests.single().id)
        assertEquals(id,PeripheralProtocol.parseStart(socket.text.last()).id)
        assertFalse(c.active(id));assertTrue(access.requests.isEmpty())
        c.media(id,2,byteArrayOf(1,2),0);assertTrue(socket.binary.isEmpty())
        c.frame(request(id,"microphone"));assertTrue(c.active(id));assertEquals(1,access.requests.size);assertTrue(access.requests.single().local)
        c.frame(request(id,"microphone"));assertEquals(1,access.requests.size)
        c.status(id,"streaming","started");assertTrue(c.state.value.microphone)
        c.disconnected(socket);assertFalse(c.state.value.microphone)
    }
    @Test fun cancelledExpiredAndRejectedPhoneStartsCannotRestartFromLateEchoes()=runTest {
        var time=1000L;val access=Access();val c=PeripheralController(access){time};val socket=Socket();c.connected(target,socket)
        val cancelled=c.startLocal("photo");c.finish(cancelled,"stopped","cancelled");c.frame(request(cancelled,"photo"));assertTrue(access.requests.isEmpty())
        val expired=c.startLocal("microphone");time+=16000;c.expire();c.frame(request(expired,"microphone"));assertTrue(access.requests.isEmpty())
        val rejected=c.startLocal("camera")
        c.frame(SessionFrame.Text("""{"v":1,"type":"peripheral_state","id":"$rejected","op":"camera","phase":"failed","detail":"missing component"}"""))
        c.frame(request(rejected,"camera"));assertTrue(access.requests.isEmpty());assertTrue(c.state.value.requests.isEmpty())
    }
    @Test fun dedupCancelAndLateFrameAreScoped()=runTest {
        val a=Access();val c=PeripheralController(a);val s=Socket();c.connected(target,s);val id="b".repeat(32)
        c.frame(request(id,"camera"));c.frame(request(id,"camera"));assertEquals(1,a.requests.size)
        c.status(id,"streaming","streaming");c.media(id,1,byteArrayOf(1,2),5);assertEquals(1,s.binary.size)
        c.frame(request("c".repeat(32),"stop",id));assertFalse(c.active(id));assertFalse(c.state.value.camera)
        c.media(id,1,byteArrayOf(1,2),6);assertEquals(1,s.binary.size);assertEquals("stop",a.requests.last().op)
    }
    @Test fun cameraFlipRequiresConfirmedTargetAndPreservesOriginalStream()=runTest {
        val a=Access();val c=PeripheralController(a);val s=Socket();c.connected(target,s)
        val camera="a".repeat(32);val flip="b".repeat(32)
        c.frame(request(flip,"camera",camera));assertTrue(a.requests.isEmpty())
        c.frame(request(camera,"camera"));c.frame(request("c".repeat(32),"camera",camera));assertEquals(1,a.requests.size)
        c.status(camera,"streaming","ready");c.media(camera,1,byteArrayOf(1),1)
        c.frame(request("d".repeat(32),"camera",camera));assertTrue(a.requests.last().cameraFlip)
        c.frame(request("e".repeat(32),"camera",camera));assertEquals(2,a.requests.size)
        c.finish("d".repeat(32),"completed","front");assertTrue(c.state.value.camera);assertTrue(c.active(camera))
        c.media(camera,1,byteArrayOf(2),2)
        assertEquals(1,java.nio.ByteBuffer.wrap(s.binary.last()).getInt(24))
        c.frame(request("f".repeat(32),"camera",camera));c.frame(request("0".repeat(32),"stop",camera))
        assertFalse(c.active("f".repeat(32)));assertFalse(c.state.value.camera)
        c.finish("f".repeat(32),"completed","late");assertFalse(c.state.value.camera)
    }
    @Test fun failedFlipAndWrongTargetNeverStopCameraOrMicrophone()=runTest {
        val a=Access();val c=PeripheralController(a);val s=Socket();c.connected(target,s)
        val camera="a".repeat(32);val mic="b".repeat(32);val flip="c".repeat(32)
        c.frame(request(camera,"camera"));c.frame(request(mic,"microphone"));c.status(camera,"streaming","ready");c.status(mic,"streaming","ready")
        c.frame(request(flip,"camera",mic));assertEquals(2,a.requests.size)
        c.frame(request("d".repeat(32),"camera",camera));c.finish("d".repeat(32),"failed","busy")
        assertTrue(c.state.value.camera);assertTrue(c.state.value.microphone)
        c.frame(request("e".repeat(32),"camera",camera));c.disconnected(s)
        assertTrue(c.state.value.requests.isEmpty());assertFalse(c.state.value.camera);assertFalse(c.state.value.microphone)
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
        assertFalse(PeripheralProtocol.listingFits(rows(32,"<".repeat(256))))
        assertTrue(PeripheralProtocol.listingFits(rows(1,"<".repeat(1024))))
        assertFalse(PeripheralProtocol.listingFits(rows(50,"<".repeat(1024))))
    }
    @Test fun oversizedDirectoryReplyIsRejectedBeforeTransportSend()=runTest {
        val c=PeripheralController(Access());val socket=Socket();c.connected(target,socket)
        val id="b".repeat(32);c.frame(request(id,"roots"))
        val rows=List(30){PeripheralEntry("a".repeat(32),"中文目录",true,0,"vnd.android.document/directory",0)}
        assertTrue("Full listing must obey the 4096-byte text transport",runCatching {c.listing(id,rows,30)}.isFailure)
        assertEquals("Oversized listing must not be emitted",1,socket.text.size)
    }
    @Test fun listingPagesPreserveEveryRootAndIncludeEnvelopeAndEscaping(){
        val rows=List(48){PeripheralEntry("%032x".format(it),"中文\"\\".repeat(100),true,0,"vnd.android.document/directory",0)}
        val received=mutableListOf<PeripheralEntry>();var offset=0;var pages=0
        do {
            val (page,next)=PeripheralProtocol.listingPage(rows,offset)
            assertTrue(page.isNotEmpty());assertTrue(page.size<=50)
            assertTrue(PeripheralProtocol.listingJson("a".repeat(32),page,next).toByteArray(Charsets.UTF_8).size<=4096)
            received+=page;pages++
            if(next==null)break
            assertTrue(next>offset);offset=next
        }while(true)
        assertTrue(pages>1);assertEquals(rows,received)
        assertTrue(PeripheralProtocol.listingPage(rows,48).first.isEmpty())
        val vectors=JsonParser.parseString(javaClass.classLoader!!.getResource("peripheral-v1.json")!!.readText()).asJsonObject["vectors"].asJsonObject
        vectors["listings"].asJsonArray.forEach {v->
            val j=v.asJsonObject;val body=JsonParser.parseString(j["value"].asString).asJsonObject
            val entries=com.google.gson.Gson().fromJson(body["entries"],Array<PeripheralEntry>::class.java).toList()
            assertEquals(j["accepted"].asBoolean,PeripheralProtocol.listingFits(entries))
        }
    }
}
