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

    @Test fun backoffIsBoundedPerPeerAndSuccessResetsOnlyThatPeer() {
        var now = 0L; val bus = SoftBusCore { now }
        for (delay in listOf(5_000L, 10_000L, 20_000L, 30_000L, 30_000L)) {
            bus.recoverableFailure("a"); assertEquals(delay, bus.remaining("a")); assertEquals(0L, bus.remaining("b"))
            now += delay; assertEquals(0L, bus.remaining("a"))
        }
        bus.recoverableFailure("b"); bus.connected("a", wifi)
        assertEquals(5_000L, bus.remaining("b")); bus.recoverableFailure("a"); assertEquals(5_000L, bus.remaining("a"))
    }

    @Test fun networkStormIsCoalescedAndRemovedPeersAreForgotten() {
        var now = 0L; val bus = SoftBusCore { now }
        bus.recoverableFailure("a"); assertTrue(bus.networkChanged()); assertEquals(0L, bus.remaining("a"))
        bus.recoverableFailure("a")
        repeat(100) { assertFalse(bus.networkChanged()) }; assertEquals(10_000L, bus.remaining("a"))
        now = 1_000; assertTrue(bus.networkChanged()); assertEquals(0L, bus.remaining("a"))
        bus.retain(emptySet()); bus.recoverableFailure("a"); assertEquals(5_000L, bus.remaining("a"))
        bus.retry("a"); assertEquals(0L, bus.remaining("a"))
    }
}
