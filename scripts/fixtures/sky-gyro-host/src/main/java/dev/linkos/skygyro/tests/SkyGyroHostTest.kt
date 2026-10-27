package dev.linkos.skygyro.tests

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.os.Handler
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.widget.Button
import android.widget.SeekBar
import android.widget.TextView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Separate test-only APK targets the exact signed production host; no production entry points added. */
@RunWith(AndroidJUnit4::class)
class SkyGyroHostTest {
    private val i get()=InstrumentationRegistry.getInstrumentation()
    private val context get()=i.targetContext
    private fun cls(name:String)=Class.forName(name,true,context.classLoader)
    private fun field(value:Any,name:String)=value.javaClass.getDeclaredField(name).apply{isAccessible=true}
    private fun get(value:Any,name:String):Any?=field(value,name).get(value)
    private fun set(value:Any,name:String,data:Any?)=field(value,name).set(value,data)
    private fun call(value:Any,name:String)=value.javaClass.getMethod(name).invoke(value)
    private fun manager():Any {
        val spec=cls("dev.linkos.app.modules.SignedFeatureSpec")
        val sky=checkNotNull(spec.enumConstants).first{(it as Enum<*>).name=="SKY_ISLAND"}
        return cls("dev.linkos.app.modules.EmbeddedModulePackage").getConstructor(android.content.Context::class.java,spec).newInstance(context,sky)
    }
    private fun bytes(name:String)=i.context.assets.open("sky-island/$name").use{it.readBytes()}
    private fun install(p:Any) {
        call(p,"uninstall")
        p.javaClass.getMethod("install",ByteArray::class.java,ByteArray::class.java,ByteArray::class.java,java.lang.Long::class.java).invoke(p,bytes("latest.json"),bytes("latest.json.sig"),bytes("payload.apk"),null)
    }
    private fun waitFor(message:String,check:()->Boolean) {
        val end=System.currentTimeMillis()+12_000
        while(System.currentTimeMillis()<end){i.waitForIdleSync();var ok=false;i.runOnMainSync{ok=check()};if(ok)return;Thread.sleep(50)}
        fail(message)
    }
    private fun views(v:View):List<View> = listOf(v)+if(v is ViewGroup)(0 until v.childCount).flatMap{views(v.getChildAt(it))}else emptyList()
    private fun button(activity:Activity,label:String)=views(activity.findViewById(android.R.id.content)).filterIsInstance<Button>().first{it.text.toString()==label}
    private fun screenshot(name:String) {
        i.waitForIdleSync();Thread.sleep(150) // Let the compositor present visibility/layout changes.
        val b=checkNotNull(i.uiAutomation.takeScreenshot())
        try{File(context.getExternalFilesDir(null),name).outputStream().use{assertTrue(b.compress(Bitmap.CompressFormat.PNG,100,it))}}finally{b.recycle()}
    }
    private fun withHost(body:(Activity,Any,Any)->Unit) {
        val p=manager();install(p);var main:Activity?=null;var host:Activity?=null
        try {
            main=i.startActivitySync(Intent(context,cls("dev.linkos.app.MainActivity")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            i.runOnMainSync{main!!.startActivity(Intent(main,cls("dev.linkos.app.games.EmbeddedGameActivity")))}
            waitFor("production signed module did not load"){
                host=ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).firstOrNull{it.javaClass.name=="dev.linkos.app.games.EmbeddedGameActivity"}
                host?.let{get(it,"module")}!=null && host!!.hasWindowFocus()
            }
            val value=checkNotNull(get(host!!,"module"));assertEquals(main!!.taskId,host!!.taskId)
            body(host!!,value,p)
        }finally {
            i.runOnMainSync{host?.finish();main?.finish()};i.waitForIdleSync();call(p,"uninstall")
            assertFalse(File(context.noBackupFilesDir,"modules/sky-island").exists())
            assertNotNull(context.packageManager.getPackageInfo(context.packageName,0))
        }
    }
    @Test fun inline_percentage_zero_persistence_and_layout_use_actual_host()=withHost { host,value,_ ->
        i.runOnMainSync {
            assertEquals(100,get(get(value,"gyroInput")!!,"motion")!!.javaClass.getMethod("getSensitivity").invoke(get(get(value,"gyroInput")!!,"motion")))
            button(host,"瞄准").performClick()
        }
        waitFor("default 100 label missing"){views(host.findViewById(android.R.id.content)).filterIsInstance<TextView>().any{it.text.toString()=="灵敏度 100"}}
        i.runOnMainSync{
            assertTrue(host.hasWindowFocus())
            val bar=views(host.findViewById(android.R.id.content)).filterIsInstance<SeekBar>().single()
            assertEquals(25,bar.min);assertEquals(400,bar.max)
            assertTrue(bar.performAccessibilityAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_SET_PROGRESS.id,Bundle().apply{putFloat(AccessibilityNodeInfo.ACTION_ARGUMENT_PROGRESS_VALUE,175f)}))
        }
        val config=File(context.noBackupFilesDir,"modules/sky-island/aim.json")
        waitFor("percentage not persisted"){config.isFile && JSONObject(config.readText()).getInt("sensitivity")==175}
        screenshot("sky-gyro-settings.png")
        i.runOnMainSync{
            button(host,"收起").performClick();button(host,"调零").performClick()
            val pad=checkNotNull(get(value,"pad"));assertEquals(0f,pad.javaClass.getMethod("getAim").invoke(pad) as Float,0f)
            assertEquals(0f,pad.javaClass.getMethod("getAimX").invoke(pad) as Float,0f)
            assertEquals(0f,pad.javaClass.getMethod("getAimY").invoke(pad) as Float,0f)
            button(host,"体感 开").performClick();assertFalse(JSONObject(config.readText()).getBoolean("gyro"))
            button(host,"瞄准").performClick();button(host,"收起").performClick();assertNotNull(button(host,"体感 关"))
            for(label in listOf("体感 关","瞄准","调零","返回")){val b=button(host,label);assertTrue(b.width>=44*host.resources.displayMetrics.density);assertTrue(b.height>=44*host.resources.displayMetrics.density);assertTrue(b.isShown)}
        }
        screenshot("sky-gyro-controls.png")
    }
    @Test fun native_shake_jumps_twice_with_aim_disabled_and_focus_releases()=withHost {host,value,_ ->
        waitFor("host service not bound"){get(value,"core")!=null}
        val pad=checkNotNull(get(value,"pad"));val shake=checkNotNull(get(value,"shakeInput"))
        i.runOnMainSync {
            (get(value,"handler") as Handler).removeCallbacks(get(value,"tick") as Runnable)
            set(value,"core",null);set(value,"ready",true);set(value,"controlId","")
            pad.javaClass.getMethod("setActive",Boolean::class.javaPrimitiveType).invoke(pad,true)
            button(host,"体感 开").performClick()
            assertEquals(false,get(value,"gyroEnabled"))
            assertEquals(true,shake.javaClass.getMethod("getRunning").invoke(shake))
        }
        fun jumps()=pad.javaClass.getMethod("getJump").invoke(pad) as Int
        fun signal(name:String){i.sendStatus(0,Bundle().apply{putString("sky_shake_native",name)})}
        Thread.sleep(400);signal("awaiting_jump_1")
        waitFor("first native shake did not jump"){jumps()==1}
        Thread.sleep(400);i.runOnMainSync{assertEquals(1,jumps())};signal("awaiting_jump_2")
        waitFor("second distinct native shake did not jump"){jumps()==2}
        i.runOnMainSync {
            button(host,"瞄准").performClick();assertEquals(false,shake.javaClass.getMethod("getRunning").invoke(shake))
            button(host,"收起").performClick();assertEquals(true,shake.javaClass.getMethod("getRunning").invoke(shake))
            value.javaClass.getMethod("focus",Boolean::class.javaPrimitiveType).invoke(value,false)
            assertEquals(false,shake.javaClass.getMethod("getRunning").invoke(shake))
        }
        signal("awaiting_stopped");Thread.sleep(450);i.runOnMainSync{assertEquals(2,jumps())}
        signal("received_two_jumps_and_focus_release")
    }
    @Test fun native_yaw_pitch_move_point_twist_ignored_and_focus_releases()=withHost {host,value,_ ->
        waitFor("host service not bound"){get(value,"core")!=null}
        val pad=checkNotNull(get(value,"pad"));val gyro=checkNotNull(get(value,"gyroInput"))
        i.runOnMainSync{
            // Offline preconditions only isolate the native sensor boundary; no online state or packet is fabricated.
            (get(value,"handler") as Handler).removeCallbacks(get(value,"tick") as Runnable)
            set(value,"core",null);set(value,"ready",true);set(value,"controlId","offline-sensor-boundary")
            pad.javaClass.getMethod("setActive",Boolean::class.javaPrimitiveType).invoke(pad,true)
            value.javaClass.getDeclaredMethod("registerGyro").apply{isAccessible=true}.invoke(value)
            assertEquals(true,gyro.javaClass.getMethod("getRunning").invoke(gyro))
        }
        fun coordinate(name:String)=pad.javaClass.getMethod(name).invoke(pad) as Float
        fun signal(name:String){i.sendStatus(0,Bundle().apply{putString("sky_gyro_native",name)})}
        val rotation=host.display!!.rotation
        signal("awaiting_neutral_1");Thread.sleep(300);i.runOnMainSync{button(host,"调零").performClick()}
        signal("awaiting_yaw_r$rotation")
        waitFor("native yaw did not move horizontal aim point"){kotlin.math.abs(coordinate("getAimX"))>.1f}
        i.runOnMainSync{assertEquals(0f,coordinate("getAimY"),.01f)}
        signal("awaiting_neutral_2");Thread.sleep(300);i.runOnMainSync{button(host,"调零").performClick()}
        signal("awaiting_pitch_r$rotation")
        waitFor("native pitch did not move vertical aim point"){kotlin.math.abs(coordinate("getAimY"))>.1f}
        i.runOnMainSync{assertEquals(0f,coordinate("getAimX"),.01f)}
        signal("awaiting_neutral_3");Thread.sleep(300);i.runOnMainSync{button(host,"调零").performClick()}
        signal("awaiting_twist");Thread.sleep(600)
        i.runOnMainSync{assertEquals(0f,coordinate("getAimX"),.01f);assertEquals(0f,coordinate("getAimY"),.01f)}
        signal("received_yaw_pitch_no_twist")
        i.runOnMainSync{
            button(host,"调零").performClick();assertEquals(0f,pad.javaClass.getMethod("getAim").invoke(pad) as Float,0f)
            button(host,"瞄准").performClick();assertTrue(host.hasWindowFocus())
            assertEquals("offline-sensor-boundary",get(value,"controlId"));assertEquals(false,gyro.javaClass.getMethod("getRunning").invoke(gyro))
            button(host,"收起").performClick();assertEquals(true,gyro.javaClass.getMethod("getRunning").invoke(gyro))
            button(host,"体感 开").performClick();assertEquals(false,gyro.javaClass.getMethod("getRunning").invoke(gyro))
            button(host,"体感 关").performClick();assertEquals(true,gyro.javaClass.getMethod("getRunning").invoke(gyro))
            value.javaClass.getMethod("focus",Boolean::class.javaPrimitiveType).invoke(value,false)
            assertEquals(false,gyro.javaClass.getMethod("getRunning").invoke(gyro));assertEquals("",get(value,"controlId"))
        }
        val aim=pad.javaClass.getMethod("getAim").invoke(pad) as Float
        Thread.sleep(300)
        i.runOnMainSync{assertEquals(aim,pad.javaClass.getMethod("getAim").invoke(pad) as Float,0f)}
    }
}
