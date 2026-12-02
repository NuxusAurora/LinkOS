package dev.linkos.app.ui

import android.content.Intent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.LinkApplication
import dev.linkos.app.MainActivity
import dev.linkos.core.PairingProtocol
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PeerPairingUiDeviceTest {
    private val i=InstrumentationRegistry.getInstrumentation()
    private fun tree(node:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> = if(node==null)emptyList() else listOf(node)+(0 until node.childCount).flatMap {tree(node.getChild(it))}
    private fun node(label:String):AccessibilityNodeInfo {
        val deadline=System.currentTimeMillis()+20_000
        while(System.currentTimeMillis()<deadline) {
            if(android.os.Build.VERSION.SDK_INT>=34)i.uiAutomation.clearCache()
            tree(i.uiAutomation.rootInActiveWindow).firstOrNull {it.text?.toString()==label || it.contentDescription?.toString()==label}?.let {return it}
            Thread.sleep(100)
        }
        error("Missing UI: $label")
    }
    private fun click(label:String){var n:AccessibilityNodeInfo?=node(label);while(n!=null && !n.isClickable)n=n.parent;assertTrue(n!!.performAction(AccessibilityNodeInfo.ACTION_CLICK))}
    private fun checkRenderedQr(expected: String, filename: String) {
        val bitmap = i.uiAutomation.takeScreenshot()!!
        try {
            val pixels = IntArray(bitmap.width * bitmap.height)
            bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
            val source = com.google.zxing.RGBLuminanceSource(bitmap.width, bitmap.height, pixels)
            val decoded = com.google.zxing.qrcode.QRCodeReader().decode(
                com.google.zxing.BinaryBitmap(com.google.zxing.common.HybridBinarizer(source)))
            assertTrue("Screenshot must encode the current invitation", expected == decoded.text)
            java.io.File(i.targetContext.filesDir, filename).outputStream().use {
                bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
            }
        } finally { bitmap.recycle() }
    }

    @Test fun homeScanOpensThePairingCameraDirectly() {
        val context=i.targetContext
        context.startActivity(Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        val monitor=i.addMonitor(com.journeyapps.barcodescanner.CaptureActivity::class.java.name,null,false)
        try {
            click("扫码")
            val scanner=checkNotNull(monitor.waitForActivityWithTimeout(5000)){"扫码应直接打开配对相机"}
            assertTrue(scanner is com.journeyapps.barcodescanner.CaptureActivity)
            i.runOnMainSync {scanner.finish()}
        } finally {i.removeMonitor(monitor)}
    }

    @Test fun invitationIsScannableAndDismissesWithoutSavingCredentials() {
        val context=i.targetContext
        val runtime=(context.applicationContext as LinkApplication).runtime
        val wasPaused=runtime.controller.state.value.automaticPaused
        context.startActivity(Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        try {
            i.runOnMainSync {runtime.controller.disconnect()}
            click("管理全部设备 · ${runtime.controller.state.value.devices.size} 台");click("＋ 添加设备");node("添加设备")
            val originalPolicy = runtime.controller.state.value.policy
            try {
                i.runOnMainSync { runtime.setTransports(false, true) }
                click("显示二维码")
                node("LinkOS 绑定二维码")
                val state = runtime.controller.state.value
                val address = PairingProtocol.parseQr(state.pairingQr, System.currentTimeMillis()/1000).endpoint
                assertEquals(PairingProtocol.ANDROID_PEER_BLUETOOTH_INVITE, address)
                node("LinkOS 绑定二维码")
                checkRenderedQr(state.pairingQr, "bt-peer-ui.png")
                click("关闭")
                node("添加设备")
                assertTrue(runtime.controller.state.value.pairingQr.isEmpty())
            } finally {
                i.runOnMainSync { runtime.setTransports(originalPolicy.wifi, originalPolicy.bluetooth) }
            }
            val deadline=System.currentTimeMillis()+15_000
            while(runtime.controller.state.value.localEndpoint.isEmpty() && System.currentTimeMillis()<deadline)Thread.sleep(100)
            click("显示二维码");node("绑定另一台安卓设备");node("LinkOS 绑定二维码")
            val state=runtime.controller.state.value
            assertTrue(state.pairingQr.isNotEmpty())
            assertEquals(state.localEndpoint,PairingProtocol.parseQr(state.pairingQr,System.currentTimeMillis()/1000).endpoint)
            checkRenderedQr(state.pairingQr, "android-peer-ui.png")
            click("关闭");Thread.sleep(150);assertEquals("",runtime.controller.state.value.pairingQr)
        } finally {i.runOnMainSync {runtime.controller.cancelPairing();if(!wasPaused)runtime.controller.allowAutomatic()}}
    }
    @Test fun sharedChatHasAnExplicitMemberPicker() {
        val context = i.targetContext
        context.startActivity(Intent(context, MainActivity::class.java).addFlags(
            Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        click("聊天")
        click("共享会话")
        click("成员")
        node("共享会话成员")
        node("在对方设备上也选中本机即可共享新消息。")
        click("取消")
        node("共享会话")
    }
}
