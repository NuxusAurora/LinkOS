package dev.linkos.core

import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class SessionInboxTest {
    @Test fun validBurstWaitsForConsumerAndPreservesOrder()=runBlocking {
        val inbox=SessionInbox(8);val full=CountDownLatch(1)
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
        val sender=scope.async {repeat(9) {inbox.put(SessionFrame.Text(it.toString()));if(it==7)full.countDown()}}
        try {
            assertTrue(full.await(2,TimeUnit.SECONDS))
            delay(100)
            assertFalse("A full local inbox must apply backpressure, not reject valid traffic",sender.isCompleted)
            repeat(9) {assertEquals(it.toString(),(withTimeout(2000){inbox.receive()} as SessionFrame.Text).value)}
            withTimeout(2000){sender.await()}
        }finally {inbox.close();scope.cancel()}
    }
    @Test fun closeUnblocksFullProducerAndPreservesTransportFailure()=runBlocking {
        val inbox=SessionInbox(1);inbox.put(SessionFrame.Text("first"))
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.IO)
        val started=CountDownLatch(1)
        val sender=scope.async {started.countDown();runCatching {inbox.put(SessionFrame.Text("second"))}}
        try {
            assertTrue(started.await(2,TimeUnit.SECONDS));delay(100)
            assertFalse(sender.isCompleted)
            val failure=TransportUnavailableException("closed")
            fun assertPreserved(error:Throwable?) {
                assertTrue(error is TransportUnavailableException);assertEquals(failure.message,error?.message)
                // Coroutine stack recovery may copy an exception and retain its origin as cause.
                assertTrue(generateSequence(error){it.cause}.take(16).any {it===failure})
            }
            inbox.close(failure)
            assertPreserved(withTimeout(2000){sender.await()}.exceptionOrNull())
            assertEquals("first",(inbox.receive() as SessionFrame.Text).value)
            assertPreserved(runCatching {inbox.receive()}.exceptionOrNull())
        }finally {inbox.close();scope.cancel()}
    }
}
