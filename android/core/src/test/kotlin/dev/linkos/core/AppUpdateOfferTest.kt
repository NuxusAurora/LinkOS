package dev.linkos.core
import org.junit.Assert.*
import org.junit.Test

class AppUpdateOfferTest{
    @Test fun sharedManifestVectors(){val spec=com.google.gson.JsonParser.parseString(javaClass.classLoader!!.getResource("app-update-v1.json")!!.readText()).asJsonObject;spec.getAsJsonArray("android_vectors").forEach {r->val row=r.asJsonObject;assertEquals(row.get("valid").asBoolean,runCatching {AppUpdateOffer.parse(row.get("text").asString)}.isSuccess)}}
    private val valid="""{"package":"dev.linkos.app","version":"0.2.0","version_code":3,"size":100,"sha256":"${"a".repeat(64)}","url":"https://space.nuxusaurora.com/updates/linkos/android/3/LinkOS.apk"}"""
    @Test fun strictFixedOriginBoundedMetadata(){assertEquals(3L,AppUpdateOffer.parse(valid).code);for(raw in listOf(valid.replace("100","-1"),valid.replace("100","9999999999"),valid.replace("space.nuxusaurora.com","evil.example"),valid.replace("dev.linkos.app","another.app"),valid.replace("\"size\":100","\"size\":100,\"size\":100"),valid.replace("\"version_code\":3","\"version_code\":\"3\""))){assertTrue(raw,runCatching {AppUpdateOffer.parse(raw)}.isFailure)}}
    @Test fun sameSignerAndNewerVersionAreMandatory(){val offer=AppUpdateOffer.parse(valid);assertTrue(offer.accepts("dev.linkos.app",3,"0.2.0",setOf("original"),2,setOf("original")));assertFalse(offer.accepts("dev.linkos.app",3,"0.2.0",setOf("other"),2,setOf("original")));assertFalse(offer.accepts("dev.linkos.app",3,"0.2.0",setOf("original"),3,setOf("original")));assertFalse(offer.accepts("dev.linkos.app",3,"0.2.0",emptySet(),2,emptySet()))}
}
