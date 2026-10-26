package dev.linkos.skyisland
import android.app.*
import android.content.*
import android.hardware.*
import android.os.*
import android.view.*
import android.widget.*
import org.json.JSONObject
import kotlin.math.PI

class EmbeddedSkyIsland(private val host:Activity):SensorEventListener{
 private val handler=Handler(Looper.getMainLooper());private var autoJoin=host.intent.getBooleanExtra("joinGameRoom",false);private var core:GameLink?=null;private var bound=false;private var resumed=false;private var focused=false;private var controlId="";private var seq=0;private var team=1;private var ready=false;private var ack=0;private var sentAt=0L
 private lateinit var pad:SkyControls;private lateinit var status:TextView;private lateinit var join:Button;private lateinit var teamButton:Button
 private val sensors=host.getSystemService(SensorManager::class.java);private val gyro=sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE);private var previous=0L;private var sensitivity=1f;private var gyroEnabled=true;private var dialog:AlertDialog?=null
 private val connection=object:ServiceConnection{override fun onServiceConnected(n:ComponentName,b:IBinder){core=GameLink(b);refresh()};override fun onServiceDisconnected(n:ComponentName){stop();core=null;status.text="LinkOS已断开"};override fun onBindingDied(n:ComponentName)=onServiceDisconnected(n);override fun onNullBinding(n:ComponentName)=onServiceDisconnected(n)}
 private val tick=object:Runnable{override fun run(){if(!resumed)return;try{refresh();send()}catch(_:Exception){stop();status.text="游戏连接已停止"};handler.postDelayed(this,33)}}
 fun create():View{
  val layout=object:LinearLayout(host){override fun dispatchKeyEvent(event:KeyEvent):Boolean{if(pad.key(event))return true;return super.dispatchKeyEvent(event)}}.apply{orientation=LinearLayout.VERTICAL;setBackgroundColor(0xff161d22.toInt());isFocusableInTouchMode=true;requestFocus()}
  pad=SkyControls(host){sendSafely()}
  val top=LinearLayout(host).apply{gravity=Gravity.CENTER_VERTICAL;setPadding(12,0,12,0)}
  status=TextView(host).apply{text="请从游戏页扫码加入";setTextColor(0xffeee9d8.toInt());textSize=14f;maxLines=2}
  join=Button(host).apply{text="加入";setOnClickListener{if(controlId.isNotEmpty())stop()else try{controlId=checkNotNull(core).open();seq=0;ack=0;ready=false}catch(e:Exception){status.text=e.message?:"无法加入游戏"}}}
  teamButton=Button(host).apply{text="1队";contentDescription="切换队伍";setOnClickListener{if(ready&&runCatching{JSONObject(core?.status()?.optString("reply").orEmpty()).optString("phase")}.getOrNull()!="waiting")return@setOnClickListener;team=team%4+1;text="${team}队";pad.releaseAll();sendSafely()}}
  val settings=Button(host).apply{text="瞄准";setOnClickListener{pad.releaseAll();sendSafely();dialog=AlertDialog.Builder(host).setTitle(if(gyro==null)"触控瞄准 · 无陀螺仪"else"陀螺仪").setItems(arrayOf("归正瞄准","灵敏度：$sensitivity",if(gyroEnabled)"关闭陀螺仪"else"开启陀螺仪")){_,which->when(which){0->pad.calibrate();1->sensitivity=when(sensitivity){.5f->1f;1f->1.5f;1.5f->2f;else->.5f};2->{gyroEnabled=!gyroEnabled;registerGyro()}}}.setNegativeButton("关闭",null).show()}}
  val back=Button(host).apply{text="返回";setOnClickListener{stop();host.finish()}}
  top.addView(status,LinearLayout.LayoutParams(0,-2,1f));top.addView(teamButton);top.addView(join);top.addView(settings);top.addView(back);layout.addView(top,LinearLayout.LayoutParams(-1,(60*host.resources.displayMetrics.density).toInt()));layout.addView(pad,LinearLayout.LayoutParams(-1,0,1f));layout.setOnApplyWindowInsetsListener{v,insets->val b=insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout());v.setPadding(b.left,b.top,b.right,b.bottom);insets};return layout
 }
 private fun refresh(){val s=core?.status()?:return;val phase=s.optString("phase");if(autoJoin&&resumed&&focused&&s.optBoolean("connected")&&s.optBoolean("available")){autoJoin=false;controlId=checkNotNull(core).open();seq=0;ack=0;return};ready=controlId.isNotEmpty()&&phase=="ready";if(controlId.isNotEmpty()&&phase in listOf("failed","stopped","idle")){controlId="";pad.releaseAll()};pad.active=ready&&resumed&&focused;join.text=if(controlId.isEmpty())"加入"else"离开";join.isEnabled=controlId.isNotEmpty()||(s.optBoolean("connected")&&s.optBoolean("available"));val reply=runCatching{JSONObject(s.optString("reply"))}.getOrNull();if(reply!=null)ack=maxOf(ack,reply.optInt("seq"));teamButton.isEnabled=controlId.isEmpty()||reply?.optString("phase")=="waiting";if(reply?.optString("phase")=="rejected"){stop();status.text="房间已满或已开始";return};status.text=if(ready&&reply!=null&&reply.has("player")){val p=reply.optInt("player");val hp=reply.optInt("hp");val machine=reply.optInt("machine");"P$p · ${reply.optInt("team")}队 · HP $hp · "+(if(machine>0)"机枪 ${machine}s"else"${reply.optInt("ammo")}/20 · ${reply.optInt("spare")}匣")+(reply.optString("item").takeIf{it!="null"&&it.isNotEmpty()}?.let{" · "+mapOf("grenade" to "手榴弹","rpg" to "RPG","machinegun" to "机枪","medical" to "医疗包")[it]}.orEmpty())}else s.optString("detail");registerGyro()}
 private fun send(){if(ready&&controlId.isNotEmpty()&&resumed&&focused){if(seq>ack){if(SystemClock.elapsedRealtime()-sentAt>500){stop();status.text="游戏回执超时"};return};if(seq==Int.MAX_VALUE){stop();return};core?.input(controlId,pad.packet(++seq,team));sentAt=SystemClock.elapsedRealtime()}}
 private fun sendSafely(){try{send()}catch(_:Exception){stop()}}
 private fun stop(){pad.releaseAll();runCatching{core?.close()};controlId="";ready=false;pad.active=false;sensors.unregisterListener(this);registered=false;previous=0}
 private var registered=false
 private fun registerGyro(){val wanted=ready&&resumed&&focused&&gyroEnabled&&gyro!=null;if(wanted==registered)return;sensors.unregisterListener(this);previous=0;registered=wanted;if(wanted)sensors.registerListener(this,gyro,SensorManager.SENSOR_DELAY_GAME)}
 override fun onSensorChanged(e:SensorEvent){if(previous!=0L){val dt=((e.timestamp-previous)/1e9).toFloat();if(dt in 0f..0.1f)pad.gyro(-e.values[2]*dt*sensitivity)};previous=e.timestamp}
 override fun onAccuracyChanged(sensor:Sensor?,accuracy:Int){}
 fun resume(){if(resumed)return;resumed=true;if(!bound){bound=host.bindService(Intent().setComponent(ComponentName(host.packageName,"dev.linkos.app.games.GameBridgeService")),connection,Context.BIND_AUTO_CREATE)};handler.post(tick)}
 fun pause(){autoJoin=false;resumed=false;handler.removeCallbacks(tick);dialog?.dismiss();dialog=null;stop();registered=false;if(bound){host.unbindService(connection);bound=false};core=null}
 fun focus(value:Boolean){focused=value;if(!value)stop()}
 fun close(){pause()}
}
