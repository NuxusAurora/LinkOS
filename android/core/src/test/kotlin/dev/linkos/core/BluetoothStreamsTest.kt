package dev.linkos.core

import com.google.gson.JsonParser
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class BluetoothStreamsTest {
    @Test fun sharedBluetoothEndpoints() {
        val vectors=JsonParser.parseString(javaClass.getResource("/bluetooth-session-v1.json")!!.readText()).asJsonObject["vectors"].asJsonObject
        vectors["valid_endpoints"].asJsonArray.forEach {PairingProtocol.validateEndpoint(it.asString)}
        vectors["invalid_endpoints"].asJsonArray.forEach {assertThrows(Exception::class.java) {PairingProtocol.validateEndpoint(it.asString)}}
    }
    @Test fun boundsAreCheckedBeforeReadingPayloadAndUtf8IsStrict() {
        val valid=byteArrayOf(0x81.toByte(),2,0x68,0x69)
        assertEquals("hi",BluetoothFrames.text(BluetoothFrames.read(ByteArrayInputStream(valid)).bytes))
        for(bytes in listOf(byteArrayOf(1,0),byteArrayOf(0x81.toByte(),0x80.toByte()),byteArrayOf(0x81.toByte(),126,0x10,1),byteArrayOf(0x89.toByte(),126,0,126),byteArrayOf(0x82.toByte(),127,0x7f,0,0,0,0,0,0,0))) {
            assertThrows(Exception::class.java) {BluetoothFrames.read(ByteArrayInputStream(bytes))}
        }
        assertThrows(Exception::class.java) {BluetoothFrames.text(byteArrayOf(0xc0.toByte(),0xaf.toByte()))}
        val output=ByteArrayOutputStream();BluetoothFrames.write(output,BluetoothFrames.Frame(2,ByteArray(65576){(it%251).toByte()}))
        val encoded=output.toByteArray();assertEquals(0xff,encoded[1].toInt() and 255)
        val mask=encoded.copyOfRange(10,14)
        assertArrayEquals(ByteArray(65576){(it%251).toByte()},ByteArray(65576){(encoded[it+14].toInt() xor mask[it%4].toInt()).toByte()})
    }
}
