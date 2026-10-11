package dev.linkos.core

import com.google.gson.JsonParser
import org.junit.Assert.*
import org.junit.Test

class ScreenMediaProtocolTest {
    private val vectors = JsonParser.parseString(javaClass.classLoader!!.getResource("screen-media-v1.json")!!.readText()).asJsonObject["vectors"].asJsonObject
    private val selected = ScreenMediaProtocol.parse(vectors["selected"].asString)
    private fun bytes(hex: String) = hex.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    private fun denied(block: () -> Unit) = assertTrue(runCatching(block).isFailure)

    @Test fun sharedControlsAndNegotiation() {
        vectors["validControls"].asJsonArray.forEach { ScreenMediaProtocol.parse(it.asString) }
        vectors["invalidControls"].asJsonArray.forEach { assertTrue(it.asString, runCatching { ScreenMediaProtocol.parse(it.asString) }.isFailure) }
        vectors["negotiations"].asJsonArray.forEach {
            val v = it.asJsonObject
            assertEquals(v.toString(), v["valid"].asBoolean, runCatching {
                ScreenMediaProtocol.negotiate(ScreenMediaProtocol.parse(v["offer"].asString), ScreenMediaProtocol.parse(v["accept"].asString))
            }.isSuccess)
        }
    }
    @Test fun sharedPacketsRoundTrip() {
        vectors["packets"].asJsonArray.forEach {
            val v = it.asJsonObject; val data = bytes(v["hex"].asString)
            val result = runCatching { ScreenMediaProtocol.packet(data, selected) }
            assertEquals(v["name"].asString, v["valid"].asBoolean, result.isSuccess)
            if (result.isSuccess) assertArrayEquals(data, ScreenMediaProtocol.encodePacket(selected, result.getOrThrow()))
        }
    }
    @Test fun sharedStateTransitionsAndCleanup() {
        vectors["streams"].asJsonArray.forEach { row ->
            val stream = row.asJsonObject; val a = ScreenMediaAssembler("authenticated-a", selected)
            stream["steps"].asJsonArray.forEach { item ->
                val step = item.asJsonObject
                val result = runCatching {
                    when (step["action"].asString) {
                        "config" -> { a.configure(step["handle"].asString, ScreenMediaProtocol.parse(step["control"].asString)); "ok" }
                        "packet" -> if (a.accept(step["handle"].asString, bytes(step["hex"].asString), step["now"].asLong) == null) "pending" else "unit"
                        "expire" -> a.expire(step["now"].asLong).toString()
                        "close" -> { a.close(); "ok" }
                        else -> error("Unknown fixture action")
                    }
                }.getOrElse { "error" }
                assertEquals(stream["name"].asString + step, step["expect"].asString, result)
                assertEquals(stream["name"].asString + step, step["buffer"].asInt, a.bufferedBytes)
            }
        }
    }
    @Test fun twoMiBKeyframeIsBoundedAndReassembledWithoutPerFragmentAck() {
        val c = selected.copy(maxAu = ScreenMediaProtocol.MAX_AU, maxChunk = ScreenMediaProtocol.MAX_CHUNK)
        val a = ScreenMediaAssembler("authenticated-a", c)
        a.configure("authenticated-a", ScreenMediaProtocol.parse(vectors["config"].asString))
        val data = ByteArray(c.maxAu) { 0x88.toByte() }; byteArrayOf(0, 0, 0, 1, 0x65).copyInto(data)
        var result: ScreenMediaUnit? = null
        for (offset in data.indices step c.maxChunk) {
            val payload = data.copyOfRange(offset, minOf(data.size, offset + c.maxChunk))
            val packet = ScreenMediaPacket(c.id, c.binding, 1, 0, 0, true, data.size, offset, payload)
            result = a.accept("authenticated-a", ScreenMediaProtocol.encodePacket(c, packet), 0)
            assertTrue(a.bufferedBytes <= c.maxAu)
        }
        assertArrayEquals(data, result!!.data); assertEquals(0, a.bufferedBytes)
        denied { ScreenMediaProtocol.encodePacket(c, ScreenMediaPacket(c.id, c.binding, 1, 1, 1, true, c.maxAu + 1, 0, ByteArray(c.maxChunk))) }
    }
    @Test fun malformedNalBudgetsAndDirectApiLimits() {
        denied { ScreenMediaProtocol.nals(bytes("0000000165000001")) }
        denied { ScreenMediaProtocol.nals(ByteArray(257 * 6).also { b -> repeat(257) { bytes("000000016588").copyInto(b, it * 6) } }) }
        denied { ScreenMediaAssembler("a", selected.copy(maxAu = 0)) }
        denied { ScreenMediaProtocol.packet(ByteArray(65), selected.copy(maxChunk = Int.MAX_VALUE)) }
    }
}
