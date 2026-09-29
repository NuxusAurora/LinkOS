package dev.linkos.core

import com.google.gson.Gson
import com.google.gson.JsonParser
import org.junit.Assert.*
import org.junit.Test

class PairingProtocolTest {
    @Test fun sharedDualTransportQrVectors() {
        val root = JsonParser.parseString(javaClass.getResource("/pairing-v1.json")!!.readText()).asJsonObject
        root["qr_vectors"].asJsonArray.forEach { element ->
            val v = element.asJsonObject
            assertEquals(v["name"].asString, v["valid"].asBoolean,
                runCatching { PairingProtocol.parseQr(v["json"].asString, v["now"].asLong) }.isSuccess)
        }
    }
    @Test fun crossLanguageSignaturesAndTranscript() {
        val root = JsonParser.parseString(javaClass.getResource("/pairing-v1.json")!!.readText()).asJsonObject
        root["auth_vectors"].asJsonArray.forEach { element ->
            val v = element.asJsonObject
            val auth = Gson().fromJson(v["auth"], AuthMessage::class.java)
            assertEquals(v["name"].asString, v["valid"].asBoolean, PairingProtocol.verify(v["server_id"].asString, v["challenge"].asString, auth))
        }
        val v = root["transcript_vector"].asJsonObject
        assertEquals(v["utf8_base64"].asString, PairingProtocol.b64(PairingProtocol.transcript(v["server_id"].asString, v["challenge"].asString, Gson().fromJson(v["auth"], AuthMessage::class.java))))
    }
    @Test fun qrExpiryAndStrictParsing() {
        val qr = """{"v":1,"name":"电脑","server_id":"${"a".repeat(64)}","endpoint":"wss://192.168.1.2:53317/linkos","token":"${PairingProtocol.b64(ByteArray(32))}","expires":220}"""
        assertEquals("电脑", PairingProtocol.parseQr(qr,100).name)
        assertThrows(Exception::class.java) { PairingProtocol.parseQr(qr,220) }
        assertThrows(Exception::class.java) { PairingProtocol.parseQr(qr,99) }
        assertThrows(Exception::class.java) { PairingProtocol.parseQr(qr.replace("\"v\":1", "\"v\":1,\"v\":1"),100) }
        assertThrows(Exception::class.java) { PairingProtocol.parseQr(qr.replace("\"v\":1", "\"v\":\"1\""),100) }
        for (address in listOf("ws://192.168.1.2:5/linkos", "wss://host:5/linkos", "wss://u@192.168.1.2:5/linkos", "wss://192.168.1.2:5/linkos?q=1", "wss://0.0.0.0:5/linkos")) {
            assertThrows(Exception::class.java) { PairingProtocol.validateEndpoint(address) }
        }
    }
}
