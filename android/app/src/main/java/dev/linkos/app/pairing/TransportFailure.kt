package dev.linkos.app.pairing

import dev.linkos.core.SessionAuthenticationException
import dev.linkos.core.SessionProtocolException
import dev.linkos.core.TransportUnavailableException
import java.io.IOException
import java.net.ProtocolException
import java.nio.charset.CharacterCodingException
import java.security.GeneralSecurityException
import javax.net.ssl.SSLException

internal fun transportFailure(error: Throwable): Exception {
    val causes = generateSequence(error) { it.cause }.take(16).toList()
    if (causes.any { it is SSLException || it is GeneralSecurityException || it is SessionAuthenticationException }) {
        return SessionAuthenticationException("电脑身份或 TLS 校验失败，请检查绑定", error)
    }
    if (causes.any { it is ProtocolException || it is CharacterCodingException || it is SessionProtocolException }) {
        return SessionProtocolException("会话协议不匹配或消息无效", error)
    }
    return if (error is IOException || error is SecurityException) TransportUnavailableException("通道不可用，请检查服务、蓝牙和附近设备权限", error)
        else (error as? Exception ?: Exception(error))
}
