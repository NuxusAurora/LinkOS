package dev.linkos.app.clipboard

import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.MainActivity
import dev.linkos.core.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ClipboardDeviceTest {
    private val i=InstrumentationRegistry.getInstrumentation()
    private class Socket:SecureConnection {
        val sent=mutableListOf<String>()
        override val serverPublicKey=byteArrayOf()
        override suspend fun receive()=error("unused")
        override fun send(text:String){sent+=text}
        override fun close(){}
    }
    @Test fun nativeClipboardWriteSensitivityAndProtocolGates() {
        // Native adapter/extension test; this socket is not a device or authentication claim.
        i.targetContext.startActivity(Intent(i.targetContext,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("chat",true))
        val deadline=android.os.SystemClock.uptimeMillis()+10000
        while(i.uiAutomation.rootInActiveWindow?.packageName!=i.targetContext.packageName &&
            android.os.SystemClock.uptimeMillis()<deadline)Thread.sleep(80)
        assertEquals("LinkOS needs actual focus for the native read",i.targetContext.packageName,
            i.uiAutomation.rootInActiveWindow?.packageName?.toString())
        val access=AndroidClipboard(i.targetContext);val controller=ClipboardController(access);val socket=Socket()
        try {
            i.runOnMainSync {
                controller.setEnabled(true)
                controller.connected(PairingTarget("test adapter","a".repeat(64),"wss://127.0.0.1:53317/linkos"),socket)
                runBlocking {controller.frame(SessionFrame.Text(ClipboardProtocol.encode(ClipboardControl(type="clipboard_mode",enabled="on"))))}
                assertTrue(controller.otp("验证码：012345，请勿泄露"))
                assertEquals("012345",access.read())
                val clip=i.targetContext.getSystemService(ClipboardManager::class.java).primaryClip!!
                assertTrue(clip.description.extras!!.getBoolean("android.content.extra.IS_SENSITIVE"))
                assertFalse(controller.capture("012345"))
                controller.setEnabled(false);assertFalse(controller.otp("验证码 654321"))
                controller.disconnected(socket);assertFalse(controller.capture("offline"))
                i.targetContext.getSystemService(ClipboardManager::class.java).clearPrimaryClip()
            }
        } finally {access.close()}
    }
    @Test fun settingsReflectSavedChoiceOrDefaultOn() {
        val app=i.targetContext.applicationContext as dev.linkos.app.LinkApplication
        assertEquals(app.getSharedPreferences("linkos-chat",0).getBoolean("clipboard-enabled",true),app.runtime.clipboard.state.value.enabled)
        i.targetContext.startActivity(Intent(i.targetContext,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("chat",true))
        waitNode("消息输入")
        click(waitNode("设置"))
        click(waitNode("共享剪贴板"))
        assertNotNull(waitNode("共享剪贴板"));assertNotNull(waitNode("短信验证码自动复制"))
        assertNotNull(waitNode("同步当前剪贴板"))
        click(waitNode("返回"))
    }
    private fun tree(n:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> = if(n==null)emptyList() else listOf(n)+(0 until n.childCount).flatMap {tree(n.getChild(it))}
    private fun waitNode(label:String):AccessibilityNodeInfo {
        val deadline=System.currentTimeMillis()+15000
        while(System.currentTimeMillis()<deadline) {
            i.uiAutomation.waitForIdle(100,1000)
            if(android.os.Build.VERSION.SDK_INT>=34)i.uiAutomation.clearCache()
            val nodes=tree(i.uiAutomation.rootInActiveWindow)
            // A newer published build may offer an update before this local test.
            // Dismiss the notice; do not install another build during verification.
            nodes.firstOrNull {it.text?.toString()=="稍后"}?.let {click(it)}
            nodes.firstOrNull {it.text?.toString()==label || it.contentDescription?.toString()==label}?.let {return it}
            Thread.sleep(100)
        }
        error("Missing UI: "+label)
    }
    private fun click(n:AccessibilityNodeInfo){var target:AccessibilityNodeInfo?=n;while(target!=null && !target.isClickable)target=target.parent;assertTrue(target!!.performAction(AccessibilityNodeInfo.ACTION_CLICK))}
}
