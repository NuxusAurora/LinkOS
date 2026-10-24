package dev.linkos.app.pairing

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import dev.linkos.core.PhoneIdentity
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.PrivateKey
import java.security.Signature
import java.security.spec.ECGenParameterSpec

class PhoneKey(private val alias: String = "linkos.identity.v1") : PhoneIdentity {
    fun tls(hosts:List<String>,requireExisting:Boolean):javax.net.ssl.SSLContext {
        val public=publicKey(requireExisting)
        val sessionKey=KeyPairGenerator.getInstance("EC").apply {initialize(ECGenParameterSpec("secp256r1"))}.generateKeyPair()
        val certificates=dev.linkos.core.PeerTlsCertificate.chain(this,public,sessionKey.public.encoded,hosts)
        // BCJSSE's TLS 1.3 selector includes the named group; never select a different EC curve.
        fun compatible(type:String?)=type=="EC" || type=="EC/secp256r1"
        val manager=object:javax.net.ssl.X509ExtendedKeyManager() {
            override fun getClientAliases(keyType:String?,issuers:Array<out java.security.Principal>?)=null
            override fun chooseClientAlias(keyType:Array<out String>?,issuers:Array<out java.security.Principal>?,socket:java.net.Socket?)=null
            override fun getServerAliases(keyType:String?,issuers:Array<out java.security.Principal>?)=if(compatible(keyType))arrayOf(alias) else null
            override fun chooseServerAlias(keyType:String?,issuers:Array<out java.security.Principal>?,socket:java.net.Socket?)=if(compatible(keyType))alias else null
            override fun chooseEngineServerAlias(keyType:String?,issuers:Array<out java.security.Principal>?,engine:javax.net.ssl.SSLEngine?)=if(compatible(keyType))alias else null
            override fun getCertificateChain(selected:String?)=if(selected==alias)certificates.copyOf() else null
            override fun getPrivateKey(selected:String?)=if(selected==alias)sessionKey.private else null
        }
        val noClientCertificates=object:javax.net.ssl.X509TrustManager {
            override fun getAcceptedIssuers()=emptyArray<java.security.cert.X509Certificate>()
            override fun checkClientTrusted(chain:Array<out java.security.cert.X509Certificate>?,type:String?) {throw java.security.cert.CertificateException("客户端身份通过签名认证")}
            override fun checkServerTrusted(chain:Array<out java.security.cert.X509Certificate>?,type:String?) {throw java.security.cert.CertificateException("仅接收端上下文")}
        }
        // Scope the provider to this server, leaving all existing clients and global providers intact.
        return javax.net.ssl.SSLContext.getInstance("TLSv1.3",org.bouncycastle.jsse.provider.BouncyCastleJsseProvider(false))
            .apply {init(arrayOf(manager),arrayOf(noClientCertificates),java.security.SecureRandom())}
    }
    private fun store() = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    @Synchronized override fun publicKey(requireExisting: Boolean): ByteArray {
        val ks = store()
        if (!ks.containsAlias(alias)) {
            check(!requireExisting) { "手机私钥丢失，不能静默替换身份" }
            KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore").apply {
                initialize(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
                    .setAlgorithmParameterSpec(ECGenParameterSpec("secp256r1")).setDigests(KeyProperties.DIGEST_SHA256).build())
            }.generateKeyPair()
        }
        return store().getCertificate(alias).publicKey.encoded
    }
    override fun sign(bytes: ByteArray): ByteArray = Signature.getInstance("SHA256withECDSA").run {
        initSign(store().getKey(alias, null) as PrivateKey); update(bytes); sign()
    }
}
