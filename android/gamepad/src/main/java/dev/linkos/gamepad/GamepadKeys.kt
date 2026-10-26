package dev.linkos.gamepad

import android.view.KeyEvent
import android.util.AtomicFile
import org.json.JSONObject
import java.io.File

/** The optional module owns both bindings and held keys; no global key interception. */
internal class GamepadKeys {
    enum class Target(val label:String,val bit:Int=0,val trigger:String="") {
        VOLUME("系统音量"), A("A",4096), B("B",8192), X("X",16384), Y("Y",32768),
        LB("LB",256), LT("LT",trigger="lt"), RB("RB",512), RT("RT",trigger="rt"),
        UP("方向上",1), DOWN("方向下",2), LEFT("方向左",4), RIGHT("方向右",8),
        SELECT("选择",32), MENU("菜单",16), L3("L3",64), R3("R3",128)
    }
    data class Bindings(val up:Target=Target.LB,val down:Target=Target.LT)
    data class State(val buttons:Int=0,val lt:Int=0,val rt:Int=0)
    var bindings=Bindings()
        private set
    private val held=mutableMapOf<Int,Target>()
    // Keep consuming the matching release after stop/focus loss, without restoring held state.
    private val consumed=mutableMapOf<Int,Long>()
    fun configure(value:Bindings){clear();bindings=value}
    fun clear(){held.clear()}
    fun handle(event:KeyEvent,enabled:Boolean):Boolean {
        val target=when(event.keyCode){KeyEvent.KEYCODE_VOLUME_UP->bindings.up;KeyEvent.KEYCODE_VOLUME_DOWN->bindings.down;else->return false}
        return when(event.action){
            KeyEvent.ACTION_DOWN->{
                if(event.keyCode in consumed){
                    if(event.repeatCount>0 || consumed[event.keyCode]==event.downTime)return true
                    consumed.remove(event.keyCode)
                }
                if(!enabled || target==Target.VOLUME)return false
                if(event.repeatCount==0){consumed[event.keyCode]=event.downTime;held[event.keyCode]=target}
                true
            }
            KeyEvent.ACTION_UP->{val owned=consumed.remove(event.keyCode)!=null;held.remove(event.keyCode);owned}
            else->false
        }
    }
    fun state():State=State(held.values.fold(0){mask,t->mask or t.bit},if(held.values.any{it.trigger=="lt"})255 else 0,if(held.values.any{it.trigger=="rt"})255 else 0)
}

/** Caller supplies the module's private directory; uninstall already removes this directory. */
internal class GamepadKeySettings(folder:File) {
    private val file=AtomicFile(File(folder,"volume-keys.json"))
    fun load():GamepadKeys.Bindings=runCatching {
        val bytes=file.openRead().use{input->
            val buffer=ByteArray(1025);var count=0
            while(count<buffer.size){val n=input.read(buffer,count,buffer.size-count);if(n<0)break;count+=n}
            buffer.copyOf(count)
        };require(bytes.size<=1024)
        val json=JSONObject(bytes.toString(Charsets.UTF_8));require(json.getInt("v")==1)
        GamepadKeys.Bindings(GamepadKeys.Target.valueOf(json.getString("up")),GamepadKeys.Target.valueOf(json.getString("down")))
    }.getOrDefault(GamepadKeys.Bindings())
    fun save(value:GamepadKeys.Bindings){
        check(file.baseFile.parentFile!!.let{it.mkdirs() || it.isDirectory})
        val bytes=JSONObject().put("v",1).put("up",value.up.name).put("down",value.down.name).toString().toByteArray(Charsets.UTF_8)
        val output=file.startWrite()
        try{output.write(bytes);file.finishWrite(output)}catch(e:Throwable){file.failWrite(output);throw e}
    }
}
