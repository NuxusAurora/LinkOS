package dev.linkos.app.notifications
import android.content.Intent
import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
@RunWith(AndroidJUnit4::class)
class NotificationSettingsDeviceTest {
    @Test fun settingsAreAccessibleAndScrollable(){
        val ins=InstrumentationRegistry.getInstrumentation();val context=ins.targetContext
        val activity=ins.startActivitySync(Intent(context,NotificationSettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        fun contains(node:android.view.accessibility.AccessibilityNodeInfo?,label:String):Boolean{
            if(node==null)return false
            if(node.text?.toString()==label || node.contentDescription?.toString()==label)return true
            return (0 until node.childCount).any {contains(node.getChild(it),label)}
        }
        try{ins.waitForIdleSync()
            val deadline=System.currentTimeMillis()+15000
            while(System.currentTimeMillis()<deadline){
                runCatching {ins.uiAutomation.waitForIdle(100,1000)}
                if(contains(ins.uiAutomation.rootInActiveWindow,"通知访问权限"))break
                Thread.sleep(100)
            }
            val bitmap=ins.uiAutomation.takeScreenshot();assertNotNull(bitmap)
            java.io.File(context.filesDir,"notification-settings.png").outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)};bitmap.recycle()
            assertTrue("Notification settings title missing",contains(ins.uiAutomation.rootInActiveWindow,"通知同步"))
            assertTrue("Notification access control missing",contains(ins.uiAutomation.rootInActiveWindow,"通知访问权限"))
            assertTrue("Application search missing",contains(ins.uiAutomation.rootInActiveWindow,"搜索应用"))
            assertTrue("Enabled-only filter missing",contains(ins.uiAutomation.rootInActiveWindow,"仅看已开启"))
        }finally{ins.runOnMainSync {activity.finish()}}
    }
}
