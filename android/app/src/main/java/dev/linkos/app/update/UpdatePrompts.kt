package dev.linkos.app.update

import android.app.Activity
import android.app.AlertDialog
import android.app.Application
import android.content.Intent
import android.os.Bundle
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/** Presentation only. The updater never starts an Activity or an installer. */
class UpdatePrompts(private val app:Application,scope:CoroutineScope,private val updates:AppUpdates):Application.ActivityLifecycleCallbacks,AutoCloseable{
    private var activity:Activity?=null
    private var dialog:AlertDialog?=null
    private var shown=0L
    private val subscription=scope.launch {updates.state.collect {present()}}
    init{app.registerActivityLifecycleCallbacks(this)}
    override fun close(){subscription.cancel();app.unregisterActivityLifecycleCallbacks(this);dialog?.dismiss();dialog=null;activity=null}
    private fun present(){
        val host=activity?:return;val state=updates.state.value
        if(host.isFinishing || host.isDestroyed || !state.available || state.notice<=shown || state.working)return
        shown=state.notice;dialog?.dismiss()
        dialog=AlertDialog.Builder(host).setTitle("已检测到新版本").setMessage("LinkOS ${state.version}\n\n本次更新\n${releaseNoteText(state.notes).ifBlank {"本次更新暂无说明"}}")
            .setNegativeButton("稍后",null).setPositiveButton("查看更新"){_,_->if(host !is AppUpdateActivity)host.startActivity(Intent(host,AppUpdateActivity::class.java))}.create().also {it.show()}
    }
    override fun onActivityResumed(value:Activity){activity=value;present()}
    override fun onActivityPaused(value:Activity){if(activity===value){dialog?.dismiss();dialog=null;activity=null}}
    override fun onActivityCreated(value:Activity,state:Bundle?){}
    override fun onActivityStarted(value:Activity){}
    override fun onActivityStopped(value:Activity){}
    override fun onActivitySaveInstanceState(value:Activity,state:Bundle){}
    override fun onActivityDestroyed(value:Activity){if(activity===value){dialog?.dismiss();dialog=null;activity=null}}
}
