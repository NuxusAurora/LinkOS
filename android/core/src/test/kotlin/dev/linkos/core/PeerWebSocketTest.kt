package dev.linkos.core

import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayOutputStream

class PeerWebSocketTest {
    @Test fun boundedHandshakeNegotiatesOnlyPeerFeatures() {
        val request="GET /linkos HTTP/1.1\r\nHost: 127.0.0.1:53317\r\nUpgrade: websocket\r\nConnection: keep-alive, Upgrade\r\nSec-WebSocket-Version: 13\r\nSec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==\r\nX-LinkOS-Android-Peer: 1\r\nX-LinkOS-Content: 1\r\n\r\n"
        val out=ByteArrayOutputStream();assertTrue(PeerWebSocket.upgrade(request.byteInputStream(),out).content)
        assertTrue(out.toString().contains("s3pPLMBiTxaQ9kYGzzhZRbK+xOo="));assertFalse(out.toString().contains("X-LinkOS-Mirror"))
        assertFalse(out.toString().contains("X-LinkOS-Peer-Notifications"))
        val withNotifications=request.replace("X-LinkOS-Content: 1\r\n","X-LinkOS-Content: 1\r\nX-LinkOS-Peer-Notifications: 1\r\n")
        val negotiated=ByteArrayOutputStream();assertTrue(PeerWebSocket.upgrade(withNotifications.byteInputStream(),negotiated).notifications)
        assertTrue(negotiated.toString().contains("X-LinkOS-Peer-Notifications: 1\r\n"))
        for(invalid in listOf(request.replace("/linkos ","/linkos/media "),request.replace("X-LinkOS-Android-Peer: 1\r\n",""),request.replace("Host:","Host: x\r\nHost:"),"x".repeat(8193))) {
            assertTrue(runCatching {PeerWebSocket.upgrade(invalid.byteInputStream(),ByteArrayOutputStream())}.isFailure)
        }
    }
    @Test fun maximumFileChunkAndPingAndInvalidFraming() {
        val bytes=ByteArray(TransferProtocol.HEADER+TransferProtocol.CHUNK){it.toByte()}
        val encoded=ByteArrayOutputStream();PeerWebSocket.write(encoded,PeerWebSocket.Frame(2,bytes))
        val frame=encoded.toByteArray();val masked=frame.copyOfRange(0,10)+byteArrayOf(1,2,3,4)+bytes.mapIndexed {i,b->(b.toInt() xor (i%4+1)).toByte()}.toByteArray()
        masked[1]=(masked[1].toInt() or 128).toByte()
        assertArrayEquals(bytes,PeerWebSocket.read(masked.inputStream()).bytes)
        val ping=byteArrayOf(0x89.toByte(),0x80.toByte(),0,0,0,0)
        assertEquals(9,PeerWebSocket.read(ping.inputStream()).opcode)
        for(invalid in listOf(byteArrayOf(0x81.toByte(),0),byteArrayOf(1,0x80.toByte()),byteArrayOf(0xC1.toByte(),0x80.toByte()),byteArrayOf(0x89.toByte(),0xFE.toByte(),0,126),byteArrayOf(0x81.toByte(),0xFE.toByte(),16,1))) {
            assertTrue(runCatching {PeerWebSocket.read(invalid.inputStream())}.isFailure)
        }
    }
}
