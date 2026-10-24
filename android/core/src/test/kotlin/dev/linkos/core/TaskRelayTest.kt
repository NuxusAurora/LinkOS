package dev.linkos.core

import com.google.gson.JsonParser
import org.junit.Assert.*
import org.junit.Test
import kotlinx.coroutines.test.runTest

class TaskRelayTest {
    @Test fun sharedUrlContract(){
        val v=JsonParser.parseString(javaClass.classLoader!!.getResource("task-relay-v1.json")!!.readText()).asJsonObject
        v["valid_urls"].asJsonArray.forEach {assertEquals(it.asString,TaskRelay.url(it.asString))}
        v["invalid_urls"].asJsonArray.forEach {assertNull(it.asString,TaskRelay.url(it.asString))}
        assertEquals("https://example.com/a",TaskRelay.sharedUrl("报告标题\nhttps://example.com/a"))
        assertNull(TaskRelay.sharedUrl("https://a.example\nhttps://b.example"))
        assertNull(TaskRelay.sharedUrl("标题\n副标题\nhttps://example.com"))
        assertNull(TaskRelay.url("https://example.com/"+"x".repeat(2048)))
        assertTrue(TaskRelay.file("Report.PDF"));assertTrue(TaskRelay.file("photo.heic"));assertFalse(TaskRelay.file("report.pdf.exe"))
    }
    @Test fun sendsAreBoundToTheExpectedAuthenticatedPeer()=runTest {
        val sent=mutableListOf<String>();val socket=object:SecureConnection {override val serverPublicKey=byteArrayOf();override suspend fun receive()=error("unused");override fun send(text:String){sent+=text};override fun close(){}}
        val chat=ChatController();val target=PairingTarget("PC","a".repeat(64),"wss://127.0.0.1:53317/linkos")
        chat.connected(target,socket);assertTrue(runCatching {chat.sendTo("wrong","https://example.com")}.isFailure);assertTrue(sent.isEmpty())
        val id=chat.sendTo(target.serverId,"https://example.com");assertEquals("sending",chat.state.value.messages.single().status)
        chat.frame(SessionFrame.Text(ChatProtocol.encode(ChatControl(type="chat_ack",id=id))));assertEquals("delivered",chat.state.value.messages.single().status)
        chat.disconnected(socket);assertTrue(runCatching {chat.sendTo(target.serverId,"https://example.com")}.isFailure)
        val files=TransferController(ReceiveDestination{error("unused")},this)
        files.connected(target,socket)
        try{assertTrue(runCatching {files.sendTo("wrong",object:SelectedFile {override val name="a.pdf";override fun open()=error("must not open")})}.isFailure);assertFalse(files.state.value.active)}finally{files.disconnected(socket)}
    }
}
