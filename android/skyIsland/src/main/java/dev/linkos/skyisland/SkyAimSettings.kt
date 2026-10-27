package dev.linkos.skyisland

import android.util.AtomicFile
import org.json.JSONObject
import java.io.File

internal class SkyAimSettings(folder: File) {
    private val record = AtomicFile(File(folder,"aim.json"))
    private fun read(): Pair<Int,Boolean> = runCatching {
        val bytes = record.openRead().use { stream ->
            val data = ByteArray(1025); val out = java.io.ByteArrayOutputStream()
            while (true) { val n = stream.read(data); if (n < 0) break; require(out.size()+n <= 1024); out.write(data,0,n) }
            out.toByteArray()
        }
        val value = JSONObject(bytes.toString(Charsets.UTF_8))
        val version=value.get("v");require(version is Int && version in 1..2)
        require(value.keys().asSequence().toSet() == if(version==1)setOf("v","sensitivity")else setOf("v","sensitivity","gyro"))
        require(value.get("sensitivity") is Int)
        val sensitivity=value.getInt("sensitivity");require(sensitivity in 25..400)
        if(version==2)require(value.get("gyro") is Boolean)
        sensitivity to if(version==1)true else value.getBoolean("gyro")
    }.getOrDefault(100 to true)
    fun load(): Int = read().first
    fun loadGyro(): Boolean = read().second
    fun saveGyro(enabled: Boolean) = save(load(),enabled)
    fun save(value: Int, enabled: Boolean = loadGyro()) {
        require(value in 25..400)
        record.baseFile.parentFile!!.mkdirs()
        val bytes = JSONObject().put("v",2).put("sensitivity",value).put("gyro",enabled).toString().toByteArray(Charsets.UTF_8)
        val stream = record.startWrite()
        try { stream.write(bytes); record.finishWrite(stream) }
        catch (e: Exception) { record.failWrite(stream); throw e }
    }
}
