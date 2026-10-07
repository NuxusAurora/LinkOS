package dev.linkos.core

import com.google.gson.Gson
import com.google.gson.JsonParser
import java.io.ByteArrayOutputStream
import org.junit.Assert.*
import org.junit.Test

class SessionTextLimitsTest {
    @Test fun legalLargeListingPassesWifiAndMaskedBluetoothButControlsRemainBounded() {
        val entries=List(50){PeripheralEntry("a".repeat(32),"file_${it}_"+"x".repeat(160),false,9,"text/plain",1)}
        val text="""{"v":1,"type":"peripheral_listing","id":"${"b".repeat(32)}","entries":${Gson().toJson(entries)}}"""
        val bytes=SessionTextLimits.outgoing(text);assertTrue(bytes.size>4096)
        val out=ByteArrayOutputStream();BluetoothFrames.write(out,BluetoothFrames.Frame(1,bytes))
        val frame=out.toByteArray();assertEquals(0x81,frame[0].toInt() and 255);assertEquals(0xfe,frame[1].toInt() and 255)
        val length=((frame[2].toInt() and 255) shl 8) or (frame[3].toInt() and 255)
        assertEquals(bytes.size,length)
        assertArrayEquals(bytes,ByteArray(length){(frame[it+8].toInt() xor frame[4+it%4].toInt()).toByte()})
        assertThrows(Exception::class.java){SessionTextLimits.outgoing(text.replace("peripheral_listing","peripheral_request"))}
        assertThrows(Exception::class.java){SessionTextLimits.outgoing(text.replace("\"v\":1","\"v\":2"))}
        assertThrows(Exception::class.java){SessionTextLimits.outgoing("x".repeat(65537))}
        val contract=JsonParser.parseString(javaClass.classLoader!!.getResource("bluetooth-session-v1.json")!!.readText()).asJsonObject["limits"].asJsonObject
        assertEquals(SessionTextLimits.CONTROL_BYTES,contract["text_bytes"].asInt)
        assertEquals(SessionTextLimits.LISTING_BYTES,contract["peripheral_listing_bytes"].asInt)
    }
}
