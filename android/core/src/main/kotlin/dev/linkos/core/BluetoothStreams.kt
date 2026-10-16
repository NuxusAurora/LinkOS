package dev.linkos.core

import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction
import java.security.SecureRandom
import javax.net.ssl.SSLEngine
import javax.net.ssl.SSLEngineResult

/** RFC6455 on the already pinned TLS connection. HTTP is deliberately absent on RFCOMM. */
object BluetoothFrames {
    data class Frame(val opcode: Int, val bytes: ByteArray)
    const val BINARY_LIMIT = 65576
    fun read(input: InputStream): Frame {
        val first = input.read(); if (first < 0) throw EOFException()
        require(first and 0xf0 == 0x80) { "不支持分片或扩展帧" }
        val opcode = first and 15
        require(opcode in listOf(1, 2, 8, 9, 10))
        val second = input.read(); require(second >= 0 && second and 128 == 0) { "服务器帧不应带掩码" }
        var length = (second and 127).toLong()
        if (length == 126L) { length = readNumber(input, 2); require(length >= 126) }
        else if (length == 127L) { length = readNumber(input, 8); require(length >= 65536) }
        val limit = when (opcode) { 1 -> 4096; 2 -> BINARY_LIMIT; else -> 125 }
        require(length in 0..limit.toLong()) { "蓝牙帧超过限制" }
        val bytes = ByteArray(length.toInt()); input.readFully(bytes)
        if (opcode == 8) require(bytes.size != 1)
        return Frame(opcode, bytes)
    }
    fun text(bytes: ByteArray): String = Charsets.UTF_8.newDecoder()
        .onMalformedInput(CodingErrorAction.REPORT).onUnmappableCharacter(CodingErrorAction.REPORT)
        .decode(ByteBuffer.wrap(bytes)).toString()
    fun write(output: OutputStream, frame: Frame, random: SecureRandom = SecureRandom()) {
        val limit = when(frame.opcode) {1 -> SessionTextLimits.LISTING_BYTES; 2 -> BINARY_LIMIT; 8,9,10 -> 125; else -> error("无效帧")}
        require(frame.bytes.size <= limit)
        if(frame.opcode==1)SessionTextLimits.outgoing(text(frame.bytes))
        output.write(128 or frame.opcode)
        when {
            frame.bytes.size < 126 -> output.write(128 or frame.bytes.size)
            frame.bytes.size < 65536 -> {output.write(128 or 126); number(output,frame.bytes.size.toLong(),2)}
            else -> {output.write(128 or 127); number(output,frame.bytes.size.toLong(),8)}
        }
        val mask = ByteArray(4).also(random::nextBytes); output.write(mask)
        output.write(ByteArray(frame.bytes.size) { (frame.bytes[it].toInt() xor mask[it % 4].toInt()).toByte() })
        output.flush()
    }
    private fun number(output: OutputStream, value: Long, count: Int) {for (i in count-1 downTo 0) output.write((value ushr (i*8)).toInt() and 255)}
    private fun readNumber(input: InputStream, count: Int): Long {
        var value=0L
        repeat(count) {val byte=input.read();require(byte>=0 && !(it==0 && count==8 && byte>=128));value=(value shl 8) or byte.toLong()}
        return value
    }
}

private fun InputStream.readFully(bytes: ByteArray) {
    var offset=0
    while(offset<bytes.size) {val count=read(bytes,offset,bytes.size-offset);if(count<0)throw EOFException();if(count>0)offset+=count}
}

/** Bounded TLS record adapter, independent of Android, Bluetooth and UI. Socket close interrupts IO. */
class BluetoothTlsStream(private val engine: SSLEngine, private val source: InputStream, private val sink: OutputStream) {
    private val engineLock=Any()
    private val writeLock=Any()
    private var encrypted=ByteBuffer.allocate(36864)
    private var plain=ByteBuffer.allocate(32768).apply {limit(0)}
    init {encrypted.limit(0)}
    private fun tasks() {while(true) {val task=engine.delegatedTask?:break;task.run()}}
    private fun record() {
        encrypted.compact()
        val header=ByteArray(5); source.readFully(header)
        val length=((header[3].toInt() and 255) shl 8) or (header[4].toInt() and 255)
        require(length in 1..18432 && encrypted.remaining()>=length+5) {"TLS 记录超过限制"}
        encrypted.put(header);val bytes=ByteArray(length);source.readFully(bytes);encrypted.put(bytes);encrypted.flip()
    }
    fun handshake() {
        engine.beginHandshake()
        var steps=0
        while(true) {
            require(++steps<=512) {"TLS 握手超过限制"}
            when(engine.handshakeStatus) {
                SSLEngineResult.HandshakeStatus.NEED_TASK -> tasks()
                SSLEngineResult.HandshakeStatus.NEED_WRAP -> wrap(ByteBuffer.allocate(0))
                SSLEngineResult.HandshakeStatus.NEED_UNWRAP -> {if(!encrypted.hasRemaining())record();val result=unwrap();if(result.status==SSLEngineResult.Status.BUFFER_UNDERFLOW)record()}
                SSLEngineResult.HandshakeStatus.NEED_UNWRAP_AGAIN -> unwrap()
                SSLEngineResult.HandshakeStatus.FINISHED,SSLEngineResult.HandshakeStatus.NOT_HANDSHAKING -> return
                else -> error("未知 TLS 状态")
            }
        }
    }
    private fun unwrap():SSLEngineResult {
        plain.compact()
        val result=synchronized(engineLock) {engine.unwrap(encrypted,plain)}
        plain.flip()
        require(result.status!=SSLEngineResult.Status.BUFFER_OVERFLOW) {"TLS 明文超过限制"}
        if(result.status==SSLEngineResult.Status.CLOSED)throw EOFException("TLS 已关闭")
        return result
    }
    private fun wrap(bytes:ByteBuffer) = synchronized(writeLock) {
        do {
            val packet=ByteBuffer.allocate(18437)
            val result=synchronized(engineLock) {engine.wrap(bytes,packet)}
            require(result.status==SSLEngineResult.Status.OK) {"TLS 发送失败"}
            packet.flip();sink.write(packet.array(),0,packet.remaining());sink.flush()
            if(result.handshakeStatus==SSLEngineResult.HandshakeStatus.NEED_TASK)synchronized(engineLock){tasks()}
            require(result.bytesConsumed()>0 || result.bytesProduced()>0 || !bytes.hasRemaining()) {"TLS 发送停滞"}
        } while(bytes.hasRemaining())
    }
    val input:InputStream=object:InputStream() {
        override fun read():Int {val one=ByteArray(1);return if(read(one,0,1)<0)-1 else one[0].toInt() and 255}
        override fun read(bytes:ByteArray,offset:Int,length:Int):Int {
            if(length==0)return 0
            while(!plain.hasRemaining()) {
                if(!encrypted.hasRemaining())record()
                val result=unwrap()
                if(result.handshakeStatus==SSLEngineResult.HandshakeStatus.NEED_TASK)synchronized(engineLock){tasks()}
                if(result.handshakeStatus==SSLEngineResult.HandshakeStatus.NEED_WRAP)wrap(ByteBuffer.allocate(0))
                if(result.status==SSLEngineResult.Status.BUFFER_UNDERFLOW)record()
            }
            val count=minOf(length,plain.remaining());plain.get(bytes,offset,count);return count
        }
    }
    val output:OutputStream=object:OutputStream() {
        override fun write(value:Int) {write(byteArrayOf(value.toByte()))}
        override fun write(bytes:ByteArray,offset:Int,length:Int) {wrap(ByteBuffer.wrap(bytes,offset,length))}
    }
}
