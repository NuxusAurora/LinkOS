package dev.linkos.app.chat

import android.app.*
import android.content.*
import android.graphics.Color
import android.graphics.Typeface
import android.os.IBinder
import android.provider.Settings
import android.view.*
import android.widget.*
import androidx.core.app.NotificationCompat
import dev.linkos.app.LinkApplication
import dev.linkos.app.MainActivity
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.combine

class ChatService:Service() {
    private val runtime get()=(application as LinkApplication).runtime
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private lateinit var windows:WindowManager
    private var panel:LinearLayout?=null
    private var expanded=false
    private var header:TextView?=null
    private var history:TextView?=null
    private var editor:EditText?=null
    private var draft=""
    private var params:WindowManager.LayoutParams?=null
    private var islandBackground:ConnectionIslandDrawable?=null
    private var connectionPhase=IslandConnectionPhase.IDLE
    override fun onBind(intent:Intent?):IBinder?=null
    override fun onCreate(){super.onCreate();windows=getSystemService(WindowManager::class.java)
        val notifications=getSystemService(NotificationManager::class.java)
        notifications.createNotificationChannel(NotificationChannel("chat","设备聊天连接",NotificationManager.IMPORTANCE_LOW))
        val open=PendingIntent.getActivity(this,1,Intent(this,MainActivity::class.java).putExtra("chat",true),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val stop=PendingIntent.getService(this,2,Intent(this,ChatService::class.java).setAction("stop"),PendingIntent.FLAG_IMMUTABLE)
        val show=PendingIntent.getService(this,3,Intent(this,ChatService::class.java).setAction("show"),PendingIntent.FLAG_IMMUTABLE)
        startForeground(30,NotificationCompat.Builder(this,"chat").setSmallIcon(dev.linkos.app.R.drawable.ic_linkos).setContentTitle("LinkOS 后台聊天").setContentText("点此打开聊天 · 可停止后台服务").setContentIntent(open).setOngoing(true).addAction(0,"显示胶囊",show).addAction(0,"停止连接",stop).build())
        runtime.backgroundStarted(true)
        scope.launch {combine(runtime.controller.state,runtime.chat.state) {pairing,chat->pairing to chat}.collect {(pairing,state)->
            val nextPhase=when {pairing.busy->IslandConnectionPhase.CONNECTING;pairing.connectedId!=null->IslandConnectionPhase.CONNECTED;else->IslandConnectionPhase.IDLE}
            if(nextPhase!=connectionPhase){connectionPhase=nextPhase;islandBackground?.setPhase(nextPhase)}
            header?.text=panelTitle()
            header?.stateDescription=panelTitle().removePrefix("L  ")
            history?.text=state.messages.filter {it.peerId==state.connectedId}.takeLast(6).joinToString("\n\n") {(if(it.outgoing) "我：" else "电脑：")+it.text}
        }}
    }
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        if(intent?.action=="stop"){runtime.setBackgroundEnabled(false);stopSelf();return START_NOT_STICKY}
        if(panel==null && Settings.canDrawOverlays(this))showPanel()
        return START_NOT_STICKY
    }
    private fun dp(value:Int)=(value*resources.displayMetrics.density).toInt()
    private fun text(value:String,size:Float=14f)=TextView(this).apply {text=value;setTextColor(Color.WHITE);textSize=size;setPadding(dp(12),dp(10),dp(12),dp(10))}
    private fun panelTitle():String {
        val pairing=runtime.controller.state.value
        val last=runtime.chat.state.value.messages.lastOrNull {it.peerId==pairing.connectedId && !it.outgoing}
        return when {pairing.busy->"L  正在连接…";pairing.connectedId==null->"L  等待连接";last!=null->"L  ${last.text.take(20)}";else->"L  设备已连接"}
    }
    private fun showPanel(){
        val decoration=ConnectionIslandDrawable(resources.displayMetrics.density)
        val root=LinearLayout(this).apply {orientation=LinearLayout.VERTICAL;setPadding(dp(8),dp(4),dp(8),dp(4));background=decoration;elevation=dp(12).toFloat()}
        val title=text(panelTitle(),14f).apply {typeface=Typeface.DEFAULT_BOLD;setSingleLine(true);minHeight=dp(44);ellipsize=android.text.TextUtils.TruncateAt.END;contentDescription="展开或收起 LinkOS 聊天";stateDescription=panelTitle().removePrefix("L  ");accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE;setOnClickListener{expanded=!expanded;renderPanel()}}
        root.addView(title);header=title
        params=WindowManager.LayoutParams(dp(190),WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,android.graphics.PixelFormat.TRANSLUCENT).apply {gravity=Gravity.TOP or Gravity.CENTER_HORIZONTAL;y=dp(40)}
        panel=root
        islandBackground=decoration
        try {windows.addView(root,params);decoration.setPhase(if(connectionPhase==IslandConnectionPhase.CONNECTING)connectionPhase else IslandConnectionPhase.IDLE);renderPanel()}catch(_:Exception){removePanel();runtime.controller.message("悬浮权限不可用，可从通知打开聊天")}
    }
    private fun renderPanel(){
        val root=panel?:return;editor?.let {draft=it.text.toString()};editor=null;while(root.childCount>1)root.removeViewAt(1);history=null
        params!!.width=minOf(dp(if(expanded)320 else 190),resources.displayMetrics.widthPixels-dp(24))
        params!!.flags=WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or (if(expanded)0 else WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        if(expanded){
            val log=text(runtime.chat.state.value.messages.filter {it.peerId==runtime.chat.state.value.connectedId}.takeLast(6).joinToString("\n\n"){(if(it.outgoing)"我：" else "电脑：")+it.text},13f).apply {setTextIsSelectable(true)}
            history=log;root.addView(ScrollView(this).apply {addView(log)},LinearLayout.LayoutParams(-1,dp(160)))
            val input=EditText(this).apply {setTextColor(Color.WHITE);setHintTextColor(Color.LTGRAY);hint="发送消息";maxLines=3;filters=arrayOf(android.text.InputFilter.LengthFilter(2048));inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE;setText(draft)}
            editor=input
            root.addView(input,LinearLayout.LayoutParams(-1,dp(64)))
            val actions=LinearLayout(this)
            fun action(label:String,click:()->Unit){actions.addView(text(label).apply {isClickable=true;contentDescription=label;setOnClickListener{click()}},LinearLayout.LayoutParams(0,dp(48),1f))}
            action("＋文件"){startActivity(Intent(this,MainActivity::class.java).putExtra("chat",true).putExtra("pickFile",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));expanded=false;renderPanel()}
            action("发送"){try{runtime.chat.send(input.text.toString());input.setText("")}catch(e:Exception){Toast.makeText(this,e.message,Toast.LENGTH_SHORT).show()}}
            action("复制"){runtime.chat.state.value.messages.lastOrNull {it.peerId==runtime.chat.state.value.connectedId && !it.outgoing}?.let {copyMessage(this,it.text)}}
            action("隐藏"){removePanel()};root.addView(actions)
        }
        try{windows.updateViewLayout(root,params)}catch(_:Exception){removePanel()}
    }
    private fun removePanel(){editor?.let {draft=it.text.toString()};editor=null;islandBackground?.dispose();islandBackground=null;panel?.let {runCatching{windows.removeView(it)}};panel=null;header=null;history=null}
    override fun onDestroy(){removePanel();scope.cancel();runtime.backgroundStarted(false);runtime.controller.disconnect();super.onDestroy()}
}
fun copyMessage(context:Context,text:String){
    val clip=ClipData.newPlainText("LinkOS 消息",text)
    if(android.os.Build.VERSION.SDK_INT>=33)clip.description.extras=android.os.PersistableBundle().apply {putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE,true)}
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
}
