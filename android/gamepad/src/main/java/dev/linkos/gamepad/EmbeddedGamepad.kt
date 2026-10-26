package dev.linkos.gamepad
import android.app.Activity
import android.content.*
import android.os.*
import android.view.*
import android.widget.*
import android.app.AlertDialog
import java.io.File
import org.json.JSONObject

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
    private val keys=GamepadKeys()
    private val keySettings=GamepadKeySettings(File(host.noBackupFilesDir,"modules/gamepad"))
    private val gyroSettings=GyroSettings(File(host.noBackupFilesDir,"modules/gamepad"))
    private val gyro=GyroInput(AndroidGyroSource(host),SystemClock::elapsedRealtimeNanos){host.display?.rotation?:Surface.ROTATION_0}
    private var settingsDialog:AlertDialog?=null
    private lateinit var status:TextView
    private lateinit var start:Button
    private lateinit var pad:GamepadView
    private lateinit var gyroButton:Button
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
        keys.configure(keySettings.load())
        gyro.configure(gyroSettings.load())
        val layout=object:LinearLayout(host){
            override fun dispatchKeyEvent(event:KeyEvent):Boolean {
                val before=keys.state()
                if(keys.handle(event,resumed && ready && controlId.isNotEmpty())){
                    val after=keys.state();if(before!=after){pad.setKeyState(after);changed()};return true
                }
                return super.dispatchKeyEvent(event)
            }
        }.apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(0xff141519.toInt());isFocusableInTouchMode=true;requestFocus()}
        val header=LinearLayout(host).apply{gravity=Gravity.CENTER_VERTICAL;setPadding(12,0,12,0)}
        status=TextView(host).apply{text="正在连接 LinkOS";setTextColor(0xffeeeeee.toInt());textSize=14f;maxLines=2}
        start=Button(host).apply{text="开始";isEnabled=false;contentDescription="开始手柄";setOnClickListener{if(controlId.isNotEmpty())stop()else try{localError=null;controlId=checkNotNull(core).start();input=InputWindow();ready=false;refresh()}catch(e:Exception){localError=e.message?:"手柄无法开始";status.text=localError}}}
        val close=Button(host).apply{text="返回";setOnClickListener{stop();host.finish()}}
        val settings=Button(host).apply{text="设置";contentDescription="手柄设置";setOnClickListener{stop();showKeySettings()}}
        gyroButton=Button(host).apply{text="体感 关";setOnClickListener{
            if(!gyro.available)showGyroSettings()else{gyro.enable(!gyro.enabled);updateGyroButton();if(ready && controlId.isNotEmpty())try{send()}catch(e:Exception){stop();localError=e.message?:"手柄已停止"}}
        }}
        updateGyroButton()
        header.addView(status,LinearLayout.LayoutParams(0,(56*host.resources.displayMetrics.density).toInt(),1f));header.addView(start);header.addView(settings);header.addView(gyroButton);header.addView(close)
        pad=GamepadView(host){changed()}
        layout.addView(header);layout.addView(pad,LinearLayout.LayoutParams(-1,0,1f));
        layout.setOnApplyWindowInsetsListener {v,insets->val bars=insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout());v.setPadding(bars.left,bars.top,bars.right,bars.bottom);insets}
        return layout
    }
    private fun snapshot()=gyro.apply(pad.snapshot(0),resumed && ready && controlId.isNotEmpty())
    private fun updateGyroButton(){gyroButton.text=if(gyro.enabled)"体感 开"else"体感 关";gyroButton.contentDescription=if(gyro.enabled)"关闭体感"else"开启体感"}
    private fun changed(){if(ready && controlId.isNotEmpty())try{input.changed(pad.snapshot(0));send()}catch(e:Exception){stop();localError=e.message?:"手柄已停止";status.text=localError}}
    private fun showGyroSettings(){
        if(!gyro.available){settingsDialog=AlertDialog.Builder(host).setTitle("体感").setMessage("手机未提供陀螺仪").setNegativeButton("关闭",null).show();return}
        val value=gyro.settings
        settingsDialog=AlertDialog.Builder(host).setTitle("体感")
            .setItems(arrayOf("灵敏度：${value.sensitivity}×","反转水平：${if(value.invertX)"开"else"关"}","反转垂直：${if(value.invertY)"开"else"关"}")){_,which->
                when(which){
                    0->{val choices=listOf(.25f,.5f,.75f,1f,1.5f,2f,3f,4f);settingsDialog=AlertDialog.Builder(host).setTitle("体感灵敏度").setSingleChoiceItems(choices.map{"${it}×"}.toTypedArray(),choices.indexOf(value.sensitivity)){d,index->saveGyro(value.copy(sensitivity=choices[index]),d)}.setNegativeButton("返回"){_,_->showGyroSettings()}.show()}
                    1->saveGyro(value.copy(invertX=!value.invertX))
                    2->saveGyro(value.copy(invertY=!value.invertY))
                }
            }.setNegativeButton("关闭",null).show()
    }
    private fun saveGyro(value:GyroConfig,dialog:DialogInterface?=null){
        try{gyroSettings.save(value);gyro.configure(value);dialog?.dismiss();showGyroSettings()}
        catch(_:Exception){Toast.makeText(host,"体感设置未保存，请重试",Toast.LENGTH_SHORT).show()}
    }
    private fun showKeySettings(){
        val value=keys.bindings
        settingsDialog=AlertDialog.Builder(host).setTitle("手柄设置")
            .setItems(arrayOf("音量加：${value.up.label}","音量减：${value.down.label}","体感设置")){_,which->if(which<2)selectKey(which)else showGyroSettings()}
            .setNegativeButton("关闭",null).show()
    }
    private fun selectKey(which:Int){
        val targets=GamepadKeys.Target.entries;val value=keys.bindings
        settingsDialog=AlertDialog.Builder(host).setTitle(if(which==0)"音量加"else"音量减")
            .setSingleChoiceItems(targets.map{it.label}.toTypedArray(),targets.indexOf(if(which==0)value.up else value.down)){dialog,index->
                val next=if(which==0)value.copy(up=targets[index])else value.copy(down=targets[index])
                try{keySettings.save(next);keys.configure(next);dialog.dismiss();showKeySettings()}
                catch(_:Exception){Toast.makeText(host,"按键设置未保存，请重试",Toast.LENGTH_SHORT).show()}
            }.setNegativeButton("返回"){_,_->showKeySettings()}.show()
    }
    private fun refresh(){
        val s=core?.status()?:return
        if(controlId.isNotEmpty())input.ack(s.optString("reply"))
        val phase=s.optString("phase");ready=controlId.isNotEmpty() && phase=="ready"
        if(controlId.isNotEmpty() && phase in setOf("failed","stopped","idle"))reset()
        status.text=localError?:listOf(s.optString("name"),s.optString("detail"),gyro.problem).filter{it.isNotBlank()}.joinToString(" · ")
        start.text=if(controlId.isEmpty())"开始"else"停止";start.contentDescription=start.text.toString()+"手柄"
        start.isEnabled=controlId.isNotEmpty() || (s.optBoolean("connected") && s.optBoolean("available"));pad.isEnabled=ready;pad.alpha=if(ready)1f else .45f
    }
    private fun send(){
        val current=pad.snapshot(0);val report=input.next(current)
        // Button edges retain raw touch/key state. Motion is sampled only when actually sending.
        val combined=gyro.apply(if(report==null)current else JSONObject(report),resumed && ready && controlId.isNotEmpty())
        if(report!=null)core?.input(controlId,combined.toString())
    }
    private fun reset(){controlId="";ready=false;keys.clear();gyro.stop();updateGyroButton();input=InputWindow();pad.releaseAll();pad.isEnabled=false;start.text="开始";start.isEnabled=false}
    private fun stop(){pad.releaseAll();runCatching{core?.stop()};reset()}
    private fun bind(){
        if(bound)return
        bound=try{host.bindService(Intent().setComponent(ComponentName("dev.linkos.app","dev.linkos.app.modules.ModuleBridgeService")),connection,Context.BIND_AUTO_CREATE)}catch(_:Exception){false}
        if(!bound)status.text="手柄服务不可用"
    }
    fun resume(){if(resumed)return;resumed=true;bind();handler.post(tick)}
    fun pause(){resumed=false;handler.removeCallbacks(tick);settingsDialog?.dismiss();settingsDialog=null;stop();if(bound){host.unbindService(connection);bound=false};core=null}
    fun focus(hasFocus:Boolean){if(!hasFocus)stop()}
    fun close(){pause()}
}
