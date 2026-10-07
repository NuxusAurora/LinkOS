package dev.linkos.core

import com.google.gson.Strictness
import com.google.gson.stream.JsonReader
import com.google.gson.stream.JsonToken
import java.io.StringReader
import java.nio.ByteBuffer

/** Independent AVC contract. The caller supplies an already authenticated transport handle. */
data class ScreenMediaControl(
    val type: String, val id: String, val binding: String, val codec: String = "avc-annexb",
    val maxAu: Int = 0, val maxChunk: Int = 0, val longEdge: Int = 0,
    val shortEdge: Int = 0, val maxFps: Int = 0, val generation: Int = 0,
    val width: Int = 0, val height: Int = 0, val rotation: Int = 0,
    val sps: String = "", val pps: String = "", val maxBFrames: Int = 0, val queueMs:Int=0,
)
data class ScreenMediaPacket(
    val id: String, val binding: String, val generation: Int, val sequence: Int,
    val timeUs: Long, val key: Boolean, val total: Int, val offset: Int, val payload: ByteArray,
)
data class ScreenMediaUnit(val generation: Int, val sequence: Int, val timeUs: Long, val key: Boolean, val data: ByteArray)

object ScreenMediaProtocol {
    const val HEADER = 64
    const val MAX_AU = 2_097_152
    const val MAX_CHUNK = 60_000
    const val TIMEOUT_MS = 500L
    const val MAX_TIME_US = 9_007_199_254_740_991L
    private val ids = Regex("[0-9a-f]{32}")
    private val integers = Regex("0|[1-9][0-9]*")
    private val base = setOf("v", "type", "id", "binding")
    private val limits = setOf("codec", "max_au", "max_chunk", "long_edge", "short_edge", "max_fps")
    private val config = setOf("codec", "generation", "width", "height", "rotation", "sps", "pps", "max_b_frames")
    private val strings = setOf("type", "id", "binding", "codec", "sps", "pps")

    fun parse(text: String): ScreenMediaControl {
        require(text.toByteArray(Charsets.UTF_8).size <= 24_576)
        val fields = mutableMapOf<String, String>()
        JsonReader(StringReader(text)).use { r ->
            r.strictness = Strictness.STRICT
            r.beginObject()
            while (r.hasNext()) {
                val name = r.nextName()
                require(name in base + limits + config + setOf("queue_ms") && name !in fields)
                require(r.peek() == if (name in strings) JsonToken.STRING else JsonToken.NUMBER)
                val value = r.nextString()
                if (name !in strings) require(integers.matches(value) && value.toIntOrNull() != null)
                fields[name] = value
            }
            r.endObject()
            require(r.peek() == JsonToken.END_DOCUMENT)
        }
        val type = fields.getValue("type")
        val keys = base + when (type) {
            "video_offer", "video_accept" -> limits
            "video_config" -> config
            "video_stop", "video_keyframe" -> setOf("generation")
            "video_feedback" -> setOf("generation","queue_ms")
            else -> error("Unknown video control")
        }
        require(fields.keys == keys && fields["v"] == "1")
        fun n(k: String) = fields[k]?.toInt() ?: 0
        return ScreenMediaControl(type, fields.getValue("id"), fields.getValue("binding"),
            fields["codec"] ?: "avc-annexb", n("max_au"), n("max_chunk"), n("long_edge"),
            n("short_edge"), n("max_fps"), n("generation"), n("width"), n("height"), n("rotation"),
            fields["sps"] ?: "", fields["pps"] ?: "", n("max_b_frames"),n("queue_ms")).also { validate(it) }
    }

    fun validate(c: ScreenMediaControl) {
        require(ids.matches(c.id) && ids.matches(c.binding) && c.codec == "avc-annexb")
        when (c.type) {
            "video_offer", "video_accept" -> require(c.maxAu in 1..MAX_AU && c.maxChunk in 1..MAX_CHUNK &&
                c.maxChunk <= c.maxAu && c.longEdge in 16..1920 && c.shortEdge in 16..1080 &&
                c.shortEdge <= c.longEdge && c.maxFps in 1..60)
            "video_config" -> {
                require(c.generation > 0 && c.width in 16..1920 && c.height in 16..1920 &&
                    minOf(c.width, c.height) <= 1080 && c.rotation in setOf(0, 90, 180, 270) && c.maxBFrames == 0)
                require(nals(hex(c.sps)).let { it == listOf(7) } && hex(c.sps).size >= 8)
                require(nals(hex(c.pps)) == listOf(8) && hex(c.pps).size >= 6)
            }
            "video_stop", "video_keyframe" -> require(c.generation > 0)
            "video_feedback" -> require(c.generation>0 && c.queueMs in 0..15000)
            else -> error("Unknown video control")
        }
    }

    fun negotiate(offer: ScreenMediaControl, accept: ScreenMediaControl): ScreenMediaControl {
        validate(offer); validate(accept)
        require(offer.type == "video_offer" && accept.type == "video_accept" &&
            offer.id == accept.id && offer.binding == accept.binding && offer.codec == accept.codec)
        require(accept.maxAu <= offer.maxAu && accept.maxChunk <= offer.maxChunk &&
            accept.longEdge <= offer.longEdge && accept.shortEdge <= offer.shortEdge && accept.maxFps <= offer.maxFps)
        return accept
    }

    fun hex(value: String): ByteArray {
        require(value.length in 2..8192 && value.length % 2 == 0 && value.all { it in "0123456789abcdef" })
        return value.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
    }

