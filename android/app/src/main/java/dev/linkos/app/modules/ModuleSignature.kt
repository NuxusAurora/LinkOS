package dev.linkos.app.modules

import org.bouncycastle.crypto.digests.Blake2bDigest
import org.bouncycastle.crypto.params.Ed25519PublicKeyParameters
import org.bouncycastle.crypto.signers.Ed25519Signer
import java.util.Base64

/** The same pinned update key used by the desktop; verifies both Minisign signatures. */
internal object ModuleSignature {
    const val PUBLIC_KEY="RWQTPrWAKGP3E8LxV/J/WcmV4nuhbJe8TsWTDzdEKIUvlMQUSDIkPFJJ"
    fun verify(data:ByteArray,signature:ByteArray,key:String=PUBLIC_KEY) {
        require(data.size in 1..8192 && signature.size in 1..2048){"组件签名无效"}
        val lines=signature.toString(Charsets.UTF_8).trimEnd('\n','\r').lines()
        require(lines.size==4 && lines[0].startsWith("untrusted comment: ") && lines[2].startsWith("trusted comment: ")){"组件签名无效"}
        val decoder=Base64.getDecoder();val pk=decoder.decode(key);val sig=decoder.decode(lines[1]);val global=decoder.decode(lines[3])
        require(pk.size==42 && pk[0]==69.toByte() && pk[1]==100.toByte() && sig.size==74 && global.size==64){"组件签名无效"}
        require(sig[0]==69.toByte() && sig[1]==68.toByte() && pk.copyOfRange(2,10).contentEquals(sig.copyOfRange(2,10))){"组件签名密钥不匹配"}
        val publicKey=Ed25519PublicKeyParameters(pk,10)
        fun check(bytes:ByteArray,value:ByteArray) {
            val verifier=Ed25519Signer();verifier.init(false,publicKey);verifier.update(bytes,0,bytes.size)
            require(verifier.verifySignature(value)){"组件签名校验失败"}
        }
        val digest=Blake2bDigest(512);digest.update(data,0,data.size);val hash=ByteArray(64);digest.doFinal(hash,0)
        check(hash,sig.copyOfRange(10,74))
        check(sig.copyOfRange(10,74)+lines[2].removePrefix("trusted comment: ").toByteArray(Charsets.UTF_8),global)
    }
}
