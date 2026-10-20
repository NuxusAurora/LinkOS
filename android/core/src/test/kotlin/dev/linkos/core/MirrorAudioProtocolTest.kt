package dev.linkos.core
import com.google.gson.JsonParser
import org.junit.Assert.*
import org.junit.Test
class MirrorAudioProtocolTest {
    @Test fun sharedBinaryVectors(){JsonParser.parseString(javaClass.getResource("/mirror-audio-v1.json")!!.readText()).asJsonObject["vectors"].asJsonArray.forEach {val v=it.asJsonObject;val bytes=v["hex"].asString.chunked(2).map {it.toInt(16).toByte()}.toByteArray();val p=runCatching {MirrorAudioProtocol.decode(bytes)};assertEquals(v["hex"].asString,v["valid"].asBoolean,p.isSuccess);if(p.isSuccess)assertArrayEquals(bytes,MirrorAudioProtocol.encode(p.getOrThrow()))}}
}
