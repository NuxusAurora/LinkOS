package dev.linkos.app.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.LinkApplication
import dev.linkos.app.MainActivity
import dev.linkos.app.notifications.PhoneNotifications
import dev.linkos.core.ClipboardState
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class UXSettingsDeviceTest {
    @Test fun clipboardHomeStatusRequiresConnectionAndBothPeers() {
        assertEquals("未开启",clipboardLabel(ClipboardState()))
        assertEquals("等待连接",clipboardLabel(ClipboardState(enabled=true)))
        assertEquals("等待电脑开启",clipboardLabel(ClipboardState(enabled=true,connected=true)))
        assertEquals("已就绪",clipboardLabel(ClipboardState(enabled=true,connected=true,peerEnabled=true)))
    }

    @Test fun firstScreenDoesNotRequestCameraSmsStorageOrOverlay() {
        val ins=InstrumentationRegistry.getInstrumentation();val context=ins.targetContext
        for(permission in listOf(Manifest.permission.CAMERA,Manifest.permission.RECORD_AUDIO,Manifest.permission.RECEIVE_SMS))
            assertEquals("Fresh isolated AVD required",PackageManager.PERMISSION_DENIED,context.checkSelfPermission(permission))
        val activity=ins.startActivitySync(Intent(context,MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        try {
            ins.waitForIdleSync();Thread.sleep(500)
            assertEquals(context.packageName,ins.uiAutomation.rootInActiveWindow?.packageName?.toString())
            for(permission in listOf(Manifest.permission.CAMERA,Manifest.permission.RECORD_AUDIO,Manifest.permission.RECEIVE_SMS))
                assertEquals(PackageManager.PERMISSION_DENIED,context.checkSelfPermission(permission))
            assertFalse(android.os.Environment.isExternalStorageManager())
            assertFalse(android.provider.Settings.canDrawOverlays(context))
        }finally {ins.runOnMainSync {activity.finish()}}
    }

    @Test fun notificationBatchPreservesOtherAppsFutureDefaultsAndExplicitWhitelist() {
        val ins=InstrumentationRegistry.getInstrumentation();val app=ins.targetContext.applicationContext as LinkApplication
        val prefs=app.getSharedPreferences("linkos-notifications",0);val saved=prefs.all.toMap();val access=app.runtime.notificationAccess
        try {ins.runOnMainSync {
            check(prefs.edit().clear().putBoolean("automatic-defaults-v1",true).putBoolean("enabled",true).putBoolean("all-apps",true).putStringSet("excluded",setOf("already.off")).commit())
            access.setAllowed(setOf("visible.one","visible.two"),false)
            val restored=PhoneNotifications(app)
            assertFalse(restored.isAllowed("visible.one"));assertFalse(restored.isAllowed("visible.two"))
            assertFalse(restored.isAllowed("already.off"));assertTrue(restored.isAllowed("future.app"))
            access.setAllowed(setOf("visible.one","visible.two"),true)
            assertTrue(access.isAllowed("visible.one"));assertFalse(access.isAllowed("already.off"))
            access.configure(true,setOf("allowed.other"))
            access.setAllowed(setOf("visible.one","visible.two"),true)
            assertTrue(access.isAllowed("allowed.other"));assertFalse(access.isAllowed("future.app"))
            access.setAllowed(setOf("visible.one","visible.two"),false)
            assertEquals(setOf("allowed.other"),access.allowed())
        }}finally {ins.runOnMainSync {
            val edit=prefs.edit().clear();saved.forEach {(key,value)->when(value){is Boolean->edit.putBoolean(key,value);is String->edit.putString(key,value);is Int->edit.putInt(key,value);is Long->edit.putLong(key,value);is Set<*>->edit.putStringSet(key,value.filterIsInstance<String>().toSet())}}
            check(edit.commit());access.refresh()
        }}
    }
}
