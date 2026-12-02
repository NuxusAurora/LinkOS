package dev.linkos.app.chat

import android.graphics.Bitmap
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.core.SelectedFile
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChatCameraDeviceTest {
    private fun temporaryPhoto():File =
        File.createTempFile("chat-camera-fixture", ".jpg", InstrumentationRegistry.getInstrumentation().targetContext.cacheDir)

    @Test fun theOriginalSurvivesUntilEveryRecipientReleasesIt() {
        val photo=temporaryPhoto()
        val bitmap=Bitmap.createBitmap(8, 8, Bitmap.Config.ARGB_8888)
        try {
            photo.outputStream().use { assertTrue(bitmap.compress(Bitmap.CompressFormat.JPEG,100,it)) }
            val original=photo.readBytes()
            val copies=mutableListOf<SelectedFile>()
            assertNull(dispatchChatPhoto(photo,true) { open->repeat(2){ copies+=open() } })
            assertEquals(2,copies.size)
            copies[0].release();copies[0].release()
            assertArrayEquals(original,copies[1].open().use { it.readBytes() })
            copies[1].release()
            assertFalse(photo.exists())
        } finally { bitmap.recycle();photo.delete() }
    }

    @Test fun cancellationAndInvalidResultsDiscardTheOutput() {
        for(success in listOf(false,true)){
            val photo=temporaryPhoto()
            try {
                photo.writeText("invalid")
                var called=false
                val error=dispatchChatPhoto(photo,success){ called=true }
                assertFalse(called)
                assertEquals(success,error!=null)
                assertFalse(photo.exists())
            } finally { photo.delete() }
        }
    }
}
