package dev.linkos.app.pairing

import android.Manifest
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import dev.linkos.core.*
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.io.Closeable
import java.net.*
import java.util.UUID
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** On-demand discovery only; no background scanner, trust storage or unpinned TLS. */
internal class PairingKeyClient(
    private val context: Context,
    private val wifiTargets: List<InetSocketAddress>? = null
) : PairingKeyResolver {
    override suspend fun resolve(key: String, policy: TransportPolicy): PairingTarget {
        val normalized = PairingKeyProtocol.normalize(key)
        if(policy.wifi) {
            val found = try { wifi(normalized) } catch(e: CancellationException) { throw e } catch(_: Exception) { null }
            if(found != null) return found
        }
        if(policy.bluetooth) {
            val found = bluetooth(normalized)
            if(found != null) return found
        }
        error("未找到配对码对应的设备")
    }
    private suspend fun wifi(key: String): PairingTarget? =
        socketIo({ DatagramSocket() }) { socket ->
            socket.broadcast = true
            socket.soTimeout = 350
            val cm = context.getSystemService(ConnectivityManager::class.java)
            val network = cm.allNetworks.firstOrNull { cm.getNetworkCapabilities(it)?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true }
                ?: cm.activeNetwork
            if(wifiTargets?.all {it.address?.isLoopbackAddress==true}!=true)network?.bindSocket(socket)
            val interfaceName = network?.let { cm.getLinkProperties(it)?.interfaceName }
            val targets = wifiTargets ?: buildList {
                add(InetSocketAddress("255.255.255.255", PairingKeyProtocol.PORT))
                NetworkInterface.getNetworkInterfaces()?.toList().orEmpty().filter { !it.isLoopback && it.isUp && (interfaceName == null || it.name == interfaceName) }
                    .flatMap { it.interfaceAddresses }.mapNotNull { it.broadcast }.distinct()
                    .forEach { add(InetSocketAddress(it, PairingKeyProtocol.PORT)) }
            }
            val probeNonce = PairingKeyProtocol.nonce()
            val bytes = PairingKeyProtocol.probe(probeNonce).toByteArray(Charsets.UTF_8)
            val attempted = mutableSetOf<InetSocketAddress>()
            val deadline = System.nanoTime() + 4_000_000_000L
            var nextSend = 0L
            while(System.nanoTime() < deadline) {
                if(System.nanoTime() >= nextSend) {
                    for(target in targets) runCatching { socket.send(DatagramPacket(bytes, bytes.size, target)) }
                    nextSend = System.nanoTime() + 700_000_000L
                }
                val packet = DatagramPacket(ByteArray(PairingKeyProtocol.LIMIT + 1), PairingKeyProtocol.LIMIT + 1)
                try { socket.receive(packet) } catch(_: SocketTimeoutException) { continue }
                if(packet.length > PairingKeyProtocol.LIMIT) continue
                val text = runCatching { BluetoothFrames.text(packet.data.copyOf(packet.length)) }.getOrNull() ?: continue
                if(!PairingKeyProtocol.available(probeNonce, text)) continue
                val peer = InetSocketAddress(packet.address, packet.port)
                if(attempted.size >= 8 || !attempted.add(peer)) continue
                val target = runCatching {
                    // Fresh SPAKE2 x for each candidate; only the public probe is broadcast.
                    val client = PairingKeyProtocol.start(key)
                    val challenge = udpReply(socket, peer, client.request, client.nonce, "key_challenge") ?: return@runCatching null
                    client.confirm(challenge).use { session ->
                        val offer = udpReply(socket, peer, session.finish, client.nonce, "key_offer") ?: return@use null
                        session.open(offer, System.currentTimeMillis()/1000)
                    }
                }.getOrNull()
                if(target != null) return@socketIo target
            }
            null
        }
    private fun udpReply(socket: DatagramSocket, peer: InetSocketAddress, text: String, nonce: String, type: String): String? {
        val bytes = text.toByteArray(Charsets.UTF_8)
        val deadline = System.nanoTime() + 2_000_000_000L
        var nextSend = 0L
        while(System.nanoTime() < deadline) {
            if(System.nanoTime() >= nextSend) { socket.send(DatagramPacket(bytes, bytes.size, peer)); nextSend = System.nanoTime() + 700_000_000L }
            val p = DatagramPacket(ByteArray(PairingKeyProtocol.LIMIT + 1), PairingKeyProtocol.LIMIT + 1)
            try { socket.receive(p) } catch(_: SocketTimeoutException) { continue }
            if(p.socketAddress != peer || p.length > PairingKeyProtocol.LIMIT) continue
            val value = runCatching { BluetoothFrames.text(p.data.copyOf(p.length)) }.getOrNull() ?: continue
            val f = runCatching { PairingProtocol.fields(value) }.getOrNull() ?: continue
            if(f["v"] == "1" && f["nonce"] == nonce && f["type"] == type) return value
        }
        return null
    }
    private suspend fun bluetooth(key: String): PairingTarget? = coroutineScope {
        if(context.checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED) return@coroutineScope null
        val adapter = context.getSystemService(BluetoothManager::class.java).adapter ?: return@coroutineScope null
        if(!adapter.isEnabled) return@coroutineScope null
        val devices = adapter.bondedDevices.sortedBy { it.address }.take(8)
        val results = Channel<PairingTarget>(8)
        val slots = Semaphore(2)
        val jobs = devices.map { device -> launch {
            try {
                slots.withPermit {
                    val target = withTimeout(5_000) {
                        socketIo({ device.createRfcommSocketToServiceRecord(UUID.fromString("4c696e6b-4f53-4001-8001-000000000001")) }) { socket ->
                            socket.connect()
                            val client = PairingKeyProtocol.start(key)
                            socket.outputStream.write((client.request + "\n").toByteArray(Charsets.UTF_8)); socket.outputStream.flush()
                            client.confirm(readLine(socket.inputStream)).use { session ->
                                socket.outputStream.write((session.finish + "\n").toByteArray(Charsets.UTF_8)); socket.outputStream.flush()
                                session.open(readLine(socket.inputStream), System.currentTimeMillis()/1000)
                            }
                        }
                    }
                    results.send(target)
                }
            } catch(e: CancellationException) { if(e !is TimeoutCancellationException) throw e }
            catch(_: Exception) { /* Untrusted candidates cannot establish a session. */ }
        } }
        val completion = launch { jobs.joinAll(); results.close() }
        try { results.receiveCatching().getOrNull() }
        finally { jobs.forEach { it.cancel() }; completion.cancel(); results.cancel() }
    }
    private fun readLine(input: java.io.InputStream): String {
        val line = java.io.ByteArrayOutputStream()
        while(line.size() <= PairingKeyProtocol.LIMIT) {
            val b = input.read()
            check(b >= 0) { "电脑未响应配对码查找" }
            if(b == 10) return BluetoothFrames.text(line.toByteArray())
            line.write(b)
        }
        error("查找消息过大")
    }
    /** Closing the actual socket interrupts blocking connect/read when the owner cancels. */
    private suspend fun <S: Closeable, T> socketIo(create: () -> S, work: (S) -> T): T = suspendCancellableCoroutine { continuation ->
        val resource = AtomicReference<S?>()
        val task = CoroutineScope(Dispatchers.IO).launch {
            try {
                val socket = create(); resource.set(socket)
                if(!continuation.isActive) return@launch
                val value = work(socket)
                if(continuation.isActive) continuation.resume(value)
            } catch(e: Exception) { if(continuation.isActive) continuation.resumeWithException(e) }
            finally { runCatching { resource.getAndSet(null)?.close() } }
        }
        continuation.invokeOnCancellation { runCatching { resource.getAndSet(null)?.close() }; task.cancel() }
    }
}
