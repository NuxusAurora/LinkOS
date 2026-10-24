package dev.linkos.core

import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.concurrent.atomic.AtomicLong

class TransferStreamTest {
    private class Wire:SecureConnection {
        override val transferStreamV1=true
        override val serverPublicKey=byteArrayOf()
        val queued=AtomicLong();val pressure=AtomicLong()
        override val queuedBytes get()=queued.get()+pressure.get()
        val out=Channel<SessionFrame>(32)
        override suspend fun receive():String=error("unused")
        override fun send(text:String){check(out.trySend(SessionFrame.Text(text)).isSuccess)}
        override fun sendBinary(bytes:ByteArray){queued.addAndGet(bytes.size.toLong());check(out.trySend(SessionFrame.Binary(bytes)).isSuccess)}
        override fun close(){out.close()}
        suspend fun next():SessionFrame=withTimeout(5000){out.receive()}.also{if(it is SessionFrame.Binary)queued.addAndGet(-it.value.size.toLong())}
    }
    private class Sink(private val slow:Boolean=false):ReceiveDestination {
        @Volatile var content:ByteArray?=null
        @Volatile var discarded=false
        override fun create(name:String)=object:PendingFile {
            private val bytes=ByteArrayOutputStream()
            override val stream=object:java.io.OutputStream(){override fun write(b:Int){bytes.write(b)};override fun write(b:ByteArray){if(slow)Thread.sleep(2);bytes.write(b)}}
            override fun commit():String{content=bytes.toByteArray();return name}
            override fun abort(){discarded=true}
        }
    }
    private fun file(size:Int)=object:SelectedFile {override val name="stream.bin";override fun open()=ByteArrayInputStream(ByteArray(size){(it%251).toByte()})}
    private suspend fun control(c:TransferController,type:String,id:String,offset:Long=0)=c.frame(SessionFrame.Text(TransferProtocol.encode(FileControl(type,id,offset=offset))))

    @Test fun allBytesAndFinishAreSentWithoutAnyAckAndLateAckCannotRegressVerifying()=runBlocking<Unit> {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default);val w=Wire();val c=TransferController(Sink(),scope);val size=TransferProtocol.WINDOW_BYTES*3+19
        try {
            c.connected(PairingTarget("PC","a".repeat(64),""),w);c.send(file(size));val offer=TransferProtocol.parse((w.next() as SessionFrame.Text).value)
            assertNull(withTimeoutOrNull(30){w.out.receive()});control(c,"accept",offer.id)
            var offset=0L
            while(offset<size){val f=TransferProtocol.decode((w.next() as SessionFrame.Binary).value);assertEquals(offset,f.offset);offset+=f.payload.size}
            assertEquals("finish",TransferProtocol.parse((w.next() as SessionFrame.Text).value).type)
            withTimeout(3000){c.state.first{it.phase=="verifying"}};assertFalse(c.state.value.phase=="completed")
            control(c,"ack",offer.id,size.toLong());delay(30);assertEquals("verifying",c.state.value.phase)
            control(c,"complete",offer.id);withTimeout(3000){c.state.first{it.phase=="completed"}}
        }finally{c.disconnected(w);scope.cancel()}
    }
    @Test fun transportBackpressureDoesNotAllocateUnboundedFramesAndCancelIsResponsive()=runBlocking<Unit> {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default);val w=Wire();val c=TransferController(Sink(),scope)
        try {
            c.connected(PairingTarget("PC","a".repeat(64),""),w);c.send(file(TransferProtocol.WINDOW_BYTES*3));val offer=TransferProtocol.parse((w.next() as SessionFrame.Text).value)
            w.pressure.set(TransferProtocol.WINDOW_BYTES.toLong());control(c,"accept",offer.id);assertNull(withTimeoutOrNull(100){w.out.receive()});assertEquals(0L,w.queued.get())
            c.cancel();assertEquals("cancel",TransferProtocol.parse((w.next() as SessionFrame.Text).value).type);withTimeout(3000){c.state.first{it.phase=="cancelled"}}
        }finally{c.disconnected(w);scope.cancel()}
    }
    @Test fun slowDestinationAppliesBoundedBackpressureBothDirectionsWithNoAckDelivery()=runBlocking<Unit> {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default);val a=Wire();val b=Wire();val sa=Sink(true);val sb=Sink(true)
        val left=TransferController(sa,scope,autoReceive={true});val right=TransferController(sb,scope,autoReceive={true})
        try {
            left.connected(PairingTarget("PC","a".repeat(64),""),a);right.connected(PairingTarget("Phone","b".repeat(64),""),b)
            fun link(w:Wire,to:TransferController)=scope.launch {while(isActive){val f=w.next();if(f is SessionFrame.Text && TransferProtocol.parse(f.value).type=="ack")continue;to.frame(f)}}
            link(a,right);link(b,left)
            for(reverse in listOf(false,true))for(size in listOf(0,7,TransferProtocol.CHUNK*79+13)){
                val sender=if(reverse)right else left;val sink=if(reverse)sa else sb
                sender.send(file(size));withTimeout(10000){sender.state.first{it.phase=="completed" && it.size==size.toLong()}}
                assertArrayEquals(ByteArray(size){(it%251).toByte()},sink.content)
                assertTrue(a.queued.get()<=TransferProtocol.WINDOW_BYTES);assertTrue(b.queued.get()<=TransferProtocol.WINDOW_BYTES)
            }
        }finally{left.disconnected(a);right.disconnected(b);scope.cancel()}
    }
}
