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

    @Test fun threeDestinationsKeepDraftAndPreferencesAccessible() {
        launchChat()
        assertNotNull(node("连接设备"))
        assertTrue(nodes("互传").isEmpty())
        assertTrue(nodes("附近").isEmpty())
        val input = messageInput()
        assertTrue(input.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "module draft 123")
        }))
        openDevices()
        assertNotNull(node("扫码绑定"))
        assertNotNull(node("密钥绑定"))
        assertTrue(nodes("附近的电脑").isEmpty())
        assertTrue(nodes("自动连接").isEmpty())
        click("设置")
        click("连接方式")
        assertNotNull(node("Wi-Fi 连接通道"))
        assertNotNull(node("系统蓝牙设置"))
        click("返回")
        assertNotNull(node("本机名称"))
        click("聊天")
        assertEquals("module draft 123", messageInput().text?.toString())
        click("设置")
        assertNotNull(node("可信设备自动接收"))
        click("后台胶囊")
        assertNotNull(node("后台灵动胶囊"))
        click("聊天")
        messageInput().performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, "")
        })
    }

    @Test fun backgroundChatIntentOpensUnifiedConversation() {
        launchChat()
        openDevices()
        assertNotNull(node("扫码绑定"))
        launchChat()
        assertNotNull(node("消息输入"))
        assertNotNull(node("连接设备"))
    }

    @Test fun keyDialogPreservesLeadingZeroRejectsInvalidInputAndClearsOnCancel() {
        val previousInfo = automation.serviceInfo
        automation.serviceInfo = android.accessibilityservice.AccessibilityServiceInfo().apply {
            flags = previousInfo.flags or android.accessibilityservice.AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            eventTypes = previousInfo.eventTypes
            feedbackType = previousInfo.feedbackType
        }
        try {
        launchChat()
        openDevices()
        click("密钥绑定")
        assertNotNull(node("5 位数字密码"))
        fun roots(): List<AccessibilityNodeInfo> {
            // Dialog window IDs can be reused; never assert against cached nodes from the closed dialog.
            if(android.os.Build.VERSION.SDK_INT >= 34) automation.clearCache()
            return (automation.windows.sortedByDescending { it.layer }.mapNotNull { it.root } +
                listOfNotNull(automation.rootInActiveWindow)).filter { it.refresh() }
        }
        fun failureSnapshot() {
            println("KEY_UI windows: " + roots().flatMap { tree(it) }.joinToString {
                "${it.windowId}:${it.className}:${it.text}:${it.contentDescription}:${it.isEditable}"
            })
            automation.takeScreenshot()?.let { bitmap ->
                java.io.File(instrumentation.targetContext.getExternalFilesDir(null), "key-ui-failure.png").outputStream().use {
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                }
                bitmap.recycle()
            }
        }
        fun input(): AccessibilityNodeInfo {
            val until = System.currentTimeMillis() + 5000
            do {
                roots().firstOrNull { root -> tree(root).any { it.text?.toString() == "5 位数字密码" } }?.let { root ->
                    tree(root).singleOrNull { it.isEditable }?.let { return it }
                }
                automation.waitForIdle(100, 1000)
                Thread.sleep(100)
            } while(System.currentTimeMillis() < until)
            error("Password dialog input missing; windows=" + automation.windows.joinToString { "${it.type}:${it.layer}:${it.root?.packageName}" })
        }
        fun cancelDialog() {
            val labels = roots().flatMap { tree(it) }
            val target = labels.first { it.text?.toString() == "取消" }
            val bounds = android.graphics.Rect().also(target::getBoundsInScreen)
            val now = android.os.SystemClock.uptimeMillis()
            listOf(android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_UP).forEach { action ->
                val event = android.view.MotionEvent.obtain(now, android.os.SystemClock.uptimeMillis(), action,
                    bounds.exactCenterX(), bounds.exactCenterY(), 0)
                try { instrumentation.sendPointerSync(event) } finally { event.recycle() }
            }
            val until = System.currentTimeMillis() + 5000
            do {
                automation.waitForIdle(100, 1000)
                val current = roots()
                val shown = current.any { root ->
                    tree(root).any { it.text?.toString() == "5 位数字密码" }
                }
                if(!shown && current.any { root -> tree(root).any { it.text?.toString() == "扫码绑定" } }) return
                Thread.sleep(100)
            } while(System.currentTimeMillis() < until)
            failureSnapshot()
            fail("Password dialog did not close after tapping Cancel")
        }
        println("KEY_UI: dialog located")
        assertTrue(input().performAction(AccessibilityNodeInfo.ACTION_CLICK))
        automation.waitForIdle(100, 1000)
        fun enter(value: String) = input().performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, value)
        }).also { automation.waitForIdle(100, 1000) }
        fun expectValue(value: String) {
            val until = System.currentTimeMillis() + 5000
            do {
                automation.waitForIdle(100, 1000)
                val current = input().text?.toString().orEmpty()
                if(current == value) return
                Thread.sleep(100)
            } while(System.currentTimeMillis() < until)
            failureSnapshot()
            assertEquals(value, input().text?.toString())
        }
        instrumentation.sendStringSync("01234")
        expectValue("01234")
        println("KEY_UI: leading zero entered")
        assertTrue(enter("12a45"))
        expectValue("01234")
        println("KEY_UI: invalid input rejected")
        assertTrue(enter("123456"))
        expectValue("01234")
        automation.takeScreenshot()?.let { bitmap ->
            java.io.File(instrumentation.targetContext.getExternalFilesDir(null), "pairing-key-dialog.png").outputStream().use {
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
            bitmap.recycle()
        }
        cancelDialog()
        click("密钥绑定")
        expectValue("")
        println("KEY_UI: cancelled draft cleared")
        cancelDialog()
        } finally { automation.serviceInfo = previousInfo }
    }

    private fun launchChat() {
        instrumentation.targetContext.startActivity(Intent(instrumentation.targetContext, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("chat", true))
        assertNotNull(node("消息输入"))
    }

    private fun openDevices() { click("设备");click("＋ 添加") }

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
