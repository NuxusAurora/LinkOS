package dev.linkos.skyisland
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import kotlin.math.*

class SkyGyroMotionTest {
 private fun turn(x:Float,y:Float,z:Float,r:Int=0,s:Int=100):Pair<Float,Float>{
  val m=SkyGyroMotion();m.sensitivity=s;val t=1_000_000_000L
  m.sample(t,x,y,z,t,r);var dx=0f;var dy=0f
  for(i in 1..100){val now=t+i*10_000_000L;val d=m.sample(now,x,y,z,now,r);dx+=d.first;dy+=d.second}
  return dx to dy
 }
 private fun pair(x:Float,y:Float,p:Pair<Float,Float>){assertEquals(x,p.first,.0001f);assertEquals(y,p.second,.0001f)}
 @Test fun yaw_pitch_and_both_signs_move_two_independent_coordinates(){
  pair(-1f,0f,turn(0f,1f,0f));pair(1f,0f,turn(0f,-1f,0f))
  pair(0f,-1f,turn(1f,0f,0f));pair(0f,1f,turn(-1f,0f,0f));pair(-1f,-1f,turn(1f,1f,0f))
 }
 @Test fun twist_is_ignored_in_every_display_rotation(){for(r in 0..3)pair(0f,0f,turn(0f,0f,10f,r))}
 @Test fun all_four_display_rotations_preserve_screen_directions(){
  pair(-1f,0f,turn(0f,1f,0f,0));pair(-1f,0f,turn(1f,0f,0f,1))
  pair(-1f,0f,turn(0f,-1f,0f,2));pair(-1f,0f,turn(-1f,0f,0f,3))
  pair(0f,-1f,turn(0f,-1f,0f,1));pair(0f,-1f,turn(0f,1f,0f,3))
 }
 @Test fun percentage_default_and_bounds(){assertEquals(100,SkyGyroMotion().sensitivity);pair(-2f,0f,turn(0f,1f,0f,s=200));pair(-.25f,0f,turn(0f,1f,0f,s=25));for(n in listOf(24,401))assertTrue(runCatching{SkyGyroMotion().sensitivity=n}.isFailure)}
 @Test fun zero_settings_rotation_and_restart_discard_old_time(){val m=SkyGyroMotion();var t=1_000_000_000L
  fun sample(r:Int=0):Pair<Float,Float>{t+=20_000_000;return m.sample(t,1f,1f,0f,t,r)}
  pair(0f,0f,sample());pair(-.02f,-.02f,sample());m.zero();pair(0f,0f,sample());m.sensitivity=200;pair(0f,0f,sample());pair(0f,0f,sample(1));m.reset();pair(0f,0f,sample())
 }
 @Test fun invalid_future_old_and_long_gap_samples_do_not_jump(){val m=SkyGyroMotion();val t=1_000_000_000L;m.sample(t,1f,1f,0f,t,0)
  pair(0f,0f,m.sample(t-1,1f,1f,0f,t,0));pair(0f,0f,m.sample(t+1,Float.NaN,0f,0f,t+1,0))
  pair(0f,0f,m.sample(t+20_000_000,1f,1f,0f,t+20_000_000,0));pair(0f,0f,m.sample(t+21_000_000,1f,1f,0f,t+20_000_000,0))
  pair(0f,0f,m.sample(t+200_000_000,1f,1f,0f,t+200_000_000,0));pair(0f,0f,m.sample(t+500_000_000,1f,1f,0f,t+500_000_000,0))
 }
 @Test fun noise_and_extreme_rate_are_bounded(){pair(0f,0f,turn(.001f,.001f,0f));pair(-20f,-20f,turn(100f,100f,0f))}
 @Test fun target_is_bounded_and_zero_does_not_change_sensitivity(){val p=SkyAimPoint();p.move(20f,-20f);assertEquals(1f,p.x,0f);assertEquals(-1f,p.y,0f);p.move(Float.NaN,0f);assertEquals(1f,p.x,0f);p.zero();assertEquals(.35f,p.x,0f);assertEquals(0f,p.y,0f);assertEquals(0f,p.angle,0f)}
 @Test fun target_touch_direction_and_overlap_are_finite(){val p=SkyAimPoint();p.touch(-100f,100f,80f);assertEquals((PI*.75).toFloat(),p.angle,.0001f);p.move(-p.x,-p.y);assertTrue(p.angle.isFinite());p.zero();p.touch(0f,0f,80f);assertEquals(0f,p.angle,0f)}
 @Test fun protocol_shared_vectors_match_kotlin_target_angles(){
  val text=File("../../protocol/game-v1.json").readText()
  val vectors=text.substringAfter("\"aim_vectors\":")
  val rows=Regex("\\{[^{}]+\\}").findAll(vectors).toList();assertEquals(5,rows.size)
  fun number(row:String,key:String)=Regex("\"$key\":\\s*(-?[0-9.]+)").find(row)!!.groupValues[1].toFloat()
  for(row in rows){val p=SkyAimPoint();p.move(number(row.value,"x")-.35f,number(row.value,"y"));assertEquals(number(row.value,"angle"),p.angle,.0001f)}
 }
}
