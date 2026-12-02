package dev.linkos.app.chat

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.core.SelectedFile
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChatCameraDeviceTest {
    private fun temporaryPhoto():File =
        File.createTempFile("chat-camera-fixture", ".jpg", InstrumentationRegistry.getInstrumentation().targetContext.cacheDir)

    @Test fun theOriginalSurvivesUntilEveryRecipientReleasesIt() {
        val photo=temporaryPhoto()
        val bitmap=Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        try {
            photo.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG,100,it)) }
            val original=photo.readBytes()
            val copies=mutableListOf<SelectedFile>()
            assertNull(dispatchChatCapture(photo,true) { open->repeat(2){ copies+=open() } })
            assertEquals(2,copies.size)
            copies[0].release();copies[0].release()
            assertArrayEquals(original,copies[1].open().use { it.readBytes() })
            copies[1].release()
            assertFalse(photo.exists())
        } finally { bitmap.recycle();photo.delete() }
    }

    @Test fun viewfinderTapAndHoldProduceJpegAndVideoBeforeConfirmation() {
        val instrument=InstrumentationRegistry.getInstrumentation()
        val context=instrument.targetContext
        val automation=instrument.uiAutomation
        val id=java.util.UUID.randomUUID().toString()
        val cameraPermission=android.Manifest.permission.CAMERA
        val microphonePermission=android.Manifest.permission.RECORD_AUDIO
        for(permission in listOf(cameraPermission,microphonePermission))
            automation.grantRuntimePermission(context.packageName,permission)
        val monitor=instrument.addMonitor(ChatCaptureActivity::class.java.name,null,false)
        var capture:ChatCaptureActivity?=null
        fun locate(label:String):android.view.accessibility.AccessibilityNodeInfo {
            fun walk(node:android.view.accessibility.AccessibilityNodeInfo?):android.view.accessibility.AccessibilityNodeInfo? {
                if(node==null)return null
                if((node.text?.toString()==label || node.contentDescription?.toString()==label) && node.isEnabled)return node
                for(i in 0 until node.childCount) walk(node.getChild(i))?.let{return it}
                return null
            }
            val end=android.os.SystemClock.elapsedRealtime()+12_000
            do {
                if(android.os.Build.VERSION.SDK_INT>=34)automation.clearCache()
                walk(automation.rootInActiveWindow)?.let{return it}
                Thread.sleep(100)
            }while(android.os.SystemClock.elapsedRealtime()<end)
            error("缺少拍摄控件 $label")
        }
        try {
            context.startActivity(android.content.Intent(context,ChatCaptureActivity::class.java).putExtra("capture",id)
                .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK))
            capture=monitor.waitForActivityWithTimeout(8000) as ChatCaptureActivity
            assertTrue(locate("快门").performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK))
            locate("发送")
            val photo=captureFile(context,id,"jpg")
            assertTrue(photo.length()>0)
            assertTrue(locate("重拍").performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK))
            val bounds=android.graphics.Rect().also(locate("快门")::getBoundsInScreen)
            val down=android.os.SystemClock.uptimeMillis()
            fun touch(action:Int) {
                val event=android.view.MotionEvent.obtain(down,android.os.SystemClock.uptimeMillis(),action,
                    bounds.exactCenterX(),bounds.exactCenterY(),0)
                event.source=android.view.InputDevice.SOURCE_TOUCHSCREEN
                try { assertTrue(automation.injectInputEvent(event,true)) } finally {event.recycle()}
            }
            touch(android.view.MotionEvent.ACTION_DOWN)
            try { locate("正在录像，松开结束");Thread.sleep(1600) } finally {touch(android.view.MotionEvent.ACTION_UP)}
            assertTrue(locate("发送").performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK))
            instrument.waitForIdleSync()
            assertFalse(photo.exists())
            val video=captureFile(context,id,"mp4")
            val copies=mutableListOf<SelectedFile>()
            assertNull(dispatchChatCapture(video,true){open->repeat(2){copies+=open()}})
            assertTrue(copies.first().name.endsWith(".mp4"))
            copies.first().release()
            assertTrue(copies.last().open().use {it.read()>=0})
            copies.last().release()
            assertFalse(video.exists())
        } finally {
            instrument.removeMonitor(monitor)
            capture?.let { instrument.runOnMainSync { if(!it.isFinishing)it.finish() } }
            captureFile(context,id,"jpg").delete()
            captureFile(context,id,"mp4").delete()
        }
    }

    @Test fun cancellationAndInvalidResultsDiscardTheOutput() {
        for(success in listOf(false,true)){
            val photo=temporaryPhoto()
            try {
                photo.writeText("invalid")
                var called=false
                val error=dispatchChatCapture(photo,success){ called=true }
                assertFalse(called)
                assertEquals(success,error!=null)
                assertFalse(photo.exists())
            } finally { photo.delete() }
        }
    }
}
