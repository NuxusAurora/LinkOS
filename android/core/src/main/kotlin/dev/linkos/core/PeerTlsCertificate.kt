package dev.linkos.core

import org.bouncycastle.asn1.*
import org.bouncycastle.asn1.x500.X500Name
import org.bouncycastle.asn1.x509.*
import org.bouncycastle.asn1.x9.X9ObjectIdentifiers
import java.math.BigInteger
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.util.Date

/** Builds a short-lived IP SAN certificate by signing in the existing non-exportable identity. */
object PeerTlsCertificate {
    fun create(identity:PhoneIdentity,publicKey:ByteArray,hosts:List<String>,now:Long=System.currentTimeMillis()):X509Certificate {
        require(hosts.isNotEmpty())
        return issue(identity,publicKey,publicKey,hosts,false,now)
    }
    /** TLS uses an in-memory key; the persistent Keystore identity signs both certificates. */
    fun chain(identity:PhoneIdentity,publicKey:ByteArray,tlsPublicKey:ByteArray,hosts:List<String>,now:Long=System.currentTimeMillis()):Array<X509Certificate> {
        PairingProtocol.publicKey(PairingProtocol.b64(publicKey));PairingProtocol.publicKey(PairingProtocol.b64(tlsPublicKey))
        val root=issue(identity,publicKey,publicKey,emptyList(),true,now)
        val leaf=issue(identity,publicKey,tlsPublicKey,hosts,false,now)
        return arrayOf(leaf,root)
    }
    /** Fixed identity anchor, not system CA trust. No additional intermediate or omitted root. */
    fun identity(chain:List<X509Certificate>,expected:String):ByteArray {
        require(chain.size==2)
        val leaf=chain[0];val root=chain[1]
        val key=root.publicKey.encoded
        require(PairingProtocol.fingerprint(key)==expected)
        PairingProtocol.publicKey(PairingProtocol.b64(key));PairingProtocol.publicKey(PairingProtocol.b64(leaf.publicKey.encoded))
        root.checkValidity();leaf.checkValidity()
        require(root.subjectX500Principal==root.issuerX500Principal && leaf.issuerX500Principal==root.subjectX500Principal)
        require(root.basicConstraints==0 && leaf.basicConstraints<0)
        require(root.keyUsage?.getOrNull(5)==true && leaf.keyUsage?.getOrNull(0)==true)
        require(root.sigAlgOID=="1.2.840.10045.4.3.2" && leaf.sigAlgOID=="1.2.840.10045.4.3.2")
        root.verify(root.publicKey);leaf.verify(root.publicKey)
        return key.copyOf()
    }
    private fun issue(identity:PhoneIdentity,issuerKey:ByteArray,subjectKey:ByteArray,hosts:List<String>,ca:Boolean,now:Long):X509Certificate {
        require(if (ca) hosts.isEmpty() else hosts.size <= 16)
        val algorithm=AlgorithmIdentifier(X9ObjectIdentifiers.ecdsa_with_SHA256)
        val names=hosts.distinct().map {host->
            PairingProtocol.validateEndpoint("wss://$host:53317/linkos")
            GeneralName(GeneralName.iPAddress,host)
        }
        val extensions=ExtensionsGenerator().apply {
            if(names.isNotEmpty())addExtension(Extension.subjectAlternativeName,false,GeneralNames(names.toTypedArray()))
            addExtension(Extension.basicConstraints,true,if(ca)BasicConstraints(0) else BasicConstraints(false))
            addExtension(Extension.keyUsage,true,KeyUsage(if(ca)KeyUsage.digitalSignature or KeyUsage.keyCertSign else KeyUsage.digitalSignature))
        }
        val tbs=V3TBSCertificateGenerator().apply {
            setSerialNumber(ASN1Integer(BigInteger(1,PairingProtocol.decode(PeerPairingTicket.nonce()).take(16).toByteArray())))
            setSignature(algorithm);setIssuer(X500Name("CN=LinkOS Identity"));setSubject(X500Name(if(ca || subjectKey.contentEquals(issuerKey))"CN=LinkOS Identity" else "CN=LinkOS Session"))
            setStartDate(Time(Date(now-300_000)));setEndDate(Time(Date(now+86_400_000)))
            setSubjectPublicKeyInfo(SubjectPublicKeyInfo.getInstance(subjectKey));setExtensions(extensions.generate())
        }.generateTBSCertificate()
        val encoded=DERSequence(arrayOf<ASN1Encodable>(tbs,algorithm,DERBitString(identity.sign(tbs.encoded)))).encoded
        return (CertificateFactory.getInstance("X.509").generateCertificate(encoded.inputStream()) as X509Certificate).also {it.verify(PairingProtocol.publicKey(PairingProtocol.b64(issuerKey)))}
    }
}
