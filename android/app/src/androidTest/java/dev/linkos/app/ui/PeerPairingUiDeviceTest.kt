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
    @Test fun invitationIsScannableAndDismissesWithoutSavingCredentials() {
        val context=i.targetContext
        val runtime=(context.applicationContext as LinkApplication).runtime
        val wasPaused=runtime.controller.state.value.automaticPaused
        context.startActivity(Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        try {
            i.runOnMainSync {runtime.controller.disconnect()}
            click("＋ 添加");node("添加设备")
            if (runtime.controller.state.value.policy.bluetooth) {
                assertTrue(node("蓝牙二维码").isEnabled)
            }
            val deadline=System.currentTimeMillis()+15_000
            while(runtime.controller.state.value.localEndpoint.isEmpty() && System.currentTimeMillis()<deadline)Thread.sleep(100)
            click("显示二维码");node("绑定另一台安卓设备");node("LinkOS 绑定二维码")
            val state=runtime.controller.state.value
            assertTrue(state.pairingQr.isNotEmpty())
            assertEquals(state.localEndpoint,PairingProtocol.parseQr(state.pairingQr,System.currentTimeMillis()/1000).endpoint)
            val bitmap=i.uiAutomation.takeScreenshot()!!
            val pixels=IntArray(bitmap.width*bitmap.height);bitmap.getPixels(pixels,0,bitmap.width,0,0,bitmap.width,bitmap.height)
            val qr=com.google.zxing.qrcode.QRCodeReader().decode(com.google.zxing.BinaryBitmap(com.google.zxing.common.HybridBinarizer(com.google.zxing.RGBLuminanceSource(bitmap.width,bitmap.height,pixels)))).text
            assertTrue("Screenshot QR must preserve the full UTF-8 invitation",state.pairingQr==qr)
            java.io.File(context.filesDir,"android-peer-ui.png").outputStream().use {bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)};bitmap.recycle()
            click("关闭");Thread.sleep(150);assertEquals("",runtime.controller.state.value.pairingQr)
        } finally {i.runOnMainSync {runtime.controller.cancelPairing();if(!wasPaused)runtime.controller.allowAutomatic()}}
    }
}
