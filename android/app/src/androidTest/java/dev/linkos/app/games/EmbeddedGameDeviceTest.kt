package dev.linkos.app.games
import android.app.Activity
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.modules.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
@RunWith(AndroidJUnit4::class)class EmbeddedGameDeviceTest{
 private val i get()=InstrumentationRegistry.getInstrumentation();private val context get()=i.targetContext
 private fun bytes(name:String)=i.context.assets.open("sky-island/$name").use{it.readBytes()}
 private fun install():EmbeddedModulePackage{val p=EmbeddedModulePackage(context,SignedFeatureSpec.SKY_ISLAND);p.uninstall();p.install(bytes("latest.json"),bytes("latest.json.sig"),bytes("payload.apk"));return p}
 @Test fun fixed_source_signature_and_separate_generation(){val p=EmbeddedModulePackage(context,SignedFeatureSpec.SKY_ISLAND);p.uninstall();assertFalse(p.installed());assertTrue(runCatching{p.loadEntry()}.isFailure);val b=bytes("payload.apk");b[b.size/2]=(b[b.size/2].toInt() xor 1).toByte();assertTrue(runCatching{p.install(bytes("latest.json"),bytes("latest.json.sig"),b)}.isFailure);assertTrue(runCatching{EmbeddedModulePackage.Offer.parse(bytes("latest.json"))}.isFailure);val before=SignedFeatureSpec.GAMEPAD.generation;val generation=SignedFeatureSpec.SKY_ISLAND.generation;p.uninstall();assertEquals(before,SignedFeatureSpec.GAMEPAD.generation);assertTrue(runCatching{p.install(bytes("latest.json"),bytes("latest.json.sig"),bytes("payload.apk"),generation)}.isFailure);assertFalse(p.installed())}
 @Test fun separate_payload_memory_load_and_exact_uninstall(){assertTrue(runCatching{context.classLoader.loadClass("dev.linkos.skyisland.SkyControls")}.isFailure);val p=install();try{val entry=p.loadEntry();assertEquals("dev.linkos.skyisland.EmbeddedSkyIsland",entry.name);assertTrue(entry.classLoader is dalvik.system.InMemoryDexClassLoader);assertTrue(runCatching{context.packageManager.getPackageInfo("dev.linkos.skyisland",0)}.isFailure)}finally{p.uninstall()};assertFalse(File(context.noBackupFilesDir,"modules/sky-island").exists());assertNotNull(context.packageManager.getPackageInfo(context.packageName,0))}
 @Test fun embedded_page_same_task_and_background_releases(){val p=install();var main:Activity?=null;var host:Activity?=null
 fun field(o:Any,n:String)=o.javaClass.getDeclaredField(n).apply{isAccessible=true}.get(o)
 fun waitFor(check:()->Boolean){val until=System.currentTimeMillis()+10000;while(System.currentTimeMillis()<until){i.waitForIdleSync();var ok=false;i.runOnMainSync{ok=check()};if(ok)return;Thread.sleep(100)};fail("game lifecycle timeout")}
 try{main=i.startActivitySync(Intent(context,dev.linkos.app.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));i.runOnMainSync{main!!.startActivity(Intent(main,EmbeddedGameActivity::class.java))};waitFor{host=androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(androidx.test.runner.lifecycle.Stage.RESUMED).firstOrNull{it is EmbeddedGameActivity};host?.let{field(it,"module")}?.let{field(it,"core")}!=null};assertEquals(main!!.taskId,host!!.taskId);val value=field(host!!,"module")!!;val bitmap=i.uiAutomation.takeScreenshot();if(bitmap!=null)try{File(context.cacheDir,"sky-controls.png").outputStream().use{bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}}finally{bitmap.recycle()};i.runOnMainSync{host!!.moveTaskToBack(true)};waitFor{field(value,"resumed")==false&&field(value,"bound")==false};assertEquals("",field(value,"controlId"));assertNull(field(value,"core"))}finally{i.runOnMainSync{host?.finish();main?.finish();EmbeddedGameActivity.stopActive()};p.uninstall()}}
}
