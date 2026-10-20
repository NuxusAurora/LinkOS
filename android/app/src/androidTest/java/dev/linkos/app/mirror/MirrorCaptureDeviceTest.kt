package dev.linkos.app.mirror

import android.content.Intent
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.app.audio.CaptureProbe
import dev.linkos.app.audio.CaptureProbeActivity
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.concurrent.TimeUnit

@RunWith(AndroidJUnit4::class)
class MirrorCaptureDeviceTest {
    @Test fun oneConsentOwnsVideoAndAudioWithMonotonicTimestamps() {
        val i=InstrumentationRegistry.getInstrumentation();CaptureProbe.reset()
        i.targetContext.startActivity(Intent(i.targetContext,CaptureProbeActivity::class.java).putExtra("video",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        assertTrue("System capture consent must be approved",CaptureProbe.complete.await(60,TimeUnit.SECONDS))
        assertTrue(CaptureProbe.result,CaptureProbe.result.contains(";combined-monotonic")&&CaptureProbe.result.endsWith(";revoked;released"))
    }
}
