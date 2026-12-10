package dev.linkos.app.ui

import android.app.Activity
import android.content.ClipData
import android.content.Intent
import android.graphics.Rect
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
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
        val contract=ImagePickerContract()
        val picker=contract.createIntent(context,PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
        assertNotEquals("image/*",picker.type)
        assertNotEquals("video/*",picker.type)
        if(picker.type=="*/*")assertArrayEquals(arrayOf("image/*","video/*"),picker.getStringArrayExtra(Intent.EXTRA_MIME_TYPES))
        @Suppress("NewApi")
        when(picker.action) {
            MediaStore.ACTION_PICK_IMAGES -> assertEquals(ImagePickerContract.MAX_ITEMS,picker.getIntExtra(MediaStore.EXTRA_PICK_IMAGES_MAX,-1))
            Intent.ACTION_GET_CONTENT -> assertTrue(picker.getBooleanExtra(Intent.EXTRA_ALLOW_MULTIPLE,false))
            else -> assertEquals(ImagePickerContract.MAX_ITEMS,picker.getIntExtra(ActivityResultContracts.PickVisualMedia.EXTRA_SYSTEM_FALLBACK_PICK_IMAGES_MAX,-1))
        }
        val first=Uri.parse("content://photos/1")
        val second=Uri.parse("content://photos/2")
        val selection=Intent().apply {
            clipData=ClipData.newRawUri("照片",first).apply {addItem(ClipData.Item(second))}
        }
        assertEquals(listOf(first,second),contract.parseResult(Activity.RESULT_OK,selection))
        assertTrue(contract.parseResult(Activity.RESULT_CANCELED,selection).isEmpty())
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
        fun options(entry:String,expect:String){
            val node=find(entry) ?: error("缺少 $entry")
            var target:AccessibilityNodeInfo?=node
            while(target!=null && !target.isLongClickable)target=target.parent
            assertTrue(target?.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK)==true)
            assertNotNull(find(expect))
            if(entry=="开启麦克风")assertTrue(freshTree().any {it.text?.toString()?.startsWith("内置麦克风")==true})
            automation.takeScreenshot()?.let { bitmap ->
                java.io.File(instrumentation.targetContext.filesDir, "quick-$entry.png").outputStream().use {
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)
                }
                bitmap.recycle()
            }
            automation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
        }
        val desktop = checkNotNull(clickable("使用我的电脑"))
        assertTrue(desktop.isClickable)
        assertFalse(desktop.isLongClickable)
        val screen = checkNotNull(clickable("屏幕投屏"))
        assertTrue(screen.isClickable)
        assertTrue(screen.isLongClickable)
        assertNull(find("游戏", false))
        options("共享耳机","耳机连接位置")
        options("开启麦克风","手机输入设备")
        assertNull(find("摄像头与麦克风",false))
        assertNotNull(find("开启摄像头"));assertNotNull(find("共享文件夹"))
        click("使用我的电脑");assertNotNull(find("开启摄像头"))
        assertNull(find("开始使用",false));assertNull(find("手机模式",false))
        assertNull(find("拍照",false))
        click("设置")
        assertNull(find("游戏", false))
        click("可选组件");click("游戏")
        assertNotNull(find("空岛枪战"))
        automation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
        assertNotNull(find("手机手柄"))
        automation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
        click("系统权限")
        assertNotNull(find("附近设备"));assertNotNull(find("悬浮显示"));assertNotNull(find("文件访问"))
    }

    @Test fun screenOptionsDefaultOnAndRememberChangesWithoutStartingProjection() {
        val context=instrumentation.targetContext
        val preferences=context.getSharedPreferences("screen-options", android.content.Context.MODE_PRIVATE)
        val keys=listOf("allow-control","share-sound")
        val previous=keys.associateWith { key -> preferences.getBoolean(key,true).takeIf { preferences.contains(key) } }
        fun openOptions() {
            val deadline=android.os.SystemClock.elapsedRealtime()+5000
            do {
                val tile=clickable("屏幕投屏")
                if(tile?.isLongClickable==true && tile.performAction(AccessibilityNodeInfo.ACTION_LONG_CLICK)){
                    assertNotNull(find("控制权限"))
                    return
                }
                Thread.sleep(80)
            } while(android.os.SystemClock.elapsedRealtime()<deadline)
            error("屏幕投屏卡片未恢复长按操作")
        }
        fun switch(label:String):AccessibilityNodeInfo {
            assertNotNull(find(label))
            return checkNotNull(clickable(label)).also { assertTrue(it.isCheckable) }
        }
        val runtime=(context.applicationContext as dev.linkos.app.LinkApplication).runtime
        val initialScreen=runtime.screenVideo.state.value
        try {
            preferences.edit().apply { keys.forEach { remove(it) } }.commit()
            launch(true)
            click("设备")
            openOptions()
            for (label in listOf("允许电脑控制","共享声音")) {
                assertTrue(switch(label).isChecked)
                click(label)
                assertFalse(switch(label).isChecked)
            }
            automation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
            openOptions()
            assertFalse(switch("允许电脑控制").isChecked)
            assertFalse(switch("共享声音").isChecked)
            click("控制权限")
            val deadline=android.os.SystemClock.elapsedRealtime()+5000
            while (automation.rootInActiveWindow?.packageName?.toString()!="com.android.settings" &&
                android.os.SystemClock.elapsedRealtime()<deadline) Thread.sleep(100)
            assertEquals("com.android.settings", automation.rootInActiveWindow?.packageName?.toString())
            automation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
            assertNotNull(find("屏幕投屏"))
            assertEquals(initialScreen.id,runtime.screenVideo.state.value.id)
            assertEquals(initialScreen.active,runtime.screenVideo.state.value.active)
        } finally {
            preferences.edit().apply {
                previous.forEach { (key,value) -> if(value==null) remove(key) else putBoolean(key,value) }
            }.commit()
        }
    }

    @Test fun headphonePopupUsesDeviceNamesAndIndependentVolumeWithoutLeavingHome() {
        val context=instrumentation.targetContext
        val runtime=(context.applicationContext as dev.linkos.app.LinkApplication).runtime
        val prefs=context.getSharedPreferences("quick-devices",android.content.Context.MODE_PRIVATE)
        val savedAnchor=prefs.getString("anchor",null)
        val savedVolume=runtime.meshAudio.state.value.sources.first {it.local}.volume
        val name=runtime.deviceName.value
        try {
            prefs.edit().remove("anchor").commit()
            context.startActivity(Intent(context,MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK).putExtra("audioOptions",true))
            assertNotNull(find("耳机连接位置"))
            val local=find(name) ?: error("缺少手机设备名称")
            var selection:AccessibilityNodeInfo?=local
            while(selection!=null && !selection.isCheckable && !selection.isSelected)selection=selection.parent
            assertTrue("Phone headphones must be the default route",selection?.isChecked==true || selection?.isSelected==true)
            fun slider(label:String):AccessibilityNodeInfo {
                var node=find("$label 音量") ?: error("缺少音量: $label")
                while(node.rangeInfo==null && node.parent!=null)node=node.parent
                return node
            }
            val localSlider=slider(name)
            val newValue=if(savedVolume<50)76 else 24
            assertTrue(localSlider.performAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.id,
                Bundle().apply {putFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE,newValue.toFloat())}))
            val deadline=android.os.SystemClock.elapsedRealtime()+3000
            while(runtime.meshAudio.state.value.sources.first {it.local}.volume!=newValue && android.os.SystemClock.elapsedRealtime()<deadline)Thread.sleep(50)
            assertEquals(newValue,runtime.meshAudio.state.value.sources.first {it.local}.volume)
            assertFalse(slider("尚未连接设备").isEnabled)
            assertNull(find("自动共享耳机",false))
            click("更多设置")
            assertNotNull(find("自动共享耳机"));assertNotNull(find("耳机连接位置"))
            instrumentation.runOnMainSync {
                val active=androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance()
                    .getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED)
                assertTrue(active.any {it is MainActivity})
            }
            click("收起设置")
            assertNotNull(find("更多设置"))
            val collapsedBy=android.os.SystemClock.elapsedRealtime()+3000
            while(matches("自动共享耳机").isNotEmpty() && android.os.SystemClock.elapsedRealtime()<collapsedBy)Thread.sleep(50)
            assertTrue("收起后自动共享开关应离开弹窗",matches("自动共享耳机").isEmpty())
            automation.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK)
            assertNotNull(find("开启麦克风"))
        } finally {
            prefs.edit().putString("anchor",savedAnchor).commit()
            runtime.meshAudio.volume(runtime.meshAudio.localId(),savedVolume)
        }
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

    @Test fun documentCaptureIsRemovedAndPairingQrCaptureStillResolves() {
        val context=instrumentation.targetContext
        val retired=Intent().setClassName(context,"dev.linkos.app.scan.DocumentScanActivity")
        assertNull(retired.resolveActivityInfo(context.packageManager,0))
        val pairing=com.journeyapps.barcodescanner.ScanOptions()
            .setDesiredBarcodeFormats(com.journeyapps.barcodescanner.ScanOptions.QR_CODE)
            .createScanIntent(context)
        assertNotNull(pairing.resolveActivityInfo(context.packageManager,0))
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
