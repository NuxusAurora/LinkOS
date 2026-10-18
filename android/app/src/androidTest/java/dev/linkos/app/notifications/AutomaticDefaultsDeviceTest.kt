package dev.linkos.app.notifications

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.LinkApplication
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class AutomaticDefaultsDeviceTest {
    @Test fun allOrdinaryAppsForwardAndIndividualExclusionTakesEffect(){
        val ins=InstrumentationRegistry.getInstrumentation();val app=ins.targetContext.applicationContext as LinkApplication;val runtime=app.runtime
        val prefs=app.getSharedPreferences("linkos-notifications",0);val saved=prefs.all.toMap();val sent=java.util.concurrent.LinkedBlockingQueue<dev.linkos.core.NotificationControl>()
        val socket=object:dev.linkos.core.SecureConnection{override val experienceV1=true;override val serverPublicKey=byteArrayOf();override suspend fun receive()="";override fun send(text:String){sent.offer(dev.linkos.core.NotificationProtocol.parse(text))};override fun close(){}}
        val fixture="dev.linkos.notificationfixture"
        fun post(title:String)=app.sendBroadcast(android.content.Intent().setComponent(android.content.ComponentName(fixture,"$fixture.FixtureCommand")).putExtra("command","post").putExtra("title",title).putExtra("text","Ordinary test message"))
        try{
            ins.runOnMainSync {check(prefs.edit().putBoolean("enabled",true).putBoolean("all-apps",true).putStringSet("excluded",emptySet()).commit());runtime.notificationAccess.refresh()}
            val deadline=System.currentTimeMillis()+10000;while(!runtime.notificationAccess.available() && System.currentTimeMillis()<deadline)Thread.sleep(100)
            ins.runOnMainSync {assertTrue(runtime.notificationAccess.available());runtime.notifications.connected(dev.linkos.core.PairingTarget("adapter","a".repeat(64),"wss://127.0.0.1:53317/linkos"),socket);kotlinx.coroutines.runBlocking {runtime.notifications.frame(dev.linkos.core.SessionFrame.Text(dev.linkos.core.NotificationProtocol.encode(dev.linkos.core.NotificationControl(type="notification_mode",enabled="on"))))}}
            post("Automatic ordinary");val end=System.currentTimeMillis()+8000;var forwarded=false
            while(System.currentTimeMillis()<end){val row=sent.poll(200,java.util.concurrent.TimeUnit.MILLISECONDS);if(row?.type=="notification_upsert" && row.title=="Automatic ordinary"){forwarded=true;break}}
            assertTrue("Default all-app policy did not forward actual ordinary notification",forwarded)
            ins.runOnMainSync {runtime.notificationAccess.setAllowed(fixture,false)};sent.clear();post("Excluded ordinary");Thread.sleep(750);assertTrue(sent.none {it.type=="notification_upsert"})
        }finally{
            app.sendBroadcast(android.content.Intent().setComponent(android.content.ComponentName(fixture,"$fixture.FixtureCommand")).putExtra("command","cancel"))
            ins.runOnMainSync {runtime.notifications.disconnected(socket);val edit=prefs.edit().clear();saved.forEach {(key,value)->when(value){is Boolean->edit.putBoolean(key,value);is Set<*>->edit.putStringSet(key,value.filterIsInstance<String>().toSet())}};check(edit.commit());runtime.notificationAccess.refresh()}
        }
    }
    @Test fun ordinaryFutureAppsExcludedAppsAndExplicitOffSurviveRecreation(){
        val ins=InstrumentationRegistry.getInstrumentation();val app=ins.targetContext.applicationContext as LinkApplication
        val prefs=app.getSharedPreferences("linkos-notifications",0);val saved=prefs.all.toMap()
        try{ins.runOnMainSync {
            check(prefs.edit().clear().commit());val first=PhoneNotifications(app);assertTrue(first.enabled());assertTrue(first.isAllowed("future.ordinary.app"));assertTrue("All-app selection must render without recursion",first.allowed().isNotEmpty())
            // No controller is needed for reconstruction; exercise persisted policy used by real adapter.
            check(prefs.edit().putStringSet("excluded",setOf("excluded.app")).putBoolean("enabled",false).commit())
            val again=PhoneNotifications(app);assertFalse(again.enabled());assertFalse(again.isAllowed("excluded.app"));assertTrue(again.isAllowed("future.ordinary.app"))
        }}finally{ins.runOnMainSync {val edit=prefs.edit().clear();saved.forEach {(key,value)->when(value){is Boolean->edit.putBoolean(key,value);is Set<*>->edit.putStringSet(key,value.filterIsInstance<String>().toSet())}};check(edit.commit());app.runtime.notificationAccess.refresh()}}
    }
}
