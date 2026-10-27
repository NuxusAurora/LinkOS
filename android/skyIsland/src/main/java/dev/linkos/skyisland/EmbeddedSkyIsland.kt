package dev.linkos.skyisland
import android.app.*
import android.content.*
import android.os.*
import android.view.*
import android.widget.*
import org.json.JSONObject

class EmbeddedSkyIsland(private val host:Activity){
 private val handler=Handler(Looper.getMainLooper());private var autoJoin=host.intent.getBooleanExtra("joinGameRoom",false);private var core:GameLink?=null;private var bound=false;private var resumed=false;private var focused=false;private var controlId="";private var seq=0;private var team=1;private var ready=false;private var ack=0;private var sentAt=0L
 private lateinit var pad:SkyControls;private lateinit var status:TextView;private lateinit var join:Button;private lateinit var teamButton:Button
 private var allowDrop=false
 private val aimSettings=SkyAimSettings(java.io.File(host.noBackupFilesDir,"modules/sky-island"))
 private val gyroInput=SkyGyroInput(host,{host.display?.rotation?:Surface.ROTATION_0}){dx,dy->pad.gyro(dx,dy)}.apply{sensitivity=aimSettings.load()}
 private val shakeInput=SkyShakeInput(host){pad.shake()}
 private var gyroEnabled=aimSettings.loadGyro();private var wantedGyro=false;private lateinit var aimPanel:SkyAimPanel
 private fun button(label:String)=Button(host).apply{text=label;minWidth=0;minimumWidth=0;minHeight=(48*host.resources.displayMetrics.density).toInt();textSize=14f;val p=(10*host.resources.displayMetrics.density).toInt();setPadding(p,0,p,0)}
 private val connection=object:ServiceConnection{override fun onServiceConnected(n:ComponentName,b:IBinder){core=GameLink(b);refresh()};override fun onServiceDisconnected(n:ComponentName){stop();core=null;status.text="LinkOS已断开"};override fun onBindingDied(n:ComponentName)=onServiceDisconnected(n);override fun onNullBinding(n:ComponentName)=onServiceDisconnected(n)}
 private val tick=object:Runnable{override fun run(){if(!resumed)return;try{refresh();send()}catch(_:Exception){stop();status.text="游戏连接已停止"};handler.postDelayed(this,33)}}
 fun create():View{
  val layout=object:LinearLayout(host){override fun dispatchKeyEvent(event:KeyEvent):Boolean{if(pad.key(event))return true;return super.dispatchKeyEvent(event)}}.apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(0xff161d22.toInt());isFocusableInTouchMode=true;requestFocus()}
  pad=SkyControls(host){sendSafely()}
  val top=LinearLayout(host).apply{gravity=Gravity.CENTER_VERTICAL;setPadding(12,0,12,0)}
  status=TextView(host).apply{text="请从游戏页扫码加入";setTextColor(0xffeee9d8.toInt());textSize=14f;maxLines=2}
  join=button("加入").apply{setOnClickListener{if(controlId.isNotEmpty())stop()else try{controlId=checkNotNull(core).open();seq=0;ack=0;ready=false;allowDrop=false}catch(e:Exception){status.text=e.message?:"无法加入游戏"}}}
  teamButton=button("1队").apply{contentDescription="切换队伍";setOnClickListener{if(ready&&runCatching{JSONObject(core?.status()?.optString("reply").orEmpty()).optString("phase")}.getOrNull()!="waiting")return@setOnClickListener;team=team%4+1;text="${team}队";pad.releaseAll();sendSafely()}}
  aimPanel=SkyAimPanel(host,gyroInput.sensitivity,
   save={value->try{aimSettings.save(value);gyroInput.sensitivity=value;true}catch(_:Exception){Toast.makeText(host,"灵敏度未保存",Toast.LENGTH_SHORT).show();false}},
   done={registerGyro()})
  val gyro=button(if(!gyroInput.available)"体感不可用"else if(gyroEnabled)"体感 开"else"体感 关").apply{
   isEnabled=gyroInput.available;contentDescription="陀螺仪开关";isSelected=gyroEnabled
   setOnClickListener{val enabled=!gyroEnabled;try{aimSettings.saveGyro(enabled);gyroEnabled=enabled;isSelected=enabled;text=if(enabled)"体感 开"else"体感 关";registerGyro()}catch(_:Exception){Toast.makeText(host,"体感设置未保存",Toast.LENGTH_SHORT).show()}}
  }
  val settings=button("瞄准").apply{setOnClickListener{
   if(aimPanel.visibility==View.VISIBLE)aimPanel.finishEdit()else aimPanel.visibility=View.VISIBLE
   registerGyro()
  }}
  val zero=button("调零").apply{contentDescription="瞄准调零";setOnClickListener{gyroInput.zero();pad.calibrate();Toast.makeText(host,"已调零",Toast.LENGTH_SHORT).show()}}

