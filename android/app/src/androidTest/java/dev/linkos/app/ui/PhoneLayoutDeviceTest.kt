package dev.linkos.app.ui

import android.content.Intent
import android.graphics.Rect
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import dev.linkos.app.MainActivity
import dev.linkos.app.transfer.ImagePickerContract
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhoneLayoutDeviceTest {
    private val instrumentation=InstrumentationRegistry.getInstrumentation()
    private val automation get()=instrumentation.uiAutomation

    @Test fun mediaSendEntryAndSystemPickerAcceptImagesAndVideos() {
        launch()
        val label=find("发图片和视频")!!
        val bounds=Rect().also(label::getBoundsInScreen)
        assertTrue(bounds.width()>0 && bounds.height()>0)
        assertNotNull(find("发文件"))
        val context=instrumentation.targetContext
        val picker=ImagePickerContract().createIntent(context,PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
        assertNotEquals("image/*",picker.type)
        assertNotEquals("video/*",picker.type)
        if(picker.type=="*/*")assertArrayEquals(arrayOf("image/*","video/*"),picker.getStringArrayExtra(Intent.EXTRA_MIME_TYPES))
        assertNotNull(picker.resolveActivity(context.packageManager))
        context.startActivity(picker.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        automation.waitForIdle(300,5000)
        val deadline=System.currentTimeMillis()+5000
        var pickerVisible=false
        do {
            val root=freshTree().firstOrNull()
            pickerVisible=root!=null && root.packageName?.toString()!=context.packageName
            if(!pickerVisible)Thread.sleep(100)
        } while(!pickerVisible && System.currentTimeMillis()<deadline)
        assertTrue("System media picker should be visible",pickerVisible)
        automation.executeShellCommand("input keyevent KEYCODE_BACK").use { java.io.FileInputStream(it.fileDescriptor).readBytes() }
        assertNotNull(find("发图片和视频"))
    }

    @Test fun homeHasOfflineActionsAndSeparateFeatureDestinations() {
        launch(true)
        click("设备")
        assertNotNull(find("发图片和视频"));assertNotNull(find("发文件"))
        // No test device is inserted into the product. Offline send remains disabled.
        if(find("未绑定电脑",false)!=null || find("扫码或输入五位配对码",false)!=null) {
            assertFalse(clickable("发文件")!!.isEnabled)
        }
        for((entry,title) in listOf("屏幕投屏" to "屏幕投屏","共享耳机" to "共享耳机","摄像头与麦克风" to "摄像头与麦克风","共享文件夹" to "共享文件夹","通知同步" to "与可信设备同步")) {
            click(entry);assertNotNull(find(title));click("返回");assertNotNull(find("发文件"))
        }
        assertNull(find("拍照",false))
        click("设置");click("系统权限")
        assertNotNull(find("附近设备"));assertNotNull(find("悬浮显示"));assertNotNull(find("文件访问"))
    }

    @Test fun deviceHomeShowsSyncActionsWithoutTaskRelay() {
        launch(true)
        click("设备")
        assertNull(find("任务接力", false))
        if (find("通知同步", false) == null) {
            assertTrue(freshTree().any {
                it.isScrollable && it.performAction(AccessibilityNodeInfo.ACTION_SCROLL_FORWARD)
            })
        }
        assertNotNull(find("共享剪贴板"))
        assertNotNull(find("通知同步"))
        assertNull(find("任务接力", false))
    }

    @Test fun peripheralActionsUseTwoOrderedRowsAndScanWorksOffline() {
        launch()
        click("摄像头与麦克风")
        val scan=clickable("扫描")!!;val photo=clickable("拍照给电脑")!!
        val camera=clickable("开启摄像头")!!;val microphone=clickable("开启麦克风")!!
        assertTrue(scan.isEnabled);assertFalse(photo.isEnabled);assertFalse(camera.isEnabled);assertFalse(microphone.isEnabled)
        assertEquals(centerY(scan),centerY(photo))
        assertEquals(centerY(camera),centerY(microphone))
        assertTrue(centerY(camera)>centerY(scan))
    }

    @Test fun chatDraftAndFileSegmentSurviveNavigationAndActivityRecreation() {
        launch(true)
        val value="layout draft 20261016"
        assertTrue(editable().performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,Bundle().apply{putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,value)}))
        click("收到的文件")
        click("设置");click("共享剪贴板")
        assertNotNull(find("同步当前剪贴板"));assertNotNull(find("短信验证码自动复制"))
        click("设备");click("聊天")
        assertEquals(value,editable().text.toString())
        assertTrue(find("收到的文件")!!.isSelected || tree(automation.rootInActiveWindow).any{it.text?.toString()=="暂无收到的文件"})
        var activity:android.app.Activity?=null
        val monitor=instrumentation.addMonitor(MainActivity::class.java.name,null,false)
        // A new onNewIntent should target chat without losing its saved state.
        launch(true)
        assertEquals(value,editable().text.toString())
        instrumentation.runOnMainSync {
            val lifecycle=androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
            activity=lifecycle.getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED).firstOrNull()
            activity!!.recreate()
        }
        monitor.waitForActivityWithTimeout(5000)
        instrumentation.removeMonitor(monitor)
        assertNotNull(find("消息输入"))
        assertEquals(value,editable().text.toString())
        editable().performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,Bundle().apply{putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,"")})
    }

    private fun launch(chat:Boolean=false) {
        instrumentation.targetContext.startActivity(Intent(instrumentation.targetContext,MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("chat",chat))
        assertNotNull(find(if(chat)"消息输入" else "设备"))
    }
    private fun tree(root:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> = if(root==null)emptyList() else listOf(root)+(0 until root.childCount).flatMap{tree(root.getChild(it))}
    private fun centerY(node:AccessibilityNodeInfo)=Rect().also(node::getBoundsInScreen).centerY()
    private fun freshTree():List<AccessibilityNodeInfo> {if(android.os.Build.VERSION.SDK_INT>=34)automation.clearCache();return tree(automation.rootInActiveWindow)}
    private fun matches(label:String)=freshTree().filter{it.text?.toString()==label || it.contentDescription?.toString()==label}
    private fun find(label:String,wait:Boolean=true):AccessibilityNodeInfo? {
        val until=System.currentTimeMillis()+if(wait)10000 else 0
        do {automation.waitForIdle(100,1000);matches(label).firstOrNull()?.let{return it};Thread.sleep(100)}while(System.currentTimeMillis()<until)
        return null
    }
    private fun clickable(label:String):AccessibilityNodeInfo? {
        val n=matches(label).lastOrNull{it.isClickable}?:matches(label).lastOrNull()?:return null
        var current:AccessibilityNodeInfo?=n
        while(current!=null && !current.isClickable)current=current.parent
        return current
    }
    private fun click(label:String) {
        val until=System.currentTimeMillis()+10000
        do {automation.waitForIdle(100,1000);val target=clickable(label);if(target!=null && target.isEnabled && target.performAction(AccessibilityNodeInfo.ACTION_CLICK)){automation.waitForIdle(100,2000);return};Thread.sleep(100)}while(System.currentTimeMillis()<until)
        error("Clickable "+label+" missing: "+freshTree().joinToString{it.text.toString()+":"+it.isClickable})
    }
    private fun editable():AccessibilityNodeInfo {
        val until=System.currentTimeMillis()+10000
        do {automation.waitForIdle(100,1000);freshTree().singleOrNull{it.isEditable}?.let{return it};Thread.sleep(100)}while(System.currentTimeMillis()<until)
        error("Message field missing")
    }
}
