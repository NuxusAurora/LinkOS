package dev.linkos.app.ui

import android.content.res.Configuration
import androidx.compose.ui.platform.LocalConfiguration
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
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.cancel
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Renders UI state without writing pairing trust or opening a transport. */
@RunWith(AndroidJUnit4::class)
class ConnectionSwitchDeviceTest {
    @Test fun onlyObservedDisconnectTimesAppearAndReconnectClearsThem() = kotlinx.coroutines.runBlocking {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val preferenceName="disconnect-test-"+java.util.UUID.randomUUID()
        val prefs=context.getSharedPreferences(preferenceName,0)
        val scope=kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob()+kotlinx.coroutines.Dispatchers.Main.immediate)
        val device=TrustedComputer("a".repeat(64),"Phone A","","wss://127.0.0.1:12345/linkos",8)
        val states=kotlinx.coroutines.flow.MutableStateFlow(PairingState(devices=listOf(device),loaded=true))
        try {
            val times=dev.linkos.app.pairing.DeviceDisconnectTimes(scope,states,prefs){123456789L}
            assertTrue(times.state.value.isEmpty())
            fun update(peer:String?) {states.value=states.value.copy(connectedId=peer)}
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main){update(device.deviceId)}
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main){update(null)}
            kotlinx.coroutines.withTimeout(2000){times.state.first {it[device.deviceId]==123456789L}}
            assertEquals(123456789L,prefs.getLong(device.deviceId,0))
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main){update(device.deviceId)}
            kotlinx.coroutines.withTimeout(2000){times.state.first {it.isEmpty()}}
            assertFalse(prefs.contains(device.deviceId))
        } finally {
            scope.cancel()
            context.deleteSharedPreferences(preferenceName)
        }
    }

    @Test fun masterSwitchStopsLocalListenerAndSurvivesActivityRecreation() = kotlinx.coroutines.runBlocking {
        val i=InstrumentationRegistry.getInstrumentation()
        val context=i.targetContext
        val runtime=(context.applicationContext as dev.linkos.app.LinkApplication).runtime
        val prefs=context.getSharedPreferences("linkos-chat",0)
        val original=runtime.controller.state.value
        val existed=prefs.contains("device-connection-enabled")
        val monitor=i.addMonitor(MainActivity::class.java.name,null,false)
        context.startActivity(Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        val activity=checkNotNull(monitor.waitForActivityWithTimeout(5000)) as MainActivity
        i.removeMonitor(monitor)
        try {
            i.runOnMainSync {
                runtime.setTransports(true,original.policy.bluetooth)
                runtime.setConnectionEnabled(true)
            }
            val online=kotlinx.coroutines.withTimeout(20000){runtime.controller.state.first {it.localEndpoint.startsWith("wss://")}}
            val endpoint=java.net.URI(online.localEndpoint)
            assertNotNull(java.net.NetworkInterface.getByInetAddress(java.net.InetAddress.getByName(endpoint.host)))
            fun find(node:AccessibilityNodeInfo?):AccessibilityNodeInfo? {
                if(node==null)return null
                if(node.contentDescription?.toString()=="本机连接")return node
                return (0 until node.childCount).firstNotNullOfOrNull {find(node.getChild(it))}
            }
            suspend fun tapSwitch(){
                var item=kotlinx.coroutines.withTimeout(7000){
                    var entry:AccessibilityNodeInfo?=null
                    while(entry==null){i.uiAutomation.clearCache();entry=find(i.uiAutomation.rootInActiveWindow);if(entry==null)kotlinx.coroutines.delay(50)}
                    checkNotNull(entry)
                }
                while(!item.isClickable && item.parent!=null)item=item.parent
                assertTrue(item.performAction(AccessibilityNodeInfo.ACTION_CLICK))
            }
            tapSwitch()
            kotlinx.coroutines.withTimeout(5000){runtime.controller.state.first {!it.connectionEnabled && it.localEndpoint.isEmpty() && it.onlineIds.isEmpty()}}
            assertFalse(prefs.getBoolean("device-connection-enabled",true))
            val failed=runCatching {java.net.Socket().use {it.connect(java.net.InetSocketAddress(endpoint.host,endpoint.port),1000)}}.exceptionOrNull()
            assertTrue("LinkOS listener must stop accepting TCP",failed is java.io.IOException)
            i.runOnMainSync {activity.recreate()}
            i.waitForIdleSync()
            assertFalse(runtime.controller.state.value.connectionEnabled)
            tapSwitch()
            kotlinx.coroutines.withTimeout(20000){runtime.controller.state.first {it.connectionEnabled && it.localEndpoint.isNotEmpty()}}
            assertTrue(prefs.getBoolean("device-connection-enabled",false))
        } finally {
            i.runOnMainSync {runtime.setTransports(original.policy.wifi,original.policy.bluetooth);runtime.setConnectionEnabled(original.connectionEnabled)}
            if(!existed)prefs.edit().remove("device-connection-enabled").commit()
        }
    }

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
        var localPower:Boolean?=null
        var pickedDevice:TrustedComputer?=null
        var added = false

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
                File(context.filesDir, name).outputStream().use {
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
            } finally {
                bitmap.recycle()
            }
        }

        val speed = androidx.compose.runtime.mutableStateOf(dev.linkos.app.pairing.SpeedState(available = true))
        fun show(home: Boolean, compact: Boolean = false, busy: Boolean = false, meshOnline: Boolean = false, light:Boolean=false, groupOnly:Boolean=false) {
            val snapshot = PairingState(
                devices = listOf(primary, peer),
                loaded = true,
                busy = busy,
                message = "等待设备连接",
                connectedId = primary.deviceId,
                activeEndpoint = primary.endpoint,
                localEndpoint = primary.endpoint,
                groupOnline = if(groupOnly) setOf(peer.deviceId) else emptySet(),
                meshEndpoints = if (meshOnline) mapOf(peer.deviceId to peer.endpoint) else emptyMap()
            )
            instrument.runOnMainSync {
                activity.setContent {
                    val configuration=Configuration(LocalConfiguration.current)
                    if(light)configuration.uiMode=(configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or Configuration.UI_MODE_NIGHT_NO
                    CompositionLocalProvider(LocalConfiguration provides configuration) {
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
                                                localName="本机测试名称",onLocalConnection={localPower=it},
                                                onClipboard={clipboard=it},onNotifications={notifications=it},
                                                onPickDevice={device,image->pickedDevice=device;media=image})
                                        } else {
                                            DeviceManagementScreen(
                                                snapshot, onBack = {}, onAdd = { added = true },
                                                onJoin = { joined = it }, onConnect = { _, _ -> },
                                                onTransport = { device, bluetooth ->
                                                    assertEquals(primary, device)
                                                    pickedRoute = if (bluetooth) "蓝牙" else "Wi-Fi"
                                                },
                                                onUsb = { device -> assertEquals(primary, device); pickedRoute = "USB" },
                                                onBluetooth = {}, onRemove = {}, onConnectionSettings = {},
                                                disconnectTimes=if(compact)mapOf(peer.deviceId to 1_790_000_000L) else emptyMap()
                                            ) {
                                                PhoneRow("大文件断点续传") {}
                                                LanSpeedControl(speed.value,
                                                    onStart = { speed.value = speed.value.copy(running = true, detail = "正在接收 16 MiB 测试文件") },
                                                    onCancel = { speed.value = speed.value.copy(running = false, detail = "已取消测速") })

                                            }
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
            node("本机测试名称")
            node("本机移动设备")
            tap("本机连接")
            assertEquals(false,localPower)
            node("发送至 末夜")
            tap("扫码")
            assertEquals(PhoneAction.ScanPairing,action)
            screenshot("connection-device-home.png")
            tap("发图片和视频")
            assertEquals(true, media)
            tap("发文件")
            assertEquals(false, media)
            assertEquals(primary,pickedDevice)
            tap("管理全部设备 · 2 台")
            assertEquals(PhoneAction.Devices, action)
            tap("共享剪贴板开关", scroll = true)
            assertEquals(false, clipboard)
            tap("通知同步开关", scroll = true)
            assertEquals(false, notifications)

            show(home = false)
            node("已断开")
            show(home = false, compact = true)
            node("我的设备 · 2")
            node("${deviceDisconnectTime(1_790_000_000L)} 断开")
            screenshot("connection-device-management.png")
            show(home=false,compact=true,light=true)
            node("重新连接")
            screenshot("connection-device-management-light.png")
            tap("＋ 添加设备")
            assertTrue(added)
            node("电脑")
            node("移动设备")
            val texts=tree(ui.rootInActiveWindow).map { it.text?.toString() }
            assertFalse("暂停连接" in texts || "本机 · Wi-Fi 已连接" in texts)
            val lastTransfer=Rect().also(node("局域网测速",scroll=true)::getBoundsInScreen)
            val helpRow=Rect().also(node("查看连接帮助",scroll=true)::getBoundsInScreen)
            assertTrue("帮助行应位于所有传输入口之后",helpRow.top>=lastTransfer.bottom)
            tap("局域网测速", scroll = true)
            node("正在测速", scroll = true)
            node("正在接收 16 MiB 测试文件", scroll = true)
            tap("取消测速", scroll = true)
            node("已取消测速", scroll = true)
            tap("重新连接")
            assertEquals(peer, joined)

            tap("末夜 设备详情")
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

            tap("关闭")
            show(home = false, compact = true, busy = true)
            assertCannotClick("重新连接")
            tap("末夜 设备详情")
            assertCannotClick("选择连接方式")
            tap("关闭")

            show(home = false, groupOnly = true)
            node("已连接 · 中继")
            tap("极光 设备详情")
            node("已连接 · 中继")
            tap("关闭")
            show(home = false, meshOnline = true)
            node("已连接 · Wi-Fi")
            node("已连接 · 蓝牙")
            screenshot("connection-multi-device.png")
            tap("极光 设备详情")
            node("极光")
            val detail = tree(ui.rootInActiveWindow)
            assertFalse(detail.any { it.isEditable || it.text?.toString() in setOf("设为当前设备", "保存名称") })
            tap("关闭")
            tap("查看连接帮助", scroll = true)
            node("连接帮助")
        } finally {
            instrument.runOnMainSync { activity.finish() }
        }
    }
}
