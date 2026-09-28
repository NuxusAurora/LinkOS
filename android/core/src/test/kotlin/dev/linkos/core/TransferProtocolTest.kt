package dev.linkos.core
import com.google.gson.JsonParser
import org.junit.Assert.*
import org.junit.Test

class TransferProtocolTest {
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
