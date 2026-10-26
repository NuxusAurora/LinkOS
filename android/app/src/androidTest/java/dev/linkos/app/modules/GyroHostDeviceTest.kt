package dev.linkos.app.modules

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class GyroHostDeviceTest {
    private val i get()=InstrumentationRegistry.getInstrumentation()
    private val context get()=i.targetContext
    private var main:Activity?=null
    private var host:Activity?=null
    private fun field(value:Any,name:String)=value.javaClass.getDeclaredField(name).apply{isAccessible=true}
    private fun waitUntil(message:String,check:()->Boolean){val until=System.currentTimeMillis()+12000;while(System.currentTimeMillis()<until){i.waitForIdleSync();if(check())return;Thread.sleep(100)};fail(message)}
    private fun open():Any {
        if(main==null)main=i.startActivitySync(Intent(context,dev.linkos.app.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        i.runOnMainSync{main!!.startActivity(Intent(main,EmbeddedGamepadActivity::class.java))}
        var module:Any?=null
        waitUntil("module did not load"){var loaded=false;i.runOnMainSync{
            host=androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED).firstOrNull{it is EmbeddedGamepadActivity}
            module=host?.let{field(it,"module").get(it)};loaded=module?.let{field(it,"core").get(it)}!=null
        };loaded}
        return checkNotNull(module)
    }
    private fun install(){
        val packages=EmbeddedModulePackage(context);packages.uninstall()
        fun bytes(name:String)=i.context.assets.open("gamepad/$name").use{it.readBytes()}
        packages.install(bytes("latest.json"),bytes("latest.json.sig"),bytes("payload.apk"))
    }
    private fun click(text:String){
        var scrolls=0
        fun scroll(node:android.view.accessibility.AccessibilityNodeInfo):Boolean {
            if(node.isScrollable && node.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD))return true
            for(n in 0 until node.childCount){val child=node.getChild(n)?:continue;if(scroll(child))return true};return false
        }
        waitUntil("missing gyro setting: $text"){
            val root=i.uiAutomation.rootInActiveWindow;val found=root?.findAccessibilityNodeInfosByText(text)?.any{it.text?.toString()==text}==true
            if(!found && root!=null && scrolls++<8)scroll(root);found
        }
        var node=i.uiAutomation.rootInActiveWindow!!.findAccessibilityNodeInfosByText(text).first{it.text?.toString()==text}
        while(!node.isClickable && node.parent!=null)node=node.parent
        assertTrue(node.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK));i.waitForIdleSync()
    }
    private fun screenshot(name:String){val bitmap=checkNotNull(i.uiAutomation.takeScreenshot());try{File(context.cacheDir,name).outputStream().use{assertTrue(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it))}}finally{bitmap.recycle()}}
    @After fun cleanup(){i.runOnMainSync{host?.finish();main?.finish();EmbeddedGamepadActivity.stopActive()};EmbeddedModulePackage(context).uninstall()}
    @Test fun switch_is_direct_off_by_default_and_settings_persist_without_enabled_state(){
        install();val value=open();val gyro=field(value,"gyro").get(value)!!
        assertFalse(field(gyro,"enabled").getBoolean(gyro));assertFalse(field(gyro,"sampling").getBoolean(gyro))
        click("体感 关");assertTrue(field(gyro,"enabled").getBoolean(gyro));assertFalse(field(gyro,"sampling").getBoolean(gyro)) // Arming offline never samples.
        click("体感 开");assertFalse(field(gyro,"enabled").getBoolean(gyro))
        click("设置");click("体感设置");click("灵敏度：1.0×");click("1.5×");click("反转水平：关");click("反转垂直：关")
        val config=File(context.noBackupFilesDir,"modules/gamepad/gyroscope.json")
        val saved=JSONObject(config.readText());assertEquals(1.5,saved.getDouble("sensitivity"),0.0);assertTrue(saved.getBoolean("invert_x"));assertTrue(saved.getBoolean("invert_y"));assertFalse(saved.has("enabled"))
        click("关闭");i.runOnMainSync{host!!.finish()};i.waitForIdleSync()
        val reopened=open();val next=field(reopened,"gyro").get(reopened)!!;assertFalse(field(next,"enabled").getBoolean(next))
        click("设置");click("体感设置");waitUntil("saved sensitivity not shown"){i.uiAutomation.rootInActiveWindow?.findAccessibilityNodeInfosByText("灵敏度：1.5×")?.isNotEmpty()==true}
        screenshot("gyro-settings.png");click("关闭")
        i.runOnMainSync{host!!.finish();main!!.finish();EmbeddedGamepadActivity.stopActive()};EmbeddedModulePackage(context).uninstall()
        assertFalse(config.exists());assertNotNull(context.packageManager.getPackageInfo(context.packageName,0))
    }
    /** Uses real SensorManager plus AVD sensor injection, with no fabricated network peer/lease. */
    @Test fun native_sensor_reaches_stick_switch_off_preserves_control_and_pause_releases(){
        install();val value=open();val gyro=field(value,"gyro").get(value)!!
        val snapshot=value.javaClass.getDeclaredMethod("snapshot").apply{isAccessible=true}
        i.runOnMainSync{
            value.javaClass.getMethod("pause").invoke(value) // Isolate the local input boundary from Binder/network/timer.
            val window=value.javaClass.classLoader!!.loadClass("dev.linkos.gamepad.InputWindow").getConstructor(kotlin.jvm.functions.Function0::class.java)
            val frozenClock:()->Long={0L};field(value,"input").set(value,window.newInstance(frozenClock)) // No network peer/ACK in this sensor-only boundary test.
            field(value,"resumed").setBoolean(value,true);field(value,"ready").setBoolean(value,true);field(value,"controlId").set(value,"offline-gyro-input-test")
            (field(value,"gyroButton").get(value) as Button).performClick();snapshot.invoke(value)
            assertTrue(field(gyro,"enabled").getBoolean(gyro));assertTrue(field(gyro,"sampling").getBoolean(gyro))
        }
        i.sendStatus(2,Bundle().apply{putString("gyro_native","awaiting_injection")})
        var report=JSONObject()
        waitUntil("native gyroscope did not produce stick input"){
            var moved=false;i.runOnMainSync{report=snapshot.invoke(value) as JSONObject;moved=kotlin.math.abs(report.getInt("rx"))+kotlin.math.abs(report.getInt("ry"))>1000};moved
        }
        assertEquals(setOf("v","seq","buttons","lx","ly","rx","ry","lt","rt"),report.keys().asSequence().toSet())
        i.sendStatus(2,Bundle().apply{putString("gyro_native","received:${report.getInt("rx")},${report.getInt("ry")}")})
        i.runOnMainSync{
            val toggle=field(value,"gyroButton").get(value) as Button;toggle.performClick()
            assertFalse(field(gyro,"sampling").getBoolean(gyro));assertFalse(field(gyro,"enabled").getBoolean(gyro));assertEquals("offline-gyro-input-test",field(value,"controlId").get(value))
            val neutral=snapshot.invoke(value) as JSONObject;assertEquals(0,neutral.getInt("rx"));assertEquals(0,neutral.getInt("ry"))
            toggle.performClick();snapshot.invoke(value);assertTrue(field(gyro,"sampling").getBoolean(gyro))
            value.javaClass.getMethod("focus",Boolean::class.javaPrimitiveType).invoke(value,false)
            assertFalse(field(gyro,"sampling").getBoolean(gyro));assertFalse(field(gyro,"enabled").getBoolean(gyro));assertEquals("",field(value,"controlId").get(value))
            val source=field(gyro,"source").get(gyro)!!;assertNull(field(source,"listener").get(source))
            value.javaClass.getMethod("pause").invoke(value);assertFalse(field(gyro,"sampling").getBoolean(gyro))
        }
    }
}
