package dev.linkos.core

import com.google.gson.JsonParser

/** Only phone directory responses need a larger outbound envelope; authentication stays 4 KiB. */
object SessionTextLimits {
    const val CONTROL_BYTES = 4096
    const val LISTING_BYTES = 65536

    fun outgoing(text:String):ByteArray {
        val bytes=text.toByteArray(Charsets.UTF_8)
        if(bytes.size<=CONTROL_BYTES)return bytes
        require(bytes.size<=LISTING_BYTES) {"目录响应超过限制"}
        val message=JsonParser.parseString(text).asJsonObject
        require(message["v"]?.asInt==1 && message["type"]?.asString=="peripheral_listing") {"会话控制消息超过限制"}
        require(PeripheralProtocol.validId(message["id"]?.asString?:"") && message["entries"].isJsonArray)
        require(message["entries"].asJsonArray.size()<=50 && message["entries"].toString().toByteArray(Charsets.UTF_8).size<=60000)
        return bytes
    }
}
