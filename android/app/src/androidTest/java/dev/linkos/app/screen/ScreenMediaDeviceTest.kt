package dev.linkos.app.screen

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.linkos.core.ScreenMediaAssembler
import dev.linkos.core.ScreenMediaProtocol
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

/** Executes the same disk contract vectors on ART. Does not start capture or a connection. */
@RunWith(AndroidJUnit4::class)
class ScreenMediaDeviceTest {
    private fun bytes(hex: String) = hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    @Test fun sharedContractVectorsOnArt() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val v = JSONObject(context.openFileInput("screen-media-v1.json").bufferedReader().use { it.readText() }).getJSONObject("vectors")
        val selected = ScreenMediaProtocol.parse(v.getString("selected"))
        for ((name, expected) in listOf("validControls" to true, "invalidControls" to false)) {
            val rows = v.getJSONArray(name)
            for (i in 0 until rows.length()) assertEquals(rows.getString(i), expected, runCatching { ScreenMediaProtocol.parse(rows.getString(i)) }.isSuccess)
        }
        val negotiations = v.getJSONArray("negotiations")
        for (i in 0 until negotiations.length()) {
            val n = negotiations.getJSONObject(i)
            assertEquals(n.toString(), n.getBoolean("valid"), runCatching {
                ScreenMediaProtocol.negotiate(ScreenMediaProtocol.parse(n.getString("offer")), ScreenMediaProtocol.parse(n.getString("accept")))
            }.isSuccess)
        }
        val packets = v.getJSONArray("packets")
        for (i in 0 until packets.length()) {
            val p = packets.getJSONObject(i)
            assertEquals(p.getString("name"), p.getBoolean("valid"), runCatching { ScreenMediaProtocol.packet(bytes(p.getString("hex")), selected) }.isSuccess)
        }
        val streams = v.getJSONArray("streams")
        for (i in 0 until streams.length()) {
            val row = streams.getJSONObject(i); val a = ScreenMediaAssembler("authenticated-a", selected); val steps = row.getJSONArray("steps")
            for (j in 0 until steps.length()) {
                val s = steps.getJSONObject(j)
                val result = runCatching {
                    when (s.getString("action")) {
                        "config" -> { a.configure(s.getString("handle"), ScreenMediaProtocol.parse(s.getString("control"))); "ok" }
                        "packet" -> if (a.accept(s.getString("handle"), bytes(s.getString("hex")), s.getLong("now")) == null) "pending" else "unit"
                        "expire" -> a.expire(s.getLong("now")).toString()
                        "close" -> { a.close(); "ok" }
                        else -> error("Unknown action")
                    }
                }.getOrElse { "error" }
                assertEquals(row.getString("name") + s, s.getString("expect"), result)
                assertEquals(row.getString("name") + s, s.getInt("buffer"), a.bufferedBytes)
            }
        }
    }
}
