package dev.linkos.core

import org.junit.Assert.*
import org.junit.Test

class AppUpdateNotesTest {
    @Test fun sharedAnnouncementVectors(){
        val spec=com.google.gson.JsonParser.parseString(javaClass.classLoader!!.getResource("app-update-v1.json")!!.readText()).asJsonObject
        spec.getAsJsonArray("announcement_vectors").forEach {entry->val row=entry.asJsonObject
            val result=runCatching {AppUpdateNotes.parse(row.get("text").asString,row.get("version").asString)}
            assertEquals(row.toString(),row.get("valid").asBoolean,result.isSuccess)
            if(result.isSuccess)assertEquals(row.get("notes").asString,result.getOrThrow())
        }
    }
    @Test fun optionalDisplayMetadataIsBoundedAndCannotSubstituteVersion(){
        fun manifest(notes:String)="""{"version":"9.0.0","notes":${com.google.gson.Gson().toJson(notes)},"platforms":{}}"""
        assertEquals("修复连接",AppUpdateNotes.parse(manifest("修复连接"),"9.0.0"))
        for(raw in listOf(manifest("中".repeat(3000)),manifest("坏\u0000字符"),"""{"version":"8.0.0","notes":"旧版"}""","""{"version":"9.0.0","notes":"a","notes":"b"}""","""{"version":"9.0.0","notes":null}"""))assertTrue(runCatching {AppUpdateNotes.parse(raw,"9.0.0")}.isFailure)
    }
}
