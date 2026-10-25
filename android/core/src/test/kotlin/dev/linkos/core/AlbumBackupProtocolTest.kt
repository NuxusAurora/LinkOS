package dev.linkos.core

import com.google.gson.JsonParser
import org.junit.Test
import org.junit.Assert.*

class AlbumBackupProtocolTest {
    @Test fun thumbnailVectorHasTheSameBoundedBinaryEnvelopeOnBothEnds(){
        val contract=JsonParser.parseString(javaClass.classLoader!!.getResource("album-backup-v1.json")!!.readText()).asJsonObject
        val limits=contract["thumbnailLimits"].asJsonObject;val vector=contract["thumbnailVector"].asJsonObject
        assertEquals(limits["edge"].asInt,PeripheralProtocol.THUMBNAIL_EDGE);assertEquals(limits["maxBytes"].asInt,PeripheralProtocol.THUMBNAIL_BYTES)
        val jpeg=java.util.Base64.getDecoder().decode(vector["jpegBase64"].asString)
        val packet=PeripheralProtocol.packet(1,vector["requestId"].asString,0,0,jpeg)
        assertEquals(vector["headerHex"].asString,packet.take(36).joinToString(""){"%02x".format(it)})
        assertEquals(vector["sha256"].asString,java.security.MessageDigest.getInstance("SHA-256").digest(packet.copyOfRange(36,packet.size)).joinToString(""){"%02x".format(it)})
    }
    @Test fun sharedRequestsRejectMissingDigestPathsAndDuplicateFields(){
        val vectors=JsonParser.parseString(javaClass.classLoader!!.getResource("album-backup-v1.json")!!.readText()).asJsonObject["vectors"].asJsonObject
        vectors["validRequests"].asJsonArray.forEach {PeripheralProtocol.parse(it.asString)}
        vectors["invalidRequests"].asJsonArray.forEach {assertTrue(it.asString,runCatching {PeripheralProtocol.parse(it.asString)}.isFailure)}
    }
}
