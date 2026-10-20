package dev.linkos.app.peripherals

import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult

/** One requested still: wait for multiple settled Camera2 results, never a fixed-delay shutter. */
internal class AutoPhotoGate(private val started:Long) {
    private var frames=0
    fun ready(now:Long,afMode:Int,af:Int?,ae:Int?):Boolean {
        frames++
        // A terminal unsuccessful AF lock is still a completed focus attempt, as in
        // Android's Camera2Basic shutter flow. Keep waiting while the lens is scanning.
        val settled=afMode==CaptureRequest.CONTROL_AF_MODE_OFF || af==null || af in setOf(CaptureResult.CONTROL_AF_STATE_PASSIVE_FOCUSED,CaptureResult.CONTROL_AF_STATE_FOCUSED_LOCKED,CaptureResult.CONTROL_AF_STATE_NOT_FOCUSED_LOCKED)
        val exposed=ae==null || ae in setOf(CaptureResult.CONTROL_AE_STATE_CONVERGED,CaptureResult.CONTROL_AE_STATE_LOCKED,CaptureResult.CONTROL_AE_STATE_FLASH_REQUIRED)
        return frames>=3 && now-started>=300 && settled && exposed
    }
}
