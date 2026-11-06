package dev.linkos.app.pairing

import android.graphics.BitmapFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.zxing.BinaryBitmap
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.HybridBinarizer
import dev.linkos.core.*
import java.io.File
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

/** Actual selected emulator reverse and EXE QR, pinned TLS, chat and two-way hash verification. */
@RunWith(AndroidJUnit4::class)
class UsbConnectionDeviceTest {
    @Test fun usbQrPairsWithOriginalTlsAndTransfersBothDirections() {
        val context=InstrumentationRegistry.getInstrumentation().targetContext
        val image=File(context.filesDir,"usb-qr.png")
        val bitmap=BitmapFactory.decodeFile(image.absolutePath)?:error("Missing USB QR image")
        val pixels=IntArray(bitmap.width*bitmap.height);bitmap.getPixels(pixels,0,bitmap.width,0,0,bitmap.width,bitmap.height)
        val qr=MultiFormatReader().decode(BinaryBitmap(HybridBinarizer(RGBLuminanceSource(bitmap.width,bitmap.height,pixels)))).text
        bitmap.recycle();image.delete()
        assertEquals(UsbTransport.ENDPOINT,PairingProtocol.parseQr(qr,System.currentTimeMillis()/1000).endpoint)
        File(context.filesDir,"parallel-qr.json").writeText(qr)
        ParallelInstanceDeviceTest().pairedExeChatsAndTransfersInBothDirections()
    }
}
