package dev.linkos.app.peripherals

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class SystemPhotoDeviceTest {
    @Test fun savedNamesCannotEscapePrivatePhotoDirectory() {
        assertTrue(SystemPhotoActivity.validPhotoName("LinkOS_12345678-1234-1234-1234-123456789abc_abcdef.jpg"))
        for(name in listOf("../secret.jpg","/data/photo.jpg","LinkOS_x_abcdef.jpg","LinkOS_12345678-1234-1234-1234-123456789abc_abcdef.jpg/other"))assertFalse(SystemPhotoActivity.validPhotoName(name))
    }
    @Test fun resultRequiresActualJpegRatherThanThumbnailOrEmptySuccess() {
        val file=File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir,"system-photo-validation.tmp")
        try {
            file.writeBytes(byteArrayOf());assertFalse(SystemPhotoActivity.validJpeg(file))
            file.writeBytes(byteArrayOf(0xff.toByte(),0xd8.toByte(),0xff.toByte(),0));assertFalse(SystemPhotoActivity.validJpeg(file))
            val bitmap=Bitmap.createBitmap(20,30,Bitmap.Config.ARGB_8888)
            try {file.outputStream().use {bitmap.compress(Bitmap.CompressFormat.JPEG,95,it)}}finally {bitmap.recycle()}
            assertTrue(SystemPhotoActivity.validJpeg(file))
        }finally {file.delete()}
    }
}
