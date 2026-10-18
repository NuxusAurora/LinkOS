package dev.linkos.core
import com.google.gson.JsonParser
import java.io.File
import java.nio.file.Files
import java.util.Base64
import org.junit.Assert.*
import org.junit.Test
class BinaryDeltaTest {
    @Test fun pythonVectorAndRejectedInputs() {
        val root=Files.createTempDirectory("linkos-delta").toFile()
        try {
            val vector=JsonParser.parseString(File("../../protocol/package-delta-v1.json").readText()).asJsonObject.getAsJsonArray("vectors")[0].asJsonObject
            val metadata=vector.getAsJsonObject("metadata").toString();val offer=DeltaOffer.parse(metadata)
            val base=File(root,"base").apply {writeBytes(ByteArray(16384){((it*73+19)%256).toByte()})};val patch=File(root,"patch").apply {writeBytes(Base64.getDecoder().decode(vector["patch_base64"].asString))};val out=File(root,"output")
            BinaryDelta.apply(base,patch,out,offer)
            assertArrayEquals(base.readBytes().copyOfRange(0,8000)+"LinkOS delta".toByteArray()+base.readBytes().copyOfRange(8000,16384),out.readBytes())
            assertTrue(offer.matches("0.2.0","0.2.1",offer.targetSize,offer.targetSha));assertFalse(offer.matches("0.1.0","0.2.1",offer.targetSize,offer.targetSha))
            assertTrue(runCatching {BinaryDelta.apply(base,patch,out,offer)}.isFailure);out.delete()
            assertTrue(runCatching {BinaryDelta.apply(base,patch,out,offer.copy(baseSha="0".repeat(64)))}.isFailure);assertFalse(out.exists())
            assertTrue(runCatching {BinaryDelta.apply(base,patch,out,offer.copy(targetSize=BinaryDelta.MAX+1))}.isFailure)
            val bytes=patch.readBytes();patch.writeBytes(bytes.copyOf(bytes.size-4));val truncated=offer.copy(patchSize=patch.length(),patchSha=BinaryDelta.sha(patch));assertTrue(runCatching {BinaryDelta.apply(base,patch,out,truncated)}.isFailure);assertFalse(out.exists())
            assertTrue(runCatching {DeltaOffer.parse(metadata.replace("\"format\":","\"unexpected\":1,\"format\":"))}.isFailure)
        }finally{root.deleteRecursively()}
    }
}
