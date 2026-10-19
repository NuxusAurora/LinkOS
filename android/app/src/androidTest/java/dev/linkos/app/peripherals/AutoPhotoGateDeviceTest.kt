package dev.linkos.app.peripherals

import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import org.junit.Assert.*
import org.junit.Test

class AutoPhotoGateDeviceTest {
    @Test fun waitsForMultipleSettledResultsAndAcceptsFixedFocus() {
        val gate=AutoPhotoGate(1000)
        repeat(3){assertFalse(gate.ready(1200,CaptureRequest.CONTROL_AF_MODE_AUTO,CaptureResult.CONTROL_AF_STATE_FOCUSED_LOCKED,CaptureResult.CONTROL_AE_STATE_CONVERGED))}
        assertFalse(gate.ready(1400,CaptureRequest.CONTROL_AF_MODE_AUTO,CaptureResult.CONTROL_AF_STATE_ACTIVE_SCAN,CaptureResult.CONTROL_AE_STATE_CONVERGED))
        assertTrue(gate.ready(1400,CaptureRequest.CONTROL_AF_MODE_AUTO,CaptureResult.CONTROL_AF_STATE_NOT_FOCUSED_LOCKED,CaptureResult.CONTROL_AE_STATE_CONVERGED))
        assertFalse(gate.ready(1400,CaptureRequest.CONTROL_AF_MODE_AUTO,CaptureResult.CONTROL_AF_STATE_FOCUSED_LOCKED,CaptureResult.CONTROL_AE_STATE_SEARCHING))
        assertTrue(gate.ready(1400,CaptureRequest.CONTROL_AF_MODE_AUTO,CaptureResult.CONTROL_AF_STATE_FOCUSED_LOCKED,CaptureResult.CONTROL_AE_STATE_CONVERGED))
        val fixed=AutoPhotoGate(0);repeat(2){assertFalse(fixed.ready(500,CaptureRequest.CONTROL_AF_MODE_OFF,null,null))};assertTrue(fixed.ready(500,CaptureRequest.CONTROL_AF_MODE_OFF,null,null))
    }
}
