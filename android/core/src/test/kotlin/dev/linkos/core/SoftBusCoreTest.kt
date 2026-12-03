package dev.linkos.core

import org.junit.Assert.*
import org.junit.Test

class SoftBusCoreTest {
    private val wifi = "wss://192.168.1.2:53317/linkos"
    private val changed = "wss://192.168.1.3:53317/linkos"
    private val bt = "bt://02:12:34:56:78:9A/linkos"
    private val target = PairingTarget("PC", "a".repeat(64), wifi, alternateEndpoint = bt)

    @Test fun failedWifiYieldsToBluetoothUntilCooldownOrNetworkChange() {
        var now = 0L; val bus = SoftBusCore { now }
        fun routes() = bus.routes(target, TransportPolicy(), listOf(wifi)).map { it.endpoint }
        assertEquals(listOf(wifi, bt), routes())
        bus.routeUnavailable(target.serverId, wifi)
        bus.connected(target.serverId, bt)
        assertEquals(listOf(bt, wifi), routes())
        now = 30_000
        assertEquals(listOf(wifi, bt), routes())
        bus.routeUnavailable(target.serverId, wifi); assertTrue(bus.networkChanged())
        assertEquals(listOf(wifi, bt), routes())
    }

    @Test fun discoveredWifiPreservesIdentityAndRespectsSwitches() {
        val bus = SoftBusCore()
        val routes = bus.routes(target, TransportPolicy(), listOf(changed, changed))
        assertEquals(listOf(changed, wifi, bt), routes.map { it.endpoint })
        assertTrue(routes.all { it.serverId == target.serverId && it.token == target.token })
        assertEquals(listOf(bt), bus.routes(target, TransportPolicy(false, true), listOf(changed)).map { it.endpoint })
        assertTrue(bus.routes(target, TransportPolicy(false, false), emptyList()).isEmpty())
        assertThrows(IllegalArgumentException::class.java) { bus.routes(target, TransportPolicy(), listOf(bt)) }
        assertThrows(IllegalArgumentException::class.java) { bus.routes(target, TransportPolicy(), List(9) { changed }) }
    }

    @Test fun networkHintsAreCoalescedAndRetryClearsOnlySelectedPeer() {
        var now = 0L
        val bus = SoftBusCore { now }
        assertTrue(bus.networkChanged())
        val other = target.copy(serverId="b".repeat(64))
        for (peer in listOf(target,other)) bus.routeUnavailable(peer.serverId,wifi)
        bus.retry(target.serverId)
        assertEquals(wifi,bus.routes(target,TransportPolicy(),emptyList()).first().endpoint)
        assertFalse(bus.networkChanged())
        assertEquals(bt,bus.routes(other,TransportPolicy(),emptyList()).first().endpoint)
        now=1_000;assertTrue(bus.networkChanged())
        assertEquals(wifi,bus.routes(other,TransportPolicy(),emptyList()).first().endpoint)
    }
}
