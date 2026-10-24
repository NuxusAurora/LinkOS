package dev.linkos.app.ui

import android.content.Intent
import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.MainActivity
import dev.linkos.core.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Isolated UI fixture only; never inserts a device into application trust or opens a transport. */
@RunWith(AndroidJUnit4::class)
class ConnectionSwitchDeviceTest {
    @Test fun deviceCardExposesBothRoutesAndDisablesWhileConnecting() {
        val instrument=InstrumentationRegistry.getInstrumentation();val ui=instrument.uiAutomation
        val monitor=instrument.addMonitor(MainActivity::class.java.name,null,false)
        instrument.targetContext.startActivity(Intent(instrument.targetContext,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        val activity=monitor.waitForActivityWithTimeout(8000) as MainActivity
        instrument.removeMonitor(monitor)
        val device=TrustedComputer("fixture","界面测试电脑","","wss://192.168.1.2:53317/linkos",0,"bt://02:12:34:56:78:9A/linkos")
        var selected:Boolean?=null
        fun show(busy:Boolean){instrument.runOnMainSync {activity.setContent {PhoneTheme {
            Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.surfaceContainerLow){
                DeviceHome(PairingState(devices=listOf(device),loaded=true,busy=busy,message="等待设备连接"),TransferState(),ClipboardState(),NotificationState(),{},{},onTransport={d,bt->assertEquals(device,d);selected=bt})
            }
        }}};instrument.waitForIdleSync()}
        fun tree(n:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> = if(n==null)emptyList() else listOf(n)+(0 until n.childCount).flatMap{tree(n.getChild(it))}
        fun button(label:String):AccessibilityNodeInfo {
            val until=System.currentTimeMillis()+5000
            do {ui.waitForIdle(100,1000);ui.clearCache();var node=tree(ui.rootInActiveWindow).firstOrNull{it.contentDescription?.toString()==label}
                while(node!=null && !node.isClickable)node=node.parent
                if(node!=null)return node
                Thread.sleep(100)
            }while(System.currentTimeMillis()<until)
            error("Missing $label")
        }
        try {
            show(false)
            val wifi=button("切换到Wi-Fi");val bluetooth=button("切换到蓝牙")
            assertTrue(wifi.isEnabled);assertTrue(bluetooth.isEnabled)
            assertTrue(Rect().also(wifi::getBoundsInScreen).height()>0)
            assertTrue(bluetooth.performAction(AccessibilityNodeInfo.ACTION_CLICK));instrument.waitForIdleSync();assertEquals(true,selected)
            assertTrue(button("切换到Wi-Fi").performAction(AccessibilityNodeInfo.ACTION_CLICK));instrument.waitForIdleSync();assertEquals(false,selected)
            ui.takeScreenshot()?.let {image->java.io.File(instrument.targetContext.getExternalFilesDir(null),"connection-switch.png").outputStream().use{image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)};image.recycle()}
            show(true);assertFalse(button("切换到Wi-Fi").isEnabled);assertFalse(button("切换到蓝牙").isEnabled)
        } finally {instrument.runOnMainSync {activity.finish()}}
    }
}
