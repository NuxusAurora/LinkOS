package dev.linkos.core

import java.io.ByteArrayOutputStream
import org.junit.Assert.*
import org.junit.Test

class SessionTextLimitsTest {
    @Test fun directoryPagesCannotBypassSessionTextBoundary() {
        val boundary="x".repeat(4096)
        assertEquals(4096,SessionTextLimits.outgoing(boundary).size)
        BluetoothFrames.write(ByteArrayOutputStream(),BluetoothFrames.Frame(1,boundary.toByteArray()))
        val tooLarge="""{"v":1,"type":"peripheral_listing","entries":["${"x".repeat(4096)}"]}"""
        assertThrows(Exception::class.java){SessionTextLimits.outgoing(tooLarge)}
        assertThrows(Exception::class.java){BluetoothFrames.write(ByteArrayOutputStream(),BluetoothFrames.Frame(1,tooLarge.toByteArray()))}
        assertThrows(Exception::class.java){SessionTextLimits.outgoing("中".repeat(1366))}
    }
}
