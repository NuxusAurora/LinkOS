package dev.linkos.core

import com.google.gson.Strictness
import com.google.gson.stream.*
import java.io.StringReader

/** Display metadata from the immutable Windows manifest; never an installation authority. */
object AppUpdateNotes {
    fun parse(text:String,expectedVersion:String):String {
        require(text.toByteArray(Charsets.UTF_8).size<=16384)
        var version:String?=null;var notes:String?=null;val seen=mutableSetOf<String>()
        JsonReader(StringReader(text)).use {r->
            r.strictness=Strictness.STRICT;r.beginObject()
            while(r.hasNext()){
                val key=r.nextName();require(seen.add(key))
                when(key){
                    "version"->{require(r.peek()==JsonToken.STRING);version=r.nextString()}
                    "notes"->{require(r.peek()==JsonToken.STRING);notes=r.nextString()}
                    else->r.skipValue()
                }
            }
            r.endObject();require(r.peek()==JsonToken.END_DOCUMENT)
        }
        require(expectedVersion.matches(Regex("[0-9]+\\.[0-9]+\\.[0-9]+")) && version==expectedVersion)
        val result=requireNotNull(notes)
        require(result.toByteArray(Charsets.UTF_8).size<=8192 && result.none {it<' ' && it !in "\n\r\t" || it=='\u007f'})
        return result.trim()
    }
}
