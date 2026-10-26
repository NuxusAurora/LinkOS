package dev.linkos.gamepad

import android.util.AtomicFile
import org.json.JSONObject
import java.io.File

internal class GyroSettings(folder:File) {
    private val file=AtomicFile(File(folder,"gyroscope.json"))
    fun load():GyroConfig=runCatching {
        val bytes=file.openRead().use{input->
            val buffer=ByteArray(1025);var count=0
            while(count<buffer.size){val n=input.read(buffer,count,buffer.size-count);if(n<0)break;count+=n}
            buffer.copyOf(count)
        };require(bytes.size<=1024)
        val o=JSONObject(bytes.toString(Charsets.UTF_8))
        require(o.keys().asSequence().toSet()==setOf("v","sensitivity","invert_x","invert_y"))
        require(o.get("v") is Int && o.getInt("v")==1 && o.get("sensitivity") is Number && o.get("invert_x") is Boolean && o.get("invert_y") is Boolean)
        GyroConfig(o.getDouble("sensitivity").toFloat(),o.getBoolean("invert_x"),o.getBoolean("invert_y"))
    }.getOrDefault(GyroConfig())
    fun save(value:GyroConfig){
        check(file.baseFile.parentFile!!.let{it.mkdirs() || it.isDirectory})
        val bytes=JSONObject().put("v",1).put("sensitivity",value.sensitivity.toDouble()).put("invert_x",value.invertX).put("invert_y",value.invertY).toString().toByteArray(Charsets.UTF_8)
        val output=file.startWrite();try{output.write(bytes);file.finishWrite(output)}catch(e:Throwable){file.failWrite(output);throw e}
    }
}
