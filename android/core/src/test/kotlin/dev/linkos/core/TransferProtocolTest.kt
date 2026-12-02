package dev.linkos.core
import com.google.gson.JsonParser
import org.junit.Assert.*
import org.junit.Test

class TransferProtocolTest {
    @Test fun sharedResumeOfferVectors() {
        val vectors = JsonParser.parseString(javaClass.classLoader!!.getResource("transfer-v1.json")!!.readText())
            .asJsonObject["resume_offer_vectors"].asJsonObject
        vectors["valid"].asJsonArray.forEachIndexed { index, row ->
            val offer = TransferProtocol.parse(row.asString)
            assertEquals(index == 1, offer.resume)
            assertEquals(offer, TransferProtocol.parse(TransferProtocol.encode(offer)))
        }
        vectors["invalid"].asJsonArray.forEach { row ->
            org.junit.Assert.assertTrue(row.asString, runCatching { TransferProtocol.parse(row.asString) }.isFailure)
        }
    }

    @Test fun sharedFileSizeLimits() {
        val contract = JsonParser.parseString(javaClass.classLoader!!.getResource("transfer-v1.json")!!.readText()).asJsonObject
        assertEquals(contract["limits"].asJsonObject["file_bytes"].asLong, TransferProtocol.MAX_FILE)
        val id = contract["vectors"].asJsonObject["id"].asString
        val digest = "0".repeat(64)
        val payload = byteArrayOf(1)
        contract["file_size_vectors"].asJsonArray.forEach { vector ->
            val (size, valid) = vector.asJsonArray.let { it[0].asLong to it[1].asBoolean }
            val offer = FileControl("offer", id, name = "large.bin", size = size, sha256 = digest)
            val saved = offer.copy(content = FileContent("save", "application/octet-stream"))
            for (control in listOf(offer, saved, FileControl("ack", id, offset = size))) {
                if (valid) {
                    assertEquals(control, TransferProtocol.parse(TransferProtocol.encode(control)))
                } else {
                    assertThrows(IllegalArgumentException::class.java) { TransferProtocol.encode(control) }
                    val withinLimit = if (control.type == "ack") control.copy(offset = size - 1)
                        else control.copy(size = size - 1)
                    val overLimit = TransferProtocol.encode(withinLimit).replace((size - 1).toString(), size.toString())
                    assertThrows(IllegalArgumentException::class.java) { TransferProtocol.parse(overLimit) }
                }
            }
            if (size == 0L) return@forEach
            val offset = size - 1
            if (valid) {
                val decoded = TransferProtocol.decode(TransferProtocol.chunk(id, offset, payload))
                assertEquals(offset, decoded.offset)
                assertArrayEquals(payload, decoded.payload)
            } else {
                assertThrows(IllegalArgumentException::class.java) { TransferProtocol.chunk(id, offset, payload) }
                val forged = TransferProtocol.chunk(id, 0, payload)
                java.nio.ByteBuffer.wrap(forged).putLong(32, offset)
                assertThrows(IllegalArgumentException::class.java) { TransferProtocol.decode(forged) }
            }
        }
    }

    @Test fun sharedWindowAckVectors() {
        val w=JsonParser.parseString(javaClass.classLoader!!.getResource("transfer-v1.json")!!.readText()).asJsonObject["window"].asJsonObject
        assertEquals(w["in_flight_bytes"].asInt,TransferProtocol.WINDOW_BYTES);assertEquals(w["ack_bytes"].asInt,TransferProtocol.ACK_BYTES)
        w["ack_vectors"].asJsonArray.forEach { val r=it.asJsonArray;assertEquals(it.toString(),r[5].asBoolean,TransferProtocol.validAck(r[3].asLong,r[0].asLong,r[1].asLong,r[2].asLong,r[4].asBoolean)) }
    }
    @Test fun sharedVectorsAndMaliciousInputs() {
        val v=JsonParser.parseString(javaClass.classLoader!!.getResource("transfer-v1.json")!!.readText()).asJsonObject["vectors"].asJsonObject
        v["valid_names"].asJsonArray.forEach { assertTrue(TransferProtocol.validName(it.asString)) }
        v["invalid_names"].asJsonArray.forEach { assertFalse(TransferProtocol.validName(it.asString)) }
        val id=v["id"].asString; val data=TransferProtocol.chunk(id,5,"LOS".toByteArray())
        assertEquals(v["chunk_hex"].asString,data.joinToString("") { "%02x".format(it) })
        val chunk=TransferProtocol.decode(data); assertEquals(id,chunk.id);assertEquals(5L,chunk.offset);assertArrayEquals("LOS".toByteArray(),chunk.payload)
        for(text in listOf("{\"v\":1,\"v\":1,\"type\":\"accept\",\"id\":\"$id\"}","{\"v\":1,\"type\":\"ack\",\"id\":\"$id\",\"offset\":-1}","{\"v\":1,\"type\":\"accept\",\"id\":\"$id\",\"extra\":1}")) assertThrows(IllegalArgumentException::class.java) { TransferProtocol.parse(text) }
        assertThrows(IllegalArgumentException::class.java) { TransferProtocol.decode(data.copyOf(40)) }
        assertThrows(IllegalArgumentException::class.java) { TransferProtocol.chunk(id,TransferProtocol.MAX_FILE,byteArrayOf(1)) }
    }
}
