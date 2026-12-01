package dev.linkos.app.update

import android.content.Intent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReleaseNotesDeviceTest {
    @Test fun packagedAnnouncementsMatchWebsiteAndOpenOffline(){
        val ins=InstrumentationRegistry.getInstrumentation();val context=ins.targetContext
        val notes=readReleaseNotes(context.assets)
        val version=context.packageManager.getPackageInfo(context.packageName,0).versionName.orEmpty()
        val bodyMarker=notes.first().text.lineSequence().first {it.isNotBlank()}
        assertEquals(context.assets.list("releases").orEmpty().count {it.endsWith(".md")},notes.size);assertEquals(version,notes.first().version)
        val source=context.assets.open("releases/$version.md").bufferedReader(Charsets.UTF_8).use { it.readText() }
        assertEquals(releaseNoteText(source),notes.first().text)
        assertTrue(notes.first {it.version=="0.2.17"}.text.contains("防火墙"))
        val activity=ins.startActivitySync(Intent(context,AppUpdateActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        fun find(node:AccessibilityNodeInfo?,text:String):AccessibilityNodeInfo? {
            if(node==null)return null
            if(node.text?.contains(text)==true)return node
            for(i in 0 until node.childCount)find(node.getChild(i),text)?.let {return it}
            return null
        }
        fun click(node:AccessibilityNodeInfo){var target:AccessibilityNodeInfo?=node;while(target!=null && !target.isClickable)target=target.parent;assertTrue(target?.performAction(AccessibilityNodeInfo.ACTION_CLICK)==true);ins.waitForIdleSync()}
        fun awaitBody(visible:Boolean){
            val deadline=System.currentTimeMillis()+5000
            while(System.currentTimeMillis()<deadline && (find(ins.uiAutomation.rootInActiveWindow,bodyMarker)!=null)!=visible)Thread.sleep(50)
            assertEquals(visible,find(ins.uiAutomation.rootInActiveWindow,bodyMarker)!=null)
        }
        try{
            val deadline=System.currentTimeMillis()+10000
            while(System.currentTimeMillis()<deadline && find(ins.uiAutomation.rootInActiveWindow,"LinkOS $version")==null)Thread.sleep(100)
            assertNotNull(find(ins.uiAutomation.rootInActiveWindow,"更新公告"))
            click(checkNotNull(find(ins.uiAutomation.rootInActiveWindow,"LinkOS $version")))
            awaitBody(false)
            click(checkNotNull(find(ins.uiAutomation.rootInActiveWindow,"LinkOS $version")))
            awaitBody(true)
        }finally{ins.runOnMainSync {activity.finish()}}
    }
    @Test fun downloadingKeepsThisVersionChangesVisibleWithoutStartingInstall(){
        val ins=InstrumentationRegistry.getInstrumentation();val context=ins.targetContext
        val activity=ins.startActivitySync(Intent(context,AppUpdateActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as AppUpdateActivity
        try{
            ins.runOnMainSync {activity.setContent {AppUpdateContent(UpdateState(phase="downloading",detail="正在下载新版",version="99.0.0",downloaded=37,total=100,available=true,notes="# LinkOS 99.0.0\n\n- 修复连接并改进更新说明"),onBack={},onEnabled={},onCheck={},onInstall={fail("reading must not install")},onDownload={fail("reading must not download")})}}
            ins.waitForIdleSync()
            fun all(n:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> = if(n==null)emptyList()else listOf(n)+(0 until n.childCount).flatMap {all(n.getChild(it))}
            val deadline=System.currentTimeMillis()+5000
            while(System.currentTimeMillis()<deadline && all(ins.uiAutomation.rootInActiveWindow).none {it.text?.contains("本次更新 · 99.0.0")==true})Thread.sleep(50)
            val nodes=all(ins.uiAutomation.rootInActiveWindow)
            assertTrue(nodes.any {it.text?.contains("修复连接并改进更新说明")==true})
            val bitmap=checkNotNull(ins.uiAutomation.takeScreenshot());java.io.File(context.filesDir,"update-announcement-download.png").outputStream().use {bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)};bitmap.recycle()
        }finally{ins.runOnMainSync {activity.finish()}}
    }
}
