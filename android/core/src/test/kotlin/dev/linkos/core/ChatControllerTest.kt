package dev.linkos.core
import com.google.gson.JsonParser
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class ChatControllerTest {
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
