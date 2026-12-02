package dev.linkos.app.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.MainActivity
import dev.linkos.core.ClipboardState
import dev.linkos.core.NotificationState
import dev.linkos.core.PairingState
import dev.linkos.core.TransferState
import dev.linkos.core.TrustedComputer
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Renders UI state without writing pairing trust or opening a transport. */
@RunWith(AndroidJUnit4::class)
class ConnectionSwitchDeviceTest {
    @Test fun deviceCardExposesThreeRoutesAndDisablesWhileConnecting() {
        val instrument = InstrumentationRegistry.getInstrumentation()
        val ui = instrument.uiAutomation
        val context = instrument.targetContext
        val monitor = instrument.addMonitor(MainActivity::class.java.name, null, false)
        context.startActivity(Intent(context, MainActivity::class.java).addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        ))
        val activity = monitor.waitForActivityWithTimeout(8_000) as MainActivity
        instrument.removeMonitor(monitor)

        val primary = TrustedComputer("primary", "末夜", "", "wss://192.168.1.2:53317/linkos", 0)
        val peer = TrustedComputer("peer", "极光", "", "bt://02:12:34:56:78:AB/linkos-peer", 0)
        var action: PhoneAction? = null
        var media: Boolean? = null
        var clipboard: Boolean? = null
        var notifications: Boolean? = null
        var pickedRoute: String? = null
        var joined: TrustedComputer? = null
        var paused = false
        var added = false
        var selected: TrustedComputer? = null

        fun tree(node: AccessibilityNodeInfo?): List<AccessibilityNodeInfo> =
            if (node == null) emptyList() else listOf(node) + (0 until node.childCount).flatMap { tree(node.getChild(it)) }

        fun node(
            label: String,
            scroll: Boolean = false,
            matches: (AccessibilityNodeInfo) -> Boolean = { true }
        ): AccessibilityNodeInfo {
            val deadline = System.currentTimeMillis() + 5_000
            do {
                ui.waitForIdle(100, 1_000)
                ui.clearCache()
                val nodes = tree(ui.rootInActiveWindow)
                nodes.firstOrNull {
                    (it.text?.toString() == label || it.contentDescription?.toString() == label) && matches(it)
                }?.let { return it }
                if (scroll) nodes.firstOrNull { it.isScrollable }?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
                Thread.sleep(100)
            } while (System.currentTimeMillis() < deadline)
            error("Missing $label: " + tree(ui.rootInActiveWindow).joinToString { it.text.toString() + "/" + it.contentDescription })
        }

        fun tap(label: String, scroll: Boolean = false, matches: (AccessibilityNodeInfo) -> Boolean = { true }) {
            var target = node(label, scroll, matches)
            while (!target.isClickable) target = target.parent ?: break
            assertTrue("Could not click $label", target.performAction(AccessibilityNodeInfo.ACTION_CLICK))
            instrument.waitForIdleSync()
        }

        fun assertCannotClick(label: String) {
            node(label) { item ->
                generateSequence(item) { it.parent }.none { target ->
                    target.isEnabled && target.actionList.any { it.id == AccessibilityNodeInfo.ACTION_CLICK }
                }
            }
        }

        fun screenshot(name: String) {
            val bitmap = ui.takeScreenshot() ?: error("No screenshot available for $name")
            try {
                File(requireNotNull(context.getExternalFilesDir(null)), name).outputStream().use {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
            } finally {
                bitmap.recycle()
            }
        }

        fun show(home: Boolean, compact: Boolean = false, busy: Boolean = false, meshOnline: Boolean = false) {
            val snapshot = PairingState(
                devices = listOf(primary, peer),
                loaded = true,
                busy = busy,
                message = "等待设备连接",
                connectedId = primary.deviceId,
                activeEndpoint = primary.endpoint,
                localEndpoint = primary.endpoint,
                meshEndpoints = if (meshOnline) mapOf(peer.deviceId to peer.endpoint) else emptyMap()
            )
            instrument.runOnMainSync {
                activity.setContent {
                    PhoneTheme(monochrome = true) {
                        Surface(
                            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing),
                            color = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            val density = LocalDensity.current
                            CompositionLocalProvider(LocalDensity provides Density(density.density, if (compact) 1.3f else density.fontScale)) {
                                Box(if (compact) Modifier.width(320.dp).fillMaxHeight() else Modifier.fillMaxSize()) {
                                    if (home) {
                                        DeviceHome(snapshot, TransferState(), ClipboardState(enabled = true),
                                            NotificationState(enabled = true, available = true), { action = it }, { media = it },
                                            onClipboard = { clipboard = it }, onNotifications = { notifications = it })
                                    } else {
                                        DeviceManagementScreen(
                                            snapshot, onBack = {}, onAdd = { added = true }, onPause = { paused = true },
                                            onContinue = {}, onJoin = { joined = it }, onConnect = { device, _ -> selected = device },
                                            onTransport = { device, bluetooth ->
                                                assertEquals(primary, device)
                                                pickedRoute = if (bluetooth) "蓝牙" else "Wi-Fi"
                                            },
                                            onUsb = { device -> assertEquals(primary, device); pickedRoute = "USB" },
                                            onBluetooth = {}, onRename = { _, _ -> }, onRemove = {}, onConnectionSettings = {}
                                        ) {
                                            PhoneRow("大文件断点续传") {}
                                            PhoneRow("局域网测速") {}
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
            instrument.waitForIdleSync()
        }

        try {
            show(home = true, meshOnline = true)
            node("已连接 · Wi-Fi")
            node("使用我的电脑")
            screenshot("connection-device-home.png")
            tap("发图片和视频")
            assertEquals(true, media)
            tap("发文件")
            assertEquals(false, media)
            tap("管理全部设备 · 2 台")
            assertEquals(PhoneAction.Devices, action)
            tap("共享剪贴板开关", scroll = true)
            assertEquals(false, clipboard)
            tap("通知同步开关", scroll = true)
            assertEquals(false, notifications)

            show(home = false, compact = true)
            node("本机 · 已连接 Wi-Fi")
            node("我的设备 · 2")
            node("未连接")
            screenshot("connection-device-management.png")
            tap("＋ 添加设备")
            assertTrue(added)
            tap("暂停连接")
            assertTrue(paused)
            tap("重新连接")
            assertEquals(peer, joined)

            val routeBounds = Rect().also(node("选择连接方式")::getBoundsInScreen)
            val detailBounds = Rect().also(node("末夜 设备详情")::getBoundsInScreen)
            assertTrue(routeBounds.right <= detailBounds.left)
            tap("选择连接方式")
            tap("切换到蓝牙")
            assertEquals("蓝牙", pickedRoute)
            tap("选择连接方式")
            tap("切换到Wi-Fi")
            assertEquals("Wi-Fi", pickedRoute)
            tap("选择连接方式")
            screenshot("connection-usb-menu.png")
            tap("切换到USB")
            assertEquals("USB", pickedRoute)

            show(home = false, compact = true, busy = true)
            assertCannotClick("选择连接方式")
            assertCannotClick("重新连接")

            show(home = false, meshOnline = true)
            node("已连接")
            node("组网在线 · 蓝牙")
            screenshot("connection-multi-device.png")
            tap("极光 设备详情")
            tap("设为当前设备")
            assertEquals(peer, selected)
            tap("查看连接帮助", scroll = true)
            node("连接帮助")
        } finally {
            instrument.runOnMainSync { activity.finish() }
        }
    }
}
