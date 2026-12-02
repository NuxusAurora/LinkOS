package dev.linkos.app.peripherals

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.LinkApplication
import dev.linkos.core.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Isolated UI fixture: no device is trusted, no transport or camera is opened. */
@RunWith(AndroidJUnit4::class)
class FolderSharingLayoutDeviceTest {
    @Test fun requestChurnAndLongStatusNeverMoveTheSharingControls() {
        val instrument=InstrumentationRegistry.getInstrumentation();val context=instrument.targetContext
        val runtime=(context.applicationContext as LinkApplication).runtime
        val controller=runtime.peripherals;val ui=instrument.uiAutomation
        val socket=object:SecureConnection {
            override val serverPublicKey=byteArrayOf()
            override suspend fun receive():String=error("unused")
            override fun send(text:String){}
            override fun sendBinary(bytes:ByteArray){error("No media may start")}
            override fun close(){}
        }
        assertNull("Use an isolated disconnected AVD",controller.state.value.connectedId)
        val monitor=instrument.addMonitor(PeripheralActivity::class.java.name,null,false)
        controller.connected(PairingTarget("界面测试电脑","d".repeat(64),"wss://127.0.0.1:5/linkos"),socket)
        context.startActivity(Intent(context,PeripheralActivity::class.java).putExtra("section","folders").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        val activity=monitor.waitForActivityWithTimeout(8000) as PeripheralActivity
        instrument.removeMonitor(monitor)
        fun tree(n:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> = if(n==null)emptyList() else listOf(n)+(0 until n.childCount).flatMap{tree(n.getChild(it))}
        fun nodes():List<AccessibilityNodeInfo> {
            instrument.waitForIdleSync();ui.waitForIdle(100,1000);ui.clearCache()
            return tree(ui.rootInActiveWindow)
        }
        fun bounds(label:String):Rect {
            val until=System.currentTimeMillis()+5000
            do {
                nodes().firstOrNull {it.text?.toString()==label}?.let {return Rect().also(it::getBoundsInScreen)}
                Thread.sleep(50)
            }while(System.currentTimeMillis()<until)
            error("Missing $label")
        }
        val labels=listOf("向这台电脑共享所有目录","选择共享文件夹")
        val prefix=InstrumentationRegistry.getArguments().getString("snapshotPrefix")?:"album-layout"
        fun screenshot(name:String){ui.takeScreenshot()?.let {image->
            java.io.File(context.getExternalFilesDir(null),"$prefix-$name.png").outputStream().use {image.compress(Bitmap.CompressFormat.PNG,100,it)};image.recycle()
        }}
        try {
            val baseline=labels.associateWith(::bounds);screenshot("idle")
            repeat(4) {
                // startLocal only reserves a request; no desktop echo means no capture starts.
                val id=controller.startLocal("photo")
                labels.forEach {assertEquals("$it moved when a request appeared",baseline[it],bounds(it))}
                assertFalse(nodes().any {it.text?.toString() in setOf("查看外设请求","摄像头与麦克风","开启摄像头","开启麦克风")})
                if(it==0)screenshot("request")
                controller.finish(id,"failed","长状态不得挤压共享设置。".repeat(12))
                labels.forEach {assertEquals("$it moved when status wrapped",baseline[it],bounds(it))}
            }
            screenshot("finished")
        } finally {
            instrument.runOnMainSync {activity.finish()}
            controller.disconnected(socket)
        }
    }

    @Test fun capturePageHasNoFolderLinkOrSharingControls() {
        val instrument=InstrumentationRegistry.getInstrumentation();val context=instrument.targetContext
        val monitor=instrument.addMonitor(PeripheralActivity::class.java.name,null,false)
        context.startActivity(Intent(context,PeripheralActivity::class.java).putExtra("section","capture").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        val activity=monitor.waitForActivityWithTimeout(8000) as PeripheralActivity
        instrument.removeMonitor(monitor)
        fun tree(n:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> = if(n==null)emptyList() else listOf(n)+(0 until n.childCount).flatMap{tree(n.getChild(it))}
        try {
            instrument.waitForIdleSync();instrument.uiAutomation.waitForIdle(100,1000);instrument.uiAutomation.clearCache()
            val texts=tree(instrument.uiAutomation.rootInActiveWindow).mapNotNull {it.text?.toString()}
            assertTrue(texts.contains("设备请求"));assertFalse(texts.contains("摄像头与麦克风"))
            assertFalse(texts.any {it in setOf("共享文件夹","向这台电脑共享所有目录","选择共享文件夹")})
        } finally {instrument.runOnMainSync {activity.finish()}}
    }
}
