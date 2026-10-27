package dev.linkos.app.games

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.modules.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

/** Uses real signed old/new APKs, never a fake online device or alternative update origin. */
@RunWith(AndroidJUnit4::class)class GameUpdateDeviceTest {
 private val i get()=InstrumentationRegistry.getInstrumentation()
 private val context get()=i.targetContext
 private val folder get()=File(context.noBackupFilesDir,"modules/sky-island")
 private fun bytes(name:String,new:Boolean=false)=i.context.assets.open((if(new)"sky-island/"else"sky-island-old/")+name).use{it.readBytes()}
 private fun old():EmbeddedModulePackage{
  val p=EmbeddedModulePackage(context,SignedFeatureSpec.SKY_ISLAND);p.uninstall();p.install(bytes("latest.json"),bytes("latest.json.sig"),bytes("payload.apk"))
  File(folder,"aim.json").writeText("{\"v\":1,\"sensitivity\":175}");return p
 }
 private fun prepare(p:EmbeddedModulePackage)=p.prepareUpdate(bytes("latest.json",true),bytes("latest.json.sig",true),bytes("payload.apk",true))
 @Test fun signed_update_keeps_settings_and_loads_new_module(){val p=old();val before=SignedFeatureSpec.GAMEPAD.generation
  try{assertEquals("1.2.0",p.installedVersion());p.activateUpdate(checkNotNull(prepare(p)));assertEquals("1.3.0",p.installedVersion());assertEquals("dev.linkos.skyisland.EmbeddedSkyIsland",p.loadEntry().name);assertTrue(File(folder,"aim.json").readText().contains("175"));assertFalse(File(folder,"3.apk").exists());assertEquals(before,SignedFeatureSpec.GAMEPAD.generation)}finally{p.uninstall()}
 }
 @Test fun same_version_and_invalid_new_bytes_preserve_old_install(){val p=old();val record=File(folder,"installed.json");val before=record.readBytes()
  try{assertNull(p.prepareUpdate(bytes("latest.json"),bytes("latest.json.sig"),byteArrayOf()));val bad=bytes("payload.apk",true);bad[bad.size/2]=(bad[bad.size/2].toInt() xor 1).toByte();assertTrue(runCatching{p.prepareUpdate(bytes("latest.json",true),bytes("latest.json.sig",true),bad)}.isFailure);assertTrue(runCatching{p.prepareUpdate(bytes("latest.json",true),byteArrayOf(1,2),bytes("payload.apk",true))}.isFailure);assertArrayEquals(before,record.readBytes());assertEquals("1.2.0",p.installedVersion());p.loadEntry();assertTrue(File(folder,"aim.json").exists())}finally{p.uninstall()}
 }
 @Test fun uninstall_and_other_activation_cancel_late_updates(){val p=old();try{val a=checkNotNull(prepare(p));val b=checkNotNull(prepare(p));p.activateUpdate(a);assertTrue(runCatching{p.activateUpdate(b)}.isFailure);assertEquals("1.3.0",p.installedVersion());p.uninstall();assertTrue(runCatching{p.activateUpdate(a)}.isFailure);assertFalse(p.installed())}finally{p.uninstall()}}
 @Test fun record_write_failure_rolls_back_and_preserves_configuration(){val p=old();try{
  val next=checkNotNull(prepare(p));val blocker=File(folder,"installed.json.new");assertTrue(blocker.mkdir());File(blocker,"keep").writeText("block AtomicFile replacement")
  assertTrue(runCatching{p.activateUpdate(next)}.isFailure);assertTrue(blocker.deleteRecursively());assertEquals("1.2.0",p.installedVersion());assertFalse(File(folder,"4.apk").exists());p.loadEntry();assertTrue(File(folder,"aim.json").readText().contains("175"))
 }finally{p.uninstall()}}
 private fun findText(node:AccessibilityNodeInfo?,text:String):AccessibilityNodeInfo?{if(node==null)return null;if(node.text?.toString()?.contains(text)==true||node.contentDescription?.toString()?.contains(text)==true)return node;for(n in 0 until node.childCount){findText(node.getChild(n),text)?.let{return it}};return null}
 private fun waitText(text:String){val until=System.currentTimeMillis()+40000;while(System.currentTimeMillis()<until){if(findText(i.uiAutomation.rootInActiveWindow,text)!=null)return;Thread.sleep(100)};fail("Missing UI text: $text")}
 private fun screenshot(name:String){i.waitForIdleSync();Thread.sleep(200);val b=checkNotNull(i.uiAutomation.takeScreenshot());try{File(context.cacheDir,name).outputStream().use{b.compress(Bitmap.CompressFormat.PNG,100,it)}}finally{b.recycle()}}
 @Test fun installed_game_page_exposes_update_and_actual_same_version_check(){val p=old();var page:Activity?=null
  try{page=i.startActivitySync(Intent(context,GamesActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));waitText("更新");waitText("1.2.0");screenshot("game-update-page.png")
   var node=checkNotNull(findText(i.uiAutomation.rootInActiveWindow,"更新"));while(!node.isClickable&&node.parent!=null)node=node.parent;assertTrue(node.performAction(AccessibilityNodeInfo.ACTION_CLICK));waitText("已是最新版本");assertEquals("1.2.0",p.installedVersion());assertTrue(File(folder,"aim.json").readText().contains("175"));screenshot("game-update-latest.png")
  }finally{i.runOnMainSync{page?.finish()};p.uninstall()}
 }
}
