package dev.linkos.app.clipboard

import android.accessibilityservice.AccessibilityServiceInfo
import android.content.ComponentName
import android.content.Intent
import android.graphics.Rect
import android.os.Bundle
import android.os.SystemClock
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.LinkRuntime
import dev.linkos.app.MainActivity
import dev.linkos.app.chat.ChatService
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.junit.Assert.*
import java.io.File

/** Called only after the actual test EXE and app have authenticated and enabled sharing. */
object IslandClipboardScenario {
    suspend fun verify(runtime:LinkRuntime,phase:(String)->Unit) {
        val i=InstrumentationRegistry.getInstrumentation()
        val context=i.targetContext
        assertNotEquals("Clipboard source must be a different UID",context.applicationInfo.uid,i.context.applicationInfo.uid)
        val ui=i.uiAutomation
        val previousInfo=ui.serviceInfo
        ui.serviceInfo=AccessibilityServiceInfo().apply {
            flags=previousInfo.flags or AccessibilityServiceInfo.FLAG_RETRIEVE_INTERACTIVE_WINDOWS
            eventTypes=previousInfo.eventTypes;feedbackType=previousInfo.feedbackType
        }
        val marker=File(context.filesDir,"island-host-checked")
        fun tree(n:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> =
            if(n==null)emptyList() else listOf(n)+(0 until n.childCount).flatMap {tree(n.getChild(it))}
        fun nodes():List<AccessibilityNodeInfo> {
            if(android.os.Build.VERSION.SDK_INT>=34)ui.clearCache()
            return (ui.windows.mapNotNull {it.root}+listOfNotNull(ui.rootInActiveWindow))
                .filter {it.refresh()}.flatMap(::tree)
        }
        suspend fun waitFor(check:()->Boolean){
            withTimeout(10000){while(!check())delay(80)}
        }
        suspend fun node(label:String):AccessibilityNodeInfo {
            var found:AccessibilityNodeInfo?=null
            waitFor {found=nodes().firstOrNull {it.text?.toString()==label || it.contentDescription?.toString()?.startsWith(label)==true};found!=null}
            return found!!
        }
        fun tap(n:AccessibilityNodeInfo){
            val bounds=Rect().also(n::getBoundsInScreen)
            val now=SystemClock.uptimeMillis()
            for(action in listOf(MotionEvent.ACTION_DOWN,MotionEvent.ACTION_UP)){
                val event=MotionEvent.obtain(now,SystemClock.uptimeMillis(),action,bounds.exactCenterX(),bounds.exactCenterY(),0)
                try{assertTrue("Cross-app tap injection failed",ui.injectInputEvent(event,true))}finally{event.recycle()}
            }
        }
        fun source(text:String){
            context.startActivity(Intent().setComponent(ComponentName(i.context.packageName,ClipboardSourceActivity::class.java.name))
                .putExtra("text",text).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        }
        suspend fun hostCheck(name:String) {
            marker.delete();phase(name)
            withTimeout(30000){while(!marker.exists())delay(80)}
            marker.delete()
        }
        fun save(name:String){
            ui.takeScreenshot()?.let {bitmap->
                File(context.getExternalFilesDir(null),name).outputStream().use {bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)}
                bitmap.recycle()
            }
        }
        try {
            withContext(Dispatchers.Main){runtime.setBackgroundEnabled(true)}
            context.startForegroundService(Intent(context,ChatService::class.java))
            node("LinkOS 灵动岛")
            source("island clipboard 文本")
            tap(node("复制测试文本"))
            node("已复制测试文本")
            waitFor {ui.rootInActiveWindow?.packageName?.toString()==i.context.packageName}
            delay(400)
            withContext(Dispatchers.Main){
                assertNull("An external app has focus; LinkOS must not read before a tap",runtime.clipboardAccess.read())
                assertFalse(runtime.clipboardAccess.captureFromFocusedWindow(false))
            }
            save("island-before-tap.png")
            hostCheck("await_island_no_tap")
            tap(node("LinkOS 灵动岛"))
            withTimeout(10000){runtime.clipboard.state.first {it.detail=="已同步到电脑"}}
            waitFor {ui.rootInActiveWindow?.packageName?.toString()==i.context.packageName}
            assertFalse("Sync must not open the chat editor",nodes().any {it.className?.toString()=="android.widget.EditText" && it.packageName?.toString()==context.packageName})
            save("island-after-tap.png")
            hostCheck("await_island_pc")
            // A duplicate/no-op must expose chat without turning sharing off.
            tap(node("LinkOS 灵动岛"));node("发送")
            assertTrue(runtime.clipboard.ready())
            assertTrue(nodes().any {it.className?.toString()=="android.widget.EditText" && it.packageName?.toString()==context.packageName})
            tap(node("LinkOS 灵动岛"));delay(350)
            // Chat remains available when sharing is off, with its existing draft.
            withContext(Dispatchers.Main){runtime.setClipboard(false)}
            tap(node("LinkOS 灵动岛"));node("发送")
            val input=nodes().first {it.className?.toString()=="android.widget.EditText" && it.packageName?.toString()==context.packageName}
            assertTrue(input.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,Bundle().apply {
                putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,"island draft")
            }))
            tap(node("LinkOS 灵动岛"));delay(350)
            tap(node("LinkOS 灵动岛"));node("发送")
            assertTrue(nodes().any {it.text?.toString()=="island draft"})
            tap(node("LinkOS 灵动岛"));delay(350)
            withContext(Dispatchers.Main){runtime.setClipboard(true)}
            withTimeout(10000){runtime.clipboard.state.first {it.enabled && it.connected && it.peerEnabled}}
            // Dragging the capsule is not consent to share a newly copied value.
            source("island drag must not sync")
            tap(node("复制测试文本"))
            node("已复制测试文本")
            val bounds=Rect().also(node("LinkOS 灵动岛")::getBoundsInScreen)
            val start=SystemClock.uptimeMillis()
            for((action,offset) in listOf(MotionEvent.ACTION_DOWN to 0f,MotionEvent.ACTION_MOVE to 140f,MotionEvent.ACTION_UP to 140f)){
                val event=MotionEvent.obtain(start,SystemClock.uptimeMillis(),action,bounds.exactCenterX(),bounds.exactCenterY()+offset,0)
                try{assertTrue("Cross-app drag injection failed",ui.injectInputEvent(event,true))}finally{event.recycle()}
            }
            delay(400);hostCheck("await_island_drag")
            // Closing sharing keeps the old chat action and cannot transmit the new text.
            withContext(Dispatchers.Main){runtime.setClipboard(false)}
            source("island disabled must not sync");tap(node("复制测试文本"));node("已复制测试文本")
            tap(node("LinkOS 灵动岛"));node("发送")
            save("island-chat-fallback.png")
            tap(node("LinkOS 灵动岛"));delay(350)
            hostCheck("await_island_disabled")
            withContext(Dispatchers.Main){runtime.setClipboard(true)}
            context.startActivity(Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK).putExtra("chat",true))
            node("消息输入")
            withContext(Dispatchers.Main){runtime.stopBackground()}
            withTimeout(10000){runtime.clipboard.state.first {it.enabled && it.connected && it.peerEnabled}}
        } finally {
            marker.delete()
            withContext(Dispatchers.Main){runtime.stopBackground()}
            ui.serviceInfo=previousInfo
        }
    }
}
