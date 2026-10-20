package dev.linkos.core

import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class MediaTransferTest {
    private class Connection(override val contentV1:Boolean=true):SecureConnection {
        override val serverPublicKey=byteArrayOf()
        val sent=Channel<SessionFrame>(8)
        override suspend fun receive()=error("unused")
        override fun send(text:String){check(sent.trySend(SessionFrame.Text(text)).isSuccess)}
        override fun sendBinary(bytes:ByteArray){check(sent.trySend(SessionFrame.Binary(bytes)).isSuccess)}
        override fun close(){}
    }
    @Test fun contentAndOrdinaryTransfersShareBoundedTransportAndCommitBeforeComplete()=runBlocking {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
        val bytes=ByteArray(150000){(it%251).toByte()};var saved:ByteArray?=null;var purpose=""
        val destination=object:ReceiveDestination {
            override fun create(name:String):PendingFile=error("use typed offer")
            override fun create(offer:FileControl):PendingFile {
                purpose=offer.content?.purpose?:"ordinary"
                return object:PendingFile {override val stream=ByteArrayOutputStream();override fun commit():String{saved=stream.toByteArray();return "native clipboard"};override fun abort(){}}
            }
        }
        val sender=TransferController(destination,scope);val receiver=TransferController(destination,scope)
        val a=Connection();val b=Connection();var released=false
        try {
            sender.connected(PairingTarget("PC","a".repeat(64),""),a);receiver.connected(PairingTarget("Phone","b".repeat(64),""),b)
            scope.launch{for(f in a.sent)receiver.frame(f)};scope.launch{for(f in b.sent)sender.frame(f)}
            sender.send(object:SelectedFile {override val name="媒体.mp4";override val content=FileContent("clipboard","video/mp4");override fun open()=ByteArrayInputStream(bytes);override fun release(){released=true}})
            withTimeout(5000){sender.state.first{it.phase=="completed"}}
            assertEquals("clipboard",purpose);assertArrayEquals(bytes,saved)
            withTimeout(2000){while(!released)delay(10)}
        } finally{sender.disconnected(a);receiver.disconnected(b);scope.cancel()}
    }
    @Test fun legacyAndStaleMediaSourcesReleaseWithoutSendingOffers()=runBlocking {
        for(legacy in listOf(false,true)){
            val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default);val socket=Connection(!legacy)
            val transfer=TransferController(ReceiveDestination{error("unused")},scope);var released=false
            try {
                transfer.connected(PairingTarget("PC","a".repeat(64),""),socket)
                transfer.send(object:SelectedFile {override val name="x.png";override val content=FileContent("clipboard","image/png");override fun valid()=legacy;override fun open()=ByteArrayInputStream(byteArrayOf(1));override fun release(){released=true}})
                withTimeout(3000){transfer.state.first{it.phase=="failed"}}
                withTimeout(1000){while(!released)delay(10)}
                assertTrue(socket.sent.tryReceive().isFailure)
            }finally{transfer.disconnected(socket);scope.cancel()}
        }
    }
    @Test fun strictContentVectorsMatchSharedContract(){
        val vectors=com.google.gson.JsonParser.parseString(javaClass.classLoader!!.getResource("transfer-v1.json")!!.readText()).asJsonObject["media_vectors"].asJsonObject
        for(v in vectors["valid"].asJsonArray)assertNotNull(TransferProtocol.parse(v.asString))
        for(v in vectors["invalid"].asJsonArray)assertTrue("${v.asString}",runCatching{TransferProtocol.parse(v.asString)}.isFailure)
        val ordinary=FileControl("offer","a".repeat(32),name="file.txt",sha256="0".repeat(64))
        assertFalse(TransferProtocol.encode(ordinary).contains("content"))
    }
    @Test fun nativeApplyFailureDoesNotAcknowledgeDelivery()=runBlocking {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default);var discarded=false
        val destination=object:ReceiveDestination {
            override fun create(name:String):PendingFile=error("typed only")
            override fun create(offer:FileControl)=object:PendingFile {
                override val stream=ByteArrayOutputStream()
                override fun commit():String=error("native clipboard denied")
                override fun abort(){discarded=true}
            }
        }
        val sender=TransferController(destination,scope);val receiver=TransferController(destination,scope);val a=Connection();val b=Connection()
        try {
            sender.connected(PairingTarget("PC","a".repeat(64),""),a);receiver.connected(PairingTarget("Phone","b".repeat(64),""),b)
            scope.launch{for(f in a.sent)receiver.frame(f)};scope.launch{for(f in b.sent)sender.frame(f)}
            sender.send(object:SelectedFile{override val name="x.png";override val content=FileContent("clipboard","image/png");override fun open()=ByteArrayInputStream(byteArrayOf(1,2,3))})
            withTimeout(5000){sender.state.first{it.phase=="failed"}}
            withTimeout(2000){while(!discarded)delay(10)}
            assertNotEquals("completed",receiver.state.value.phase)
        }finally{sender.disconnected(a);receiver.disconnected(b);scope.cancel()}
    }
}
