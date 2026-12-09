package dev.linkos.core

import kotlinx.coroutines.*
import kotlinx.coroutines.selects.select

/** Both probes stop before authentication sends the single-use token. */
internal suspend fun openPairingRoute(
    routes: List<PairingTarget>,
    transport: PairingTransport,
    wifiRoutes: (suspend () -> List<PairingTarget>)? = null
): Pair<PairingTarget, SecureConnection> {
    val sockets = java.util.concurrent.ConcurrentLinkedQueue<SecureConnection>()
    var delivered: SecureConnection? = null
    try {
        val result = coroutineScope {
            suspend fun probe(candidates: List<PairingTarget>): Pair<PairingTarget, SecureConnection>? {
                for (candidate in candidates) {
                    val socket = try {
                        withTimeoutOrNull(if (candidate.endpoint == PairingProtocol.ANDROID_PEER_BLUETOOTH_INVITE) 33_000L else 15_000L) {
                            transport.open(candidate).also { sockets.add(it) }
                        }
                    } catch (_: TransportUnavailableException) { null } ?: continue
                    if (PairingProtocol.fingerprint(socket.serverPublicKey) != candidate.serverId)
                        throw SessionAuthenticationException("设备身份不匹配")
                    return candidate to socket
                }
                return null
            }
            val probes = routes.filterNot { wifiRoutes != null && it.endpoint.startsWith("wss://") }
                .map { route -> async { probe(listOf(route)) } }.toMutableList()
            if (wifiRoutes != null) probes.add(async { probe(wifiRoutes()) })
            while (probes.isNotEmpty()) {
                val (probe, candidate) = select<Pair<Deferred<Pair<PairingTarget, SecureConnection>?>, Pair<PairingTarget, SecureConnection>?>> {
                    probes.forEach { task -> task.onAwait { value -> task to value } }
                }
                probes.remove(probe)
                if (candidate != null) {
                    probes.forEach { it.cancel() }
                    return@coroutineScope candidate
                }
            }
            throw TransportUnavailableException("Wi-Fi 和蓝牙均不可达")
        }
        delivered = result.second
        return result
    } finally {
        sockets.filter { it !== delivered }.forEach { it.close() }
    }
}
