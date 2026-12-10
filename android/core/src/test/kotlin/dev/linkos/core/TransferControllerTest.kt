package dev.linkos.core

import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class TransferControllerTest {
    @Test fun awaitedAttachmentsStartNextFileOnlyAfterReceiptAndReportRejection()=runBlocking {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
        val controller=TransferController(Sink(),scope)
        val socket=Connection()
        val peer="a".repeat(64)
        fun file(name:String)=object:SelectedFile {
            override val name=name
            override fun open()=ByteArrayInputStream(byteArrayOf(7))
        }
        suspend fun nextControl()=TransferProtocol.parse((socket.outgoing.receive() as SessionFrame.Text).value)
        suspend fun reply(control:FileControl)=controller.frame(SessionFrame.Text(TransferProtocol.encode(control)))
        try {
            controller.connected(PairingTarget("PC",peer,""),socket)
            withTimeout(5_000) {
                val batch=async {
                    val first=controller.sendToAndWait(peer,file("first.jpg"))
                    check(first.phase=="completed")
                    listOf(first,controller.sendToAndWait(peer,file("second.jpg")))
                }
                val first=nextControl()
                assertEquals("first.jpg",first.name)
                reply(FileControl("accept",first.id))
                assertTrue(socket.outgoing.receive() is SessionFrame.Binary)
                reply(FileControl("ack",first.id,offset=1))
                assertEquals(FileControl("finish",first.id),nextControl())
                assertFalse(batch.isCompleted)
                assertTrue(socket.outgoing.tryReceive().isFailure)
                reply(FileControl("complete",first.id))
                val second=nextControl()
                assertEquals("second.jpg",second.name)
                assertNotEquals(first.id,second.id)
                reply(FileControl("reject",second.id))
                val terminals=batch.await()
                assertEquals(listOf(first.id,second.id),terminals.map {it.id})
                assertEquals(listOf("completed","rejected"),terminals.map {it.phase})
            }
        } finally {
            controller.disconnected(socket)
            scope.coroutineContext.job.cancelAndJoin()
        }
    }

    @Test fun blockedStorageCannotBlockDisconnectOrPublishLate()=runBlocking {
        for(stage in listOf("create","write","commit")) {
            val entered=java.util.concurrent.CountDownLatch(1);val release=java.util.concurrent.CountDownLatch(1)
            val detached=java.util.concurrent.CountDownLatch(1)
            val aborted=java.util.concurrent.atomic.AtomicBoolean(false);val committed=java.util.concurrent.atomic.AtomicBoolean(false)
            fun block(at:String) {if(at==stage){entered.countDown();check(release.await(5,java.util.concurrent.TimeUnit.SECONDS))}}
            val sink=ReceiveDestination {
                block("create")
                object:PendingFile {
                    override val stream=object:java.io.OutputStream(){override fun write(value:Int){block("write")};override fun write(bytes:ByteArray){block("write")}}
                    override fun commit():String {block("commit");committed.set(true);return "saved"}
                    override fun abort(){aborted.set(true);committed.set(false)}
                }
            }
            val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO);val controller=TransferController(sink,scope)
            val socket=Connection();val replacement=Connection();var disconnect:Thread?=null
            try {
                controller.connected(PairingTarget("PC","a".repeat(64),""),socket)
                val data=if(stage=="write")byteArrayOf(1) else byteArrayOf()
                val hash=java.security.MessageDigest.getInstance("SHA-256").digest(data).joinToString(""){"%02x".format(it)}
                val id="d".repeat(32)
                controller.frame(SessionFrame.Text(TransferProtocol.encode(FileControl("offer",id,name="blocked.txt",size=data.size.toLong(),sha256=hash))))
                withTimeout(2000){controller.state.first {it.phase=="offered"}};controller.accept()
                if(stage!="create")withTimeout(2000){controller.state.first {it.phase=="transferring"}}
                if(stage=="write")controller.frame(SessionFrame.Binary(TransferProtocol.chunk(id,0,data)))
                if(stage=="commit")controller.frame(SessionFrame.Text(TransferProtocol.encode(FileControl("finish",id))))
                assertTrue("Storage operation did not begin: $stage",entered.await(2,java.util.concurrent.TimeUnit.SECONDS))
                disconnect=Thread {controller.disconnected(socket);detached.countDown()}.apply {start()}
                assertTrue("Slow $stage blocked session teardown",detached.await(500,java.util.concurrent.TimeUnit.MILLISECONDS))
                assertNull(controller.state.value.connectedId)
                controller.connected(PairingTarget("New PC","b".repeat(64),""),replacement)
                val replacementState=controller.state.value
                release.countDown()
                withTimeout(2000){while(!aborted.get())delay(10)}
                assertFalse("A stale commit must be discarded",committed.get())
                assertEquals("failed",controller.state.value.phase)
                assertEquals("Old storage must not overwrite the new session",replacementState,controller.state.value)
                assertTrue(replacement.outgoing.tryReceive().isFailure)
            }finally {release.countDown();disconnect?.join(2000);controller.disconnected(socket);controller.disconnected(replacement);scope.cancel()}
        }
    }
    @Test fun deliveryIdIsReservedBeforeReadingAndPreparationFailureIsObservable()=runBlocking {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default)
        val controller=TransferController(Sink(),scope);val connection=Connection()
        val id=java.util.concurrent.atomic.AtomicReference<String>()
        try {
            controller.connected(PairingTarget("PC","a".repeat(64),""),connection)
            controller.send(object:SelectedFile {override val name="unavailable.jpg";override fun open():java.io.InputStream {assertNotNull(id.get());error("source unavailable")}}) {id.set(it)}
            val failed=withTimeout(5000){controller.state.first {it.phase=="failed"}}
            assertTrue(PeripheralProtocol.validId(id.get()));assertEquals(id.get(),failed.id)
            assertFalse(failed.active)
        }finally {controller.disconnected(connection);scope.cancel()}
    }
    private class Sink:ReceiveDestination {
        var committed:ByteArray?=null;var aborted=0
        override fun create(name:String)=object:PendingFile {
            override val stream=ByteArrayOutputStream()
            override fun commit():String {committed=stream.toByteArray();return name}
            override fun abort() {aborted++}
        }
    }
    private class Connection(override val resumeOfferV1: Boolean = false):SecureConnection {
        val outgoing=Channel<SessionFrame>(8);override val serverPublicKey=byteArrayOf()
        var largestFrame=0
        override suspend fun receive():String=error("unused")
        override fun send(text:String) {check(outgoing.trySend(SessionFrame.Text(text)).isSuccess)}
        override fun sendBinary(bytes:ByteArray) {largestFrame=maxOf(largestFrame,bytes.size);check(outgoing.trySend(SessionFrame.Binary(bytes)).isSuccess)}
        override fun close() {outgoing.close()}
    }
    @Test fun nextFileCanResumeOnTheEstablishedConnectionAndAnOfferedFileKeepsItsSetting() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val root = java.nio.file.Files.createTempDirectory("linkos-next-transfer").toFile()
        val sink = Sink()
        val enabled = java.util.concurrent.atomic.AtomicBoolean(false)
        val peer = "b".repeat(64)
        val socket = Connection(resumeOfferV1 = true)
        val controller = TransferController(sink, scope, resumeDir = root, resumeEnabled = enabled::get)
        val initial = FileControl("offer", "1".repeat(32), "large.bin", TransferProtocol.RESUME_MIN_BYTES, "0".repeat(64))

        suspend fun wire(control: FileControl) {
            controller.frame(SessionFrame.Text(TransferProtocol.encode(control)))
        }
        suspend fun response() = withTimeout(3_000) {
            TransferProtocol.parse((socket.outgoing.receive() as SessionFrame.Text).value)
        }
        suspend fun offered(offer: FileControl) {
            wire(offer)
            withTimeout(3_000) { controller.state.first { it.phase == "offered" && it.id == offer.id } }
        }

        try {
            ResumeFile.open(root, peer, initial, sink).apply {
                stream.write(ByteArray(TransferProtocol.CHUNK))
                suspendFile()
            }
            controller.connected(PairingTarget("Peer", peer, ""), socket)
            offered(initial)
            enabled.set(true)
            controller.accept()
            assertEquals("accept", response().type)
            wire(FileControl("cancel", initial.id))
            withTimeout(3_000) { controller.state.first { it.phase == "cancelled" } }

            val next = initial.copy(id = "2".repeat(32))
            offered(next)
            enabled.set(false)
            controller.accept()
            assertEquals(FileControl("resume_accept", next.id, offset = TransferProtocol.CHUNK.toLong()), response())
            wire(FileControl("cancel", next.id))
            withTimeout(3_000) { controller.state.first { it.phase == "cancelled" } }

            ResumeFile.open(root, peer, initial, sink).apply {
                stream.write(ByteArray(TransferProtocol.CHUNK))
                suspendFile()
            }
            val requested = initial.copy(id = "3".repeat(32), resume = true)
            offered(requested)
            controller.accept()
            assertEquals(FileControl("resume_accept", requested.id, offset = TransferProtocol.CHUNK.toLong()), response())
        } finally {
            controller.disconnected(socket)
            scope.coroutineContext.job.cancelAndJoin()
            root.deleteRecursively()
        }
    }

    @Test fun trustedAutoReceiveCompletesWithoutUiAcceptance()=runBlocking {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default);val sink=Sink();val sender=TransferController(Sink(),scope);val receiver=TransferController(sink,scope,autoReceive={true});val a=Connection();val b=Connection()
        try {
            sender.connected(PairingTarget("PC","a".repeat(64),""),a);receiver.connected(PairingTarget("Phone","b".repeat(64),""),b)
            scope.launch {for(frame in a.outgoing)receiver.frame(frame)};scope.launch {for(frame in b.outgoing)sender.frame(frame)}
            val bytes=ByteArray(100000){(it%251).toByte()}
            sender.send(object:SelectedFile {override val name="自动接收.txt";override fun open()=ByteArrayInputStream(bytes)})
            withTimeout(5000){sender.state.first {it.phase=="completed"}};assertArrayEquals(bytes,sink.committed)
            assertTrue(sender.state.value.userInitiated);assertFalse(receiver.state.value.userInitiated)
        }finally {sender.disconnected(a);receiver.disconnected(b);scope.cancel()}
    }
    @Test fun chunksRequireAcceptanceAndBothDirectionsCompleteWithMatchingContent()= runBlocking {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default);val leftSink=Sink();val rightSink=Sink();val left=TransferController(leftSink,scope);val right=TransferController(rightSink,scope);val a=Connection();val b=Connection()
        try {
            left.connected(PairingTarget("PC","a".repeat(64),""),a);right.connected(PairingTarget("Phone","b".repeat(64),""),b)
            scope.launch {for(frame in a.outgoing)right.frame(frame)};scope.launch {for(frame in b.outgoing)left.frame(frame)}
            for(reverse in listOf(false,true)) {
                val sender=if(reverse) right else left;val receiver=if(reverse) left else right;val sink=if(reverse) leftSink else rightSink
                val bytes=ByteArray(200000) {(it%251).toByte()}
                sender.send(object:SelectedFile {override val name="视频.mp4";override fun open()=ByteArrayInputStream(bytes)})
                val offered=withTimeout(5000) {receiver.state.first {it.phase=="offered"}}
                assertFalse(offered.userInitiated);assertNull(sink.committed)
                receiver.accept();withTimeout(5000) {sender.state.first {it.phase=="completed"}}
                assertTrue(receiver.state.value.userInitiated)
                assertArrayEquals(bytes,sink.committed);assertEquals(bytes.size.toLong(),receiver.state.value.bytes)
            }
            assertTrue(a.largestFrame<=TransferProtocol.CHUNK+TransferProtocol.HEADER);assertTrue(b.largestFrame<=TransferProtocol.CHUNK+TransferProtocol.HEADER)
        } finally {left.disconnected(a);right.disconnected(b);scope.cancel()}
    }
    @Test fun checksumFailureAndDisconnectDiscardPendingContent()=runBlocking {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default);val sink=Sink();val controller=TransferController(sink,scope);val c=Connection();val id="a".repeat(32)
        try {
            controller.connected(PairingTarget("PC","b".repeat(64),""),c)
            suspend fun offer() {controller.frame(SessionFrame.Text(TransferProtocol.encode(FileControl("offer",id,name="test.txt",size=3,sha256="0".repeat(64)))));withTimeout(5000) {controller.state.first {it.phase=="offered"}};controller.accept();withTimeout(5000) {controller.state.first {it.phase=="transferring"}}}
            offer();controller.frame(SessionFrame.Binary(TransferProtocol.chunk(id,0,byteArrayOf(1,2,3))));controller.frame(SessionFrame.Text(TransferProtocol.encode(FileControl("finish",id))))
            withTimeout(5000) {controller.state.first {it.phase=="failed"}};assertNull(sink.committed);assertTrue(sink.aborted>=1)
            offer();controller.disconnected(c);withTimeout(5000) {while(sink.aborted<2) delay(10)};assertNull(sink.committed);assertEquals("failed",controller.state.value.phase)
        } finally {controller.disconnected(c);scope.cancel()}
    }

    @Test fun storageFailureRecoversAndOldDisconnectCannotCloseNewSession()=runBlocking {
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Default);val sink=Sink();var unavailable=true
        val controller=TransferController(ReceiveDestination {name->if(unavailable)error("disk full") else sink.create(name)},scope)
        val old=Connection();val current=Connection();val id="c".repeat(32)
        try {
            controller.connected(PairingTarget("Old","a".repeat(64),""),old)
            controller.disconnected(old)
            controller.connected(PairingTarget("Current","b".repeat(64),""),current)
            controller.disconnected(old)
            assertEquals("b".repeat(64),controller.state.value.connectedId)
            suspend fun offer() {
                controller.frame(SessionFrame.Text(TransferProtocol.encode(FileControl("offer",id,name="empty.txt",sha256="e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855"))))
                withTimeout(5000) {controller.state.first {it.phase=="offered"}}
                controller.accept()
            }
            offer();withTimeout(5000) {controller.state.first {it.phase=="failed"}};assertNull(sink.committed)
            unavailable=false;offer();withTimeout(5000) {controller.state.first {it.phase=="transferring"}}
            controller.frame(SessionFrame.Text(TransferProtocol.encode(FileControl("finish",id))))
            withTimeout(5000) {controller.state.first {it.phase=="completed"}}
            assertArrayEquals(byteArrayOf(),sink.committed)
            controller.disconnected(current);assertNull(controller.state.value.connectedId)
        } finally {controller.disconnected(current);scope.cancel()}
    }
}
