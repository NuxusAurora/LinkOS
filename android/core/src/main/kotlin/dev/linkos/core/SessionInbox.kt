package dev.linkos.core

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.selects.select

/** Bounded handoff from a transport reader to the session owner. */
class SessionInbox(capacity:Int=8) {
    private val messages=Channel<SessionFrame>(capacity)
    private val stopped=CompletableDeferred<Throwable>()
    // Called only by a transport reader, never the main/UI thread. A legal burst
    // applies bounded backpressure instead of being mistaken for hostile input.
    fun put(frame:SessionFrame) {runBlocking {select<Unit> {
        stopped.onAwait {throw it}
        messages.onSend(frame) {}
    }}}
    suspend fun receive():SessionFrame=messages.receive()
    fun close(error:Throwable?=null) {stopped.complete(error?:TransportUnavailableException("通道已关闭"));messages.close(error)}
}
