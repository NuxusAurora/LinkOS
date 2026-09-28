package dev.linkos.core
import com.google.gson.JsonParser
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class ChatControllerTest {
    @Test fun routingKeepsStrictEnvelopeAndBusinessValidation() {
        val id="a".repeat(32)
        for(text in listOf(
            "{\"type\":\"offer\",\"type\":\"chat\"}",
            "{\"type\":7}","{\"v\":1}","{\"type\":\"chat\"}{}",
            "{\"type\":\"chat\",\"padding\":\"${"a".repeat(4096)}\"}"
        )) assertTrue(runCatching {ChatProtocol.handles(SessionFrame.Text(text))}.isFailure)
        val invalidChat="{\"v\":1,\"type\":\"chat\",\"id\":\"$id\",\"text\":7}"
        assertTrue(ChatProtocol.handles(SessionFrame.Text(invalidChat)))
        assertTrue(runCatching {ChatProtocol.parse(invalidChat)}.isFailure)
        assertFalse(ChatProtocol.handles(SessionFrame.Binary(byteArrayOf(1))))
    }

    @Test fun chatAndFilesShareTheSessionWithNumericFileFields()=runTest {
        val chat=ChatController()
        val controls=mutableListOf<FileControl>();val chunks=mutableListOf<TransferProtocol.Chunk>()
        val files=object:SessionExtension {
            override fun connected(target:PairingTarget,connection:SecureConnection) {}
            override fun disconnected(connection:SecureConnection) {}
            override suspend fun frame(frame:SessionFrame) {when(frame) {
                is SessionFrame.Text -> controls+=TransferProtocol.parse(frame.value)
                is SessionFrame.Binary -> chunks+=TransferProtocol.decode(frame.value)
            }}
        }
        val replies=mutableListOf<String>()
        val socket=object:SecureConnection {
            override val serverPublicKey=byteArrayOf()
            override suspend fun receive()=error("unused")
            override fun send(text:String){replies+=text}
            override fun close(){}
        }
        val router=SessionRouter(listOf(ChatProtocol::handles to chat,{_:SessionFrame->true} to files))
        router.connected(PairingTarget("PC","a".repeat(64),"wss://127.0.0.1:53317/linkos"),socket)
        val id="b".repeat(32);val payload=byteArrayOf(1,2,3)
        router.frame(SessionFrame.Text(TransferProtocol.encode(FileControl("offer",id,name="test.txt",size=3,sha256="c".repeat(64)))))
        router.frame(SessionFrame.Text(ChatProtocol.encode(ChatControl(type="chat",id="d".repeat(32),text="interleaved chat"))))
        router.frame(SessionFrame.Binary(TransferProtocol.chunk(id,0,payload)))
        router.frame(SessionFrame.Text(TransferProtocol.encode(FileControl("ack",id,offset=3))))
        assertEquals(listOf("offer","ack"),controls.map {it.type})
        assertEquals(3L,controls[0].size);assertEquals(3L,controls[1].offset)
        assertArrayEquals(payload,chunks.single().payload)
        assertEquals("interleaved chat",chat.state.value.messages.single().text)
        assertEquals("chat_ack",ChatProtocol.parse(replies.single()).type)
    }

    @Test fun sharedContractAndDelivery()=runTest {
        val v=JsonParser.parseString(javaClass.classLoader!!.getResource("chat-v1.json")!!.readText()).asJsonObject["vectors"].asJsonObject
        v["valid"].asJsonArray.forEach {ChatProtocol.parse(it.asString)}
        v["invalid"].asJsonArray.forEach {assertTrue(runCatching {ChatProtocol.parse(it.asString)}.isFailure)}
        assertFalse(ChatProtocol.validText("中".repeat(683)))
        val sent=mutableListOf<String>()
        val socket=object:SecureConnection {override val serverPublicKey=byteArrayOf();override suspend fun receive()=error("unused");override fun send(text:String){sent+=text};override fun close(){}}
        var now=1000L;val chat=ChatController{now};assertTrue(runCatching {chat.send("hello")}.isFailure)
        chat.connected(PairingTarget("PC","id","wss://127.0.0.1:53317/linkos"),socket)
        val incoming=SessionFrame.Text(v["valid"].asJsonArray[0].asString)
        chat.frame(incoming);chat.frame(incoming);assertEquals(1,chat.state.value.messages.size);assertEquals(2,sent.size)
        chat.send("reply");val id=chat.state.value.messages.last().id
        chat.frame(SessionFrame.Text(ChatProtocol.encode(ChatControl(type="chat_ack",id=id))))
        assertEquals("delivered",chat.state.value.messages.last().status)
        chat.send("timeout");now+=30000;chat.expire();assertEquals("failed",chat.state.value.messages.last().status)
        chat.send("pending");chat.disconnected(socket);assertEquals("failed",chat.state.value.messages.last().status)
    }
}
