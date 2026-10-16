package dev.linkos.core

/** Control and directory pages share the current 4 KiB session boundary. */
object SessionTextLimits {
    const val CONTROL_BYTES = 4096
    const val LISTING_BYTES = CONTROL_BYTES
    fun outgoing(text:String):ByteArray = text.toByteArray(Charsets.UTF_8).also {
        require(it.size <= CONTROL_BYTES) {"会话控制消息超过限制"}
    }
}
