package dev.linkos.gamepad

import android.view.KeyEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class GamepadKeysDeviceTest {
    private fun event(key:Int,up:Boolean=false,repeat:Int=0,time:Long=1)=KeyEvent(time,time+repeat,if(up)KeyEvent.ACTION_UP else KeyEvent.ACTION_DOWN,key,repeat)
    private val plus=KeyEvent.KEYCODE_VOLUME_UP
    private val minus=KeyEvent.KEYCODE_VOLUME_DOWN
    @Test fun default_hold_simultaneous_and_release(){
        val keys=GamepadKeys()
        assertTrue(keys.handle(event(plus),true));assertEquals(256,keys.state().buttons)
        assertTrue(keys.handle(event(minus),true));assertEquals(255,keys.state().lt)
        repeat(50){assertTrue(keys.handle(event(plus,repeat=it+1),true))}
        assertTrue(keys.handle(event(plus,up=true),true));assertEquals(0,keys.state().buttons);assertEquals(255,keys.state().lt)
        assertTrue(keys.handle(event(minus,up=true),true));assertEquals(GamepadKeys.State(),keys.state())
    }
    @Test fun custom_same_target_keeps_other_key_held(){
        val keys=GamepadKeys();keys.configure(GamepadKeys.Bindings(GamepadKeys.Target.A,GamepadKeys.Target.A))
        keys.handle(event(plus),true);keys.handle(event(minus),true);keys.handle(event(plus,up=true),true)
        assertEquals(4096,keys.state().buttons);keys.handle(event(minus,up=true),true);assertEquals(0,keys.state().buttons)
    }
    @Test fun disabled_system_volume_and_unrelated_keys_pass_through(){
        val keys=GamepadKeys();assertFalse(keys.handle(event(plus),false))
        keys.configure(GamepadKeys.Bindings(GamepadKeys.Target.VOLUME,GamepadKeys.Target.RT))
        assertFalse(keys.handle(event(plus),true));assertFalse(keys.handle(event(plus,up=true),true))
        assertFalse(keys.handle(event(KeyEvent.KEYCODE_BACK),true));assertEquals(GamepadKeys.State(),keys.state())
        keys.handle(event(minus),true);assertEquals(255,keys.state().rt)
    }
    @Test fun stop_or_reconfigure_clears_and_repeat_cannot_resume_old_hold(){
        val keys=GamepadKeys();keys.handle(event(plus),true);keys.clear()
        assertTrue(keys.handle(event(plus,repeat=1),true));assertEquals(0,keys.state().buttons)
        assertTrue(keys.handle(event(plus,up=true),false));assertEquals(0,keys.state().buttons)
        keys.handle(event(plus,time=10),true);assertEquals(256,keys.state().buttons)
        keys.configure(GamepadKeys.Bindings(GamepadKeys.Target.B,GamepadKeys.Target.LT))
        assertEquals(0,keys.state().buttons);keys.handle(event(plus,repeat=2,time=10),true);assertEquals(0,keys.state().buttons)
        // An UP lost outside the window must not swallow the next fresh press.
        keys.handle(event(plus,time=20),true);assertEquals(8192,keys.state().buttons)
    }
    @Test fun every_choice_has_expected_full_trigger_or_button_state(){
        for(t in GamepadKeys.Target.entries){
            val keys=GamepadKeys();keys.configure(GamepadKeys.Bindings(t,t));keys.handle(event(plus),true)
            assertEquals(t.label,t.bit,keys.state().buttons)
            assertEquals(if(t==GamepadKeys.Target.LT)255 else 0,keys.state().lt)
            assertEquals(if(t==GamepadKeys.Target.RT)255 else 0,keys.state().rt)
        }
    }
    @Test fun touch_and_hardware_merge_without_releasing_touch_and_opposites_are_neutral(){
        val i=InstrumentationRegistry.getInstrumentation();i.runOnMainSync{
            val view=GamepadView(i.targetContext){};view.layout(0,0,2400,850)
            val p=view.accessibilityNodeProvider!!;var index=0
            while(p.createAccessibilityNodeInfo(index)?.let{n->val match=n.contentDescription=="A";n.recycle();!match}==true)index++
            assertTrue(p.performAction(index,android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK,null))
            view.setKeyState(GamepadKeys.State(256,255,0));assertEquals(4352,view.snapshot(1).getInt("buttons"));assertEquals(255,view.snapshot(1).getInt("lt"))
            view.setKeyState(GamepadKeys.State());assertEquals(4096,view.snapshot(2).getInt("buttons"))
            view.setKeyState(GamepadKeys.State(15));assertEquals(4096,view.snapshot(3).getInt("buttons"))
            view.releaseAll();assertEquals(0,view.snapshot(4).getInt("buttons"));assertEquals(0,view.snapshot(4).getInt("lt"))
        }
    }
    @Test fun configuration_roundtrip_invalid_fallback_and_instance_isolation(){
        val folder=File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir,"key-settings-test");folder.deleteRecursively()
        try{
            val store=GamepadKeySettings(folder);assertEquals(GamepadKeys.Bindings(),store.load())
            val custom=GamepadKeys.Bindings(GamepadKeys.Target.RB,GamepadKeys.Target.VOLUME);store.save(custom)
            assertEquals(custom,GamepadKeySettings(folder).load())
            File(folder,"volume-keys.json").writeText("{\"v\":1,\"up\":\"UNKNOWN\",\"down\":\"A\"}")
            assertEquals(GamepadKeys.Bindings(),store.load())
            File(folder,"volume-keys.json").writeText("x".repeat(1025));assertEquals(GamepadKeys.Bindings(),store.load())
            val one=GamepadKeys();one.handle(event(plus),true);assertEquals(GamepadKeys.State(),GamepadKeys().state())
        }finally{folder.deleteRecursively()}
    }
}
