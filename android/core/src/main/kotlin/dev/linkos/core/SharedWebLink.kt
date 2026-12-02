package dev.linkos.core

import java.net.URI

/** Extracts HTTP(S) links from text supplied by the Android Sharesheet. */
object SharedWebLink {
    fun url(text:String):String? {
        val value=text.trim()
        if(!ChatProtocol.validText(value) || value.any {it.isWhitespace() || it.isISOControl() || it=='\\'} || Regex("%(00|0a|0d)",RegexOption.IGNORE_CASE).containsMatchIn(value))return null
        return runCatching {
            val uri=URI(value)
            if(uri.scheme !in setOf("http","https") || uri.host.isNullOrBlank() || uri.rawUserInfo!=null || uri.port !in -1..65535)return null
            value
        }.getOrNull()
    }
    // Browsers commonly share a title followed by a URL. Never pick one of several links.
    fun extract(text:String):String? {
        if(text.toByteArray().size>4096)return null
        url(text)?.let {return it}
        val lines=text.trim().lines().map {it.trim()}.filter {it.isNotEmpty()}
        if(lines.size!=2 || lines.first().contains(Regex("https?://",RegexOption.IGNORE_CASE)))return null
        return url(lines.last())
    }
}
