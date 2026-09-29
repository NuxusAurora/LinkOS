package dev.linkos.app.ui

import android.content.Intent
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.MainActivity
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ModuleNavigationDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val automation get() = instrumentation.uiAutomation

    @Test fun twoDestinationsKeepDraftAndPreferencesAccessible() {
        launchChat()
        assertNotNull(node("连接设备"))
        assertTrue(nodes("互传").isEmpty())
        assertTrue(nodes("附近").isEmpty())
        val input = messageInput()
        assertTrue(input.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "module draft 123")
        }))
        click("连接")
        assertNotNull(node("扫码绑定"))
        assertTrue(nodes("附近的电脑").isEmpty())
        assertTrue(nodes("自动连接").isEmpty())
        click("连接设置")
        assertNotNull(node("Wi-Fi 连接通道"))
        assertNotNull(node("系统蓝牙设置"))
        click("收起设置")
        assertNotNull(node("连接设置"))
        assertTrue(nodes("Wi-Fi 连接通道").isEmpty())
        click("聊天")
        assertEquals("module draft 123", messageInput().text?.toString())
        click("设置")
        assertNotNull(node("后台灵动胶囊"))
        assertNotNull(node("可信设备自动接收"))
        click("完成")
        messageInput().performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "")
        })
    }

    @Test fun backgroundChatIntentOpensUnifiedConversation() {
        launchChat()
        click("连接")
        assertNotNull(node("扫码绑定"))
        launchChat()
        assertNotNull(node("消息输入"))
        assertNotNull(node("连接设备"))
    }

    private fun launchChat() {
        instrumentation.targetContext.startActivity(Intent(instrumentation.targetContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("chat", true))
        assertNotNull(node("消息输入"))
    }

    private fun tree(root: AccessibilityNodeInfo?): List<AccessibilityNodeInfo> {
        if(root == null) return emptyList()
        return listOf(root) + (0 until root.childCount).flatMap {tree(root.getChild(it))}
    }

    private fun nodes(label: String): List<AccessibilityNodeInfo> =
        tree(automation.rootInActiveWindow)
            .filter {it.text?.toString() == label || it.contentDescription?.toString() == label}

    private fun messageInput(): AccessibilityNodeInfo {
        assertNotNull(node("消息输入"))
        return tree(automation.rootInActiveWindow).single {it.isEditable}
    }

    private fun node(label: String): AccessibilityNodeInfo? {
        val until = System.currentTimeMillis() + 15000
        do {
            automation.waitForIdle(100, 1000)
            nodes(label).firstOrNull()?.let {return it}
            Thread.sleep(100)
        } while(System.currentTimeMillis() < until)
        println("Missing $label: " + tree(automation.rootInActiveWindow).joinToString {"${it.className}:${it.text}:${it.contentDescription}:${it.actionList}"})
        return null
    }

    private fun click(label: String) {
        assertNotNull(node(label))
        val target = nodes(label).lastOrNull {it.isClickable} ?: nodes(label).last().let {
            var parent = it.parent
            while(parent != null && !parent.isClickable) parent = parent.parent
            parent
        }
        assertNotNull("Clickable $label", target)
        assertTrue(target!!.performAction(AccessibilityNodeInfo.ACTION_CLICK))
        automation.waitForIdle(100, 3000)
    }
}
