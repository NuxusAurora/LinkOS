package dev.linkos.gamepad
import android.os.*
/** The companion depends only on this fixed same-signature IPC, never core implementation. */
class CoreLink(private val remote:IBinder) {
    private val token=Binder()
    private fun call(code:Int,write:(Parcel)->Unit={}):String {
        val input=Parcel.obtain();val output=Parcel.obtain()
        try{input.writeInterfaceToken("dev.linkos.module.v1");write(input);check(remote.transact(code,input,output,0)){"主程序版本不支持手柄"};output.readException();return if(code<=2)output.readString().orEmpty()else ""}
        finally{input.recycle();output.recycle()}
    }
    fun status()=org.json.JSONObject(call(1))
    fun start()=call(2){it.writeStrongBinder(token)}
    fun input(id:String,payload:String){call(3){it.writeStrongBinder(token);it.writeString(id);it.writeString(payload)}}
    fun stop(){call(4){it.writeStrongBinder(token)}}
}
