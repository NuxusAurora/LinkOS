package dev.linkos.core

/** App-local routing/recovery only. Trust, sockets and business operations stay with their owners. */
class SoftBusCore(private val monotonicMillis: () -> Long = { System.nanoTime() / 1_000_000 }) {
    private data class Recovery(val failures: Int, val due: Long)
    private val recovery = mutableMapOf<String, Recovery>()
    private val unavailable = mutableMapOf<Pair<String, String>, Long>()
    private var lastNetworkWake: Long? = null

    fun routes(target: PairingTarget, policy: TransportPolicy, discovered: List<String>): List<PairingTarget> {
        val now = monotonicMillis()
        // Discovery supplies candidate addresses, never identities or permission grants.
        require(discovered.size <= 8)
        discovered.forEach { require(it.startsWith("wss://")); PairingProtocol.validateEndpoint(it) }
        val candidates = (if (policy.wifi) discovered.map { target.copy(endpoint = it, alternateEndpoint = "") } else emptyList()) + policy.candidates(target)
        return candidates.distinctBy { it.endpoint }.sortedWith(compareBy<PairingTarget> {
            (unavailable[target.serverId to it.endpoint] ?: Long.MIN_VALUE) > now
        }.thenBy { when(UsbTransport.kind(it.endpoint)){2->-1;else->UsbTransport.kind(it.endpoint)} })
    }

    fun routeUnavailable(peer: String, endpoint: String) {
        unavailable[peer to endpoint] = monotonicMillis() + 30_000
    }

    fun connected(peer: String, endpoint: String) {
        recovery.remove(peer)
        unavailable.remove(peer to endpoint)
    }

    fun recoverableFailure(peer: String) {
        val failures = ((recovery[peer]?.failures ?: 0) + 1).coerceAtMost(4)
        val delay = minOf(30_000L, 5_000L shl (failures - 1))
        recovery[peer] = Recovery(failures, monotonicMillis() + delay)
    }

    fun remaining(peer: String): Long = ((recovery[peer]?.due ?: Long.MIN_VALUE).let {
        if (it == Long.MIN_VALUE) 0 else it - monotonicMillis()
    }).coerceAtLeast(0)

    /** Rate-limit network storms; controller still enforces pause/lifecycle/authentication blocks. */
    fun networkChanged(): Boolean {
        val now = monotonicMillis()
        if (lastNetworkWake?.let { now - it < 1_000 } == true) return false
        lastNetworkWake = now
        recovery.replaceAll { _, value -> value.copy(due = now) }
        unavailable.clear()
        return true
    }

    fun retry(peer: String) {
        recovery.remove(peer)
        unavailable.keys.removeAll { it.first == peer }
    }

    fun reset() { recovery.clear(); unavailable.clear() }
    fun retain(peers: Set<String>) {
        recovery.keys.retainAll(peers)
        unavailable.keys.removeAll { it.first !in peers || unavailable.getValue(it) <= monotonicMillis() }
    }
}
