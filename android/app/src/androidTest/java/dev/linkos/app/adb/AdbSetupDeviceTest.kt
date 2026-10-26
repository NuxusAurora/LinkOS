package dev.linkos.app.adb

import android.content.ActivityNotFoundException
import android.content.Intent
import android.provider.Settings
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.net.InetAddress

@RunWith(AndroidJUnit4::class)
class AdbSetupDeviceTest {
    private val instrumentation=InstrumentationRegistry.getInstrumentation()
    private val context get()=instrumentation.targetContext
    @Test fun addressSnapshotRejectsUnusableAddressesAndClearsDisconnectedWifi() {
        val info=WirelessAdbPlatform.select(listOf(listOf("192.168.1.4","127.0.0.1","0.0.0.0","169.254.1.1","224.0.0.1","::1","fe80::1","192.168.1.4").map(InetAddress::getByName)))
        assertEquals(listOf("192.168.1.4"),info.addresses)
        assertEquals("未连接 Wi-Fi",WirelessAdbPlatform.select(emptyList()).status)
        assertTrue(WirelessAdbPlatform.select(emptyList()).addresses.isEmpty())
        assertEquals("当前 Wi-Fi 没有 IPv4 地址",WirelessAdbPlatform.select(listOf(listOf(InetAddress.getByName("fe80::1")))).status)
    }
    @Test fun settingsNavigationFallsBackWithoutEnablingDebugging() {
        val actions=mutableListOf<String?>()
        assertEquals(AdbSettingsDestination.Developer,WirelessAdbPlatform.open {intent->
            actions+=intent.action
            if(actions.size==1)throw ActivityNotFoundException()
            assertEquals(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS,intent.action)
            assertEquals("toggle_adb_wireless",intent.getStringExtra(":settings:fragment_args_key"))
        })
        assertEquals(2,actions.size)
        assertEquals(AdbSettingsDestination.Settings,WirelessAdbPlatform.open {intent->if(intent.action!=Settings.ACTION_SETTINGS)throw SecurityException()})
        assertEquals(AdbSettingsDestination.Unavailable,WirelessAdbPlatform.open {throw ActivityNotFoundException()})
        var disabledAction:String?=null
        assertEquals(AdbSettingsDestination.Settings,WirelessAdbPlatform.open(false){disabledAction=it.action})
        assertEquals(Settings.ACTION_SETTINGS,disabledAction)
    }
    @Test fun settingsEntryShowsLiveWifiAddressAndSystemPairingStatus() {
        val activity=instrumentation.startActivitySync(Intent(context,dev.linkos.app.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        try {
            click("设置");click("ADB")
            assertNotNull(find("Wi-Fi IP"));assertNotNull(find("刷新地址"));assertNotNull(find("打开无线调试"))
            val info=WirelessAdbPlatform.read(context)
            assertNotNull(find(info.status))
            info.addresses.forEach {address->assertTrue(nodes().any {it.text?.toString()?.contains(address)==true})}
            click("刷新地址")
            assertNotNull(find(WirelessAdbPlatform.read(context).status))
            // Only explicit taps may leave LinkOS; loading/refresh must remain here.
            assertTrue(nodes().any {it.packageName==context.packageName})
            click("返回")
            assertNotNull(find("设置"))
        }finally {instrumentation.runOnMainSync {activity.finish()}}
    }
    private fun tree(node:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> = if(node==null)emptyList()else listOf(node)+(0 until node.childCount).flatMap{tree(node.getChild(it))}
    private fun nodes():List<AccessibilityNodeInfo> {
        if(android.os.Build.VERSION.SDK_INT>=34)instrumentation.uiAutomation.clearCache()
        return tree(instrumentation.uiAutomation.rootInActiveWindow)
    }
    private fun find(label:String):AccessibilityNodeInfo? {
        val until=System.currentTimeMillis()+10000
        do {
            instrumentation.uiAutomation.waitForIdle(100,1000)
            nodes().firstOrNull {it.text?.toString()==label || it.contentDescription?.toString()==label}?.let{return it}
            nodes().firstOrNull {it.isScrollable}?.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
            Thread.sleep(100)
        }while(System.currentTimeMillis()<until)
        return null
    }
    private fun click(label:String) {
        var node=find(label) ?: error("Missing $label")
        while(!node.isClickable)node=node.parent ?: error("Not clickable: $label")
        assertTrue(node.performAction(AccessibilityNodeInfo.ACTION_CLICK))
        instrumentation.uiAutomation.waitForIdle(100,2000)
    }
}
