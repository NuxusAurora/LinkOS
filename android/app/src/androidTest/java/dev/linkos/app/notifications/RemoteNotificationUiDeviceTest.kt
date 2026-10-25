package dev.linkos.app.notifications

import android.content.Intent
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import androidx.activity.compose.setContent
import androidx.compose.runtime.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.MainActivity
import dev.linkos.app.ui.PhoneTheme
import dev.linkos.core.*
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Pure presentation fixture, never creates application trust or a pretend online device. */
@RunWith(AndroidJUnit4::class)
class RemoteNotificationUiDeviceTest {
    @Test fun explicitReplyRevisionResetAndScrollableNativeLayout() {
        val ins=InstrumentationRegistry.getInstrumentation();val ui=ins.uiAutomation
        val monitor=ins.addMonitor(MainActivity::class.java.name,null,false)
        ins.targetContext.startActivity(Intent(ins.targetContext,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
        val activity=monitor.waitForActivityWithTimeout(10_000) as MainActivity;ins.removeMonitor(monitor)
        val c=NotificationControl(type="notification_upsert",id="b".repeat(32),revision="c".repeat(32),app="测试应用",title="项目进度通知",text="这是一条用于验证手机和平板布局的通知。",dismiss="yes",a0="d".repeat(32),l0="回复",k0="reply",a1="e".repeat(32),l1="标记已读",k1="button",a2="",l2="",k2="")
        var state by mutableStateOf(RemoteNotificationState("a".repeat(64),"测试来源手机","f".repeat(32),true,true,true,true,listOf(RemoteNotice(c,0)),"通知同步中"))
        var sent=""
        ins.runOnMainSync {activity.setContent {PhoneTheme {RemoteNotificationsContent(state,true,{}, {}, {}, {_,_,_,text->sent=text})}}}
        fun tree(n:AccessibilityNodeInfo?):List<AccessibilityNodeInfo> = if(n==null)emptyList() else listOf(n)+(0 until n.childCount).flatMap {tree(n.getChild(it))}
        fun node(label:String):AccessibilityNodeInfo {val end=System.currentTimeMillis()+10_000;while(System.currentTimeMillis()<end){ui.clearCache();tree(ui.rootInActiveWindow).firstOrNull {it.text?.toString()==label || it.contentDescription?.toString()==label}?.let {return it};Thread.sleep(100)};error("Missing notification UI: $label")}
        fun click(label:String){var n:AccessibilityNodeInfo?=node(label);while(n!=null && !n.isClickable)n=n.parent;assertTrue(n!!.performAction(AccessibilityNodeInfo.ACTION_CLICK))}
        fun input():AccessibilityNodeInfo {var n:AccessibilityNodeInfo?=node("对端通知回复内容");while(n!=null && !n.isEditable)n=n.parent;return n?:error("Reply description has no editable ancestor")}
        try {
            node("对端通知");click("测试应用：回复")
            assertTrue(input().performAction(AccessibilityNodeInfo.ACTION_SET_TEXT,Bundle().apply {putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE,"明确测试回复")}))
            click("发送回复");ins.waitForIdleSync();assertEquals("明确测试回复",sent)
            ins.runOnMainSync {state=state.copy(items=listOf(RemoteNotice(c.copy(revision="9".repeat(32),title="新版通知"),0)))}
            // Main-loop idle does not guarantee a new Compose semantics frame.
            node("新版通知")
            click("测试应用：回复");assertFalse(input().text?.contains("明确测试回复")==true)
            click("取消")
            val end=System.currentTimeMillis()+5000
            do {ui.clearCache();if(tree(ui.rootInActiveWindow).none {it.isEditable})break;Thread.sleep(50)}while(System.currentTimeMillis()<end)
            ui.clearCache();assertTrue("Reply editor must close",tree(ui.rootInActiveWindow).none {it.isEditable})
            ui.waitForIdle(100,1000)
            ui.takeScreenshot()!!.let {bitmap->java.io.File(ins.targetContext.filesDir,"peer-notifications-ui.png").outputStream().use {bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it)};bitmap.recycle()}
        } finally {ins.runOnMainSync {activity.finish()}}
    }
}
