package dev.linkos.core

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

interface ScanSource {
    fun start(onPacket: (ByteArray, Int) -> Unit, onError: (String) -> Unit)
    fun stop()
}

enum class ScanPhase { Idle, Scanning, Stopped, Completed, Error }
enum class Signal { Strong, Medium, Weak, Unknown }
data class DiscoveredDevice(
    val id: String,
    val name: String,
    val windowsVersion: Int,
    val rssi: Int?,
    val lastSeenMs: Long,
) {
    val signal: Signal get() = when { rssi == null -> Signal.Unknown; rssi >= -60 -> Signal.Strong; rssi >= -80 -> Signal.Medium; else -> Signal.Weak }
}
data class DiscoveryState(
    val phase: ScanPhase = ScanPhase.Idle,
    val message: String = "允许附近设备权限，开始发现电脑",
    val devices: List<DiscoveredDevice> = emptyList(),
    val nowMs: Long = 0,
) {
    val scanning: Boolean get() = phase == ScanPhase.Scanning
    fun recentlySeen(device: DiscoveredDevice): Boolean = scanning && nowMs - device.lastSeenMs < STALE_MS
    companion object { const val STALE_MS = 10_000L }
}

/** Owns one foreground scan. Call commands on the supplied scope's dispatcher. */
class DiscoveryController(
    private val source: ScanSource,
    private val scope: CoroutineScope,
    private val clock: () -> Long = { System.nanoTime() / 1_000_000 },
) {
    private val mutableState = MutableStateFlow(DiscoveryState())
    val state: StateFlow<DiscoveryState> = mutableState.asStateFlow()
    private val devices = linkedMapOf<String, DiscoveredDevice>()
    private var generation = 0L
    private var ticker: Job? = null
    private var lastStart: Long? = null
    private var running = false

    fun start() {
        if (running) return
        val now = clock()
        if (lastStart?.let { now - it < RESTART_GAP_MS } == true) {
            publish(ScanPhase.Stopped, "扫描操作过于频繁，请稍候再试（启动间隔至少 10 秒）")
            return
        }
        lastStart = now
        generation += 1
        val session = generation
        running = true
        prune(now)
        publish(ScanPhase.Scanning, "正在扫描附近电脑 · 30 秒后自动停止")
        try {
            source.start(onPacket = { bytes, rssi ->
                // Copy untrusted buffers before crossing the callback boundary.
                val copy = bytes.copyOf()
                scope.launch {
                    if (running && session == generation) {
                        val packet = DiscoveryPacket.decode(copy) ?: return@launch
                        val timestamp = clock()
                        prune(timestamp)
                        if (devices.containsKey(packet.id) || devices.size < MAX_DEVICES) {
                            devices[packet.id] = DiscoveredDevice(packet.id, packet.name, packet.windowsVersion, rssi.takeIf { it in -127..20 }, timestamp)
                            // Packet updates keep the countdown owned by the scan ticker.
                            publish(ScanPhase.Scanning, mutableState.value.message)
                        }
                    }
                }
            }, onError = { message -> scope.launch { if (running && session == generation) finish(ScanPhase.Error, message) } })
        } catch (error: Exception) {
            finish(ScanPhase.Error, error.message ?: "扫描启动失败")
            return
        }
        ticker = scope.launch {
            while (running && session == generation) {
                delay(1000)
                val tick = clock()
                prune(tick)
                if (tick - now >= SCAN_WINDOW_MS) {
                    finish(ScanPhase.Completed, "本轮扫描已结束。需要更新设备状态时，请重新扫描")
                    break
                }
                publish(ScanPhase.Scanning, "正在扫描附近电脑 · ${(SCAN_WINDOW_MS - (tick - now)) / 1000} 秒后停止")
            }
        }
    }

    fun stop() { if (running) finish(ScanPhase.Stopped, "扫描已停止，列表保留上次结果") }
    fun fail(message: String) { finish(ScanPhase.Error, message) }
    fun close() { stop(); ticker?.cancel() }

    private fun finish(phase: ScanPhase, message: String) {
        generation += 1 // Invalidates pending callbacks, including a previous start.
        running = false
        ticker?.cancel()
        ticker = null
        var detail = message
        try { source.stop() } catch (_: Exception) { detail += "；系统停止扫描失败，请检查蓝牙权限" }
        publish(phase, detail)
    }
    private fun prune(now: Long) { devices.entries.removeAll { now - it.value.lastSeenMs >= RETAIN_MS } }
    private fun publish(phase: ScanPhase, message: String) {
        mutableState.value = DiscoveryState(phase, message, devices.values.sortedWith(compareByDescending<DiscoveredDevice> { it.rssi ?: -128 }.thenBy { it.id }), clock())
    }

    companion object {
        const val SCAN_WINDOW_MS = 30_000L
        const val RESTART_GAP_MS = 10_000L
        const val RETAIN_MS = 60_000L
        const val MAX_DEVICES = 100
    }
}
