package dev.linkos.app.peripherals

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CameraPreviewOutputDeviceTest {
    @Test fun producerAndViewLeasesReleaseOnlyTheirOwnResources() {
        val output=CameraPreviewOutput(640,480,90,false)
        assertFalse(output.hasView())
        val first=output.borrow();val second=output.borrow()
        assertFalse(output.hasView())
        first.visible(true)
        assertTrue(output.hasView())
        first.visible(false);assertFalse(output.hasView())
        second.visible(true);assertTrue(output.hasView())
        output.close();output.close()
        assertFalse(output.hasView())
        assertFalse(output.surface.isValid);assertFalse(output.texture.isReleased)
        assertTrue(runCatching {output.borrow()}.isFailure)
        first.close();first.close();assertFalse(output.texture.isReleased)
        second.close();second.close();assertTrue(output.texture.isReleased)
    }
    @Test fun textureMappingPreservesAllFourSensorOrientationsAndFit() {
        val output=CameraPreviewOutput(640,480,90,false)
        try {
            for(rotation in listOf(0,90,180,270)) {
                val shape=PreviewDimensions(640,480,rotation)
                val matrix=output.transform(shape.displayWidth,shape.displayHeight,rotation)
                val points=floatArrayOf(0f,0f,shape.displayWidth.toFloat(),0f,0f,shape.displayHeight.toFloat())
                matrix.mapPoints(points)
                val expected=when(rotation){
                    0->floatArrayOf(0f,480f,0f,0f,640f,480f)
                    90->floatArrayOf(0f,0f,480f,0f,0f,640f)
                    180->floatArrayOf(640f,0f,640f,480f,0f,0f)
                    else->floatArrayOf(480f,640f,0f,640f,480f,0f)
                }
                expected.indices.forEach {assertEquals(expected[it],points[it],.001f)}
            }
            assertEquals(90,output.rotation(0));assertEquals(0,output.rotation(90));assertEquals(180,output.rotation(270))
        } finally {output.close()}
    }
}
