package dev.linkos.core

import java.nio.ByteBuffer
import java.nio.charset.CodingErrorAction

data class DiscoveryPacket(val id: String, val name: String, val windowsVersion: Int) {
    companion object {
        const val COMPANY_ID = 0xffff // Internal testing only. Not a production allocation.
        val PREFIX = byteArrayOf(0x4c, 0x4b, 1)

        fun decode(bytes: ByteArray): DiscoveryPacket? {
            if (bytes.size !in 13..24 || !bytes.copyOfRange(0, 3).contentEquals(PREFIX)) return null
            val os = bytes[3].toInt() and 0xff
            if (os !in listOf(0, 10, 11)) return null
            val name = runCatching {
                Charsets.UTF_8.newDecoder().onMalformedInput(CodingErrorAction.REPORT)
                    .onUnmappableCharacter(CodingErrorAction.REPORT)
                    .decode(ByteBuffer.wrap(bytes, 12, bytes.size - 12)).toString()
            }.getOrNull() ?: return null
            if (name.isBlank() || name.any { it.isISOControl() }) return null
            val id = bytes.copyOfRange(4, 12).joinToString("") { "%02x".format(it.toInt() and 0xff) }
            return DiscoveryPacket(id, name, os)
        }
    }
}
