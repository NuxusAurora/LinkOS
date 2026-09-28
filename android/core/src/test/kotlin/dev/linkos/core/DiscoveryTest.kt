package dev.linkos.core

import com.google.gson.JsonParser
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class DiscoveryTest {
    private fun packet(id: Int = 1) = byteArrayOf(0x4c, 0x4b, 1, 11, 1, 2, 3, 4, 5, 6, 7, id.toByte()) + "My PC".toByteArray()
    private class FakeScanner : ScanSource {
        var starts = 0; var stops = 0
        lateinit var emit: (ByteArray, Int) -> Unit
        lateinit var error: (String) -> Unit
        override fun start(onPacket: (ByteArray, Int) -> Unit, onError: (String) -> Unit) { starts++; emit = onPacket; error = onError }
        override fun stop() { stops++ }
    }

    @Test fun sharedWireVectors() {
        val spec = JsonParser.parseReader(javaClass.getResourceAsStream("/discovery-v1.json")!!.reader()).asJsonObject
        spec.getAsJsonArray("vectors").forEach { item ->
            val v = item.asJsonObject
            val bytes = v["hex"].asString.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
            val actual = DiscoveryPacket.decode(bytes)
            assertEquals(v["name"].asString, v["valid"].asBoolean, actual != null)
            actual?.let {
                assertEquals(v["device_name"].asString, it.name)
                assertEquals(v["id"].asString, it.id)
                assertEquals(v["os"].asInt, it.windowsVersion)
            }
        }
    }
    @Test fun deduplicatesAndExpiresWithoutClaimingConnection() = runTest {
        val source = FakeScanner()
        val c = DiscoveryController(source, backgroundScope) { testScheduler.currentTime }
        c.start(); c.start(); assertEquals(1, source.starts)
        source.emit(packet(), -55); runCurrent()
        source.emit(packet(), -70); runCurrent()
        val d = c.state.value.devices.single()
        assertEquals(-70, d.rssi); assertEquals(Signal.Medium, d.signal)
        assertTrue(c.state.value.recentlySeen(d))
        advanceTimeBy(10_001); runCurrent()
        assertFalse(c.state.value.recentlySeen(d))
        advanceTimeBy(20_000); runCurrent()
        assertEquals(ScanPhase.Completed, c.state.value.phase)
        assertEquals(1, source.stops)
        advanceTimeBy(31_000); c.start(); runCurrent()
        assertTrue(c.state.value.devices.isEmpty())
        c.close()
    }
    @Test fun stoppedAndPreviousSessionCallbacksAreIgnored() = runTest {
        val source = FakeScanner()
        val c = DiscoveryController(source, backgroundScope) { testScheduler.currentTime }
        c.start(); val old = source.emit; c.stop()
        old(packet(), -40); runCurrent(); assertTrue(c.state.value.devices.isEmpty())
        advanceTimeBy(10_000); c.start()
        old(packet(), -40); source.emit(packet(2), -60); runCurrent()
        assertEquals("0102030405060702", c.state.value.devices.single().id)
        c.close()
    }
    @Test fun throttlesRestartsAndSurfacesScanFailures() = runTest {
        val source = FakeScanner()
        val c = DiscoveryController(source, backgroundScope) { testScheduler.currentTime }
        c.start(); c.stop(); c.start(); assertEquals(1, source.starts)
        assertTrue(c.state.value.message.contains("频繁"))
        advanceTimeBy(10_000); c.start(); source.error("蓝牙关闭"); runCurrent()
        assertEquals(ScanPhase.Error, c.state.value.phase)
        assertEquals("蓝牙关闭", c.state.value.message)
        source.emit(packet(), -30); runCurrent(); assertTrue(c.state.value.devices.isEmpty())
    }
    @Test fun malformedPacketsAndFloodDoNotGrowTheListUnbounded() = runTest {
        val source = FakeScanner()
        val c = DiscoveryController(source, backgroundScope) { testScheduler.currentTime }
        c.start(); source.emit(byteArrayOf(1, 2), -20)
        repeat(150) { source.emit(packet(it), -60) }; runCurrent()
        assertEquals(100, c.state.value.devices.size)
        c.close()
    }
}
