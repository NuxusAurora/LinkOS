package dev.linkos.app.update

import android.content.Intent
import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.audio.AudioShareActivity
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UpdateSettingsDeviceTest{
    @Test fun realAutomaticControlsAreVisibleAndDoNotStartUnconnectedAudio(){
        val ins=InstrumentationRegistry.getInstrumentation();val context=ins.targetContext
        fun contains(node:android.view.accessibility.AccessibilityNodeInfo?,label:String):Boolean=node!=null && (node.text?.toString()==label || node.contentDescription?.toString()==label || (0 until node.childCount).any {contains(node.getChild(it),label)})
        for((cls,label,name) in listOf(Triple(AppUpdateActivity::class.java,"自动更新","automatic-update-settings.png"),Triple(AudioShareActivity::class.java,"自动共享耳机","automatic-audio-settings.png"))){
            val activity=ins.startActivitySync(Intent(context,cls).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            try{ins.waitForIdleSync();val deadline=System.currentTimeMillis()+10000;while(System.currentTimeMillis()<deadline && !contains(ins.uiAutomation.rootInActiveWindow,label))Thread.sleep(100)
                assertTrue(label,contains(ins.uiAutomation.rootInActiveWindow,label));val bitmap=checkNotNull(ins.uiAutomation.takeScreenshot());java.io.File(context.filesDir,name).outputStream().use {bitmap.compress(Bitmap.CompressFormat.PNG,100,it)};bitmap.recycle()
            }finally{ins.runOnMainSync {activity.finish()}}
        }
        assertFalse((context.applicationContext as dev.linkos.app.LinkApplication).runtime.audio.state.value.active)
    }
}
