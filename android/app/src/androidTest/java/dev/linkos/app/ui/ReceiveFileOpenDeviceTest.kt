package dev.linkos.app.ui

import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import android.content.Intent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.LinkApplication
import dev.linkos.app.MainActivity
import dev.linkos.app.transfer.ReceivedFilePresentation
import dev.linkos.core.TransferState
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ReceiveFileOpenDeviceTest {
    private val instrumentation=InstrumentationRegistry.getInstrumentation()
    private val context get()=instrumentation.targetContext
    private val runtime get()=(context.applicationContext as LinkApplication).runtime
    private fun main(block:()->Unit)=instrumentation.runOnMainSync(block)
    private fun tree(n:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> = if(n==null)emptyList() else listOf(n)+(0 until n.childCount).flatMap{tree(n.getChild(it))}
    private fun find(label:String):AccessibilityNodeInfo? {
        repeat(50){
            if(android.os.Build.VERSION.SDK_INT>=34)instrumentation.uiAutomation.clearCache()
            val nodes=tree(instrumentation.uiAutomation.rootInActiveWindow)
            (nodes.firstOrNull{it.contentDescription?.toString()==label}
                ?:nodes.firstOrNull{it.text?.toString()==label})?.let{return it}
            Thread.sleep(100)
        };return null
    }
    private fun click(label:String){var n=find(label)?:error("Missing $label");while(!n.isClickable)n=n.parent?:error("Not clickable $label");assertTrue(n.performAction(AccessibilityNodeInfo.ACTION_CLICK));instrumentation.waitForIdleSync()}
    private fun launch(received:Boolean=false){context.startActivity(Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP).putExtra("receivedFiles",received));assertNotNull(find("聊天"))}
    private fun completion(id:String=java.util.UUID.randomUUID().toString(),purpose:String="",phase:String="completed",direction:String="receive")=TransferState(id=id,purpose=purpose,phase=phase,direction=direction)

    @Test fun receiveNavigationWorksForNewAndReusedActivity() {
        launch(true);assertNotNull(find("暂无收到的文件"))
        click("消息");click("设置")
        launch(true);assertNotNull(find("暂无收到的文件"))
        click("设备");launch(true);assertNotNull(find("暂无收到的文件"))
    }

    @Test fun completedBannerReturnsThePageThroughIntermediatePositions() {
        val monitor=instrumentation.addMonitor(MainActivity::class.java.name,null,false)
        context.startActivity(Intent(context,MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        val activity=requireNotNull(monitor.waitForActivityWithTimeout(8000)) as MainActivity
        instrumentation.removeMonitor(monitor)
        val positions=java.util.concurrent.CopyOnWriteArrayList<Int>()
        try {
            main { activity.setContent {
                PhoneTheme(monochrome=true) {
                    Column {
                        TransferIsland(completion("animation").copy(name="文件.bin",size=16,bytes=16)) {}
                        Text("设备管理",Modifier.onGloballyPositioned { positions.add(it.positionInRoot().y.toInt()) })
                    }
                }
            } }
            val until=android.os.SystemClock.elapsedRealtime()+9000
            while(android.os.SystemClock.elapsedRealtime()<until && (positions.size<3 || positions.lastOrNull()!=0))Thread.sleep(50)
            assertTrue("退场位置 $positions",positions.distinct().size>=3 && positions.first()>0 && positions.last()==0)
        } finally {main { activity.finish() }}
    }

    @Test fun peripheralBannerMovesContentThroughIntermediatePositionsInBothDirections() {
        val monitor=instrumentation.addMonitor(MainActivity::class.java.name,null,false)
        context.startActivity(Intent(context,MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        val activity=requireNotNull(monitor.waitForActivityWithTimeout(8000)) as MainActivity
        instrumentation.removeMonitor(monitor)
        val positions=java.util.concurrent.CopyOnWriteArrayList<Int>()
        val active=androidx.compose.runtime.mutableStateOf(false)
        try {
            main {activity.setContent {PhoneTheme(monochrome=true) {Column {
                CaptureOperationBanner(active.value,{},{})
                Text("设备列表",Modifier.onGloballyPositioned {positions.add(it.positionInRoot().y.toInt())})
            }}}}
            assertNotNull(find("设备列表"))
            main {active.value=true}
            assertNotNull(find("手机外设使用中"))
            Thread.sleep(500)
            assertTrue("外设展开位置 $positions",positions.distinct().size>=3 && positions.last()>0)
            main {positions.clear();active.value=false}
            val deadline=android.os.SystemClock.elapsedRealtime()+3000
            while(positions.lastOrNull()!=0 && android.os.SystemClock.elapsedRealtime()<deadline)Thread.sleep(35)
            assertTrue("外设收起位置 $positions",positions.distinct().size>=3 && positions.last()==0)
        } finally {main {activity.finish()}}
    }

    @Test fun swipingEitherWayDismissesOnlyThisTransferAndAnimatesThePage() {
        val monitor=instrumentation.addMonitor(MainActivity::class.java.name,null,false)
        context.startActivity(Intent(context,MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        val activity=requireNotNull(monitor.waitForActivityWithTimeout(8000)) as MainActivity
        instrumentation.removeMonitor(monitor)
        val positions=java.util.concurrent.CopyOnWriteArrayList<Int>()
        val model=androidx.compose.runtime.mutableStateOf(completion("left",phase="failed").copy(name="示例.bin"))
        var cancelled=false
        try {
            main { activity.setContent {
                PhoneTheme(monochrome=true) {
                    Column {
                        TransferIsland(model.value){cancelled=true}
                        Text("列表",Modifier.onGloballyPositioned {positions.add(it.positionInRoot().y.toInt())})
                    }
                }
            } }
            for(right in listOf(false,true)) {
                val title=if(right)"正在接收" else "传输未完成"
                val banner=requireNotNull(find("$title 示例.bin"))
                val bounds=android.graphics.Rect().also {banner.getBoundsInScreen(it)}
                val start=bounds.left+bounds.width()*(if(right)2 else 8)/10
                val end=bounds.left+bounds.width()*(if(right)8 else 2)/10
                val y=bounds.centerY()
                android.os.ParcelFileDescriptor.AutoCloseInputStream(instrumentation.uiAutomation
                    .executeShellCommand("input swipe $start $y $end $y 260")).use {it.readBytes()}
                val deadline=android.os.SystemClock.elapsedRealtime()+4000
                while(positions.lastOrNull()!=0 && android.os.SystemClock.elapsedRealtime()<deadline)Thread.sleep(30)
                assertTrue("滑动后的内容位置 $positions",positions.distinct().size>=3 && positions.last()==0)
                if(!right)main {
                    positions.clear()
                    model.value=completion("right",phase="transferring").copy(name="示例.bin")
                }
            }
            main {model.value=model.value.copy(phase="completed")}
            instrumentation.waitForIdleSync()
            assertEquals(0,positions.last())
            assertFalse(cancelled)
        } finally {main {activity.finish()}}
    }

    @Test fun tappedReceiptShowsTheFileInItsFolder() {
        val name="位置-"+System.nanoTime()+".unknown"
        val pending=runtime.fileAccess.create(name)
        val location=pending.commit()
        val receipt=requireNotNull(runtime.fileAccess.completed(location))
        try {
            runtime.refreshReceived()
            launch(true)
            click(name)
            var visible=false
            val deadline=android.os.SystemClock.elapsedRealtime()+10000
            while(android.os.SystemClock.elapsedRealtime()<deadline && !visible) {
                val root=instrumentation.uiAutomation.rootInActiveWindow
                visible=root!=null && root.packageName!=context.packageName &&
                    tree(root).any { it.text?.toString()==name || it.contentDescription?.contains(name)==true }
                if(!visible)Thread.sleep(100)
            }
            assertTrue("文件管理器应展示这个收件",visible)
        } finally {
            context.contentResolver.delete(receipt.uri,null,null)
            runtime.refreshReceived()
        }
    }

    @Test fun settingPersistsAndCompletionOnlyPresentsOnce() {
        val original=runtime.receivedPresentation.enabled.value
        try {
            main {runtime.receivedPresentation.setEnabled(true)}
            launch();click("设置");click("收到文件后打开 LinkOS")
            main {assertFalse(runtime.receivedPresentation.enabled.value);assertFalse(ReceivedFilePresentation(context).enabled.value)}
            val receipt=completion()
            main {runtime.receivedPresentation.completed(receipt,true)}
            assertNotNull(find("同步与接收"))
            click("收到文件后打开 LinkOS")
            main {assertTrue(runtime.receivedPresentation.enabled.value);assertTrue(ReceivedFilePresentation(context).enabled.value)}
            // Enabling later must not replay a receipt already handled with the switch off.
            main {runtime.receivedPresentation.completed(receipt,true)}
            assertNotNull(find("同步与接收"))
            for(state in listOf(completion(purpose="benchmark"),completion(purpose="clipboard"),completion(phase="failed"),completion(direction="send"))) {
                main {runtime.receivedPresentation.completed(state,true)}
                assertNotNull(find("同步与接收"))
            }
            val next=completion()
            main {runtime.receivedPresentation.completed(next,true)}
            assertNotNull(find("暂无收到的文件"))
            click("设置")
            main {runtime.receivedPresentation.completed(next.copy(detail="renamed"),true)}
            assertNotNull(find("同步与接收"))
        } finally {main {runtime.receivedPresentation.setEnabled(original);runtime.receivedPresentation.opened()}}
    }
}
