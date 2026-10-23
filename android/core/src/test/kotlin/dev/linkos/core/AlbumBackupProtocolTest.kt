package dev.linkos.core

import com.google.gson.JsonParser
import org.junit.Test
import org.junit.Assert.*

class AlbumBackupProtocolTest {
    @Test fun sharedRequestsRejectMissingDigestPathsAndDuplicateFields(){
        val vectors=JsonParser.parseString(javaClass.classLoader!!.getResource("album-backup-v1.json")!!.readText()).asJsonObject["vectors"].asJsonObject
        vectors["validRequests"].asJsonArray.forEach {PeripheralProtocol.parse(it.asString)}
        vectors["invalidRequests"].asJsonArray.forEach {assertTrue(it.asString,runCatching {PeripheralProtocol.parse(it.asString)}.isFailure)}
    }
}
