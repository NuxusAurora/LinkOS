package dev.linkos.core

/** Bounded binary frame on relay-only authenticated links. */
internal data class MeshRelayFrame(
    val source: String, val destination: String, val id: String, val hops: Int, val payload: ByteArray
) {
    fun encode(): ByteArray =
        (if (groupData) GROUP_MAGIC else MAGIC) + byteArrayOf(hops.toByte()) + (source + destination + id).toByteArray(Charsets.US_ASCII) + payload

    val groupData get() = payload.firstOrNull()?.toInt() in 21..24
    companion object {
        private val GROUP_MAGIC = "LMG2".toByteArray(Charsets.US_ASCII)
        private val MAGIC = "LMR1".toByteArray(Charsets.US_ASCII)
        private const val HEADER = 4 + 1 + 64 + 64 + 32
        private const val MAX_PAYLOAD = 4400
        private val messageId = Regex("[0-9a-f]{32}")

        fun read(bytes: ByteArray): MeshRelayFrame? {
            if (bytes.size <= HEADER) return null
            val group = bytes[HEADER].toInt() in 21..24 && bytes.copyOfRange(0,4).contentEquals(GROUP_MAGIC)
            if (bytes.size > HEADER + (if(group) 33_000 else MAX_PAYLOAD) ||
                !group && !bytes.copyOfRange(0,4).contentEquals(MAGIC)) return null
            if (!group && bytes[HEADER].toInt() in 21..24) return null
            val hops = bytes[4].toInt()
            if (hops !in 1..8) return null
            val source = bytes.copyOfRange(5, 69).toString(Charsets.US_ASCII)
            val destination = bytes.copyOfRange(69, 133).toString(Charsets.US_ASCII)
            val id = bytes.copyOfRange(133, HEADER).toString(Charsets.US_ASCII)
            if (!PairingProtocol.validId(source) || !PairingProtocol.validId(destination) ||
                source == destination || !messageId.matches(id)) return null
            return MeshRelayFrame(source, destination, id, hops, bytes.copyOfRange(HEADER, bytes.size))
        }
    }
}
