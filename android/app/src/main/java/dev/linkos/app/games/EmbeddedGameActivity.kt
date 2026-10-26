package dev.linkos.app.games
import dev.linkos.app.modules.EmbeddedModulePackage
import dev.linkos.app.modules.SignedFeatureSpec

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.view.WindowManager
import kotlinx.coroutines.*
import java.lang.ref.WeakReference

/** The feature is a LinkOS page. Only the downloaded module implements its controls. */
class EmbeddedGameActivity:Activity() {
    companion object {
        private var active=WeakReference<EmbeddedGameActivity>(null)
        fun stopActive(){active.get()?.let{it.closeModule();it.finish()}}
    }
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private var module:Any?=null
    private var resumed=false
    private var closed=false
    private fun call(name:String,vararg args:Any){
        val value=module?:return
        if(args.isEmpty())value.javaClass.getMethod(name).invoke(value)
        else value.javaClass.getMethod(name,Boolean::class.javaPrimitiveType).invoke(value,*args)
    }
    override fun onCreate(state:Bundle?){
        super.onCreate(state);stopActive();active=WeakReference(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        setContentView(TextView(this).apply{text="正在打开游戏…";gravity=android.view.Gravity.CENTER})
        scope.launch{
            try{
                val entry=withContext(Dispatchers.IO){EmbeddedModulePackage(this@EmbeddedGameActivity,SignedFeatureSpec.SKY_ISLAND).loadEntry()}
                if(closed)return@launch
                val value=entry.getConstructor(Activity::class.java).newInstance(this@EmbeddedGameActivity);module=value
                setContentView(entry.getMethod("create").invoke(value) as View)
                if(resumed){call("resume");call("focus",hasWindowFocus())}
            }catch(e:Exception){
                if(e is CancellationException)throw e
                closeModule();setContentView(TextView(this@EmbeddedGameActivity).apply{text="游戏无法打开，请返回重新下载组件";gravity=android.view.Gravity.CENTER})
            }
        }
    }
    override fun onResume(){super.onResume();resumed=true;runCatching{call("resume")}.onFailure{closeModule();finish()}}
    override fun onPause(){resumed=false;runCatching{call("pause")}.onFailure{closeModule();finish()};super.onPause()}
    override fun onWindowFocusChanged(focus:Boolean){super.onWindowFocusChanged(focus);runCatching{call("focus",focus)}.onFailure{closeModule();finish()}}
    private fun closeModule(){if(closed)return;closed=true;runCatching{call("close")};module=null;scope.cancel()}
    override fun onDestroy(){closeModule();if(active.get()===this)active.clear();super.onDestroy()}
}
