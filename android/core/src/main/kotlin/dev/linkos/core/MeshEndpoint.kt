package dev.linkos.core

import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel

/** End-to-end control session ownership. Physical neighbours see only envelopes. */
internal class MeshEndpoint(
    private val identity: PhoneIdentity,
    private val crypto: CoroutineDispatcher,
    private val trust: (String) -> TrustedComputer?,
    private val sendPacket: (String, ByteArray) -> Boolean,
    private val canAccept: (String) -> Boolean,
    private val acceptSocket: (String, SecureConnection) -> Unit,
    private val clock: () -> Long,
    private val group: Boolean = false
) {
    private data class Opening(val proof: MeshControlSession.Pending, val result: CompletableDeferred<SecureConnection>)
    private data class Candidate(val channel: MeshControlSession, val since: Long)
    private val opening = mutableMapOf<String, Opening>()
    private val candidates = mutableMapOf<String, Candidate>()
    private val sockets = mutableMapOf<String, Socket>()
    private var localId: String? = null
    private val offset = if (group) 10 else 0
    private val openProof = if (group) MeshControlSession.OPEN_GROUP else MeshControlSession.OPEN
    private val readyProof = if (group) MeshControlSession.READY_GROUP else MeshControlSession.READY_ANDROID

    fun busy(peer: String) = peer in opening || peer in candidates || peer in sockets
    fun restrict(peers: Set<String>) {
        sockets.values.toList().filter { it.peer !in peers }.forEach(Socket::close)
        candidates.keys.retainAll(peers)
        opening.filterKeys { it !in peers }.values.forEach { it.result.cancel() }
    }

    private suspend fun ownId(): String = localId ?: withContext(crypto) {
        PairingProtocol.fingerprint(identity.publicKey(true))
    }.also { localId = it }

    suspend fun open(peer: String): SecureConnection {
        val current = sockets[peer]
        if (current != null) throw TransportUnavailableException("已有中继业务会话")
        val local = ownId()
        val proof = withContext(crypto) { MeshControlSession.initiate(local, peer, trust, identity::sign) }
        val pending = Opening(proof, CompletableDeferred())
        require(opening.putIfAbsent(peer, pending) == null)
        try {
            if (!sendPacket(peer, handshake((HELLO + offset).toByte(), proof.hello))) throw TransportUnavailableException("暂无中继链路")
            return withTimeout(7_000) { pending.result.await() }
        } finally {
            if (opening[peer] === pending) opening.remove(peer)
            sockets[peer]?.takeIf { !it.ready }?.terminate()
        }
    }

    suspend fun receive(peer: String, payload: ByteArray) {
        if (trust(peer) == null || payload.isEmpty()) return
        // Dropped, stale, or malformed endpoint traffic never closes a routing neighbour.
        try {
            when (payload[0].toInt() - offset) {
                HELLO -> receiveHello(peer, parseHandshake(payload))
                ANSWER -> receiveAnswer(peer, parseHandshake(payload))
                DATA -> receiveData(peer, payload)
            }
        } catch (e: CancellationException) { throw e }
        catch (_: Exception) { /* Invalid endpoint proof or stale ciphertext. */ }
    }

    private suspend fun receiveHello(peer: String, hello: MeshCrypto.Handshake) {
        if (!canAccept(peer) || peer in sockets || peer in candidates || candidates.size >= 8) return
        val local = ownId()
        if (peer in opening && local < peer) return
        val accepted = withContext(crypto) { MeshControlSession.accept(local, peer, hello, trust, identity::sign) }
        if (!canAccept(peer) || trust(peer) == null || peer in sockets || peer in candidates || candidates.size >= 8) return
        candidates[peer] = Candidate(accepted.session, clock())
        if (!sendPacket(peer, handshake((ANSWER + offset).toByte(), accepted.answer))) candidates.remove(peer)
    }

    private fun receiveAnswer(peer: String, answer: MeshCrypto.Handshake) {
        val pending = opening[peer] ?: return
        if (peer in sockets || peer in candidates) return
        val channel = pending.proof.finish(answer)
        val socket = Socket(peer, channel)
        sockets[peer] = socket
        if (!socket.emit(openProof)) socket.terminate()
    }

    private fun receiveData(peer: String, payload: ByteArray) {
        if (payload.size < 70) return
        val stream = payload.copyOfRange(1, 45).toString(Charsets.US_ASCII)
        val record = payload.copyOfRange(45, payload.size)
        val socket = sockets[peer]
        if (socket?.stream == stream) {
            val frame = socket.channel.open(peer, record)
            socket.lastSeen = clock()
            when (frame.value) {
                MeshControlSession.READY_ANDROID, MeshControlSession.READY_DESKTOP, MeshControlSession.READY_GROUP -> {
                    if (group != (frame.value == MeshControlSession.READY_GROUP)) return
                    val pending = opening[peer] ?: return
                    if (socket.ready) return
                    socket.android = frame.value == MeshControlSession.READY_ANDROID
                    socket.ready = true
                    pending.result.complete(socket)
                }
                MeshControlSession.CLOSE -> socket.terminate()
                MeshControlSession.HEARTBEAT -> Unit
                MeshControlSession.OPEN, MeshControlSession.OPEN_GROUP -> Unit
                else -> if (socket.ready && (!group || ChatProtocol.handles(frame)) && socket.inbox.trySend(frame).isFailure) socket.close()
            }
            return
        }
        val candidate = candidates[peer] ?: return
        if (candidate.channel.sessionId != stream || !canAccept(peer)) return
        if (candidate.channel.open(peer, record).value != openProof) return
        candidates.remove(peer)
        val incoming = Socket(peer, candidate.channel)
        incoming.android = true
        incoming.ready = true
        sockets[peer] = incoming
        if (!incoming.emit(readyProof)) {
            incoming.terminate()
            return
        }
        val pending = opening[peer]
        if (pending != null) pending.result.complete(incoming) else acceptSocket(peer, incoming)
    }

    fun tick() {
        val now = clock()
        candidates.entries.removeIf { now - it.value.since >= 10_000 || trust(it.key) == null }
        sockets.values.toList().forEach { socket ->
            if (trust(socket.peer) == null || now - socket.lastSeen >= 40_000) socket.terminate()
            else if (socket.ready && now - socket.lastSent >= 10_000) socket.emit(MeshControlSession.HEARTBEAT)
        }
    }

    fun stop() {
        sockets.values.toList().forEach(Socket::terminate)
        candidates.clear()
        opening.values.forEach { it.result.cancel() }
        opening.clear()
    }

    private inner class Socket(val peer: String, val channel: MeshControlSession) : SecureConnection {
        val stream = channel.sessionId
        val inbox = Channel<SessionFrame.Text>(32)
        var ready = false
        var android = false
        var lastSeen = clock()
        var lastSent = clock()
        override val serverPublicKey get() = trust(peer)?.let { PairingProtocol.decode(it.publicKey) } ?: byteArrayOf()
        override val androidPeerV1 get() = android
        override val peerNotificationsV1 get() = android
        override val relayed get() = true
        override suspend fun receive() = inbox.receive().value
        override suspend fun receiveFrame(): SessionFrame = inbox.receive()

        override fun send(text: String) {
            if (group) require(ChatProtocol.handles(SessionFrame.Text(text)))
            if (!ready || !emit(text)) throw TransportUnavailableException("中继会话已断开")
        }

        fun emit(text: String): Boolean {
            if (sockets[peer] !== this) return false
            val sealed = runCatching { channel.seal(text) }.getOrNull() ?: return false
            val sent = sendPacket(peer, byteArrayOf((DATA + offset).toByte()) + stream.toByteArray(Charsets.US_ASCII) + sealed)
            if (sent) lastSent = clock()
            return sent
        }

        override fun close() {
            emit(MeshControlSession.CLOSE)
            terminate()
        }

        fun terminate() {
            if (sockets[peer] === this) sockets.remove(peer)
            inbox.close()
        }
    }

    private companion object {
        const val HELLO = 1
        const val ANSWER = 2
        const val DATA = 3

        fun handshake(type: Byte, proof: MeshCrypto.Handshake): ByteArray =
            byteArrayOf(type) + "${proof.key}\n${proof.signature}".toByteArray(Charsets.US_ASCII)

        fun parseHandshake(bytes: ByteArray): MeshCrypto.Handshake {
            require(bytes.size in 102..186)
            require(bytes[89] == 10.toByte())
            return MeshCrypto.Handshake(bytes.copyOfRange(1, 89).toString(Charsets.US_ASCII),
                bytes.copyOfRange(90, bytes.size).toString(Charsets.US_ASCII))
        }
    }
}
