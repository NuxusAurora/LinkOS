package dev.linkos.core

import com.google.gson.JsonParser
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.math.BigInteger

class PairingKeyProtocolTest {
    @org.junit.Test fun androidHostRejectsWrongCodeAndWrongConfirmation() {
        val client=PairingKeyProtocol.start("00123")
        PairingKeyProtocol.respond("00124",client.request).use {wrong->
            org.junit.Assert.assertTrue(runCatching {client.confirm(wrong.challenge)}.isFailure)
        }
        PairingKeyProtocol.respond("00123",client.request).use {right->
            client.confirm(right.challenge).use {session->
                org.junit.Assert.assertTrue(runCatching {right.offer(session.finish.replace("key_finish","key_probe"),"private")}.isFailure)
            }
        }
    }

    private val spec = JsonParser.parseString(File("../../protocol/pairing-v1.json").readText()).asJsonObject
    private val v get() = spec["key_vector"].asJsonObject
    private fun client(code: String = "01234") = PairingKeyProtocol.Client(code, v["nonce"].asString, BigInteger(v["x"].asString, 16))
    private fun reject(block: () -> Any) {
        try { block(); fail("invalid credential accepted") }
        catch(_: IllegalArgumentException) {} catch(_: javax.crypto.AEADBadTagException) {} catch(_: IllegalStateException) {}
    }
    @Test fun rfc9382Vector() {
        val r = spec["spake2_rfc_vector"].asJsonObject
        val keys = PairingKeyProtocol.rfcVector(BigInteger(r["w"].asString, 16), BigInteger(r["x"].asString, 16), BigInteger(r["y"].asString, 16))
        for((i, name) in listOf("ke", "ca", "cb").withIndex()) {
            assertEquals(r[name].asString, keys[i].joinToString("") { "%02x".format(it) })
        }
    }
    @Test fun sharedVectorKeepsLeadingZeroAndRequiresConfirmation() {
        assertEquals("00000", PairingKeyProtocol.normalize(" 00000 "))
        val c = client()
        assertEquals(v["start"].asString, c.request)
        c.confirm(v["challenge"].asString).use { session ->
            assertEquals(v["finish"].asString, session.finish)
            val target = session.open(v["offer"].asString, 100)
            assertEquals("Key PC", target.name); assertTrue(target.alternateEndpoint.startsWith("bt://"))
            reject { session.open(v["offer"].asString, 220) }
            val changed = JsonParser.parseString(v["offer"].asString).asJsonObject.apply { addProperty("sealed", PairingProtocol.b64(ByteArray(300))) }
            reject { session.open(changed.toString(), 100) }
        }
        reject { client("01235").confirm(v["challenge"].asString) }
        for(input in listOf("1234", "123456", "12a45", "１２３４５", "12 34", "01234\n")) reject { PairingKeyProtocol.normalize(input) }
        for(bad in listOf(
            v["challenge"].asString.replace("key_challenge", "other"),
            v["challenge"].asString.replace("\"v\":1", "\"v\":1,\"v\":1"),
            v["challenge"].asString.replace("\"v\":1", "\"v\":1,\"extra\":\"x\""),
            v["challenge"].asString.replace(v["nonce"].asString, PairingKeyProtocol.nonce())
        )) reject { client().confirm(bad) }
        val badPoint = JsonParser.parseString(v["challenge"].asString).asJsonObject.apply { addProperty("element", PairingProtocol.b64(ByteArray(65))) }
        reject { client().confirm(badPoint.toString()) }
    }
}
