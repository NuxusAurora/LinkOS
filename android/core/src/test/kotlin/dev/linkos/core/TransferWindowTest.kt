package dev.linkos.core

import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class TransferWindowTest {
    private class Wire(override val transferWindowV1:Boolean):SecureConnection {
        override val serverPublicKey=byteArrayOf()
        val outgoing=Channel<SessionFrame>(32)
        override suspend fun receive():String=error("unused")
        override fun send(text:String){check(outgoing.trySend(SessionFrame.Text(text)).isSuccess)}
        override fun sendBinary(bytes:ByteArray){check(outgoing.trySend(SessionFrame.Binary(bytes)).isSuccess)}
        override fun close(){outgoing.close()}
    }
    private class Sink:ReceiveDestination {
        var bytes:ByteArray?=null
        var aborted=false
        override fun create(name:String)=object:PendingFile {
            override val stream=ByteArrayOutputStream()
            override fun commit():String {bytes=stream.toByteArray();return name}
            override fun abort(){aborted=true}
        }
    }
    private fun selected(size:Int)=object:SelectedFile {override val name="data.bin";override fun open()=ByteArrayInputStream(ByteArray(size){(it%251).toByte()})}
    private suspend fun next(w:Wire)=withTimeout(5000){w.outgoing.receive()}
    private suspend fun control(c:TransferController,type:String,id:String,offset:Long=0)=c.frame(SessionFrame.Text(TransferProtocol.encode(FileControl(type,id,offset=offset))))

    @Test fun boundedWindowRefillAndCancel()=runBlocking {
        for(window in listOf(false,true)) {
            val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default);val w=Wire(window);val c=TransferController(Sink(),scope)
            try {
                c.connected(PairingTarget("PC","a".repeat(64),""),w);c.send(selected(TransferProtocol.CHUNK*40))
                val offer=TransferProtocol.parse((next(w) as SessionFrame.Text).value);control(c,"accept",offer.id)
                val chunks=if(window)16 else 1
                repeat(chunks){assertEquals(it.toLong()*TransferProtocol.CHUNK,TransferProtocol.decode((next(w) as SessionFrame.Binary).value).offset)}
                assertNull(withTimeoutOrNull(50){w.outgoing.receive()})
                val ack=if(window)TransferProtocol.ACK_BYTES.toLong() else TransferProtocol.CHUNK.toLong();control(c,"ack",offer.id,ack)
                repeat(if(window)4 else 1){assertEquals((chunks+it).toLong()*TransferProtocol.CHUNK,TransferProtocol.decode((next(w) as SessionFrame.Binary).value).offset)}
                assertEquals(ack,c.state.value.bytes);assertNull(withTimeoutOrNull(50){w.outgoing.receive()})
                c.cancel();assertEquals("cancel",TransferProtocol.parse((next(w) as SessionFrame.Text).value).type)
                withTimeout(5000){c.state.first{it.phase=="cancelled"}}
            } finally {c.disconnected(w);scope.cancel()}
        }
    }

    @Test fun forgedAckCannotFinish()=runBlocking {
        for(offset in listOf(0L,1L,TransferProtocol.WINDOW_BYTES.toLong()+TransferProtocol.CHUNK)) {
            val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default);val w=Wire(true);val c=TransferController(Sink(),scope)
            try {
                c.connected(PairingTarget("PC","a".repeat(64),""),w);c.send(selected(TransferProtocol.CHUNK*40))
                val offer=TransferProtocol.parse((next(w) as SessionFrame.Text).value);control(c,"accept",offer.id);repeat(16){assertTrue(next(w) is SessionFrame.Binary)}
                control(c,"ack",offer.id,offset);assertEquals("error",TransferProtocol.parse((next(w) as SessionFrame.Text).value).type)
                withTimeout(5000){c.state.first{it.phase=="failed"}}
            }finally {c.disconnected(w);scope.cancel()}
        }
    }

    @Test fun bothDirectionsEmptyTailAndMultipleWindowsKeepContent()=runBlocking {
        for(window in listOf(false,true)) {
            val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default);val a=Wire(window);val b=Wire(window);val sa=Sink();val sb=Sink()
            val left=TransferController(sa,scope,autoReceive={true});val right=TransferController(sb,scope,autoReceive={true});var ackCount=0
            try {
                left.connected(PairingTarget("PC","a".repeat(64),""),a);right.connected(PairingTarget("Phone","b".repeat(64),""),b)
                fun forward(w:Wire,c:TransferController)=scope.launch {for(f in w.outgoing){if(f is SessionFrame.Text && TransferProtocol.parse(f.value).type=="ack")synchronized(sa){ackCount++};c.frame(f)}}
                forward(a,right);forward(b,left)
                for(reverse in listOf(false,true))for(size in listOf(0,1,TransferProtocol.CHUNK*3+7,TransferProtocol.WINDOW_BYTES*3+19)) {
                    val sender=if(reverse)right else left;val sink=if(reverse)sa else sb;val before=ackCount
                    sender.send(selected(size));withTimeout(10000){sender.state.first{it.phase=="completed" && it.size==size.toLong()}}
                    assertArrayEquals(ByteArray(size){(it%251).toByte()},sink.bytes)
                    val step=if(window)TransferProtocol.ACK_BYTES else TransferProtocol.CHUNK
                    assertEquals((size+step-1)/step,ackCount-before)
                }
            }finally {left.disconnected(a);right.disconnected(b);scope.cancel()}
        }
    }

    @Test fun disconnectDiscardsUnacknowledgedPartialAndChecksumFailureCannotCommit()=runBlocking {
        for(disconnect in listOf(false,true)) {
            val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default);val w=Wire(true);val sink=Sink();val c=TransferController(sink,scope,autoReceive={true});val id="b".repeat(32)
            try {
                c.connected(PairingTarget("PC","a".repeat(64),""),w)
                c.frame(SessionFrame.Text(TransferProtocol.encode(FileControl("offer",id,name="bad.bin",size=3,sha256="0".repeat(64)))))
                assertEquals("accept",TransferProtocol.parse((next(w) as SessionFrame.Text).value).type)
                c.frame(SessionFrame.Binary(TransferProtocol.chunk(id,0,byteArrayOf(1,2,3))));assertEquals("ack",TransferProtocol.parse((next(w) as SessionFrame.Text).value).type)
                if(disconnect)c.disconnected(w) else control(c,"finish",id)
                withTimeout(5000){while(!sink.aborted)delay(1)};assertNull(sink.bytes);assertEquals("failed",c.state.value.phase)
            }finally {c.disconnected(w);scope.cancel()}
        }
    }
}
