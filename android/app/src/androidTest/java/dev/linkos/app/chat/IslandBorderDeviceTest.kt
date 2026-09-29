package dev.linkos.app.chat

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class IslandBorderDeviceTest {
    @Test fun accelerationKeepsTheHeadAndSuccessRetainsTheTraceBeforeFading() {
        val motion = IslandBorderMotion()
        motion.advance(400f)
        val slowDistance = motion.head
        motion.setPhase(IslandConnectionPhase.CONNECTING)
        assertEquals(slowDistance, motion.head, .0001f)
        motion.advance(400f)
        assertTrue(motion.head - slowDistance > slowDistance * 3f)
        val head = motion.head
        motion.setPhase(IslandConnectionPhase.CONNECTED)
        assertEquals(head, motion.head, .0001f)
        val tail = motion.length
        motion.advance(400f)
        assertTrue(motion.length > tail)
        assertEquals(1f, motion.opacity, 0f)
        motion.advance(550f)
        assertEquals(1f, motion.length, 0f)
        assertEquals(head, motion.head, .0001f)
        motion.advance(150f)
        assertEquals(1f, motion.opacity, 0f)
        motion.advance(900f)
        assertEquals(.5f, motion.opacity, .0001f)
        motion.setPhase(IslandConnectionPhase.CONNECTED)
        assertEquals(.5f, motion.opacity, .0001f)
        motion.advance(900f)
        assertTrue(motion.finished)
        motion.setPhase(IslandConnectionPhase.IDLE)
        assertEquals(1f, motion.opacity, 0f)
        assertEquals(tail, motion.length, 0f)
    }

    @Test fun renderedTrailClosesAndFadesOnBothCapsuleOrientations() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val folder = File(context.getExternalFilesDir(null), "island-border-review").apply { mkdirs() }
        for ((width, height) in listOf(128 to 44, 44 to 128)) {
            val motion = IslandBorderMotion()
            val drawable = ConnectionIslandDrawable(3f, motion).apply { setBounds(0, 0, width * 3, height * 3) }
            fun frame(name: String): Int {
                val image = Bitmap.createBitmap(width * 3, height * 3, Bitmap.Config.ARGB_8888)
                drawable.draw(Canvas(image))
                File(folder, "${width}-${height}-${name}.png").outputStream().use { image.compress(Bitmap.CompressFormat.PNG, 100, it) }
                var blue = 0
                for (x in 0 until image.width) for (y in 0 until image.height) {
                    val pixel = image.getPixel(x, y)
                    if (Color.blue(pixel) - Color.red(pixel) > 20) blue++
                }
                image.recycle()
                return blue
            }
            val idle = frame("idle")
            assertTrue(idle > 0)
            motion.setPhase(IslandConnectionPhase.CONNECTING)
            motion.advance(250f)
            frame("connecting")
            motion.setPhase(IslandConnectionPhase.CONNECTED)
            motion.advance(400f)
            val growing = frame("success-trace")
            assertTrue(growing > idle)
            motion.advance(550f)
            val closed = frame("closed")
            assertTrue(closed > growing)
            motion.advance(1050f)
            frame("fading")
            motion.advance(900f)
            assertEquals(0, frame("finished"))
            drawable.dispose()
        }
    }
}
