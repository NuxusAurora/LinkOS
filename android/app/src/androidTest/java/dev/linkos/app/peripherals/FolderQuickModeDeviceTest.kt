package dev.linkos.app.peripherals

import android.content.Intent
import android.os.SystemClock
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.LinkApplication
import dev.linkos.app.MainActivity
import dev.linkos.core.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class FolderQuickModeDeviceTest {
    private val test=InstrumentationRegistry.getInstrumentation()
    private val ctx get()=test.targetContext
    private val ui get()=test.uiAutomation
    private fun tree(node:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> =
        if(node==null) emptyList() else listOf(node)+(0 until node.childCount).flatMap {tree(node.getChild(it))}
    private fun nodes():List<AccessibilityNodeInfo>{ui.clearCache();return tree(ui.rootInActiveWindow)}
    private fun waitNode(predicate:(AccessibilityNodeInfo)->Boolean):AccessibilityNodeInfo {
        val end=SystemClock.elapsedRealtime()+7000
        do {nodes().firstOrNull(predicate)?.let{return it};Thread.sleep(80)}while(SystemClock.elapsedRealtime()<end)
        error("控件不可见 "+nodes().mapNotNull {it.text ?: it.contentDescription}.take(40))
    }
    private fun label(s:String)=waitNode {it.text?.toString()==s || it.contentDescription?.toString()==s}
    private fun tap(n:AccessibilityNodeInfo,long:Boolean=false) {
        val action=if(long) AccessibilityNodeInfo.ACTION_LONG_CLICK else AccessibilityNodeInfo.ACTION_CLICK
        assertTrue(generateSequence(n){it.parent}.first {it.actionList.any {a->a.id==action}}.performAction(action))
    }
    private fun eventually(check:()->Boolean){
        val end=SystemClock.elapsedRealtime()+5000
        while(!check() && SystemClock.elapsedRealtime()<end)Thread.sleep(60)
        assertTrue(check())
    }
    @Test fun pickerSavesOnlySelectedFolderAndTapReusesIt() {
        val runtime=(ctx.applicationContext as LinkApplication).runtime
        val peer="b".repeat(64)
        val folders=runtime.peripheralAccess.folders
        val socket=object:SecureConnection {
            override val serverPublicKey=byteArrayOf()
            override suspend fun receive():String=error("unused")
            override fun send(text:String){}
            override fun close(){}
        }
        try {
            test.runOnMainSync {
                folders.remove(peer);folders.pause(peer,true)
                runtime.peripherals.connected(PairingTarget("测试电脑",peer,"wss://127.0.0.1:5/linkos"),socket)
            }
            ctx.startActivity(Intent(ctx,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NEW_TASK))
            fun options() {
                tap(label("共享文件夹"),true)
                label("共享所有文件夹");label("共享指定文件夹")
                assertFalse(nodes().any {it.text?.toString()=="更多设置" || it.className=="android.widget.Switch"})
            }
            options();tap(label("共享所有文件夹"))
            eventually {folders.wantsAll(peer) && folders.paused(peer)}
            options();tap(label("共享指定文件夹"))
            waitNode {it.packageName?.toString()?.contains("documentsui")==true}
            assertTrue(ui.performGlobalAction(android.accessibilityservice.AccessibilityService.GLOBAL_ACTION_BACK))
            label("共享文件夹")
            assertTrue(folders.wantsAll(peer));assertTrue(folders.paused(peer))
            options();tap(label("共享指定文件夹"))
            val documents=waitNode {it.packageName?.toString()?.contains("documentsui")==true &&
                it.text?.toString() in setOf("Documents","文档")}
            tap(documents)
            tap(waitNode {it.text?.toString()?.lowercase() in setOf("use this folder","使用此文件夹","使用此文件夹进行保存")})
            tap(waitNode {it.text?.toString()?.lowercase() in setOf("allow","允许")})
            tap(label("保存"))
            eventually {folders.hasSelection(peer) && !folders.wantsAll(peer)}
            assertTrue(folders.paused(peer))
            tap(label("共享文件夹"))
            eventually {folders.active(peer)}
            assertEquals(1,folders.roots(peer).size)
            assertFalse(folders.allEnabled(peer))
            tap(label("共享文件夹"));eventually {folders.paused(peer)}
            val reloaded=PhoneFolders(ctx)
            assertTrue(reloaded.roots(peer).isEmpty());assertTrue(reloaded.hasSelection(peer))
            assertFalse(reloaded.wantsAll(peer))
            tap(label("共享文件夹"));eventually {reloaded.active(peer)}
            assertEquals(folders.selected(peer),reloaded.selected(peer))
            assertFalse(folders.hasSelection("a".repeat(64)))
        }finally{test.runOnMainSync {runtime.peripherals.disconnected(socket);folders.remove(peer)}}
    }
}
