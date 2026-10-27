package dev.linkos.skyisland

import android.util.AtomicFile
import org.json.JSONObject
import java.io.File

internal class SkyAimSettings(folder: File) {
    private val record = AtomicFile(File(folder,"aim.json"))
    fun load(): Int = runCatching {
        val bytes = record.openRead().use { stream ->
            val data = ByteArray(1025); val out = java.io.ByteArrayOutputStream()
            while (true) { val n = stream.read(data); if (n < 0) break; require(out.size()+n <= 1024); out.write(data,0,n) }
            out.toByteArray()
        }
        val value = JSONObject(bytes.toString(Charsets.UTF_8))
        require(value.keys().asSequence().toSet() == setOf("v","sensitivity"))
        require(value.get("v") is Int && value.getInt("v") == 1 && value.get("sensitivity") is Int)
        value.getInt("sensitivity").also { require(it in 25..400) }
    }.getOrDefault(100)
    fun save(value: Int) {
        require(value in 25..400)
        record.baseFile.parentFile!!.mkdirs()
        val bytes = JSONObject().put("v",1).put("sensitivity",value).toString().toByteArray(Charsets.UTF_8)
        val stream = record.startWrite()
        try { stream.write(bytes); record.finishWrite(stream) }
        catch (e: Exception) { record.failWrite(stream); throw e }
    }
}
