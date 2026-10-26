package dev.linkos.app.modules

import android.app.Service
import android.content.Intent
import android.os.*
import dev.linkos.app.LinkApplication
import org.json.JSONObject

/** Fixed same-signature companion IPC; never exposes identity, paths, shell or arbitrary routing. */
class ModuleBridgeService:Service() {
    private val runtime get()=(application as LinkApplication).runtime
    private var owner:IBinder?=null
    private var death:IBinder.DeathRecipient?=null
    private fun close(){runtime.modules.close();val token=owner;val callback=death;owner=null;death=null;if(token!=null && callback!=null)runCatching{token.unlinkToDeath(callback,0)}}
    private val binder=object:Binder(){
        override fun onTransact(code:Int,data:Parcel,reply:Parcel?,flags:Int):Boolean {
            if(code !in 1..4)return super.onTransact(code,data,reply,flags)
            if(Binder.getCallingUid()!=applicationInfo.uid)enforceCallingPermission("dev.linkos.permission.OPTIONAL_MODULE","需要同签组件")
            data.enforceInterface("dev.linkos.module.v1")
            try{synchronized(this@ModuleBridgeService){
                when(code){
                    1->{
                        val s=runtime.modules.state.value;val p=runtime.controller.state.value
                        val name=p.devices.firstOrNull{it.deviceId==p.connectedId}?.deviceName.orEmpty()
                        reply?.writeNoException();reply?.writeString(JSONObject().put("connected",s.connected && !p.androidPeer && !p.activeEndpoint.startsWith("bt://")).put("available",s.available).put("name",name).put("reply",s.reply).put("phase",s.phase).put("detail",s.detail).toString())
                    }
                    2->{
                        val token=checkNotNull(data.readStrongBinder());check(data.dataAvail()==0)
                        check(owner==null || owner==token){"手柄已由另一窗口使用"}
                        val p=runtime.controller.state.value;check(!p.androidPeer && p.connectedId!=null && !p.activeEndpoint.startsWith("bt://")){"请先连接可信Wi-Fi电脑"}
                        close()
                        val callback=IBinder.DeathRecipient{synchronized(this@ModuleBridgeService){if(owner==token)close()}}
                        token.linkToDeath(callback,0)
                        val id=try{runtime.modules.open()}catch(e:Exception){token.unlinkToDeath(callback,0);throw e};owner=token;death=callback
                        reply?.writeNoException();reply?.writeString(id)
                    }
                    3->{
                        val token=data.readStrongBinder();val id=data.readString().orEmpty();val payload=data.readString().orEmpty();check(data.dataAvail()==0)
                        check(owner!=null && owner==token){"组件窗口已变化"};runtime.modules.input(id,payload);reply?.writeNoException()
                    }
                    4->{val token=data.readStrongBinder();check(data.dataAvail()==0);if(owner==token)close();reply?.writeNoException()}
                }
            }}catch(e:Exception){reply?.writeException(IllegalStateException(e.message?:"组件操作失败"))}
            return true
        }
    }
    override fun onBind(intent:Intent):IBinder {runtime.foregroundStarted(this,true);return binder}
    override fun onUnbind(intent:Intent):Boolean {synchronized(this){close()};runtime.foregroundStarted(this,false);return false}
    override fun onDestroy(){synchronized(this){close()};runtime.foregroundStarted(this,false);super.onDestroy()}
}
