package dev.linkos.app.peripherals

import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PreviewDimensionsDeviceTest {
    @Test fun landscapeSensorFitsPortraitAndLandscapeWithoutStretching() {
        for(rotation in listOf(0,90,180,270)) {
            val dimensions=PreviewDimensions(640,480,rotation)
            val portrait=rotation==90 || rotation==270
            assertEquals(if(portrait)480 else 640,dimensions.displayWidth)
            assertEquals(if(portrait)640 else 480,dimensions.displayHeight)
            assertEquals(if(portrait).75f else 4f/3f,dimensions.aspectRatio,0.00001f)
            for((availableWidth,availableHeight) in listOf(300 to 360,600 to 200)) {
                val scale=minOf(availableWidth.toFloat()/dimensions.displayWidth,availableHeight.toFloat()/dimensions.displayHeight)
                assertTrue(dimensions.displayWidth*scale<=availableWidth+.001f)
                assertTrue(dimensions.displayHeight*scale<=availableHeight+.001f)
            }
        }
    }
    @Test fun invalidDimensionsAndNonCameraRotationsAreRejected() {
        for((w,h,r) in listOf(Triple(0,480,90),Triple(640,-1,0),Triple(640,480,45)))assertTrue(runCatching {PreviewDimensions(w,h,r)}.isFailure)
    }
}
