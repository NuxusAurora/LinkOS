package dev.linkos.core

import com.google.gson.Strictness
import com.google.gson.stream.*
import java.io.StringReader

data class AppUpdateOffer(val code:Long,val version:String,val size:Long,val sha:String){
    val url get()="https://space.nuxusaurora.com/updates/linkos/android/$code/LinkOS.apk"
    fun accepts(pkg:String,code:Long,version:String?,signers:Set<String>,installedCode:Long,installedSigners:Set<String>)=
        pkg=="dev.linkos.app" && code==this.code && version==this.version && code>installedCode && installedSigners.isNotEmpty() && signers==installedSigners
    companion object {
        fun parse(text:String):AppUpdateOffer{
            require(text.toByteArray().size<=16384)
            val fields=mutableMapOf<String,String>()
            JsonReader(StringReader(text)).use {r->r.strictness=Strictness.STRICT;r.beginObject();while(r.hasNext()){
                val key=r.nextName();require(key in setOf("package","version","version_code","size","sha256","url") && key !in fields)
                require(r.peek()==if(key in setOf("version_code","size"))JsonToken.NUMBER else JsonToken.STRING)
                fields[key]=r.nextString()
            };r.endObject();require(r.peek()==JsonToken.END_DOCUMENT)}
            require(fields.size==6 && fields["package"]=="dev.linkos.app")
            fun number(key:String):Long{val raw=fields.getValue(key);require(raw.matches(Regex("[1-9][0-9]*")));return raw.toLong()}
            val result=AppUpdateOffer(number("version_code"),fields.getValue("version"),number("size"),fields.getValue("sha256"))
            require(result.code<=Int.MAX_VALUE && result.size<=200L*1024*1024 && result.version.matches(Regex("[0-9]+\\.[0-9]+\\.[0-9]+")) && result.sha.matches(Regex("[0-9a-f]{64}")) && fields["url"]==result.url)
            return result
        }
    }
}
