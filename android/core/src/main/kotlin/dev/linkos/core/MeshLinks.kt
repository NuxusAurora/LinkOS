package dev.linkos.core

import kotlinx.coroutines.*
import java.util.concurrent.TimeUnit

/** Owns relay-only links. Call on the same dispatcher as PairingController. */
internal class MeshLinks(
    private val scope: CoroutineScope,
    private val transport: PairingTransport,
    private val identity: PhoneIdentity,
    private val crypto: CoroutineDispatcher,
    private val name: () -> String
) {
    private data class Link(val socket: SecureConnection, val outgoing: Boolean, val endpoint: String)
    private val links = mutableMapOf<String, Link>()
    private val dialing = mutableMapOf<String, Job>()
    private val attempts = mutableMapOf<String, Long>()
    private val seen = LinkedHashMap<String, Long>()
    private var devices = emptyMap<String, TrustedComputer>()
    private var policy = TransportPolicy(false, false)
    private var enabled = false

    fun configure(active: Boolean, state: PairingState) {
        enabled = active && state.loaded && !state.automaticPaused && (state.policy.wifi || state.policy.bluetooth)
        devices = state.devices.associateBy { it.deviceId }
        policy = state.policy
        val obsolete = links.entries.filter { (id, link) ->
            !enabled || id !in devices || !policy.allows(link.endpoint)
        }.map { it.key }
        obsolete.forEach { links.remove(it)?.socket?.close() }
        if (!enabled) {
            dialing.values.forEach(Job::cancel)
            dialing.clear()
            attempts.clear()
            seen.clear()
        }
        attempts.keys.retainAll(devices.keys)
    }

    fun schedule() {
        if (!enabled || dialing.isNotEmpty() || links.size >= MAX_LINKS) return
        val now = monotonic()
        val peer = devices.values.filter {
            it.deviceId !in links && (attempts[it.deviceId]?.let { deadline -> deadline <= now } ?: true)
        }.minByOrNull { attempts[it.deviceId] ?: Long.MIN_VALUE } ?: return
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
        previous?.socket?.close()
        if (outgoing) dialing.remove(peer.deviceId)
        try {
            onRegistered()
            var rateAt = monotonic()
            var count = 0
            while (allowed(peer, endpoint) && links[peer.deviceId] === link) {
                val incoming = socket.receiveFrame() as? SessionFrame.Binary ?: break
                val now = monotonic()
                if (now - rateAt >= 1000) { rateAt = now; count = 0 }
                if (++count > 40) break
                val packet = MeshRelayFrame.read(incoming.value) ?: break
                if (packet.hops <= 1 || packet.source == local || packet.destination == local || !mark(packet, now)) continue
                forward(packet.copy(hops = packet.hops - 1), peer.deviceId)
            }
        } finally {
            if (links[peer.deviceId] === link) links.remove(peer.deviceId)
        }
    }

    private fun mark(packet: MeshRelayFrame, now: Long): Boolean {
        seen.entries.removeIf { now - it.value >= 120_000 }
        val key = packet.source + packet.id
        if (key in seen || seen.size >= 4096) return false
        seen[key] = now
        return true
    }

    private fun forward(packet: MeshRelayFrame, previous: String?) {
        val frame = packet.encode()
        val neighbours = links.filterKeys { it != previous }
        val direct = neighbours[packet.destination]
        val targets = direct?.let(::listOf) ?: neighbours.values
        targets.forEach { link ->
            try { link.socket.sendBinary(frame) } catch (_: Exception) { link.socket.close() }
        }
    }

    private fun monotonic() = TimeUnit.NANOSECONDS.toMillis(System.nanoTime())

    private companion object { const val MAX_LINKS = 8 }
}
