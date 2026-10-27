package dev.linkos.skyisland
import android.view.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
@RunWith(AndroidJUnit4::class)class SkyInputDeviceTest{
 @Test fun touch_stick_jump_gyro_and_cancel(){val i=InstrumentationRegistry.getInstrumentation();i.runOnMainSync{val v=SkyControls(i.targetContext){};v.layout(0,0,1600,650);v.active=true
 fun touch(action:Int,x:Float,y:Float){val e=MotionEvent.obtain(0,1,action,x,y,0);try{v.onTouchEvent(e)}finally{e.recycle()}}
 touch(MotionEvent.ACTION_DOWN,272f,403f);touch(MotionEvent.ACTION_MOVE,440f,403f);assertTrue(JSONObject(v.packet(1,2)).getDouble("move")>.8);touch(MotionEvent.ACTION_CANCEL,440f,403f);assertEquals(0.0,JSONObject(v.packet(2,2)).getDouble("move"),.001)
 touch(MotionEvent.ACTION_DOWN,1344f,494f);assertEquals(1,JSONObject(v.packet(3,2)).getInt("jump"));touch(MotionEvent.ACTION_UP,1344f,494f);v.gyro(0f,.5f);assertEquals(.5,JSONObject(v.packet(4,2)).getDouble("aimY"),.001);v.active=false;v.gyro(0f,.5f);assertEquals(.5,JSONObject(v.packet(5,2)).getDouble("aimY"),.001)
 }}
 @Test fun volume_keys_merge_repeat_and_release_only_when_active(){val i=InstrumentationRegistry.getInstrumentation();i.runOnMainSync{var changes=0;val v=SkyControls(i.targetContext){changes++};assertFalse(v.key(KeyEvent(0,KeyEvent.KEYCODE_VOLUME_UP)));v.active=true;assertTrue(v.key(KeyEvent(0,KeyEvent.KEYCODE_VOLUME_UP)));repeat(100){v.key(KeyEvent(0,KeyEvent.KEYCODE_VOLUME_UP))};assertEquals(1,changes);v.key(KeyEvent(0,KeyEvent.KEYCODE_VOLUME_DOWN));v.key(KeyEvent(1,KeyEvent.KEYCODE_VOLUME_UP));assertTrue(JSONObject(v.packet(1,1)).getBoolean("fire"));v.key(KeyEvent(1,KeyEvent.KEYCODE_VOLUME_DOWN));assertFalse(JSONObject(v.packet(2,1)).getBoolean("fire"));v.key(KeyEvent(0,KeyEvent.KEYCODE_VOLUME_UP));v.active=false;assertFalse(JSONObject(v.packet(3,1)).getBoolean("fire"));assertFalse(v.key(KeyEvent(1,KeyEvent.KEYCODE_VOLUME_UP)))}}
 @Test fun aim_wraps_and_release_does_not_create_button_edges(){val i=InstrumentationRegistry.getInstrumentation();i.runOnMainSync{val v=SkyControls(i.targetContext){};v.active=true;repeat(100){v.gyro(0f,1f)};val p=JSONObject(v.packet(1,4));assertTrue(kotlin.math.abs(p.getDouble("aim"))<=Math.PI);v.releaseAll();val q=JSONObject(v.packet(2,4));assertEquals(0,q.getInt("jump"));assertEquals(0,q.getInt("reload"));assertEquals(0,q.getInt("use"));assertEquals(4,q.getInt("team"))}}
}
