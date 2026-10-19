package dev.linkos.app.update

import android.content.Intent
import android.graphics.Bitmap
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.LinkApplication
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.OutputStream

@RunWith(AndroidJUnit4::class)
class UpdateProgressDeviceTest{
    @Test fun streamedBytesFallbackAndFailures(){
        val events=mutableListOf<Pair<Long,Long>>()
        fun copy(bytes:Int,expected:Long,allowed:Boolean=true)=ByteArrayOutputStream().also {out->copyUpdateDownload(ByteArrayInputStream(ByteArray(bytes)),out,expected,{allowed}){a,b->events.add(a to b)}}
        assertEquals(200000,copy(200000,200000).size());assertEquals(0L to 200000L,events.first());assertEquals(200000L to 200000L,events.last())
        events.clear();assertEquals(10,copy(10,10).size());assertEquals(0L to 10L,events.first()) // New full download resets patch progress.
        for((bytes,expected,allowed) in listOf(Triple(3,4L,true),Triple(5,4L,true),Triple(4,4L,false))){events.clear();assertTrue(runCatching {copy(bytes,expected,allowed)}.isFailure);assertFalse(events.any {it.first==expected})}
        events.clear();val output=object:OutputStream(){override fun write(b:Int){throw IOException("write failed")}}
        assertTrue(runCatching {copyUpdateDownload(ByteArrayInputStream(ByteArray(4)),output,4,{true}){a,b->events.add(a to b)}}.isFailure)
        assertEquals(listOf(0L to 4L),events)
    }
    @Test fun visibleStagesHaveHonestAccessibleProgress(){
        val ins=InstrumentationRegistry.getInstrumentation();val context=ins.targetContext
        val updates=(context.applicationContext as LinkApplication).runtime.appUpdates;val enabled=updates.state.value.enabled;updates.setEnabled(false)
        val activity=ins.startActivitySync(Intent(context,AppUpdateActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) as AppUpdateActivity
        val preview=mutableStateOf(UpdateState())
        fun nodes(node:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> = if(node==null)emptyList()else listOf(node)+(0 until node.childCount).flatMap {nodes(node.getChild(it))}
        try{
            ins.runOnMainSync {activity.setContent {AppUpdateContent(preview.value,onBack={},onEnabled={},onCheck={},onInstall={})}}
            for((phase,detail,ratio) in listOf(Triple("downloading","正在下载新版",0.37f),Triple("rebuilding","正在合成新版",null),Triple("verifying","正在校验新版",null),Triple("ready","新版已就绪，等待系统安装确认",1f),Triple("failed","暂时无法更新，保留当前版本",null))){
                ins.runOnMainSync {preview.value=UpdateState(phase=phase,detail=detail,version="0.2.4",ready=phase=="ready",downloaded=37*1024*1024,total=100*1024*1024)}
                val deadline=System.currentTimeMillis()+5000
                while(System.currentTimeMillis()<deadline && nodes(ins.uiAutomation.rootInActiveWindow).none {it.text?.toString()==detail})Thread.sleep(50)
                val tree=nodes(ins.uiAutomation.rootInActiveWindow);assertTrue(phase,tree.any {it.text?.toString()==detail})
                val ranges=tree.mapNotNull {it.rangeInfo}.filter {it.max>it.min}
                if(ratio!=null)assertTrue("$phase progress",ranges.any {kotlin.math.abs(it.current-ratio)<0.02f})else assertTrue("$phase must not show a percentage",ranges.isEmpty())
                if(phase=="downloading")assertTrue(tree.any {it.text?.toString()?.startsWith("37% · ")==true})
                ins.waitForIdleSync();Thread.sleep(250) // Accessibility can precede the rendered frame.
                val shot=checkNotNull(ins.uiAutomation.takeScreenshot());java.io.File(context.filesDir,"update-progress-$phase.png").outputStream().use {shot.compress(Bitmap.CompressFormat.PNG,100,it)};shot.recycle()
            }
        }finally{ins.runOnMainSync {activity.finish()};updates.setEnabled(enabled)}
    }
}
