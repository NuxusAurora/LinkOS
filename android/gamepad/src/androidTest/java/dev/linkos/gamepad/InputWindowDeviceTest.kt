package dev.linkos.gamepad
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.json.JSONObject

@RunWith(AndroidJUnit4::class)class InputWindowDeviceTest{
    private fun state(buttons:Int)=JSONObject().put("buttons",buttons)
    @Test fun quick_press_release_survives_inflight_and_stale_edges_stop(){
        var now=0L;val w=InputWindow{now};assertNotNull(w.next(state(0)))
        w.changed(state(4096));w.changed(state(0));assertNull(w.next(state(0)))
        w.ack("{\"seq\":1}");assertEquals(4096,JSONObject(w.next(state(0))!!).getInt("buttons"))
        w.ack("{\"seq\":2}");assertEquals(0,JSONObject(w.next(state(0))!!).getInt("buttons"))
        w.changed(state(4096));w.ack("{\"seq\":3}");now=151;assertTrue(runCatching{w.next(state(0))}.isFailure)
    }
    @Test fun timeout_overflow_and_future_ack_reject(){var now=0L;val w=InputWindow{now};w.next(state(0));now=500;assertTrue(runCatching{w.next(state(0))}.isFailure);assertTrue(runCatching{w.ack("{\"seq\":99}")}.isFailure);repeat(4){w.changed(state(it))};assertTrue(runCatching{w.changed(state(5))}.isFailure)}
}
