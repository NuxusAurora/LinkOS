package dev.linkos.app.notifications

import android.app.*
import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PhoneNotificationActionsDeviceTest {
    private val context=InstrumentationRegistry.getInstrumentation().targetContext
    private fun action(code:Int,reply:Boolean=false)=Notification.Action.Builder(null,"动作$code",
        PendingIntent.getBroadcast(context,code,Intent("dev.linkos.test.ACTION.$code").setPackage(context.packageName),PendingIntent.FLAG_MUTABLE)).apply {
        if(reply)addRemoteInput(RemoteInput.Builder("text$code").build())
    }.build()
    private fun notice()=Notification.Builder(context,"test").setSmallIcon(android.R.drawable.ic_dialog_info)
    @Test fun replyAfterThreeButtonsSurvivesBudget() {
        val n=notice().addAction(action(1)).addAction(action(2)).addAction(action(3)).addAction(action(4,true)).build()
        val chosen=PhoneNotificationActions.select(n,true)
        assertEquals(3,chosen.size);assertTrue(chosen.first().reply);assertEquals("动作4",chosen.first().action.title)
    }
    @Test fun wearableReplyIsPreservedAndDeduplicated() {
        val reply=action(5,true)
        val n=notice().addAction(action(1)).extend(Notification.WearableExtender().addAction(reply).addAction(reply)).build()
        val chosen=PhoneNotificationActions.select(n,true)
        assertTrue(chosen.first().reply);assertEquals(2,chosen.size)
        assertNotEquals(PhoneNotificationActions.signature(n),PhoneNotificationActions.signature(notice().addAction(action(1)).build()))
    }
    @Test fun fallbackUsesOnlyOriginalActivityAndDoesNotDisplaceReplyOrCalls() {
        val content=PendingIntent.getActivity(context,7,Intent(context,dev.linkos.app.MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
        val n=notice().setContentIntent(content).addAction(action(1)).build()
        assertEquals(content,PhoneNotificationActions.select(n,true).first().action.actionIntent)
        assertTrue(PhoneNotificationActions.select(n,true).first().open)
        assertFalse(PhoneNotificationActions.select(n,false).any {it.open})
        assertFalse(PhoneNotificationActions.select(notice().setContentIntent(content).addAction(action(5,true)).build(),true).any {it.open})
        assertFalse(PhoneNotificationActions.select(notice().setContentIntent(content).setCategory(Notification.CATEGORY_CALL).build(),true).any {it.open})
        assertFalse(PhoneNotificationActions.select(notice().setContentIntent(action(1).actionIntent).build(),true).any {it.open})
    }
    @Test fun multipleTextInputsNeverBecomeAnArbitraryReply() {
        val multi=Notification.Action.Builder(action(8,true)).addRemoteInput(RemoteInput.Builder("second").build()).build()
        assertTrue(PhoneNotificationActions.select(notice().addAction(multi).build(),true).isEmpty())
    }
}
