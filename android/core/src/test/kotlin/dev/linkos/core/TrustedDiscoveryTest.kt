package dev.linkos.core
import com.google.gson.JsonParser
import org.junit.Assert.*
import org.junit.Test

class TrustedDiscoveryTest {
    @Test fun sharedOfferVectorsAndSourceAddress() {
        val d=JsonParser.parseString(javaClass.getResource("/trusted-discovery-v1.json")!!.readText()).asJsonObject
        val id=d["server_id"].asString;val nonce=d["nonce"].asString
        for(v in d["offer_vectors"].asJsonArray){val x=v.asJsonObject
            assertEquals(x["name"].asString,x["valid"].asBoolean,runCatching {TrustedDiscoveryProtocol.endpoint(id,nonce,x["json"].asString,"192.168.43.93")}.isSuccess)
        }
        assertEquals("wss://192.168.43.93:53317/linkos",TrustedDiscoveryProtocol.endpoint(id,nonce,d["offer"].toString(),"192.168.43.93"))
        for(source in listOf("host","0.0.0.0","u@192.168.43.93","255.255.255.255"))assertTrue(runCatching {TrustedDiscoveryProtocol.endpoint(id,nonce,d["offer"].toString(),source)}.isFailure)
    }
}
