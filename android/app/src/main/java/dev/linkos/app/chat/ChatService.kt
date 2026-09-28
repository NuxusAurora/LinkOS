package dev.linkos.app.chat

import android.app.*
import android.content.*
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.os.IBinder
import android.provider.Settings
import android.view.*
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.core.app.NotificationCompat
import dev.linkos.app.LinkApplication
import dev.linkos.app.MainActivity
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.combine
import kotlin.math.abs
import kotlin.math.roundToInt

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
    private fun usableSize():Pair<Int,Int> {
        val metrics=windows.currentWindowMetrics
        val safe=metrics.windowInsets.getInsetsIgnoringVisibility(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
        val keyboard=panel?.rootWindowInsets?.getInsets(WindowInsets.Type.ime())?.bottom?:0
        return (metrics.bounds.width()-safe.left-safe.right).coerceAtLeast(1) to
            (metrics.bounds.height()-safe.top-maxOf(safe.bottom,keyboard)).coerceAtLeast(1)
    }
    private fun positionPanel(force:Boolean=false){
        val root=panel?:return;val layout=params?:return;val (width,height)=usableSize()
        val margin=dp(12)
        val maxX=(width-layout.width-margin).coerceAtLeast(0)
        val maxY=(height-root.height-margin).coerceAtLeast(0)
        val x=layout.x.coerceIn(minOf(margin,maxX),maxX)
        val y=layout.y.coerceIn(minOf(margin,maxY),maxY)
        if(!force && x==layout.x && y==layout.y)return
        layout.x=x;layout.y=y
        try{windows.updateViewLayout(root,layout)}catch(_:Exception){removePanel()}
    }
    private fun headerGestures(title:TextView){
        val slop=ViewConfiguration.get(this).scaledTouchSlop
        var pointer=MotionEvent.INVALID_POINTER_ID;var originX=0f;var originY=0f
        var windowX=0;var windowY=0;var dragging=false
        title.setOnTouchListener {view,event->
            when(event.actionMasked){
                MotionEvent.ACTION_DOWN->{
                    pointer=event.getPointerId(0);originX=event.rawX;originY=event.rawY
                    windowX=params?.x?:0;windowY=params?.y?:0;dragging=false;view.isPressed=true
                }
                MotionEvent.ACTION_MOVE->{
                    val index=event.findPointerIndex(pointer)
                    if(index>=0){
                        val dx=event.getRawX(index)-originX;val dy=event.getRawY(index)-originY
                        if(!dragging && (abs(dx)>slop || abs(dy)>slop)){dragging=true;view.isPressed=false}
                        if(dragging){params?.let {it.x=windowX+dx.roundToInt();it.y=windowY+dy.roundToInt()};positionPanel(force=true)}
                    }
                }
                MotionEvent.ACTION_POINTER_DOWN->{dragging=true;view.isPressed=false}
                MotionEvent.ACTION_POINTER_UP->if(event.getPointerId(event.actionIndex)==pointer){pointer=MotionEvent.INVALID_POINTER_ID;view.isPressed=false}
                MotionEvent.ACTION_UP->{
                    if(pointer!=MotionEvent.INVALID_POINTER_ID && !dragging)view.performClick()
                    pointer=MotionEvent.INVALID_POINTER_ID;view.isPressed=false
                }
                MotionEvent.ACTION_CANCEL->{pointer=MotionEvent.INVALID_POINTER_ID;view.isPressed=false}
            }
            true
        }
    }
    private fun collapsePanel(){
        if(!expanded)return
        panel?.let {getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(it.windowToken,0)}
        expanded=false;renderPanel()
    }
    private fun showPanel(){
        val decoration=ConnectionIslandDrawable(resources.displayMetrics.density)
        val root=LinearLayout(this).apply {orientation=LinearLayout.VERTICAL;setPadding(dp(8),dp(4),dp(8),dp(4));background=decoration;elevation=dp(12).toFloat()}
        val title=text(panelTitle(),14f).apply {typeface=Typeface.DEFAULT_BOLD;setSingleLine(true);minHeight=dp(44);ellipsize=android.text.TextUtils.TruncateAt.END;contentDescription="轻点展开或收起 LinkOS 聊天，按住拖动";stateDescription=panelTitle().removePrefix("L  ");accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE;setOnClickListener{if(expanded)collapsePanel()else{expanded=true;renderPanel()}}}
        headerGestures(title)
        root.addView(title);header=title
        params=WindowManager.LayoutParams(dp(190),WindowManager.LayoutParams.WRAP_CONTENT,WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,android.graphics.PixelFormat.TRANSLUCENT).apply {
                gravity=Gravity.TOP or Gravity.LEFT;x=(usableSize().first-dp(190))/2;y=dp(40)
                setFitInsetsTypes(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout());setFitInsetsIgnoringVisibility(true)
                softInputMode=WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
            }
        panel=root
        islandBackground=decoration
        root.addOnLayoutChangeListener {_,left,top,right,bottom,oldLeft,oldTop,oldRight,oldBottom->
            if(right-left!=oldRight-oldLeft || bottom-top!=oldBottom-oldTop)positionPanel()
        }
        root.setOnApplyWindowInsetsListener {view,insets->view.post {if(panel===view)positionPanel()};insets}
        try {windows.addView(root,params);decoration.setPhase(if(connectionPhase==IslandConnectionPhase.CONNECTING)connectionPhase else IslandConnectionPhase.IDLE);renderPanel()}catch(_:Exception){removePanel();runtime.controller.message("悬浮权限不可用，可从通知打开聊天")}
    }
    private fun renderPanel(){
        val root=panel?:return;editor?.let {draft=it.text.toString()};editor=null;while(root.childCount>1)root.removeViewAt(1);history=null
        params!!.width=minOf(dp(if(expanded)320 else 190),(usableSize().first-dp(24)).coerceAtLeast(1))
        params!!.flags=WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or (if(expanded)0 else WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        if(expanded){
            val log=text(runtime.chat.state.value.messages.filter {it.peerId==runtime.chat.state.value.connectedId}.takeLast(6).joinToString("\n\n"){(if(it.outgoing)"我：" else "电脑：")+it.text},13f).apply {setTextIsSelectable(true)}
            history=log;root.addView(ScrollView(this).apply {addView(log)},LinearLayout.LayoutParams(-1,dp(160)))
            val input=EditText(this).apply {setTextColor(Color.WHITE);setHintTextColor(Color.LTGRAY);hint="发送消息";maxLines=3;filters=arrayOf(android.text.InputFilter.LengthFilter(2048));inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE;setText(draft)}
            editor=input
            root.addView(input,LinearLayout.LayoutParams(-1,dp(64)))
            val actions=LinearLayout(this)
            fun action(label:String,click:()->Unit){actions.addView(text(label).apply {isClickable=true;contentDescription=label;setOnClickListener{click()}},LinearLayout.LayoutParams(0,dp(48),1f))}
            action("＋文件"){collapsePanel();startActivity(Intent(this,MainActivity::class.java).putExtra("chat",true).putExtra("pickFile",true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}
            action("发送"){try{runtime.chat.send(input.text.toString());input.setText("")}catch(e:Exception){Toast.makeText(this,e.message,Toast.LENGTH_SHORT).show()}}
            action("复制"){runtime.chat.state.value.messages.lastOrNull {it.peerId==runtime.chat.state.value.connectedId && !it.outgoing}?.let {copyMessage(this,it.text)}}
            action("收起"){collapsePanel()};root.addView(actions)
        }
        positionPanel(force=true)
    }
    override fun onConfigurationChanged(newConfig:Configuration){super.onConfigurationChanged(newConfig);if(panel!=null)renderPanel()}
    private fun removePanel(){editor?.let {draft=it.text.toString()};editor=null;islandBackground?.dispose();islandBackground=null;panel?.let {runCatching{windows.removeView(it)}};panel=null;header=null;history=null}
    override fun onDestroy(){removePanel();scope.cancel();runtime.backgroundStarted(false);runtime.controller.disconnect();super.onDestroy()}
}
fun copyMessage(context:Context,text:String){
    val clip=ClipData.newPlainText("LinkOS 消息",text)
    if(android.os.Build.VERSION.SDK_INT>=33)clip.description.extras=android.os.PersistableBundle().apply {putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE,true)}
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
}
