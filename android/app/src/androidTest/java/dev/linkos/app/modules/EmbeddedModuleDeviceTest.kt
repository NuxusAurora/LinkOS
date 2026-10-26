package dev.linkos.app.modules

import android.app.Activity
import android.content.Intent
import android.view.View
import android.widget.Button
import android.view.ViewGroup
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Uses the actual separately built payload and production signatures in test-only assets. */
@RunWith(AndroidJUnit4::class)
class EmbeddedModuleDeviceTest {
    private val i get()=InstrumentationRegistry.getInstrumentation()
    private val context get()=i.targetContext
    private fun bytes(name:String)=i.context.assets.open("gamepad/$name").use{it.readBytes()}
    private fun install():EmbeddedModulePackage {
        val packages=EmbeddedModulePackage(context);packages.uninstall()
        packages.install(bytes("latest.json"),bytes("latest.json.sig"),bytes("payload.apk"));return packages
    }
    @Test fun not_downloaded_and_tampered_payloads_never_load(){
        val packages=EmbeddedModulePackage(context);packages.uninstall();assertFalse(packages.installed())
        assertTrue(runCatching{packages.loadEntry()}.isFailure)
        val payload=bytes("payload.apk");payload[payload.size/2]=(payload[payload.size/2].toInt() xor 1).toByte()
        assertTrue(runCatching{packages.install(bytes("latest.json"),bytes("latest.json.sig"),payload)}.isFailure)
        assertFalse(packages.installed())
        val manifest=JSONObject(bytes("latest.json").toString(Charsets.UTF_8)).put("host_api",99).toString().toByteArray()
        assertTrue(runCatching{packages.install(manifest,bytes("latest.json.sig"),bytes("payload.apk"))}.isFailure)
        assertFalse(packages.installed())
    }
    @Test fun uninstall_cancels_an_older_inflight_download(){
        val packages=EmbeddedModulePackage(context);packages.uninstall()
        val generation=EmbeddedModulePackage::class.java.getDeclaredField("generation").apply{isAccessible=true}.getLong(null)
        packages.uninstall()
        val result=runCatching{packages.install(bytes("latest.json"),bytes("latest.json.sig"),bytes("payload.apk"),generation)}
        assertTrue(result.isFailure);assertEquals("组件下载已取消",result.exceptionOrNull()?.message)
        assertFalse(packages.installed())
    }
    @Test fun fixed_offer_rejects_other_locations_and_incompatible_host(){
        val original=bytes("latest.json").toString(Charsets.UTF_8)
        for(change in listOf("url" to "https://other.invalid/a.apk","host_api" to 2,"host_api" to "1","platform" to "android","sha256" to "bad","code" to -1)){
            assertTrue(change.first,runCatching{EmbeddedModulePackage.Offer.parse(JSONObject(original).put(change.first,change.second).toString().toByteArray())}.isFailure)
        }
    }
    @Test fun background_unbinds_and_settings_and_pad_are_linkos_pages(){
        val packages=install();var main:Activity?=null;var manager:Activity?=null;var host:Activity?=null
        fun field(value:Any,name:String):Any?=value.javaClass.getDeclaredField(name).apply{isAccessible=true}.get(value)
        fun waitUntil(check:()->Boolean){val until=System.currentTimeMillis()+10000;while(System.currentTimeMillis()<until){i.waitForIdleSync();var ok=false;i.runOnMainSync{ok=check()};if(ok)return;Thread.sleep(100)};fail("Timed out waiting for module lifecycle")}
        fun resumed(type:Class<*>):Activity?=androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED).firstOrNull{type.isInstance(it)}
        fun screenshot(name:String){val bitmap=checkNotNull(i.uiAutomation.takeScreenshot());try{File(context.cacheDir,name).outputStream().use{assertTrue(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it))}}finally{bitmap.recycle()}}
        try{
            main=i.startActivitySync(Intent(context,dev.linkos.app.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            i.runOnMainSync{main!!.startActivity(Intent(main,OptionalModuleActivity::class.java))}
            waitUntil{manager=resumed(OptionalModuleActivity::class.java);manager!=null}
            assertEquals(main!!.taskId,manager!!.taskId);screenshot("embedded-settings.png")
            i.runOnMainSync{manager!!.startActivity(Intent(manager,EmbeddedGamepadActivity::class.java))}
            waitUntil{host=resumed(EmbeddedGamepadActivity::class.java);host?.let{field(it,"module")}?.let{field(it,"core")}!=null}
            assertEquals(main!!.taskId,host!!.taskId);screenshot("embedded-pad.png")
            val value=field(host!!,"module")!!
            i.runOnMainSync{assertEquals(true,field(value,"bound"));assertTrue(host!!.moveTaskToBack(true))}
            waitUntil{field(value,"resumed")==false && field(value,"bound")==false}
            assertEquals("",field(value,"controlId"));assertNull(field(value,"core"))
            i.runOnMainSync{host!!.finish()};waitUntil{field(host!!,"module")==null}
        }finally{i.runOnMainSync{host?.finish();manager?.finish();main?.finish();EmbeddedGamepadActivity.stopActive()};packages.uninstall()}
        assertFalse(packages.installed())
    }
    @Test fun private_signed_module_loads_without_installing_another_app_and_uninstalls(){
        assertTrue(runCatching{context.classLoader.loadClass("dev.linkos.gamepad.GamepadView")}.isFailure)
        val packages=install()
        try{
            assertTrue(packages.installed());val entry=packages.loadEntry()
            assertEquals("dev.linkos.gamepad.EmbeddedGamepad",entry.name)
            assertTrue(entry.classLoader is dalvik.system.InMemoryDexClassLoader)
            assertTrue(runCatching{context.packageManager.getPackageInfo("dev.linkos.gamepad",0)}.isFailure)
            val code=JSONObject(bytes("latest.json").toString(Charsets.UTF_8)).getLong("code")
            val file=File(context.noBackupFilesDir,"modules/gamepad/$code.apk")
            file.setWritable(true);file.appendBytes(byteArrayOf(1));file.setReadOnly()
            assertTrue(runCatching{packages.loadEntry()}.isFailure)
        }finally{packages.uninstall()}
        assertFalse(packages.installed());assertFalse(File(context.noBackupFilesDir,"modules/gamepad").exists())
        assertNotNull(context.packageManager.getPackageInfo(context.packageName,0))
    }
    @Test fun page_belongs_to_linkos_task_and_back_releases_module(){
        val packages=install();var activity:Activity?=null
        try{
            val main=i.startActivitySync(Intent(context,dev.linkos.app.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            i.waitForIdleSync()
            i.runOnMainSync{main.startActivity(Intent(main,EmbeddedGamepadActivity::class.java))}
            val deadline=System.currentTimeMillis()+10000
            while(System.currentTimeMillis()<deadline){
                i.waitForIdleSync()
                i.runOnMainSync{activity=androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED).firstOrNull{it is EmbeddedGamepadActivity}}
                var found=false;i.runOnMainSync{found=activity?.findViewById<ViewGroup>(android.R.id.content)?.let{hasText(it,"开始")}==true}
                if(found)break;Thread.sleep(100)
            }
            assertNotNull(activity)
            i.runOnMainSync{
                val host=activity!!;assertEquals(context.packageName,host.packageName);assertEquals(main.taskId,host.taskId)
                assertEquals(android.content.pm.ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE,host.requestedOrientation)
                assertTrue(hasText(host.findViewById(android.R.id.content),"开始"))
                host.finish()
            }
            i.waitForIdleSync();i.runOnMainSync{main.finish()}
        }finally{i.runOnMainSync{activity?.finish();EmbeddedGamepadActivity.stopActive()};packages.uninstall()}
        assertFalse(packages.installed())
    }
    @Test fun volume_key_choices_are_linkos_ui_persist_and_uninstall_with_module(){
        val packages=install();var main:Activity?=null;var host:Activity?=null
        fun waitUntil(check:()->Boolean){val until=System.currentTimeMillis()+10000;while(System.currentTimeMillis()<until){i.waitForIdleSync();if(check())return;Thread.sleep(100)};fail("Timed out waiting for key settings")}
        fun click(text:String){
            android.util.Log.i("GamepadKeysTest","click: $text")
            var scrolls=0
            fun scrollBack(node:android.view.accessibility.AccessibilityNodeInfo):Boolean {
                if(node.isScrollable && node.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD))return true
                for(n in 0 until node.childCount){val child=node.getChild(n)?:continue;if(scrollBack(child))return true}
                return false
            }
            try{waitUntil{
                val root=i.uiAutomation.rootInActiveWindow
                val found=root?.findAccessibilityNodeInfosByText(text)?.any{it.text?.toString()==text}==true
                if(!found && root!=null && scrolls++<8)scrollBack(root)
                found
            }}
            catch(e:AssertionError){
                val bitmap=i.uiAutomation.takeScreenshot();if(bitmap!=null)try{File(context.cacheDir,"gamepad-key-failure.png").outputStream().use{bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}}finally{bitmap.recycle()}
                throw AssertionError("Missing setting: $text",e)
            }
            val node=i.uiAutomation.rootInActiveWindow!!.findAccessibilityNodeInfosByText(text).first{it.text?.toString()==text}
            try{var target=node;while(!target.isClickable && target.parent!=null)target=target.parent;assertTrue(target.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK))}finally{node.recycle()}
            i.waitForIdleSync()
        }
        fun open(){
            i.runOnMainSync{main!!.startActivity(Intent(main,EmbeddedGamepadActivity::class.java))}
            waitUntil{var found=false;i.runOnMainSync{host=androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED).firstOrNull{it is EmbeddedGamepadActivity};found=host?.findViewById<ViewGroup>(android.R.id.content)?.let{hasText(it,"按键")}==true};found}
        }
        val config=File(context.noBackupFilesDir,"modules/gamepad/volume-keys.json")
        try{
            main=i.startActivitySync(Intent(context,dev.linkos.app.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));open()
            click("按键");click("音量加：LB");click("A");click("音量减：LT");click("系统音量")
            waitUntil{config.exists() && JSONObject(config.readText()).getString("up")=="A" && JSONObject(config.readText()).getString("down")=="VOLUME"}
            click("关闭");i.runOnMainSync{host!!.finish()};i.waitForIdleSync();open();click("按键")
            waitUntil{i.uiAutomation.rootInActiveWindow?.findAccessibilityNodeInfosByText("音量加：A")?.isNotEmpty()==true}
            assertTrue(i.uiAutomation.rootInActiveWindow!!.findAccessibilityNodeInfosByText("音量减：系统音量").isNotEmpty())
            val bitmap=checkNotNull(i.uiAutomation.takeScreenshot());try{File(context.cacheDir,"gamepad-volume-settings.png").outputStream().use{assertTrue(bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it))}}finally{bitmap.recycle()}
            click("关闭")
        }finally{i.runOnMainSync{host?.finish();main?.finish();EmbeddedGamepadActivity.stopActive()};packages.uninstall()}
        assertFalse(config.exists());assertNotNull(context.packageManager.getPackageInfo(context.packageName,0))
    }
    /** Exercise actual Activity/View key dispatch offline; no network lease or online device is fabricated. */
    @Test fun volume_events_reach_downloaded_view_and_repeat_does_not_overflow_input(){
        val packages=install();var main:Activity?=null;var host:Activity?=null
        fun field(value:Any,name:String)=value.javaClass.getDeclaredField(name).apply{isAccessible=true}
        try{
            main=i.startActivitySync(Intent(context,dev.linkos.app.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            i.runOnMainSync{main!!.startActivity(Intent(main,EmbeddedGamepadActivity::class.java))}
            val until=System.currentTimeMillis()+10000
            while(System.currentTimeMillis()<until){
                i.waitForIdleSync();var loaded=false;i.runOnMainSync{host=androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED).firstOrNull{it is EmbeddedGamepadActivity};loaded=host?.let{field(it,"module").get(it)}?.let{field(it,"core").get(it)}!=null}
                if(loaded)break;Thread.sleep(100)
            }
            i.runOnMainSync{
                val activity=checkNotNull(host);val value=checkNotNull(field(activity,"module").get(activity))
                value.javaClass.getMethod("pause").invoke(value) // Remove timer and Binder before checking the input boundary.
                field(value,"resumed").setBoolean(value,true);field(value,"ready").setBoolean(value,true);field(value,"controlId").set(value,"offline-dispatch-test")
                val pad=field(value,"pad").get(value) as View
                fun state()=pad.javaClass.getMethod("snapshot",Int::class.javaPrimitiveType).invoke(pad,0) as JSONObject
                fun key(code:Int,up:Boolean=false,repeat:Int=0)=assertTrue(activity.dispatchKeyEvent(android.view.KeyEvent(1,1L+repeat,if(up)android.view.KeyEvent.ACTION_UP else android.view.KeyEvent.ACTION_DOWN,code,repeat)))
                key(android.view.KeyEvent.KEYCODE_VOLUME_UP);assertEquals(256,state().getInt("buttons"))
                repeat(100){key(android.view.KeyEvent.KEYCODE_VOLUME_UP,repeat=it+1)}
                assertEquals("offline-dispatch-test",field(value,"controlId").get(value));assertNull(field(value,"localError").get(value))
                key(android.view.KeyEvent.KEYCODE_VOLUME_UP,true);assertEquals(0,state().getInt("buttons"))
                key(android.view.KeyEvent.KEYCODE_VOLUME_DOWN);assertEquals(255,state().getInt("lt"))
                value.javaClass.getMethod("focus",Boolean::class.javaPrimitiveType).invoke(value,false)
                assertEquals(0,state().getInt("lt"));assertEquals("",field(value,"controlId").get(value))
                key(android.view.KeyEvent.KEYCODE_VOLUME_DOWN,true);assertEquals(0,state().getInt("lt"))
            }
        }finally{i.runOnMainSync{host?.finish();main?.finish();EmbeddedGamepadActivity.stopActive()};packages.uninstall()}
    }
    private fun hasText(view:View,text:String):Boolean=(view is Button && view.text.toString()==text) || (view is ViewGroup && (0 until view.childCount).any{hasText(view.getChildAt(it),text)})
}
