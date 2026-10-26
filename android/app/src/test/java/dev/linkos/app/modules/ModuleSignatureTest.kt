package dev.linkos.app.modules

import org.bouncycastle.crypto.digests.Blake2bDigest
import org.bouncycastle.crypto.params.Ed25519PrivateKeyParameters
import org.bouncycastle.crypto.signers.Ed25519Signer
import org.junit.Assert.*
import org.junit.Test
import java.util.Base64

class ModuleSignatureTest {
    private val privateKey=Ed25519PrivateKeyParameters(ByteArray(32){it.toByte()},0)
    private val id=ByteArray(8){(it+20).toByte()}
    private val encoder=Base64.getEncoder()
    private val publicKey=encoder.encodeToString(byteArrayOf(69,100)+id+privateKey.generatePublicKey().encoded)
    private val data="{\"module\":\"gamepad\"}".toByteArray()
    private fun sign(bytes:ByteArray)=Ed25519Signer().run{init(true,privateKey);update(bytes,0,bytes.size);generateSignature()}
    private fun signature():ByteArray {
        val digest=Blake2bDigest(512);digest.update(data,0,data.size);val hash=ByteArray(64);digest.doFinal(hash,0)
        val sig=sign(hash);val comment="timestamp:1\tfile:latest.json"
        return "untrusted comment: test\n${encoder.encodeToString(byteArrayOf(69,68)+id+sig)}\ntrusted comment: $comment\n${encoder.encodeToString(sign(sig+comment.toByteArray()))}\n".toByteArray()
    }
    @Test fun verifies_both_hashed_and_global_signatures(){ModuleSignature.verify(data,signature(),publicKey)}
    @Test fun rejects_changed_payload_and_trusted_comment(){
        assertTrue(runCatching{ModuleSignature.verify(data+1,signature(),publicKey)}.isFailure)
        assertTrue(runCatching{ModuleSignature.verify(data,signature().toString(Charsets.UTF_8).replace("timestamp:1","timestamp:2").toByteArray(),publicKey)}.isFailure)
    }
    @Test fun rejects_wrong_key_legacy_and_oversized_input(){
        assertTrue(runCatching{ModuleSignature.verify(data,signature())}.isFailure)
        val lines=signature().toString(Charsets.UTF_8).lines().toMutableList();val sig=Base64.getDecoder().decode(lines[1]);sig[1]=100;lines[1]=encoder.encodeToString(sig)
        assertTrue(runCatching{ModuleSignature.verify(data,lines.joinToString("\n").toByteArray(),publicKey)}.isFailure)
        assertTrue(runCatching{ModuleSignature.verify(ByteArray(8193),signature(),publicKey)}.isFailure)
    }
}
