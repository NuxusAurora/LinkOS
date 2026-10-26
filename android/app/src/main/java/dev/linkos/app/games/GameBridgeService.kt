package dev.linkos.app.games

import android.app.Service
import android.content.Intent
import android.os.*
import dev.linkos.app.LinkApplication
import org.json.JSONObject

/** Fixed same-signature companion IPC; never exposes identity, paths, shell or arbitrary routing. */
class GameBridgeService:Service() {
    private val runtime get()=(application as LinkApplication).runtime
    private var guest=false
    private var coreForeground=false
    private fun releaseForeground(){if(coreForeground){runtime.foregroundStarted(this,false);coreForeground=false}}
    private var owner:IBinder?=null
    private var death:IBinder.DeathRecipient?=null
    private fun close(){if(guest)runtime.gameRoom.close()else runtime.games.close();val token=owner;val callback=death;owner=null;death=null;if(token!=null && callback!=null)runCatching{token.unlinkToDeath(callback,0)}}
    private val binder=object:Binder(){
        override fun onTransact(code:Int,data:Parcel,reply:Parcel?,flags:Int):Boolean {
            if(code !in 1..4)return super.onTransact(code,data,reply,flags)
            if(Binder.getCallingUid()!=applicationInfo.uid)enforceCallingPermission("dev.linkos.permission.OPTIONAL_MODULE","需要同签组件")
            data.enforceInterface("dev.linkos.game.v1")
            try{synchronized(this@GameBridgeService){
                when(code){
                    1->{
                        val selected=if(owner==null)runtime.gameRoom.selected else guest
                        val s=if(selected)runtime.gameRoom.state.value else runtime.games.state.value;val p=if(selected)null else runtime.controller.state.value
                        val name=p?.let{snapshot->snapshot.devices.firstOrNull{it.deviceId==snapshot.connectedId}?.deviceName}.orEmpty()
                        reply?.writeNoException();reply?.writeString(JSONObject().put("connected",s.connected && (selected || (p!=null && !p.androidPeer && !p.activeEndpoint.startsWith("bt://")))).put("available",s.available).put("name",if(selected)"游戏房间"else name).put("reply",s.reply).put("phase",s.phase).put("detail",s.detail).toString())
                    }
                    2->{
                        val token=checkNotNull(data.readStrongBinder());check(data.dataAvail()==0)
                        check(owner==null || owner==token){"游戏已由另一窗口使用"}
                        val selected=runtime.gameRoom.selected
                        if(!selected){val p=runtime.controller.state.value;check(!p.androidPeer && p.connectedId!=null && !p.activeEndpoint.startsWith("bt://")){"请从游戏页扫码加入"}}
                        close();guest=selected
                        val callback=IBinder.DeathRecipient{synchronized(this@GameBridgeService){if(owner==token)close()}}
                        token.linkToDeath(callback,0)
                        val id=try{if(guest)runtime.gameRoom.open()else runtime.games.open()}catch(e:Exception){token.unlinkToDeath(callback,0);throw e};owner=token;death=callback
                        reply?.writeNoException();reply?.writeString(id)
                    }
                    3->{
                        val token=data.readStrongBinder();val id=data.readString().orEmpty();val payload=data.readString().orEmpty();check(data.dataAvail()==0)
                        check(owner!=null && owner==token){"组件窗口已变化"};if(guest)runtime.gameRoom.input(id,payload)else runtime.games.input(id,payload);reply?.writeNoException()
                    }
                    4->{val token=data.readStrongBinder();check(data.dataAvail()==0);if(owner==token)close();reply?.writeNoException()}
                }
            }}catch(e:Exception){reply?.writeException(IllegalStateException(e.message?:"组件操作失败"))}
            return true
        }
    }
    override fun onBind(intent:Intent):IBinder {if(!runtime.gameRoom.selected){runtime.foregroundStarted(this,true);coreForeground=true};return binder}
    override fun onUnbind(intent:Intent):Boolean {synchronized(this){close()};releaseForeground();return false}
    override fun onDestroy(){synchronized(this){close()};releaseForeground();super.onDestroy()}
}
