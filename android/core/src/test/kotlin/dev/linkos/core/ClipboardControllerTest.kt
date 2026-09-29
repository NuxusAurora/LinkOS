package dev.linkos.core

import com.google.gson.JsonParser
import kotlinx.coroutines.test.runTest
import org.junit.Assert.*
import org.junit.Test

class ClipboardControllerTest {
    private class Socket:SecureConnection {
        val sent=mutableListOf<String>()
        override val serverPublicKey=byteArrayOf()
        override suspend fun receive()=error("unused")
        override fun send(text:String){sent+=text}
        override fun close(){}
    }
    private val target=PairingTarget("PC","a".repeat(64),"wss://127.0.0.1:53317/linkos")
    private fun mode(on:Boolean)=SessionFrame.Text(ClipboardProtocol.encode(ClipboardControl(type="clipboard_mode",enabled=if(on)"on" else "off")))
    @Test fun sharedContract() {
        val vectors=JsonParser.parseString(javaClass.classLoader!!.getResource("clipboard-v1.json")!!.readText()).asJsonObject["vectors"].asJsonObject
        vectors["valid"].asJsonArray.forEach {ClipboardProtocol.parse(it.asString)}
        vectors["invalid"].asJsonArray.forEach {assertTrue(it.asString,runCatching {ClipboardProtocol.parse(it.asString)}.isFailure)}
        assertTrue(ClipboardProtocol.validText("中".repeat(682)))
        assertFalse(ClipboardProtocol.validText("中".repeat(683)))
    }
    @Test fun negotiationDedupEchoAndDisable()=runTest {
        val writes=mutableListOf<String>()
        val c=ClipboardController(ClipboardPort {text,_->writes+=text})
        val s=Socket();c.connected(target,s);assertTrue(s.sent.isEmpty())
        c.frame(mode(true));assertEquals("off",ClipboardProtocol.parse(s.sent.last()).enabled)
        c.setEnabled(true);c.frame(mode(true));assertTrue(c.ready())
        val size=s.sent.size;c.frame(mode(true));assertEquals(size,s.sent.size)
        val text=ClipboardControl(type="clipboard",id="b".repeat(32),text="remote 文本",kind="text")
        val incoming=SessionFrame.Text(ClipboardProtocol.encode(text))
        c.frame(incoming);c.frame(incoming);assertEquals(listOf("remote 文本"),writes)
        assertFalse(c.capture("remote 文本"))
        assertTrue(c.capture("new 手机文本"))
        val event=ClipboardProtocol.parse(s.sent.last())
        c.frame(SessionFrame.Text(ClipboardProtocol.encode(ClipboardControl(type="clipboard_ack",id=event.id,status="applied"))))
        assertEquals("已同步到电脑",c.state.value.detail)
        c.setEnabled(false);c.frame(incoming);assertEquals(1,writes.size)
        assertEquals("disabled",ClipboardProtocol.parse(s.sent.last()).status)
        c.disconnected(s);assertFalse(c.capture("offline"))
    }
    @Test fun failureAndConflictingId()=runTest {
        val c=ClipboardController(ClipboardPort {_,_->error("busy")});val s=Socket()
        c.setEnabled(true);c.connected(target,s);c.frame(mode(true))
        c.frame(SessionFrame.Text(ClipboardProtocol.encode(ClipboardControl(type="clipboard",id="c".repeat(32),text="copy",kind="text"))))
        assertEquals("failed",ClipboardProtocol.parse(s.sent.last()).status)
        val ok=ClipboardController(ClipboardPort {_,_->});val other=Socket()
        ok.setEnabled(true);ok.connected(target,other);ok.frame(mode(true))
        ok.frame(SessionFrame.Text(ClipboardProtocol.encode(ClipboardControl(type="clipboard",id="c".repeat(32),text="copy",kind="text"))))
        assertTrue(runCatching {ok.frame(SessionFrame.Text(ClipboardProtocol.encode(ClipboardControl(type="clipboard",id="c".repeat(32),text="different",kind="text"))))}.isFailure)
        val fresh=Socket();ok.connected(target,fresh);ok.disconnected(other);assertTrue(ok.state.value.connected)
    }
    @Test fun otpGatesAndSensitivity()=runTest {
        val writes=mutableListOf<Pair<String,Boolean>>();val c=ClipboardController(ClipboardPort {text,sensitive->writes+=text to sensitive});val s=Socket()
        assertFalse(c.otp("验证码 654321"));c.setEnabled(true);c.connected(target,s);assertFalse(c.otp("验证码 654321"))
        c.frame(mode(true));assertTrue(c.otp("验证码 654321，5分钟内有效。"));assertEquals(listOf("654321" to true),writes)
        assertEquals("otp",ClipboardProtocol.parse(s.sent.last()).kind)
        assertFalse(c.otp("验证码 654321"));assertFalse(c.otp("余额 123456"));assertFalse(c.otp("验证码 1234，旧码 5678"))
    }
    @Test fun otpExtractionIsConservative() {
        assertEquals("012345",OtpExtractor.extract("【账户】验证码：012345，请勿告知他人"))
        assertEquals("012345",OtpExtractor.extract("验证码012345请勿泄露"))
        assertEquals("654321",OtpExtractor.extract("654321是您的验证码"))
        assertEquals("4321",OtpExtractor.extract("Your verification code is 4321."))
        assertEquals("654321",OtpExtractor.extract("654321 is your security code"))
        assertNull(OtpExtractor.extract("联系电话 13800138000"))
        assertNull(OtpExtractor.extract("验证码 13800138000"))
        assertNull(OtpExtractor.extract("code abc1234def"))
        assertNull(OtpExtractor.extract("code é1234é"))
        assertNull(OtpExtractor.extract("验证码 1234 或 5678"))
        assertNull(OtpExtractor.extract("code "+"x".repeat(5000)))
    }
    @Test fun failedAckAndTimeoutAllowExplicitRecopy()=runTest {
        var time=1000L;val c=ClipboardController(ClipboardPort {_,_->},{time});val s=Socket()
        c.setEnabled(true);c.connected(target,s);c.frame(mode(true))
        assertTrue(c.capture("retry same text"))
        val id=ClipboardProtocol.parse(s.sent.last()).id
        c.frame(SessionFrame.Text(ClipboardProtocol.encode(ClipboardControl(type="clipboard_ack",id=id,status="failed"))))
        assertTrue(c.capture("retry same text"))
        time+=11000;c.expire();assertTrue(c.capture("retry same text"))
        // Alternating mode packets cannot reset the receive flood budget.
        repeat(19){c.frame(mode(it%2==0))}
        assertTrue(runCatching {c.frame(mode(true));c.frame(mode(false))}.isFailure)
    }
}
