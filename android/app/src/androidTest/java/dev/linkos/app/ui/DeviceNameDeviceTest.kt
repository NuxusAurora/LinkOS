package dev.linkos.app.ui

import android.content.Intent
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.LinkApplication
import dev.linkos.app.MainActivity
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class DeviceNameDeviceTest {
    private val instrument=InstrumentationRegistry.getInstrumentation()
    private val automation get()=instrument.uiAutomation
    private fun tree(n:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> = if(n==null) emptyList() else listOf(n)+(0 until n.childCount).flatMap {tree(n.getChild(it))}
    private fun find(label:String):AccessibilityNodeInfo {
        val deadline=System.currentTimeMillis()+8000
        do {automation.waitForIdle(100,1000);if(android.os.Build.VERSION.SDK_INT>=34)automation.clearCache();tree(automation.rootInActiveWindow).firstOrNull {it.text?.toString()==label || it.contentDescription?.toString()==label}?.let {return it};Thread.sleep(100)}while(System.currentTimeMillis()<deadline)
        error("Missing $label")
    }
    private fun click(label:String){var n:AccessibilityNodeInfo?=find(label);while(n!=null && !n.isClickable)n=n.parent;assertTrue(n!!.performAction(AccessibilityNodeInfo.ACTION_CLICK))}
    @Test fun customNameSettingsValidatePersistAndDoNotChangeTrust() {
        val context=instrument.targetContext;val prefs=context.getSharedPreferences("linkos-chat",0)
        val existed=prefs.contains("device-name");val old=(context.applicationContext as dev.linkos.app.LinkApplication).runtime.deviceName.value
        val runtime=(context.applicationContext as LinkApplication).runtime
        kotlinx.coroutines.runBlocking {kotlinx.coroutines.withTimeout(5000){runtime.controller.state.first {it.loaded}}}
        val before=runtime.controller.state.value.devices
        try {
            context.startActivity(Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("chat",true))
            find("消息输入");click("设置");click("本机名称")
            fun enter(value:String){
                // Compose exposes the description as a child of the actual EditText.
                // Find a fresh editable ancestor after each recomposition.
                var input:AccessibilityNodeInfo?=find("手机名称输入")
                while(input!=null && !input.isEditable)input=input.parent
                assertNotNull("Name field has no editable ancestor",input)
                assertTrue(input!!.isEnabled)
                assertTrue(input.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,Bundle().apply {putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,value)}))
                automation.waitForIdle(100,1000)
                val until=System.currentTimeMillis()+5000
                do {if(android.os.Build.VERSION.SDK_INT>=34)automation.clearCache();if(tree(automation.rootInActiveWindow).any{it.isEditable && it.text?.toString()==value})return;Thread.sleep(100)}while(System.currentTimeMillis()<until)
                error("Name did not update to expected value")
            }
            enter(" ");assertFalse(find("保存手机名称").let {if(it.isClickable)it else it.parent}.isEnabled)
            enter("我的华为手机");click("保存手机名称")
            val deadline=System.currentTimeMillis()+5000
            while(prefs.getString("device-name","")!="我的华为手机" && System.currentTimeMillis()<deadline)Thread.sleep(50)
            assertEquals("我的华为手机",prefs.getString("device-name",""));assertEquals(before,runtime.controller.state.value.devices)
            automation.takeScreenshot()?.let {bitmap->java.io.File(context.filesDir,"device-name-settings.png").outputStream().use {bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)};bitmap.recycle()}
        } catch(error:Throwable) {
            java.io.File(context.filesDir,"device-name-failure.txt").writeText(tree(automation.rootInActiveWindow).joinToString("\n"){it.toString()})
            throw error
        } finally {
            instrument.runOnMainSync {runtime.setDeviceName(old)}
            val until=System.currentTimeMillis()+3000
            while(prefs.getString("device-name","")!=old && System.currentTimeMillis()<until)Thread.sleep(50)
            if(!existed)prefs.edit().remove("device-name").commit()
        }
    }
}
