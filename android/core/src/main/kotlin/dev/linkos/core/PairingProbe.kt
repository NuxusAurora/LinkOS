package dev.linkos.core

import kotlinx.coroutines.*
import kotlinx.coroutines.selects.select

/** Both probes stop before authentication sends the single-use token. */
internal suspend fun openPairingRoute(
    routes: List<PairingTarget>,
    transport: PairingTransport
): Pair<PairingTarget, SecureConnection> {
    val sockets = java.util.concurrent.ConcurrentLinkedQueue<SecureConnection>()
    var delivered: SecureConnection? = null
    try {
        val result = coroutineScope {
            val probes = routes.sortedBy { !it.endpoint.startsWith("wss://") }.map { route ->
                async {
                    try {
                        val socket = withTimeoutOrNull(if (route.endpoint == PairingProtocol.ANDROID_PEER_BLUETOOTH_INVITE) 33_000L else 15_000L) {
                            transport.open(route).also { sockets.add(it) }
                        } ?: return@async null
                        if (PairingProtocol.fingerprint(socket.serverPublicKey) != route.serverId)
                            throw SessionAuthenticationException("设备身份不匹配")
                        route to socket
                    } catch (_: TransportUnavailableException) { null }
                }
            }.toMutableList()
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