    // Validate Annex B framing, not entropy-coded slices. Decoder validation remains mandatory.
    fun nals(data: ByteArray): List<Int> {
        require(data.size in 5..MAX_AU)
        val starts = mutableListOf<Pair<Int, Int>>()
        var i = 0
        while (i + 3 <= data.size) {
            val size = if (data[i] == 0.toByte() && data[i + 1] == 0.toByte()) {
                if (data[i + 2] == 1.toByte()) 3
                else if (i + 4 <= data.size && data[i + 2] == 0.toByte() && data[i + 3] == 1.toByte()) 4 else 0
            } else 0
            if (size > 0) {
                starts += i to (i + size); require(starts.size <= 256); i += size
            } else i++
        }
        require(starts.isNotEmpty() && starts.first().first == 0)
        return starts.mapIndexed { index, (_, start) ->
            val end = starts.getOrNull(index + 1)?.first ?: data.size
            require(end > start && data[start].toInt() and 128 == 0)
            (data[start].toInt() and 31).also { require(it in 1..23) }
        }
    }

    fun packet(bytes: ByteArray, selected: ScreenMediaControl): ScreenMediaPacket {
        validate(selected); require(selected.type == "video_accept")
        require(bytes.size in (HEADER + 1)..(HEADER + selected.maxChunk))
        val b = ByteBuffer.wrap(bytes)
        require(b.int == 0x4c505356 && b.get() == 1.toByte() && b.get() == 1.toByte())
        val flags = b.get().toInt(); require(flags in 0..1 && b.get() == 0.toByte())
        fun id() = ByteArray(16).also { b.get(it) }.joinToString("") { "%02x".format(it) }
        val binding = id(); val id = id(); val generation = b.int; val sequence = b.int
        val time = b.long; val total = b.int; val offset = b.int
        require(binding == selected.binding && id == selected.id && generation > 0 && sequence >= 0 &&
            time in 0..MAX_TIME_US && total in 1..selected.maxAu && offset in 0 until total)
        require(bytes.size - HEADER == minOf(selected.maxChunk, total - offset))
        return ScreenMediaPacket(id, binding, generation, sequence, time, flags == 1, total, offset, bytes.copyOfRange(HEADER, bytes.size))
    }

    fun encodePacket(selected: ScreenMediaControl, p: ScreenMediaPacket): ByteArray {
        validate(selected); require(selected.type == "video_accept" && p.payload.size in 1..selected.maxChunk)
        val bytes = ByteBuffer.allocate(HEADER + p.payload.size).apply {
            putInt(0x4c505356); put(1); put(1); put(if (p.key) 1 else 0); put(0)
            put(hex(p.binding)); put(hex(p.id)); putInt(p.generation); putInt(p.sequence)
            putLong(p.timeUs); putInt(p.total); putInt(p.offset); put(p.payload)
        }.array()
        packet(bytes, selected)
        return bytes
    }
}

/** Single-owner receiver; no sockets, UI, clocks or decoder resources are acquired here. */
class ScreenMediaAssembler(private val transport: String, private val selected: ScreenMediaControl) {
    init { require(transport.isNotEmpty()); ScreenMediaProtocol.validate(selected); require(selected.type == "video_accept") }
    private var generation = 0
    private var sequence = 0L
    private var lastTime = -1L
    private var firstKey = true
    private var failed = true
    private var pending: ScreenMediaPacket? = null
    private var data: ByteArray? = null
    private var filled = 0
    private var started = 0L
    val bufferedBytes get() = data?.size ?: 0

    private fun clear() { pending = null; data = null; filled = 0 }
    fun close() { clear(); failed = true }
    private fun checkTransport(handle: String) { require(handle == transport) }
    fun configure(handle: String, c: ScreenMediaControl) {
        checkTransport(handle)
        try {
            ScreenMediaProtocol.validate(c)
            require(c.type == "video_config" && c.id == selected.id && c.binding == selected.binding &&
                c.generation.toLong() == generation.toLong() + 1 &&
                maxOf(c.width, c.height) <= selected.longEdge && minOf(c.width, c.height) <= selected.shortEdge)
            clear(); generation = c.generation; sequence = 0; lastTime = -1; firstKey = true; failed = false
        } catch (e: Exception) { close(); throw e }
    }
    fun expire(nowMs: Long): Boolean {
        require(nowMs >= 0)
        if (pending != null && (nowMs < started || nowMs - started >= ScreenMediaProtocol.TIMEOUT_MS)) { close(); return true }
        return false
    }
    fun accept(handle: String, bytes: ByteArray, nowMs: Long): ScreenMediaUnit? {
        checkTransport(handle)
        try {
            require(nowMs >= 0 && !expire(nowMs) && !failed)
            val p = ScreenMediaProtocol.packet(bytes, selected)
            require(p.generation == generation && p.sequence.toLong() == sequence && p.timeUs > lastTime)
            val old = pending
            if (old == null) {
                require(p.offset == 0 && (!firstKey || p.key))
                pending = p.copy(payload = byteArrayOf()); data = ByteArray(p.total); started = nowMs
            } else require(p.generation == old.generation && p.sequence == old.sequence && p.timeUs == old.timeUs &&
                p.key == old.key && p.total == old.total)
            require(p.offset == filled)
            p.payload.copyInto(data!!, filled); filled += p.payload.size
            if (filled < p.total) return null
            val result = data!!
            val nals = ScreenMediaProtocol.nals(result)
            require(nals.all { it in setOf(1, 5, 6, 9, 12) } && nals.any { it == 1 || it == 5 } &&
                p.key == (5 in nals) && !(1 in nals && 5 in nals))
            clear(); lastTime = p.timeUs; sequence++; firstKey = false
            return ScreenMediaUnit(generation, p.sequence, p.timeUs, p.key, result)
        } catch (e: Exception) { close(); throw e }
    }
}
