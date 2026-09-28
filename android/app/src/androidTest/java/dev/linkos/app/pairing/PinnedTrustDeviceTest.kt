package dev.linkos.app.pairing

import androidx.test.ext.junit.runners.AndroidJUnit4
import java.lang.reflect.InvocationTargetException
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PinnedTrustDeviceTest {
    // Conscrypt invokes this overload reflectively with a null host for a hostless SSLEngine.
    private fun rejected(expectedHost:String,host:String?):Throwable {
        val method=PinnedTrust::class.java.getMethod("checkServerTrusted",Array<X509Certificate>::class.java,String::class.java,String::class.java)
        return try {
            method.invoke(PinnedTrust("a".repeat(64),expectedHost),emptyArray<X509Certificate>(),"ECDHE_ECDSA",host)
            error("An empty certificate chain must never be trusted")
        } catch(error:InvocationTargetException) {error.targetException}
    }
    @Test fun hostlessBluetoothStillValidatesCertificates() {
        val error=rejected("",null)
        assertTrue(error is CertificateException)
        assertEquals("需要固定身份的自签证书",error.message)
    }
    @Test fun wifiRequiresItsExactHost() {
        for(host in listOf(null,"","127.0.0.2")) {
            val error=rejected("127.0.0.1",host)
            assertTrue(error is CertificateException)
            assertEquals("连接地址发生变化",error.message)
        }
        assertEquals("需要固定身份的自签证书",rejected("127.0.0.1","127.0.0.1").message)
    }
}
