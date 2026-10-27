package dev.linkos.skyisland
import android.view.*
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
@RunWith(AndroidJUnit4::class)class SkyInputDeviceTest{
 @Test fun shake_uses_existing_jump_counter_and_ignores_inactive_controls(){val i=InstrumentationRegistry.getInstrumentation();i.runOnMainSync{
  val v=SkyControls(i.targetContext){};v.shake();assertEquals(0,v.jump);v.active=true;v.shake();v.shake();assertEquals(2,JSONObject(v.packet(1,1)).getInt("jump"));v.active=false;v.shake();assertEquals(2,v.jump)
 }}
 @Test fun touch_stick_jump_gyro_and_cancel(){val i=InstrumentationRegistry.getInstrumentation();i.runOnMainSync{val v=SkyControls(i.targetContext){};v.layout(0,0,1600,650);v.active=true
 fun touch(action:Int,x:Float,y:Float){val e=MotionEvent.obtain(0,1,action,x,y,0);try{v.onTouchEvent(e)}finally{e.recycle()}}
 touch(MotionEvent.ACTION_DOWN,272f,403f);touch(MotionEvent.ACTION_MOVE,440f,403f);assertTrue(JSONObject(v.packet(1,2)).getDouble("move")>.8);touch(MotionEvent.ACTION_CANCEL,440f,403f);assertEquals(0.0,JSONObject(v.packet(2,2)).getDouble("move"),.001)
 touch(MotionEvent.ACTION_DOWN,1344f,494f);assertEquals(1,JSONObject(v.packet(3,2)).getInt("jump"));touch(MotionEvent.ACTION_UP,1344f,494f);v.gyro(0f,.5f);assertEquals(.5,JSONObject(v.packet(4,2)).getDouble("aimY"),.001);v.active=false;v.gyro(0f,.5f);assertEquals(.5,JSONObject(v.packet(5,2)).getDouble("aimY"),.001)
 }}
 @Test fun volume_up_fires_and_down_uses_once_without_cross_trigger(){val i=InstrumentationRegistry.getInstrumentation();i.runOnMainSync{
  val v=SkyControls(i.targetContext){};assertFalse(v.key(KeyEvent(0,KeyEvent.KEYCODE_VOLUME_DOWN)));v.active=true
  fun packet()=JSONObject(v.packet(1,1))
  v.key(KeyEvent(0,KeyEvent.KEYCODE_VOLUME_DOWN));repeat(100){v.key(KeyEvent(0,KeyEvent.KEYCODE_VOLUME_DOWN))}
  assertEquals(1,packet().getInt("use"));assertEquals(0,packet().getInt("firePress"));assertFalse(packet().getBoolean("fire"))
  v.key(KeyEvent(0,KeyEvent.KEYCODE_VOLUME_UP));repeat(100){v.key(KeyEvent(0,KeyEvent.KEYCODE_VOLUME_UP))}
  assertEquals(1,packet().getInt("firePress"));assertTrue(packet().getBoolean("fire"));assertEquals(1,packet().getInt("use"))
  v.key(KeyEvent(1,KeyEvent.KEYCODE_VOLUME_DOWN));assertTrue(packet().getBoolean("fire"));v.key(KeyEvent(1,KeyEvent.KEYCODE_VOLUME_UP));assertFalse(packet().getBoolean("fire"))
  v.key(KeyEvent(0,KeyEvent.KEYCODE_VOLUME_DOWN));assertEquals(2,packet().getInt("use"));v.active=false;assertFalse(v.key(KeyEvent(1,KeyEvent.KEYCODE_VOLUME_DOWN)));assertFalse(packet().getBoolean("fire"))
 }}
 @Test fun left_stick_up_has_hysteresis_rearms_and_keeps_horizontal_move(){val i=InstrumentationRegistry.getInstrumentation();i.runOnMainSync{
  val v=SkyControls(i.targetContext){};v.layout(0,0,1600,650);v.active=true
  fun touch(action:Int,x:Float,y:Float){val e=MotionEvent.obtain(0,1,action,x,y,0);try{v.onTouchEvent(e)}finally{e.recycle()}}
  fun jump()=JSONObject(v.packet(1,1)).getInt("jump")
  touch(0,272f,351f);touch(2,272f,260f);assertEquals(0,jump());touch(2,400f,190f);assertEquals(1,jump());assertTrue(v.move>.4f)
  repeat(20){touch(2,272f,240f)};assertEquals(1,jump());touch(2,272f,300f);touch(2,272f,200f);assertEquals(2,jump())
  touch(3,272f,200f);assertEquals(0f,v.move,0f);touch(0,272f,200f);assertEquals(3,jump());touch(1,272f,200f)
  v.gyro(.5f,.5f);v.calibrate();val p=JSONObject(v.packet(1,1));assertEquals(0.0,p.getDouble("aimX"),0.0);assertEquals(0.0,p.getDouble("aimY"),0.0)
 }}
 @Test fun aim_wraps_and_release_does_not_create_button_edges(){val i=InstrumentationRegistry.getInstrumentation();i.runOnMainSync{val v=SkyControls(i.targetContext){};v.active=true;repeat(100){v.gyro(0f,1f)};val p=JSONObject(v.packet(1,4));assertTrue(kotlin.math.abs(p.getDouble("aim"))<=Math.PI);v.releaseAll();val q=JSONObject(v.packet(2,4));assertEquals(0,q.getInt("jump"));assertEquals(0,q.getInt("reload"));assertEquals(0,q.getInt("use"));assertEquals(4,q.getInt("team"))}}
 @Test fun down_stick_only_sends_drop_when_supported_and_rearms(){val i=InstrumentationRegistry.getInstrumentation();i.runOnMainSync{
  val v=SkyControls(i.targetContext){};v.layout(0,0,1600,650);v.active=true
  fun touch(action:Int,x:Float,y:Float){val e=MotionEvent.obtain(0,1,action,x,y,0);try{v.onTouchEvent(e)}finally{e.recycle()}}
  touch(0,272f,351f);touch(2,272f,500f);repeat(5){touch(2,272f,500f)}
  assertFalse(JSONObject(v.packet(1,1)).has("drop"));assertEquals(1,JSONObject(v.packet(2,1,true)).getInt("drop"))
  touch(2,272f,351f);touch(2,272f,500f);assertEquals(2,JSONObject(v.packet(3,1,true)).getInt("drop"))
  touch(3,272f,500f);assertEquals(2,JSONObject(v.packet(4,1,true)).getInt("drop"))
 }}
}
