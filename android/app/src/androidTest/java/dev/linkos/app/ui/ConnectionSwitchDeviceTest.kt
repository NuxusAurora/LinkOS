package dev.linkos.app.ui

import android.content.Intent
import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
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
        fun tree(n:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> = if(n==null)emptyList() else listOf(n)+(0 until n.childCount).flatMap{tree(n.getChild(it))}
        fun show(busy:Boolean,compact:Boolean=false,connected:Boolean=false,management:Boolean=false){instrument.runOnMainSync {activity.setContent {PhoneTheme {
            Surface(Modifier.fillMaxSize(),color=MaterialTheme.colorScheme.surfaceContainerLow){
                val density=LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density,if(compact)1.3f else density.fontScale)) {
                    Box(if(compact)Modifier.width(320.dp).fillMaxHeight() else Modifier.fillMaxSize()) {
                        val state=PairingState(devices=listOf(device),loaded=true,busy=busy,message="等待设备连接",
                            connectedId=if(connected)device.deviceId else null,activeEndpoint=if(connected)device.endpoint else "")
                        if(management) PairingScreen(state,{},{_,_->},{},{},{_,_->},{},{},{},{},true,{},showConfiguration=false)
                        else DeviceHome(state,TransferState(),ClipboardState(),NotificationState(),{},{},onTransport={d,bt->assertEquals(device,d);selected=bt})
                    }
                }
            }
        }}};instrument.waitForIdleSync()
            val expected=if(connected) "已连接" else if(busy) "正在连接设备" else "重新连接设备"
            val until=System.currentTimeMillis()+5000
            do {
                ui.waitForIdle(100,1000);ui.clearCache()
                val nodes=tree(ui.rootInActiveWindow)
                val present=nodes.any {it.contentDescription?.toString()==expected || it.text?.toString()==expected}
                if(present) return
                Thread.sleep(50)
            } while(System.currentTimeMillis()<until)
            error("UI did not reach $expected: "+tree(ui.rootInActiveWindow).joinToString {"${it.text}/${it.contentDescription}"})
        }
        fun button(label:String,ready:(AccessibilityNodeInfo)->Boolean={true}):AccessibilityNodeInfo {
            val until=System.currentTimeMillis()+5000
            do {ui.waitForIdle(100,1000);ui.clearCache();var node=tree(ui.rootInActiveWindow).firstOrNull{it.contentDescription?.toString()==label || it.text?.toString()==label}
                while(node!=null && !node.isClickable)node=node.parent
                if(node!=null && ready(node))return node
                Thread.sleep(100)
            }while(System.currentTimeMillis()<until)
            error("Missing ready $label: "+tree(ui.rootInActiveWindow).joinToString {"${it.text}/${it.contentDescription} checked=${it.isChecked} enabled=${it.isEnabled}"})
        }
        fun sameRow(label:String) {
            val action=Rect().also(button(label)::getBoundsInScreen)
            val wifi=Rect().also(button("切换到Wi-Fi")::getBoundsInScreen)
            val bluetooth=Rect().also(button("切换到蓝牙")::getBoundsInScreen)
            assertEquals(action.top,wifi.top);assertEquals(wifi.top,bluetooth.top)
            assertEquals(action.height(),wifi.height());assertEquals(wifi.height(),bluetooth.height())
            assertTrue(action.right<=wifi.left);assertTrue(wifi.right<=bluetooth.left)
        }
        fun screenshot(name:String) {
            ui.takeScreenshot()?.let {image->java.io.File(instrument.targetContext.getExternalFilesDir(null),name).outputStream().use{image.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)};image.recycle()}
        }
        try {
            show(false)
            val wifi=button("切换到Wi-Fi");val bluetooth=button("切换到蓝牙")
            assertTrue(wifi.isEnabled);assertTrue(bluetooth.isEnabled)
            assertTrue(Rect().also(wifi::getBoundsInScreen).height()>0)
            sameRow("重新连接设备")
            assertTrue(bluetooth.performAction(AccessibilityNodeInfo.ACTION_CLICK));instrument.waitForIdleSync();assertEquals(true,selected)
            assertTrue(button("切换到Wi-Fi").performAction(AccessibilityNodeInfo.ACTION_CLICK));instrument.waitForIdleSync();assertEquals(false,selected)
            screenshot("connection-switch.png")
            show(true);sameRow("正在连接设备");assertFalse(button("切换到Wi-Fi").isEnabled);assertFalse(button("切换到蓝牙").isEnabled)
            show(false,compact=true);sameRow("重新连接设备");screenshot("connection-inline-compact.png")
            show(true,compact=true);sameRow("正在连接设备");screenshot("connection-inline-busy.png")
            // Material3 FilterChip exposes the Checkbox role to Android accessibility.
            show(false,connected=true);screenshot("connection-inline-connected.png");assertTrue(button("切换到Wi-Fi"){it.isChecked}.isChecked)
            show(false,compact=true,management=true);sameRow("重新连接设备");screenshot("connection-inline-management.png")
        } finally {instrument.runOnMainSync {activity.finish()}}
    }
}
