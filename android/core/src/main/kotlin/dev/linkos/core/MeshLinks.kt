package dev.linkos.core

import kotlinx.coroutines.*
import java.util.concurrent.TimeUnit

/** Owns relay-only links. Call on the same dispatcher as PairingController. */
internal class MeshLinks(
    private val scope: CoroutineScope,
    private val transport: PairingTransport,
    private val identity: PhoneIdentity,
    private val crypto: CoroutineDispatcher,
    private val name: () -> String,
    canAccept: (String) -> Boolean,
    acceptSocket: (String, SecureConnection) -> Unit,
    private val sharedChat: SharedChat?,
    private val onLinksChanged: (Map<String, String>) -> Unit
) {
    private data class Link(val socket: SecureConnection, val outgoing: Boolean, val endpoint: String)
    private val links = mutableMapOf<String, Link>()
    private val dialing = mutableMapOf<String, Job>()
    private val attempts = mutableMapOf<String, Long>()
    private val requested = linkedSetOf<String>()
    private val seen = LinkedHashMap<String, Long>()
    @Volatile private var devices = emptyMap<String, TrustedComputer>()
    private var policy = TransportPolicy(false, false)
    private var enabled = false
    private var localId: String? = null
    private val endpoint = MeshEndpoint(identity, crypto, { devices[it] }, ::send, canAccept, acceptSocket, ::monotonic)

    private val group = sharedChat?.let { chat ->
        MeshEndpoint(identity, crypto, { devices[it] }, ::send, { it in chat.state.value.members }, chat::accept, ::monotonic, group = true)
    }
    private val groupDials = mutableMapOf<String, Long>()
    suspend fun connect(peer: String): SecureConnection = endpoint.open(peer)

    fun tick() {
        endpoint.tick()
        val group = group ?: return
        val chat = checkNotNull(sharedChat)
        chat.tick()
        val members = chat.state.value.members.intersect(devices.keys)
        if (members != chat.state.value.members && enabled) chat.select(members)
        group.restrict(members)
        group.tick()
        groupDials.keys.retainAll(members)
        if (!enabled || links.isEmpty()) return
        val now = monotonic()
        val next = members.firstOrNull { !group.busy(it) && (groupDials[it]?.let { deadline -> now >= deadline } ?: true) } ?: return
        groupDials[next] = now + 15_000
        scope.launch {
            try {
                val socket = group.open(next)
                if (enabled) chat.accept(next, socket) else socket.close()
            } catch (_: TimeoutCancellationException) {
            } catch (e: CancellationException) { throw e }
            catch (_: Exception) { /* Recheck on the next route attempt. */ }
        }
    }

    private fun send(target: String, payload: ByteArray): Boolean {
        val local = localId ?: return false
        if (!enabled || links.isEmpty() || target == local) return false
        val packet = MeshRelayFrame(local, target, NotificationProtocol.id(), 8, payload)
        return forward(packet, null)
    }

    fun retry(peer: String) {
        if (peer !in devices || peer in links || peer in dialing) return
        requested.add(peer)
        attempts.remove(peer)
    }

    private fun publishLinks() = onLinksChanged(links.mapValues { it.value.endpoint })

    fun configure(active: Boolean, state: PairingState) {
        enabled = active && state.loaded && !state.automaticPaused && (state.policy.wifi || state.policy.bluetooth)
        devices = state.devices.associateBy { it.deviceId }
        policy = state.policy
        val obsolete = links.entries.filter { (id, link) ->
            !enabled || id !in devices || !policy.allows(link.endpoint)
        }.map { it.key }
        obsolete.forEach { links.remove(it)?.socket?.close() }
        if (obsolete.isNotEmpty()) publishLinks()
        if (!enabled) {
            dialing.values.forEach(Job::cancel)
            dialing.clear()
            attempts.clear()
            requested.clear()
            seen.clear()
            endpoint.stop()
            group?.stop()
            groupDials.clear()
        }
        attempts.keys.retainAll(devices.keys)
        requested.retainAll(devices.keys)
    }

    fun schedule() {
        if (!enabled || dialing.isNotEmpty() || links.size >= MAX_LINKS) return
        val now = monotonic()
        val eligible = devices.values.filter {
            it.deviceId !in links && (attempts[it.deviceId]?.let { deadline -> deadline <= now } ?: true)
        }
        val peer = eligible.firstOrNull { it.deviceId in requested }
            ?: eligible.minByOrNull { attempts[it.deviceId] ?: Long.MIN_VALUE } ?: return
        requested.remove(peer.deviceId)
        attempts[peer.deviceId] = now + 30_000
        val task = scope.launch(start = CoroutineStart.LAZY) {
            try {
                val target = PairingTarget(peer.deviceName, peer.deviceId, peer.endpoint, alternateEndpoint = peer.alternateEndpoint)
                for (candidate in policy.candidates(target).filterNot { UsbTransport.isUsb(it.endpoint) }) {
                    if (!allowed(peer, candidate.endpoint)) break
                    var socket: SecureConnection? = null
                    try {
                        withTimeout(15_000) {
                            socket = transport.open(candidate)
                            require(allowed(peer, candidate.endpoint))
                            authenticate(checkNotNull(socket), peer)
                        }
                        serve(checkNotNull(socket), peer, candidate.endpoint, outgoing = true)
                        break
                    } catch (_: TimeoutCancellationException) {
                        // A stalled route permits trying the other pinned address.
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: TransportUnavailableException) {
                        // The next enabled address has the same pinned identity.
                    } catch (_: Exception) {
                        break
                    } finally {
                        socket?.close()
                    }
                }
            } finally {
                if (dialing[peer.deviceId] === currentCoroutineContext().job) dialing.remove(peer.deviceId)
            }
        }
        // Dial permits are needed only during connection setup. The active link
        // has its own lifetime, so an established neighbour doesn't block others.
        dialing[peer.deviceId] = task
        task.start()
    }

    private fun allowed(peer: TrustedComputer, endpoint: String) =
        enabled && devices[peer.deviceId]?.publicKey == peer.publicKey && policy.allows(endpoint)

    private suspend fun authenticate(socket: SecureConnection, peer: TrustedComputer) {
        if (!socket.meshV1) throw TransportUnavailableException("对端尚未支持中继")
        require(PairingProtocol.b64(socket.serverPublicKey) == peer.publicKey)
        val challenge = PairingProtocol.fields(socket.receive())
        require(challenge.keys == setOf("v", "type", "server_id", "challenge"))
        require(challenge["v"] == "1" && challenge["type"] == "challenge" && challenge["server_id"] == peer.deviceId)
        val nonce = challenge.getValue("challenge")
        require(PairingProtocol.decode(nonce).size == 32)
        val auth = withContext(crypto) {
            val own = identity.publicKey(true)
            val unsigned = AuthMessage(mode = "mesh_resume", public_key = PairingProtocol.b64(own), name = name(), token = "")
            require(PairingProtocol.validName(unsigned.name))
            unsigned.copy(signature = PairingProtocol.b64(identity.sign(PairingProtocol.transcript(peer.deviceId, nonce, unsigned))))
        }
        socket.send(PairingProtocol.encode(auth))
        val ready = PairingProtocol.fields(socket.receive())
        require(ready.keys == setOf("v", "type", "server_id", "session_id"))
        require(ready["v"] == "1" && ready["type"] == "ready" && ready["server_id"] == peer.deviceId)
        require(PairingProtocol.decode(ready.getValue("session_id")).size == 32)
    }

    suspend fun serve(
        socket: SecureConnection, peer: TrustedComputer, endpoint: String, outgoing: Boolean,
        onRegistered: () -> Unit = {}
    ) {
        if (!allowed(peer, endpoint)) return
        val local = withContext(crypto) { PairingProtocol.fingerprint(identity.publicKey(true)) }
        if (!allowed(peer, endpoint) || peer.deviceId == local) return
        val previous = links[peer.deviceId]
        if (previous == null && links.size >= MAX_LINKS) return
        // Both Androids may dial. Keep the one initiated by the lower id.
        if (previous != null && (previous.outgoing == outgoing || previous.outgoing == (local < peer.deviceId))) return
        val link = Link(socket, outgoing, endpoint)
        links[peer.deviceId] = link
        localId = local
        previous?.socket?.close()
        if (outgoing) dialing.remove(peer.deviceId)
        try {
            onRegistered()
            publishLinks()
            var rateAt = monotonic()
            var count = 0
            while (allowed(peer, endpoint) && links[peer.deviceId] === link) {
                val incoming = socket.receiveFrame() as? SessionFrame.Binary ?: break
                val now = monotonic()
                if (now - rateAt >= 1000) { rateAt = now; count = 0 }
                if (++count > 40) break
                val packet = MeshRelayFrame.read(incoming.value) ?: break
                if (packet.source == local || !mark(packet, now)) continue
                if (packet.destination == local) {
                    val stream = if (packet.payload.first().toInt() in 11..13) group else this.endpoint
                    stream?.receive(packet.source, packet.payload)
                }
                else if (packet.hops > 1) forward(packet.copy(hops = packet.hops - 1), peer.deviceId)
            }
        } finally {
            if (links[peer.deviceId] === link) {
                links.remove(peer.deviceId)
                publishLinks()
            }
        }
    }

    private fun mark(packet: MeshRelayFrame, now: Long): Boolean {
        seen.entries.removeIf { now - it.value >= 120_000 }
        val key = packet.source + packet.id
        if (key in seen || seen.size >= 4096) return false
        seen[key] = now
        return true
    }

    private fun forward(packet: MeshRelayFrame, previous: String?): Boolean {
        val frame = packet.encode()
        val neighbours = links.filterKeys { it != previous }
        val direct = neighbours[packet.destination]
        val targets = direct?.let(::listOf) ?: neighbours.values
        var sent = false
        targets.forEach { link ->
            try { link.socket.sendBinary(frame); sent = true } catch (_: Exception) { link.socket.close() }
        }
        return sent
    }

    private fun monotonic() = TimeUnit.NANOSECONDS.toMillis(System.nanoTime())

    private companion object { const val MAX_LINKS = 8 }
}
