package dev.linkos.gamepad
import android.graphics.RectF
import android.view.MotionEvent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class GamepadInputDeviceTest {
    @Test fun face_button_hit_rectangles_do_not_overlap_each_other_or_right_stick(){
        val i=InstrumentationRegistry.getInstrumentation();i.runOnMainSync{
            for((w,h) in listOf(2400 to 850,1600 to 600)){
                val v=GamepadView(i.targetContext){};v.layout(0,0,w,h);val provider=v.accessibilityNodeProvider!!
                val rects=mutableMapOf<String,android.graphics.Rect>();var n=0
                while(true){val node=provider.createAccessibilityNodeInfo(n++)?:break;val r=android.graphics.Rect();node.getBoundsInParent(r);rects[node.contentDescription.toString()]=r;node.recycle()}
                val face=listOf("A","B","X","Y")
                for(a in face)for(b in face)if(a!=b)assertFalse("$w:$a/$b",android.graphics.Rect.intersects(rects.getValue(a),rects.getValue(b)))
                assertFalse(android.graphics.Rect.intersects(rects.getValue("右摇杆"),rects.getValue("X")))
                for(a in face)for(b in listOf("RB","RT","R3"))assertFalse("$w:$a/$b",android.graphics.Rect.intersects(rects.getValue(a),rects.getValue(b)))
            }
        }
    }
    @Test fun simultaneous_stick_and_button_pointer_release_and_cancel(){
        val i=InstrumentationRegistry.getInstrumentation()
        i.runOnMainSync{
            val view=GamepadView(i.targetContext){};view.layout(0,0,1200,600);view.isEnabled=true
            fun touch(action:Int,ids:IntArray,points:List<Pair<Float,Float>>){
                val p=ids.map{MotionEvent.PointerProperties().apply{id=it;toolType=MotionEvent.TOOL_TYPE_FINGER}}.toTypedArray()
                val c=points.map{(x,y)->MotionEvent.PointerCoords().apply{this.x=x;this.y=y;pressure=1f;size=1f}}.toTypedArray()
                val e=MotionEvent.obtain(1,2,action,ids.size,p,c,0,0,1f,1f,0,0,android.view.InputDevice.SOURCE_TOUCHSCREEN,0)
                try{assertTrue(view.onTouchEvent(e))}finally{e.recycle()}
            }
            touch(MotionEvent.ACTION_DOWN,intArrayOf(7),listOf(192f to 240f))
            touch(MotionEvent.ACTION_MOVE,intArrayOf(7),listOf(290f to 240f));assertTrue(view.snapshot(1).getInt("lx")>20000)
            // A center: x=1032,y=240+85 at this density-independent geometry.
            val b=kotlin.math.max(48*i.targetContext.resources.displayMetrics.density,kotlin.math.min(1200/13f,600/5.5f))
            touch(MotionEvent.ACTION_POINTER_DOWN or (1 shl MotionEvent.ACTION_POINTER_INDEX_SHIFT),intArrayOf(7,13),listOf(290f to 240f,1032f to (342f+b*1.12f)))
            assertEquals(4096,view.snapshot(2).getInt("buttons"));assertTrue(view.snapshot(2).getInt("lx")>20000)
            touch(MotionEvent.ACTION_POINTER_UP,intArrayOf(7,13),listOf(290f to 240f,1032f to (342f+b*1.12f)))
            assertEquals(0,view.snapshot(3).getInt("lx"));assertEquals(4096,view.snapshot(3).getInt("buttons"))
            touch(MotionEvent.ACTION_CANCEL,intArrayOf(13),listOf(1032f to 325f));assertEquals(0,view.snapshot(4).getInt("buttons"))
        }
    }
    @Test fun disabled_control_and_dead_zone_are_neutral(){val i=InstrumentationRegistry.getInstrumentation();i.runOnMainSync{val v=GamepadView(i.targetContext){};v.layout(0,0,1200,600);v.isEnabled=false;val e=MotionEvent.obtain(0,1,MotionEvent.ACTION_DOWN,192f,240f,0);try{assertFalse(v.onTouchEvent(e))}finally{e.recycle()};assertEquals(0,v.snapshot(1).getInt("buttons"));assertEquals(0,v.snapshot(1).getInt("lx"))}}
}
