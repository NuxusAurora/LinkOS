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
    private val audioAccept: ((String, SecureConnection) -> Unit)? = null,
    private val onDirectName: suspend (String, String) -> Unit,
    private val onLinksChanged: (Map<String, String>, Set<String>) -> Unit
) {
    private data class Link(val socket: SecureConnection, val outgoing: Boolean, val endpoint: String)
    private val links = mutableMapOf<String, Link>()
    @Volatile private var groupLinks=emptyMap<String,Link>()
    private val dialing = mutableMapOf<String, Job>()
    private val requested = linkedSetOf<String>()
    private val seen = LinkedHashMap<String, Long>()
    @Volatile private var devices = emptyMap<String, TrustedComputer>()
    private var policy = TransportPolicy(false, false)
    private var enabled = false
    private var localId: String? = null
    private var localKey=byteArrayOf()
    private var advertised=Long.MIN_VALUE
    private val routes=MeshGroupRoutes(::monotonic)
    private val endpoint = MeshEndpoint(identity, crypto, { devices[it] }, ::send, canAccept, acceptSocket, ::monotonic)

    private val group = sharedChat?.let { chat ->
        MeshEndpoint(identity, crypto, { routes.route(it)?.peer }, ::sendGroup, { routes.route(it)?.role in 1..2 }, chat::accept, ::monotonic, group = true)
    }
    private val audio = audioAccept?.let { accept ->
        MeshEndpoint(identity, crypto, { routes.route(it)?.peer },
            { target, payload -> sendGroup(target, AUDIO_ENVELOPE + payload) },
            { routes.route(it)?.role in 1..2 }, accept, ::monotonic, group = true, audio = true)
    }
    private data class Opening(val membership: Long, var offers: Int = 0, var next: Long = 0, var established: Boolean = false)
    private val audioDials = mutableMapOf<String, Opening>()
    private val groupDials = mutableMapOf<String, Opening>()
    suspend fun connect(peer: String): SecureConnection = endpoint.open(peer)

    fun tick() {
        endpoint.tick()
        if(enabled && links.isNotEmpty() && (advertised==Long.MIN_VALUE || monotonic()-advertised>=4_000)) {
            val source=localId ?: return
            val beacon=MeshGroupRoutes.beacon(localKey,name(),sharedChat!=null)
            val id=NotificationProtocol.id()
            links.forEach { (dest,link) ->
                if(!link.outgoing && routes.route(dest)?.via!=dest) return@forEach
                runCatching {
                link.socket.sendBinary(MeshRelayFrame(source,dest,id,8,beacon).encode())
            } }
            advertised=monotonic()
        }
        sharedChat?.tick()
        val members = routes.members()
        group?.let { maintainGroup(it, members, groupDials, checkNotNull(sharedChat)::accept) }
        audio?.let { maintainGroup(it, members, audioDials, checkNotNull(audioAccept)) }
    }

    private fun maintainGroup(group: MeshEndpoint, members: Set<String>, attempts: MutableMap<String, Opening>,
                              accept: (String, SecureConnection) -> Unit) {
        group.restrict(members)
        group.tick()
        attempts.keys.retainAll(members)
        if (!enabled || links.isEmpty()) return
        val now = monotonic()
        for (peer in members) {
            val route = routes.route(peer) ?: continue
            if (route.role != 2 && localId.orEmpty() >= peer || group.busy(peer)) continue
            val opening = attempts[peer]?.takeIf { it.membership == route.learnedAt }
                ?: Opening(route.learnedAt).also { attempts[peer] = it }
            // A new route needs announcements in both directions before the peer can verify an offer.
            // Negotiate on the existing transport only; never reopen an established endpoint here.
            if (route.at - route.learnedAt < 4_000 || opening.established || opening.offers >= MAX_INITIAL_OFFERS || now < opening.next) continue
            opening.offers++
            opening.next = now + 12_000
            scope.launch {
                try {
                    val socket = group.open(peer)
                    opening.established = true
                    if (enabled) accept(peer, socket) else socket.close()
                } catch (_: TimeoutCancellationException) {
                } catch (e: CancellationException) { throw e }
                catch (_: Exception) { /* Other members negotiate independently. */ }
            }
        }
    }

    private fun sendGroup(target:String,payload:ByteArray):Boolean {
        val src=localId ?: return false
        val via=routes.route(target)?.via ?: return false
        val link=groupLinks[via] ?: return false
        val packet=MeshRelayFrame(src,target,NotificationProtocol.id(),8,payload)
        return runCatching { link.socket.sendBinary(packet.encode()) }.isSuccess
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
        schedule()
    }

    private fun publishLinks() {
        groupLinks=links.toMap()
        onLinksChanged(links.mapValues { it.value.endpoint },links.filterValues { it.socket.androidPeerV1 }.keys.toSet())
    }

    fun configure(active: Boolean, state: PairingState) {
        enabled = active && state.loaded && !state.automaticPaused && (state.policy.wifi || state.policy.bluetooth)
        devices = state.devices.associateBy { it.deviceId }
        policy = state.policy
        val obsolete = links.entries.filter { (id, link) ->
            !enabled || id !in devices || !policy.allows(link.endpoint)
        }.map { it.key }
        obsolete.forEach { routes.removeLink(it);links.remove(it)?.socket?.close() }
        if (obsolete.isNotEmpty()) publishLinks()
        if (!enabled) {
            dialing.values.forEach(Job::cancel)
            dialing.clear()
            requested.clear()
            seen.clear()
            endpoint.stop()
            group?.stop()
            audio?.stop(); audioDials.clear()
            routes.clear();advertised=Long.MIN_VALUE
            groupDials.clear()
        }
        requested.retainAll(devices.keys)
    }

    fun schedule() {
        if (!enabled || links.size + dialing.size >= MAX_LINKS) return
        val id = requested.firstOrNull() ?: return
        requested.remove(id)
        val peer = devices[id] ?: return
        if (id in links || id in dialing) return
        val task = scope.launch(start = CoroutineStart.LAZY) {
            try {
                val target = PairingTarget(peer.deviceName, peer.deviceId, peer.endpoint, alternateEndpoint = peer.alternateEndpoint)
                for (candidate in policy.candidates(target).filterNot { UsbTransport.isUsb(it.endpoint) }) {
                    if (!allowed(peer, candidate.endpoint)) break
                    var socket: SecureConnection? = null
                    var authenticated = false
                    try {
                        withTimeout(15_000) {
                            socket = transport.open(candidate)
                            require(allowed(peer, candidate.endpoint))
                            authenticate(checkNotNull(socket), peer)
                        }
                        authenticated = true
                        serve(checkNotNull(socket), peer, candidate.endpoint, outgoing = true)
                        break
                    } catch (_: TimeoutCancellationException) {
                        if (authenticated) break
                    } catch (e: CancellationException) {
                        throw e
                    } catch (_: TransportUnavailableException) {
                        if (authenticated) break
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
        onRegistered: suspend () -> Unit = {}
    ) {
        if (!allowed(peer, endpoint)) return
        val key=withContext(crypto) { identity.publicKey(true) }
        val local=PairingProtocol.fingerprint(key)
        if (!allowed(peer, endpoint) || peer.deviceId == local) return
        val previous = links[peer.deviceId]
        if (previous == null && links.size >= MAX_LINKS) return
        // Both Androids may dial. Keep the one initiated by the lower id.
        if (previous != null && (previous.outgoing == outgoing || previous.outgoing == (local < peer.deviceId))) return
        val link = Link(socket, outgoing, endpoint)
        links[peer.deviceId] = link
        localId = local
        localKey=key;advertised=Long.MIN_VALUE
        previous?.socket?.close()
        if (outgoing) dialing.remove(peer.deviceId)
        try {
            onRegistered()
            publishLinks()
            var rateAt = monotonic()
            var count = 0
            while (allowed(peer, endpoint) && links[peer.deviceId] === link) {
                val incoming = socket.receiveFrame() as? SessionFrame.Binary ?: break
                if(!allowed(peer,endpoint) || links[peer.deviceId]!==link) break
                val now = monotonic()
                if (now - rateAt >= 1000) { rateAt = now; count = 0 }
                val packet = MeshRelayFrame.read(incoming.value) ?: break
                if(packet.source==local)continue
                if(packet.groupData) {
                    if(routes.route(peer.deviceId)?.via!=peer.deviceId)continue
                    if(packet.destination==local) {
                        val body = packet.payload
                        if (body.size > AUDIO_ENVELOPE.size && AUDIO_ENVELOPE.indices.all { body[it] == AUDIO_ENVELOPE[it] }) {
                            audio?.receive(packet.source, body.copyOfRange(AUDIO_ENVELOPE.size, body.size))
                        } else group?.receive(packet.source, body)
                    }
                    else if(packet.hops>1) {
                        val next=routes.route(packet.destination)?.via
                        if(next!=peer.deviceId) links[next]?.let { target -> runCatching {
                            target.socket.sendBinary(packet.copy(hops=packet.hops-1).encode())
                        } }
                    }
                    continue
                }
                if (++count > 40) break
                if (!mark(packet, now)) {
                    if(packet.destination==local && packet.hops==8 && packet.source==peer.deviceId && packet.payload[0]==20.toByte())
                        routes.learn(packet,peer.deviceId)
                    continue
                }
                if(packet.destination==local && packet.payload[0]==20.toByte()){
                    if (!routes.learn(packet, peer.deviceId)) continue
                    // Only the authenticated neighbour can name itself. Forwarded advertisements are routing hints.
                    if (packet.hops == 8 && packet.source == peer.deviceId) {
                        routes.route(peer.deviceId)?.peer?.let { onDirectName(peer.deviceId, it.deviceName) }
                    }
                    if(packet.hops>1){
                        links.forEach { (id,target) ->
                            if(id!=peer.deviceId && id!=packet.source && routes.route(id)?.via==id)
                                runCatching { target.socket.sendBinary(packet.copy(destination=id,hops=packet.hops-1).encode()) }
                        }
                    }
                    continue
                }
                if (packet.destination == local) {
                    this.endpoint.receive(packet.source, packet.payload)
                }
                else if (packet.hops > 1) forward(packet.copy(hops = packet.hops - 1), peer.deviceId)
            }
        } finally {
            if (links[peer.deviceId] === link) {
                links.remove(peer.deviceId)
                routes.removeLink(peer.deviceId)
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

    private companion object {
        const val MAX_INITIAL_OFFERS = 3
        const val MAX_LINKS = 8
        // Invalid as a base64 session ID. Older group endpoints safely ignore this stream.
        val AUDIO_ENVELOPE = byteArrayOf(24) + ByteArray(44) { '!'.code.toByte() }
    }
}
