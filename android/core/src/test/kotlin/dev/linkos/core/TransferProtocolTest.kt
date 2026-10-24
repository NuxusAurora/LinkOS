package dev.linkos.core
import com.google.gson.JsonParser
import org.junit.Assert.*
import org.junit.Test

class TransferProtocolTest {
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
