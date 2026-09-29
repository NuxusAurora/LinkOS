package dev.linkos.app.pairing

import dev.linkos.core.SessionAuthenticationException
import dev.linkos.core.SessionProtocolException
import dev.linkos.core.TransportUnavailableException
import org.junit.Assert.*
import org.junit.Test
import java.io.IOException
import java.net.ProtocolException
import java.nio.charset.MalformedInputException
import javax.net.ssl.SSLHandshakeException

class TransportFailureDeviceTest {
    @Test fun networkFailureAllowsFallback() {
        assertTrue(transportFailure(IOException("socket closed")) is TransportUnavailableException)
    }
    @Test fun wrappedCertificateFailureIsTerminal() {
        assertTrue(transportFailure(IOException("connect", SSLHandshakeException("pin"))) is SessionAuthenticationException)
    }
    @Test fun protocolAndInvalidUtf8AreTerminal() {
        assertTrue(transportFailure(ProtocolException("invalid frame")) is SessionProtocolException)
        assertTrue(transportFailure(MalformedInputException(1)) is SessionProtocolException)
        assertTrue(transportFailure(IOException("frame", ProtocolException("invalid frame"))) is SessionProtocolException)
    }
}
