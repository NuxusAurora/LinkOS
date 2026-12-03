package dev.linkos.core

/** App-local route selection only. Trust, sockets and business operations stay with their owners. */
class SoftBusCore(private val monotonicMillis: () -> Long = { System.nanoTime() / 1_000_000 }) {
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
        val now = monotonicMillis()
        unavailable.entries.removeAll { it.value <= now }
        unavailable[peer to endpoint] = now + 30_000
    }

    fun connected(peer: String, endpoint: String) {
        unavailable.remove(peer to endpoint)
    }

    /** Rate-limit network storms; controller still enforces pause/lifecycle/authentication blocks. */
    fun networkChanged(): Boolean {
        val now = monotonicMillis()
        if (lastNetworkWake?.let { now - it < 1_000 } == true) return false
        lastNetworkWake = now
        unavailable.clear()
        return true
    }

    fun retry(peer: String) {
        unavailable.keys.removeAll { it.first == peer }
    }

    fun reset() { unavailable.clear() }
}
