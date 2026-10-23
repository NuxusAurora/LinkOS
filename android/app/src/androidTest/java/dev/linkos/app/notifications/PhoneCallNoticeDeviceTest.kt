package dev.linkos.app.notifications

import android.app.*
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhoneCallNoticeDeviceTest {
    @Test fun callStyleMetadataAndLockedControlsCannotBeForgedByAnOrdinaryApp(){
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        fun pending(code:Int)=PendingIntent.getActivity(context,code,Intent(context,dev.linkos.app.MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
        val answer=pending(101);val decline=pending(102);val other=pending(103)
        val person=Person.Builder().setName("Emulator test caller").build()
        val incoming=Notification.Builder(context,"phone-test").setSmallIcon(android.R.drawable.sym_call_incoming).setCategory(Notification.CATEGORY_CALL).setStyle(Notification.CallStyle.forIncomingCall(person,decline,answer)).build()
        assertEquals("ringing",PhoneCallNotice.state(incoming));assertEquals("Emulator test caller",PhoneCallNotice.title(incoming).toString());assertTrue(PhoneCallNotice.isControl(incoming,answer));assertTrue(PhoneCallNotice.isControl(incoming,decline));assertFalse(PhoneCallNotice.isControl(incoming,other))
        val action=incoming.actions.first {it.actionIntent==answer}
        assertFalse("CallStyle from an ordinary app never grants locked control",PhoneCallNotice.allowsLocked(context,context.packageName,incoming,action))
        assertFalse("A phone package cannot lend its identity to another UID",PhoneCallNotice.allowsLocked(context,"android",incoming,action))
        val plain=Notification.Builder(context,"phone-test").setCategory(Notification.CATEGORY_CALL).build()
        assertNull("Missed/finished call notices are not active call controls",PhoneCallNotice.state(plain))
        plain.flags=plain.flags or Notification.FLAG_ONGOING_EVENT;assertEquals("unknown",PhoneCallNotice.state(plain))
        val legacy=Notification.Builder(context,"phone-test").setOngoing(true).setUsesChronometer(true).build()
        assertNull(PhoneCallNotice.state(legacy));assertNull("Ordinary timer is not a call",PhoneCallNotice.state(legacy,context,context.packageName))
        assertEquals("unknown",PhoneCallNotice.state(legacy,context,"android"))
        val ongoing=Notification.Builder(context,"phone-test").setCategory(Notification.CATEGORY_CALL).setStyle(Notification.CallStyle.forOngoingCall(person,other)).build()
        assertEquals("ongoing",PhoneCallNotice.state(ongoing));assertTrue(PhoneCallNotice.isControl(ongoing,other))
        answer.cancel();decline.cancel();other.cancel()
    }
}
