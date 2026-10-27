package dev.linkos.skyisland

import org.junit.Assert.*
import org.junit.Test

class SkyShakeMotionTest {
    private class Trace(val motion: SkyShakeMotion = SkyShakeMotion()) {
        var time=1_000_000_000L
        fun sample(x:Float=0f,y:Float=0f,z:Float=9.81f,step:Long=20_000_000L):Boolean {
            time+=step
            return motion.sample(time,x,y,z,time)
        }
        fun rest(n:Int=20) { repeat(n){assertFalse(sample())} }
    }
    @Test fun two_distinct_shakes_create_two_edges_and_continuous_shake_does_not_repeat() {
        val t=Trace();t.rest()
        assertTrue(t.sample(30f));assertFalse(t.sample(-30f));assertFalse(t.sample(30f))
        t.rest(25);assertTrue(t.sample(-30f));assertFalse(t.sample(30f))
    }
    @Test fun weak_hand_motion_and_gravity_in_any_orientation_do_not_jump() {
        for(axis in 0..2) {
            val m=SkyShakeMotion();var time=1_000_000_000L
            repeat(60){n->time+=20_000_000L;val v=FloatArray(3){if(it==axis)9.81f else if(n%2==0)1f else -1f};assertFalse(m.sample(time,v[0],v[1],v[2],time))}
        }
    }
    @Test fun cooldown_requires_rest_and_a_second_sensor_lease_has_no_old_history() {
        val t=Trace();t.rest();assertTrue(t.sample(30f));repeat(15){assertFalse(t.sample(if(it%2==0)30f else -30f))}
        t.motion.reset();assertFalse(t.sample(30f));t.rest(60);assertTrue(t.sample(-30f))
    }
    @Test fun invalid_stale_out_of_order_and_gap_samples_do_not_jump() {
        val t=Trace();t.rest();val m=t.motion
        assertFalse(m.sample(t.time+1,Float.NaN,0f,0f,t.time+1))
        assertFalse(m.sample(t.time-1,30f,0f,0f,t.time))
        assertFalse(m.sample(t.time+1,30f,0f,0f,t.time+300_000_000L))
        assertFalse(m.sample(t.time+1,30f,0f,0f,t.time))
        assertFalse(t.sample(30f,step=500_000_000L));t.rest(60);assertTrue(t.sample(-30f))
    }
    @Test fun instances_do_not_share_cooldown() {
        val a=Trace();val b=Trace();a.rest();b.rest();assertTrue(a.sample(30f));assertTrue(b.sample(30f))
    }
}
