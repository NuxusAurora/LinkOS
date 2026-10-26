package dev.linkos.gamepad
import android.app.Activity
import android.content.*
import android.os.*
import android.view.*
import android.widget.*

/** Resource-free view plugin; the host Activity belongs to LinkOS, with no installed companion. */
class EmbeddedGamepad(private val host:Activity) {
    private val handler=Handler(Looper.getMainLooper())
    private var core:CoreLink?=null
    private var bound=false
    private var controlId=""
    private var input=InputWindow()
    private var localError:String?=null
    private var ready=false
    private var resumed=false
    private lateinit var status:TextView
    private lateinit var start:Button
    private lateinit var pad:GamepadView
    private val connection=object:ServiceConnection {
        override fun onServiceConnected(name:ComponentName,binder:IBinder){core=CoreLink(binder);refresh()}
        override fun onServiceDisconnected(name:ComponentName){core=null;reset();status.text="主程序已断开"}
        override fun onBindingDied(name:ComponentName){onServiceDisconnected(name)}
        override fun onNullBinding(name:ComponentName){onServiceDisconnected(name)}
    }
    private val tick=object:Runnable {
        override fun run(){if(!resumed)return;try{refresh();if(ready && controlId.isNotEmpty())send()}catch(e:Exception){stop();localError=e.message?:"手柄连接已停止";status.text=localError};handler.postDelayed(this,33)}
    }
    fun create():View {
        val layout=LinearLayout(host).apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(0xff141519.toInt())}
        val header=LinearLayout(host).apply{gravity=Gravity.CENTER_VERTICAL;setPadding(12,0,12,0)}
        status=TextView(host).apply{text="正在连接 LinkOS";setTextColor(0xffeeeeee.toInt());textSize=14f;maxLines=2}
        start=Button(host).apply{text="开始";isEnabled=false;contentDescription="开始手柄";setOnClickListener{if(controlId.isNotEmpty())stop()else try{localError=null;controlId=checkNotNull(core).start();input=InputWindow();ready=false;refresh()}catch(e:Exception){localError=e.message?:"手柄无法开始";status.text=localError}}}
        val close=Button(host).apply{text="返回";setOnClickListener{stop();host.finish()}}
        header.addView(status,LinearLayout.LayoutParams(0,(56*host.resources.displayMetrics.density).toInt(),1f));header.addView(start);header.addView(close)
        pad=GamepadView(host){if(ready && controlId.isNotEmpty())try{input.changed(pad.snapshot(0));send()}catch(e:Exception){stop();localError=e.message?:"手柄已停止";status.text=localError}}
        layout.addView(header);layout.addView(pad,LinearLayout.LayoutParams(-1,0,1f));
        layout.setOnApplyWindowInsetsListener {v,insets->val bars=insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout());v.setPadding(bars.left,bars.top,bars.right,bars.bottom);insets}
        return layout
    }
    private fun refresh(){
        val s=core?.status()?:return
        if(controlId.isNotEmpty())input.ack(s.optString("reply"))
        val phase=s.optString("phase");ready=controlId.isNotEmpty() && phase=="ready"
        if(controlId.isNotEmpty() && phase in setOf("failed","stopped","idle"))reset()
        status.text=localError?:listOf(s.optString("name"),s.optString("detail")).filter{it.isNotBlank()}.joinToString(" · ")
        start.text=if(controlId.isEmpty())"开始"else"停止";start.contentDescription=start.text.toString()+"手柄"
        start.isEnabled=controlId.isNotEmpty() || (s.optBoolean("connected") && s.optBoolean("available"));pad.isEnabled=ready;pad.alpha=if(ready)1f else .45f
    }
    private fun send(){val report=input.next(pad.snapshot(0))?:return;core?.input(controlId,report)}
    private fun reset(){controlId="";ready=false;input=InputWindow();pad.releaseAll();pad.isEnabled=false;start.text="开始";start.isEnabled=false}
    private fun stop(){pad.releaseAll();runCatching{core?.stop()};reset()}
    private fun bind(){
        if(bound)return
        bound=try{host.bindService(Intent().setComponent(ComponentName("dev.linkos.app","dev.linkos.app.modules.ModuleBridgeService")),connection,Context.BIND_AUTO_CREATE)}catch(_:Exception){false}
        if(!bound)status.text="手柄服务不可用"
    }
    fun resume(){if(resumed)return;resumed=true;bind();handler.post(tick)}
    fun pause(){resumed=false;handler.removeCallbacks(tick);stop();if(bound){host.unbindService(connection);bound=false};core=null}
    fun focus(hasFocus:Boolean){if(!hasFocus)stop()}
    fun close(){pause()}
}
