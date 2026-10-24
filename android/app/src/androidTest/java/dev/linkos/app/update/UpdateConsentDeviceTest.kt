package dev.linkos.app.update

import android.content.Intent
import android.graphics.Bitmap
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.LinkApplication
import dev.linkos.core.AppUpdateOffer
import kotlinx.coroutines.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.atomic.AtomicInteger

/** Isolated metadata fixture, never an online device or an installable payload. */
@RunWith(AndroidJUnit4::class)
class UpdateConsentDeviceTest{
    @Test fun enablingChecksImmediatelyAndPromptCannotDownloadOrInstall(){
        val ins=InstrumentationRegistry.getInstrumentation();val app=ins.targetContext.applicationContext as LinkApplication
        val previous=app.runtime.appUpdates.state.value.enabled;app.runtime.appUpdates.setEnabled(false)
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate);val calls=AtomicInteger()
        val updates=AppUpdates(app,scope,notesSource={"# LinkOS 99.0.0\n\n- 修复连接并改进更新说明"}){calls.incrementAndGet();AppUpdateOffer(2000000000,"99.0.0",123,"a".repeat(64))}
        lateinit var prompts:UpdatePrompts
        ins.runOnMainSync {prompts=UpdatePrompts(app,scope,updates)}
        val activity=ins.startActivitySync(Intent(app,AppUpdateActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        fun nodes(n:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> = if(n==null)emptyList()else listOf(n)+(0 until n.childCount).flatMap {nodes(n.getChild(it))}
        try{
            ins.runOnMainSync {updates.setEnabled(true)}
            val deadline=System.currentTimeMillis()+5000
            while(System.currentTimeMillis()<deadline && nodes(ins.uiAutomation.rootInActiveWindow).none {it.text?.toString()=="已检测到新版本"})Thread.sleep(50)
            assertEquals(1,calls.get());assertEquals("available",updates.state.value.phase)
            assertTrue(updates.state.value.available);assertFalse(updates.state.value.ready);assertEquals(0L,updates.state.value.downloaded)
            assertTrue("New-version prompt must be visible",nodes(ins.uiAutomation.rootInActiveWindow).any {it.text?.toString()=="已检测到新版本"})
            assertTrue(nodes(ins.uiAutomation.rootInActiveWindow).any {it.text?.contains("修复连接并改进更新说明")==true})
            assertTrue(updates.state.value.notes.contains("修复连接"))
            ins.waitForIdleSync();Thread.sleep(100)
            val shot=checkNotNull(ins.uiAutomation.takeScreenshot());java.io.File(app.filesDir,"update-consent-prompt.png").outputStream().use {shot.compress(Bitmap.CompressFormat.PNG,100,it)};shot.recycle()
            val later=nodes(ins.uiAutomation.rootInActiveWindow).first {it.text?.toString()=="稍后"}
            assertTrue(later.performAction(AccessibilityNodeInfo.ACTION_CLICK));ins.waitForIdleSync();Thread.sleep(600)
            assertTrue(nodes(ins.uiAutomation.rootInActiveWindow).none {it.text?.toString()=="已检测到新版本"})
            assertEquals("available",updates.state.value.phase);assertFalse(updates.state.value.ready)
            ins.runOnMainSync {updates.setEnabled(true)};Thread.sleep(200);assertEquals(1,calls.get()) // No duplicate on unchanged switch.
            ins.runOnMainSync {updates.setEnabled(false);updates.setEnabled(true)}
            val secondDeadline=System.currentTimeMillis()+5000;while(calls.get()<2 && System.currentTimeMillis()<secondDeadline)Thread.sleep(50)
            assertEquals(2,calls.get())
        }finally{ins.runOnMainSync {prompts.close();activity.finish();scope.cancel()};app.runtime.appUpdates.setEnabled(previous)}
    }
    @Test fun concurrentChecksAndDisableDuringCheckCannotPublishLateOffer()=runBlocking{
        val app=InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as LinkApplication
        val previous=app.runtime.appUpdates.state.value.enabled;app.runtime.appUpdates.setEnabled(false)
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
        val entered=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>();val calls=AtomicInteger()
        val updates=AppUpdates(app,scope){calls.incrementAndGet();entered.complete(Unit);release.await();AppUpdateOffer(2000000000,"99.0.0",123,"a".repeat(64))}
        try{
            updates.setEnabled(true);withTimeout(5000){entered.await()}
            updates.checkForUpdate(manual=true);assertEquals(1,calls.get())
            updates.setEnabled(false);release.complete(Unit)
            withTimeout(5000){while(updates.state.value.phase!="disabled")delay(20)}
            assertFalse(updates.state.value.available);assertFalse(updates.state.value.ready);assertEquals(0L,updates.state.value.notice)
        }finally{scope.cancel();app.runtime.appUpdates.setEnabled(previous)}
    }
    @Test fun missingNotesDoesNotBlockOfferAndDisabledLateNotesCannotPublish()=runBlocking{
        val app=InstrumentationRegistry.getInstrumentation().targetContext.applicationContext as LinkApplication
        val previous=app.runtime.appUpdates.state.value.enabled;app.runtime.appUpdates.setEnabled(false)
        val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
        val missing=AppUpdates(app,scope,notesSource={throw java.io.IOException("missing")}){AppUpdateOffer(2000000000,"99.0.0",123,"a".repeat(64))}
        try{
            missing.checkForUpdate(manual=true);assertEquals("available",missing.state.value.phase);assertEquals("",missing.state.value.notes);assertFalse(missing.state.value.ready)
            val entered=CompletableDeferred<Unit>();val release=CompletableDeferred<Unit>()
            val delayed=AppUpdates(app,scope,notesSource={entered.complete(Unit);release.await();"迟到公告"}){AppUpdateOffer(2000000000,"99.0.0",123,"a".repeat(64))}
            delayed.setEnabled(true);withTimeout(5000){entered.await()};delayed.setEnabled(false);release.complete(Unit)
            withTimeout(5000){while(delayed.state.value.phase!="disabled")delay(20)}
            assertFalse(delayed.state.value.available);assertEquals("",delayed.state.value.notes)
        }finally{scope.cancel();app.runtime.appUpdates.setEnabled(previous)}
    }
}
