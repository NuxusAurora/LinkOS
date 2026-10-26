package dev.linkos.skyisland
import android.os.*
import org.json.JSONObject
/** Fixed host ABI, with no dependency on app/core or network/storage permissions. */
internal class GameLink(private val remote:IBinder){
 private val owner=Binder()
 private fun transact(code:Int,fill:(Parcel)->Unit={}):String{val data=Parcel.obtain();val reply=Parcel.obtain();try{data.writeInterfaceToken("dev.linkos.game.v1");fill(data);check(remote.transact(code,data,reply,0));reply.readException();return if(code<=2)reply.readString().orEmpty()else""}finally{data.recycle();reply.recycle()}}
 fun status()=JSONObject(transact(1));fun open()=transact(2){it.writeStrongBinder(owner)}
 fun input(id:String,payload:String){transact(3){it.writeStrongBinder(owner);it.writeString(id);it.writeString(payload)}}
 fun close(){transact(4){it.writeStrongBinder(owner)}}
}
