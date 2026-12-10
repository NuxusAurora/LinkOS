package dev.linkos.app.ui

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.MainActivity
import dev.linkos.core.ChatMessage
import dev.linkos.core.ChatState
import dev.linkos.core.PairingState
import dev.linkos.core.TransferState
import dev.linkos.core.TrustedComputer
import java.io.File
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Layout fixture only. It never updates the trust store or establishes a device session. */
@RunWith(AndroidJUnit4::class)
class ChatConnectionLayoutDeviceTest {
    @Test
    fun connectionStateControlsTheComposerAndPreservesTheCurrentPeer() {
        val instrument = InstrumentationRegistry.getInstrumentation()
        val ui = instrument.uiAutomation
        val monitor = instrument.addMonitor(MainActivity::class.java.name, null, false)
        instrument.targetContext.startActivity(Intent(instrument.targetContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        val activity = checkNotNull(monitor.waitForActivityWithTimeout(8_000)) as MainActivity
        instrument.removeMonitor(monitor)
        val phone = TrustedComputer("phone", "测试手机", "", "wss://192.168.1.2:53317/linkos", 0)
        val tablet = TrustedComputer("tablet", "测试平板", "", "wss://192.168.1.3:53317/linkos", 0)
        val offline = TrustedComputer("offline", "离线电脑", "", tablet.endpoint, 0)
        val state = mutableStateOf(PairingState(
            devices = listOf(phone, tablet, offline), loaded = true, busy = true,
            message = "正在连接并验证 · Wi-Fi", connectingId = phone.deviceId, connectingName = phone.deviceName,
        ))
        val online=mutableStateOf(emptySet<String>())
        val messages = mutableStateOf(emptyList<ChatMessage>())
        val camera=AtomicReference<Boolean?>()
        val switched=AtomicReference<String?>()
        val cancelled = AtomicInteger()
        val sent = AtomicReference<String?>()
        val copied = AtomicReference<String?>()

        fun tree(node: AccessibilityNodeInfo?): List<AccessibilityNodeInfo> =
            if (node == null) emptyList() else listOf(node) + (0 until node.childCount).flatMap { tree(node.getChild(it)) }

        fun node(label: String, matches: (AccessibilityNodeInfo) -> Boolean = { true }): AccessibilityNodeInfo {
            val deadline = System.nanoTime() + 8_000_000_000
            do {
                ui.clearCache()
                tree(ui.rootInActiveWindow).firstOrNull {
                    (label in it.text?.toString().orEmpty().lines() || label in it.contentDescription?.toString().orEmpty().lines()) && matches(it)
                }?.let { return it }
                Thread.sleep(75)
            } while (System.nanoTime() < deadline)
            val visible = tree(ui.rootInActiveWindow).joinToString {
                "${it.text}/${it.contentDescription} (enabled=${it.isEnabled}, editable=${it.isEditable})"
            }
            error("Chat control missing: $label. Visible nodes: $visible")
        }

        fun click(label: String) {
            var target: AccessibilityNodeInfo? = node(label)
            while (target != null && !target.isClickable) target = target.parent
            assertTrue("Chat control was not clickable: $label",
                target?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true)
        }

        fun editableInput(): AccessibilityNodeInfo {
            node("消息输入")
            val deadline = System.nanoTime() + 5_000_000_000
            do {
                ui.clearCache()
                tree(ui.rootInActiveWindow).firstOrNull { it.isEnabled && it.isEditable }?.let { return it }
                Thread.sleep(75)
            } while (System.nanoTime() < deadline)
            error("The message composer has no enabled input")
        }

        fun hasSendAction(): Boolean = generateSequence(node("发送")) { it.parent }.any { node ->
            node.isEnabled && node.actionList.any { it.id == AccessibilityNodeInfo.ACTION_CLICK }
        }

        try {
            instrument.runOnMainSync {
                activity.setContent {
                    PhoneTheme(monochrome = true) {
                        Surface(Modifier.fillMaxSize().safeDrawingPadding(), color = MaterialTheme.colorScheme.surfaceContainerLow) {
                            val current = state.value
                            ChatScreen(
                                current, ChatState(connectedId = current.connectedId, messages = messages.value), emptyList(),
                                onSend = { sent.set(it); true }, onCopy = { copied.set(it) }, onPick = {}, onOpen = {},
                                onTakePhoto={camera.set(it)},
                                shared=dev.linkos.core.SharedChatState(members=online.value,online=online.value),
                                onSwitchPeer={switched.set(it.deviceId)}, onConnection = {}, transfer = TransferState(connectedId = current.connectedId),
                                onCancelConnection = {
                                    cancelled.incrementAndGet()
                                    state.value = state.value.copy(busy = false, connectingId = null, connectingName = "",
                                        message = "等待设备连接")
                                },
                            )
                        }
                    }
                }
            }
            node("测试手机")
            node("正在连接并验证 · Wi-Fi")
            node("还没有消息")
            ui.takeScreenshot()?.let { bitmap ->
                instrument.targetContext.cacheDir.let { directory ->
                    File(directory, "chat-connecting-layout.png").outputStream().use {
                        bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
                    }
                }
                bitmap.recycle()
            }
            node("消息输入")
            assertTrue("Connecting without a peer must block editing", tree(ui.rootInActiveWindow).none { it.isEditable })
            assertFalse("Sending requires a connected peer", hasSendAction())
            click("取消")
            editableInput()
            assertEquals(1, cancelled.get())
            click("共享会话")
            assertTrue(tree(ui.rootInActiveWindow).none { it.text?.toString()=="成员" })
            assertFalse("Sending to a shared session requires an online member", hasSendAction())
            click("收到的文件")
            node("暂无收到的文件")
            click("消息")

            instrument.runOnMainSync {
                state.value = state.value.copy(connectedId = phone.deviceId, activeEndpoint = phone.endpoint,
                    connectingId = tablet.deviceId, connectingName = tablet.deviceName, busy = true)
            }
            node("测试手机")
            node("正在连接 测试平板")
            click("添加图片、视频或文件")
            node("图片和视频");node("文件");click("拍照")
            assertEquals(false,camera.get())
            instrument.runOnMainSync { online.value=setOf(phone.deviceId,tablet.deviceId) }
            click("共享会话")
            click("添加图片、视频或文件");click("拍照")
            assertEquals(true,camera.get())
            click("消息")
            val composer = editableInput()
            assertTrue(composer.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "当前会话仍可发送")
            }))
            click("发送")
            assertNotEquals("当前会话仍可发送", editableInput().text?.toString())
            assertEquals("当前会话仍可发送", sent.get())

            val multiline = "文件已经准备好了。\n这一行用于检查复制按钮的位置。\n最后一行"
            instrument.runOnMainSync {
                messages.value = listOf(
                    ChatMessage("short", phone.deviceId, "你好", false, "received", 1),
                    ChatMessage("long", phone.deviceId, multiline, false, "received", 2),
                    ChatMessage("failed", phone.deviceId, "我发的消息", true, "failed", 3),
                )
            }
            val shortBody = Rect().also(node("你好")::getBoundsInScreen)
            val longBody = Rect().also(node("最后一行")::getBoundsInScreen)
            node("未送达")
            ui.clearCache()
            val chatNodes = tree(ui.rootInActiveWindow)
            assertEquals("私聊收件气泡无需重复显示设备名", 1, chatNodes.count { it.text?.toString() == phone.deviceName })
            assertTrue("复制应显示为有无障碍名称的图标", chatNodes.none { it.text?.toString() == "复制" })
            val copyTargets = chatNodes.filter { it.contentDescription?.toString() == "复制消息" && it.isClickable }
                .map { it to Rect().also(it::getBoundsInScreen) }.sortedBy { it.second.centerY() }
            assertEquals(3, copyTargets.size)
            assertTrue(copyTargets[0].second.centerX() > shortBody.centerX())
            assertTrue(copyTargets[0].second.centerY() in shortBody.top..shortBody.bottom)
            assertTrue("多行消息的复制按钮应贴近最后一行", copyTargets[1].second.centerY() > longBody.centerY())
            ui.takeScreenshot()?.let { screenshot ->
                File(instrument.targetContext.cacheDir, "chat-copy-bubble.png").outputStream().use {
                    screenshot.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
                screenshot.recycle()
            }
            assertTrue(copyTargets[0].first.performAction(AccessibilityNodeInfo.ACTION_CLICK))
            instrument.waitForIdleSync()
            assertEquals("你好", copied.get())
            val longCopy = copyTargets[1].second
            ui.executeShellCommand("input tap ${longCopy.centerX()} ${longCopy.centerY()}").use {
                java.io.FileInputStream(it.fileDescriptor).readBytes()
            }
            instrument.waitForIdleSync()
            assertEquals(multiline, copied.get())

            instrument.runOnMainSync {
                messages.value = emptyList()
                state.value=state.value.copy(androidPeer=true,connectingId=null,connectingName="",busy=false,
                    meshEndpoints=mapOf(tablet.deviceId to tablet.endpoint),mobileNeighbours=emptySet())
            }
            node("测试手机")
            assertNull("看到其他在线设备时继续保留当前会话", switched.get())
            click("切换")
            click("测试平板")
            node("切换")
            node("测试平板")
            assertEquals("手动选择在线电脑",tablet.deviceId,switched.get())
            val currentRow = generateSequence(node("测试平板")) { it.parent }.first { it.isClickable }
            val bounds = android.graphics.Rect().also(currentRow::getBoundsInScreen)
            // Tap the icon side of the row, away from both the title and trailing action.
            ui.executeShellCommand("input tap ${bounds.left + 5} ${bounds.centerY()}").use {
                java.io.FileInputStream(it.fileDescriptor).readBytes()
            }
            node("测试手机")
            node("离线电脑")
            ui.waitForIdle(350,3000)
            val rows = listOf("测试平板","测试手机","离线电脑").map { label ->
                val row = generateSequence(node(label)) { it.parent }.first { it.isClickable }
                android.graphics.Rect().also(row::getBoundsInScreen)
            }.sortedBy { it.top }
            rows.zipWithNext().forEach { (a,b) -> assertEquals("设备行紧贴排列",a.bottom,b.top) }
            assertEquals("共享会话仅在页签出现",1,tree(ui.rootInActiveWindow).count { it.text?.toString()=="共享会话" })
            ui.takeScreenshot()?.let { screenshot ->
                val directory = instrument.targetContext.cacheDir
                File(directory, "chat-device-menu.png").outputStream().use {
                    screenshot.compress(Bitmap.CompressFormat.PNG, 100, it)
                }
                screenshot.recycle()
            }
            click("测试手机")
            node("测试手机")
            node("切换")
            assertEquals("切回已连接手机不重复发起连接", tablet.deviceId, switched.get())
            click("切换")
            click("离线电脑")
            node("切换")
            assertEquals(offline.deviceId, switched.get())
            assertFalse(hasSendAction())
            click("切换")
            click("共享会话")
            node("还没有共享消息")
            node("切换")
        } finally {
            instrument.runOnMainSync { activity.finish() }
        }
    }
}