  val back=button("返回").apply{setOnClickListener{stop();host.finish()}}
  val d=host.resources.displayMetrics.density
  status.setPadding((12*d).toInt(),(4*d).toInt(),(12*d).toInt(),0);layout.addView(status,LinearLayout.LayoutParams(-1,-2))
  for(b in listOf(teamButton,join,gyro,settings,zero,back))top.addView(b)
  val actions=HorizontalScrollView(host).apply{isHorizontalScrollBarEnabled=false;addView(top,ViewGroup.LayoutParams(-2,-1))}
  layout.addView(actions,LinearLayout.LayoutParams(-1,(60*d).toInt()));layout.addView(aimPanel,LinearLayout.LayoutParams(-1,-2));layout.addView(pad,LinearLayout.LayoutParams(-1,0,1f));layout.setOnApplyWindowInsetsListener{v,insets->val b=insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout());v.setPadding(b.left,b.top,b.right,b.bottom);insets};return layout
 }
 private fun refresh(){val s=core?.status()?:return;val phase=s.optString("phase");if(autoJoin&&resumed&&focused&&s.optBoolean("connected")&&s.optBoolean("available")){autoJoin=false;controlId=checkNotNull(core).open();seq=0;ack=0;allowDrop=false;return};ready=controlId.isNotEmpty()&&phase=="ready";if(controlId.isNotEmpty()&&phase in listOf("failed","stopped","idle")){controlId="";allowDrop=false;pad.releaseAll()};pad.active=ready&&resumed&&focused;join.text=if(controlId.isEmpty())"加入"else"离开";join.isEnabled=controlId.isNotEmpty()||(s.optBoolean("connected")&&s.optBoolean("available"));val reply=runCatching{JSONObject(s.optString("reply"))}.getOrNull();if(reply!=null){ack=maxOf(ack,reply.optInt("seq"));allowDrop=reply.optBoolean("dropSupported",false)};teamButton.isEnabled=controlId.isEmpty()||reply?.optString("phase")=="waiting";if(reply?.optString("phase")=="rejected"){stop();status.text="房间已满或已开始";return};status.text=if(ready&&reply!=null&&reply.has("player")){val p=reply.optInt("player");val hp=reply.optInt("hp");val machine=reply.optInt("machine");"P$p · ${reply.optInt("team")}队 · ${reply.optInt("lives",1)}命 · HP $hp · "+(reply.optString("weaponLabel").takeIf{it.isNotBlank()}?.let{"$it · "}.orEmpty())+(if(machine>0)"机枪 ${machine}s"else"${reply.optInt("ammo")}/20 · ${reply.optInt("spare")}匣")+(reply.optString("item").takeIf{it!="null"&&it.isNotEmpty()}?.let{" · "+mapOf("grenade" to "手榴弹","rpg" to "RPG","machinegun" to "机枪","medical" to "医疗包")[it]}.orEmpty())}else s.optString("detail");registerGyro();if(ready&&gyroEnabled){val issue=if(!gyroInput.available)"体感不可用"else gyroInput.problem;if(issue.isNotEmpty())status.append(" · $issue")}}
 private fun send(){if(ready&&controlId.isNotEmpty()&&resumed&&focused){if(seq>ack){if(SystemClock.elapsedRealtime()-sentAt>500){stop();status.text="游戏回执超时"};return};if(seq==Int.MAX_VALUE){stop();return};core?.input(controlId,pad.packet(++seq,team,allowDrop));sentAt=SystemClock.elapsedRealtime()}}
 private fun sendSafely(){try{send()}catch(_:Exception){stop()}}
 private fun stop(){pad.releaseAll();runCatching{core?.close()};controlId="";ready=false;allowDrop=false;pad.active=false;wantedGyro=false;gyroInput.stop();shakeInput.stop();aimPanel.finishEdit()}
 private fun registerGyro(){
  val shakeWanted=ready&&resumed&&focused&&aimPanel.visibility!=View.VISIBLE
  if(shakeWanted)shakeInput.start()else shakeInput.stop()
  val wanted=ready&&resumed&&focused&&gyroEnabled&&gyroInput.available&&aimPanel.visibility!=View.VISIBLE
  if(wanted==wantedGyro)return
  wantedGyro=wanted
  if(wanted)gyroInput.start()else gyroInput.stop()
 }

 fun resume(){if(resumed)return;resumed=true;if(!bound){bound=host.bindService(Intent().setComponent(ComponentName(host.packageName,"dev.linkos.app.games.GameBridgeService")),connection,Context.BIND_AUTO_CREATE)};handler.post(tick)}
 fun pause(){autoJoin=false;resumed=false;handler.removeCallbacks(tick);stop();if(bound){host.unbindService(connection);bound=false};core=null}
 fun focus(value:Boolean){focused=value;if(!value)stop()}
 fun close(){pause()}
}
