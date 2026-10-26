package dev.linkos.gamepad

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import kotlin.math.hypot

@RunWith(AndroidJUnit4::class)
class GyroDeviceTest {
    private class Source(override val available:Boolean=true,var succeeds:Boolean=true):GyroSource {
        var callback:((Long,Float,Float)->Unit)?=null
        var starts=0;var stops=0
        override fun start(sample:(Long,Float,Float)->Unit):Boolean{starts++;callback=sample;return succeeds}
        override fun stop(){stops++}
    }
    private fun report(lt:Int=0,rx:Int=0,ry:Int=0)=JSONObject().put("v",1).put("seq",1).put("buttons",4096).put("lx",12000).put("ly",-9000).put("rx",rx).put("ry",ry).put("lt",lt).put("rt",140)
    @Test fun display_rotations_remap_velocity_and_invert_axes(){
        val expected=listOf(-.4f to .2f,-.2f to -.4f,.4f to -.2f,.2f to .4f)
        for(rotation in 0..3){
            val motion=GyroMotion();motion.sample(1_000_000_000L,.2f,.4f,rotation,1_000_000_000L)
            val normal=motion.read(1_000_000_000L,GyroConfig(),rotation)
            assertEquals(expected[rotation].first*32767,normal.x.toFloat(),1f);assertEquals(expected[rotation].second*32767,normal.y.toFloat(),1f)
            val inverse=motion.read(1_000_000_000L,GyroConfig(invertX=true,invertY=true),rotation)
            assertEquals(-normal.x,inverse.x);assertEquals(-normal.y,inverse.y)
            assertEquals(GyroMotion.Stick(),motion.read(1_000_000_000L,GyroConfig(),(rotation+1)%4))
        }
    }
    @Test fun noise_stale_invalid_samples_and_reset_are_neutral(){
        val motion=GyroMotion();val config=GyroConfig()
        motion.sample(1_000_000_000L,.01f,.01f,0,1_000_000_000L);assertEquals(GyroMotion.Stick(),motion.read(1_000_000_000L,config,0))
        motion.sample(1_020_000_000L,.5f,.5f,0,1_020_000_000L);assertNotEquals(GyroMotion.Stick(),motion.read(1_020_000_000L,config,0))
        assertEquals(GyroMotion.Stick(),motion.read(1_170_000_001L,config,0))
        motion.sample(1_040_000_000L,Float.NaN,1f,0,1_040_000_000L);assertEquals(GyroMotion.Stick(),motion.read(1_040_000_000L,config,0))
        motion.sample(2_000_000_000L,1f,1f,0,1_040_000_000L);assertEquals(GyroMotion.Stick(),motion.read(1_040_000_000L,config,0))
        motion.sample(1_050_000_000L,1f,1f,8,1_050_000_000L);assertEquals(GyroMotion.Stick(),motion.read(1_050_000_000L,config,0))
        motion.reset();assertEquals(GyroMotion.Stick(),motion.read(1_050_000_000L,config,0))
    }
    @Test fun rate_does_not_integrate_drift_and_sensitivity_is_bounded(){
        val motion=GyroMotion();var now=1_000_000_000L
        repeat(100){motion.sample(now,.25f,.25f,3,now);now+=20_000_000L}
        val one=motion.read(now,GyroConfig(),3);assertEquals(8192.0,one.x.toDouble(),1.0);assertEquals(8192.0,one.y.toDouble(),1.0)
        val two=motion.read(now,GyroConfig(sensitivity=2f),3);assertEquals(one.x*2.0,two.x.toDouble(),2.0);assertEquals(one.y*2.0,two.y.toDouble(),2.0)
        val max=motion.read(now,GyroConfig(sensitivity=4f),3);assertTrue(hypot(max.x.toDouble(),max.y.toDouble())<=32768)
        motion.sample(now,0f,0f,3,now);assertEquals(GyroMotion.Stick(),motion.read(now,GyroConfig(),3))
        assertTrue(runCatching{GyroConfig(sensitivity=Float.NaN)}.isFailure);assertTrue(runCatching{GyroConfig(sensitivity=5f)}.isFailure)
    }
    @Test fun filtering_uses_elapsed_time_and_drops_out_of_order_events(){
        fun response(step:Long):Int{val m=GyroMotion();m.sample(1_000_000_000L,0f,0f,3,1_000_000_000L);m.sample(1_000_000_000L+step,1f,0f,3,1_000_000_000L+step);return m.read(1_000_000_000L+step,GyroConfig(),3).x}
        assertTrue(response(40_000_000)>response(20_000_000))
        val m=GyroMotion();m.sample(1_020_000_000L,.5f,0f,1,1_020_000_000L);val expected=m.read(1_020_000_000L,GyroConfig(),1)
        m.sample(1_010_000_000L,-1f,0f,1,1_020_000_000L);assertEquals(expected,m.read(1_020_000_000L,GyroConfig(),1))
    }
    @Test fun default_off_manual_toggle_and_control_gate_register_only_when_needed(){
        val source=Source();var now=1_000_000_000L;val input=GyroInput(source,{now},{3})
        input.apply(report(255),true);assertEquals(0,source.starts)
        input.configure(GyroConfig());input.apply(report(),true);assertEquals(0,source.starts);input.enable(true)
        input.apply(report(255),false);assertEquals(0,source.starts)
        input.apply(report(255),true);assertTrue(input.sampling);assertEquals(1,source.starts)
        source.callback!!(now,.4f,.2f);val result=input.apply(report(255),true);assertTrue(result.getInt("rx")>0)
        input.apply(report(255),true);assertEquals(1,source.starts)
        input.enable(false);val released=input.apply(report(),true);assertFalse(input.sampling);assertEquals(0,released.getInt("rx"))
    }
    @Test fun late_callbacks_and_old_control_cannot_restore_motion(){
        val source=Source();val now=1_000_000_000L;val input=GyroInput(source,{now},{3})
        input.configure(GyroConfig());input.enable(true);input.apply(report(),true);val old=source.callback!!
        old(now,.4f,.4f);assertTrue(input.apply(report(),true).getInt("rx")>0)
        input.stop();old(now,1f,1f);assertFalse(input.sampling);assertFalse(input.enabled);input.enable(true)
        input.apply(report(),true);old(now,1f,1f);assertEquals(0,input.apply(report(),true).getInt("rx"))
        source.callback!!(now,.4f,.4f);assertTrue(input.apply(report(),true).getInt("rx")>0)
        assertEquals(0,input.apply(report(),false).getInt("rx"));assertFalse(input.sampling)
    }
    @Test fun gyro_and_touch_combine_without_changing_other_fields_or_expanding_protocol(){
        val source=Source();var now=1_000_000_000L;val input=GyroInput(source,{now},{3});input.configure(GyroConfig());input.enable(true)
        input.apply(report(),true);source.callback!!(now,1f,1f)
        val combined=input.apply(report(rx=30000,ry=30000),true)
        assertTrue(hypot(combined.getInt("rx").toDouble(),combined.getInt("ry").toDouble())<=32768)
        assertEquals(setOf("v","seq","buttons","lx","ly","rx","ry","lt","rt"),combined.keys().asSequence().toSet())
        assertEquals(4096,combined.getInt("buttons"));assertEquals(12000,combined.getInt("lx"));assertEquals(-9000,combined.getInt("ly"));assertEquals(140,combined.getInt("rt"))
        now++;source.callback!!(now,0f,0f);assertEquals(30000,input.apply(report(rx=30000),true).getInt("rx"))
    }
    @Test fun missing_or_failed_sensor_isolated_and_not_retried_each_frame(){
        for(source in listOf(Source(available=false),Source(succeeds=false))){
            val input=GyroInput(source,{1_000_000_000L},{3});input.configure(GyroConfig());input.enable(true)
            repeat(100){assertEquals(1200,input.apply(report(rx=1200),true).getInt("rx"))}
            assertFalse(input.sampling);assertTrue(input.problem.isNotBlank());assertTrue(source.starts<=1)
            input.stop();assertEquals("",input.problem)
        }
    }
    @Test fun queued_button_edges_receive_latest_motion_and_cannot_replay_disabled_gyro(){
        val source=Source();val now=1_000_000_000L;val gyro=GyroInput(source,{now},{3});gyro.enable(true)
        val window=InputWindow{0};gyro.apply(JSONObject(window.next(report())!!),true)
        source.callback!!(now,.5f,.5f);window.changed(report())
        gyro.enable(false);window.ack("{\"seq\":1}")
        val edge=gyro.apply(JSONObject(window.next(report())!!),true)
        assertEquals(0,edge.getInt("rx"));assertEquals(0,edge.getInt("ry"));assertEquals(4096,edge.getInt("buttons"))
    }
    @Test fun settings_roundtrip_invalid_fallback_and_no_other_module_files_removed(){
        val folder=File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir,"gyro-settings-test");folder.deleteRecursively();folder.mkdirs()
        try{
            val settings=GyroSettings(folder);assertEquals(GyroConfig(),settings.load())
            val chosen=GyroConfig(1.5f,true,false);settings.save(chosen);assertEquals(chosen,GyroSettings(folder).load())
            for(text in listOf("x".repeat(1025),"{}","{\"v\":1,\"mode\":\"ALWAYS\",\"sensitivity\":999,\"invert_x\":false,\"invert_y\":false}")){
                File(folder,"gyroscope.json").writeText(text);assertEquals(GyroConfig(),settings.load())
            }
            File(folder,"other.txt").writeText("kept");settings.save(chosen);assertEquals("kept",File(folder,"other.txt").readText())
        }finally{folder.deleteRecursively()}
    }
}
