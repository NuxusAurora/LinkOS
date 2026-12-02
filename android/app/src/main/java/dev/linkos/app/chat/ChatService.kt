package dev.linkos.app.chat

import android.app.*
import android.content.*
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.Typeface
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import android.view.*
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.core.app.NotificationCompat
import dev.linkos.app.LinkApplication
import dev.linkos.app.MainActivity
import dev.linkos.app.dynamicisland.SystemTransferIsland
import dev.linkos.app.dynamicisland.islandProgress
import dev.linkos.app.dynamicisland.geometry.ScreenGeometryProvider
import dev.linkos.app.dynamicisland.geometry.IslandPosition
import dev.linkos.app.dynamicisland.overlay.IslandWindowManager
import dev.linkos.app.dynamicisland.ui.LongEdgeIslandView
import dev.linkos.app.dynamicisland.ui.IslandContentView
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlin.math.abs
import kotlin.math.roundToInt

class ChatService:Service() {
    private val runtime get()=(application as LinkApplication).runtime
    private val scope=CoroutineScope(SupervisorJob()+Dispatchers.Main.immediate)
    private lateinit var windows:WindowManager
    private lateinit var systemIsland:SystemTransferIsland
    private val islandRequested=MutableStateFlow(false)
    private var systemIslandVisible=false
    private var panel:LinearLayout?=null
    private var expanded=false
    private var attachmentsExpanded=false
    private var header:TextView?=null
    private var history:TextView?=null
    private var historyScroll:ScrollView?=null
    private var editor:EditText?=null
    private var draft=""
    private var islandWindows:IslandWindowManager?=null
    private var islandPosition=IslandPosition()
    private var island:LongEdgeIslandView?=null
    private var content:IslandContentView?=null
    private var islandBackground:ConnectionIslandDrawable?=null
    private var connectionPhase=IslandConnectionPhase.IDLE
    private var clipboardTapPending=false
    private var automaticCopyAfter:Long?=null
    private var automaticCopyEpoch=0L
    private val copyListener=object:dev.linkos.app.clipboard.ClipboardCopyGesture.Listener {
        override fun available() = !expanded && island!=null && runtime.backgroundEnabled.value &&
            runtime.clipboard.ready() && unlocked()
        override fun copied(notBefore:Long){
            if(!available())return
            beginClipboardFocus(notBefore)
        }
        override fun cancel(){cancelClipboardTap()}
    }
    private val screenReceiver=object:BroadcastReceiver(){
        override fun onReceive(context:Context?,intent:Intent?){cancelClipboardTap();reconcileIsland()}
    }
    private var clipboardFocusTimeout:Job?=null
    private var clipboardFeedback:Job?=null
    private var showingClipboardFeedback=false
    private var clipboardFeedbackMessage:String?=null
    override fun onBind(intent:Intent?):IBinder?=null
    override fun onCreate(){super.onCreate();windows=getSystemService(WindowManager::class.java)
        runtime.clipboardCopyGesture.listener=copyListener
        androidx.core.content.ContextCompat.registerReceiver(this,screenReceiver,IntentFilter(Intent.ACTION_SCREEN_OFF),androidx.core.content.ContextCompat.RECEIVER_NOT_EXPORTED)
        val notifications=getSystemService(NotificationManager::class.java)
        notifications.createNotificationChannel(NotificationChannel("chat","设备聊天连接",NotificationManager.IMPORTANCE_LOW))
        val open=PendingIntent.getActivity(this,1,Intent(this,MainActivity::class.java).putExtra("chat",true),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val stop=PendingIntent.getService(this,2,Intent(this,ChatService::class.java).setAction("stop"),PendingIntent.FLAG_IMMUTABLE)
        val show=PendingIntent.getService(this,3,Intent(this,ChatService::class.java).setAction("show"),PendingIntent.FLAG_IMMUTABLE)
        startForeground(30,NotificationCompat.Builder(this,"chat").setSmallIcon(dev.linkos.app.R.drawable.ic_linkos).setContentTitle("LinkOS 后台聊天").setContentText("点此打开聊天 · 可停止后台服务").setContentIntent(open).setOngoing(true).addAction(0,"显示胶囊",show).addAction(0,"停止连接",stop).build())
        val openTransfer=PendingIntent.getActivity(this,4,Intent(this,MainActivity::class.java),PendingIntent.FLAG_IMMUTABLE)
        systemIsland=SystemTransferIsland(this,openTransfer)
        scope.launch {
            systemIsland.follow(runtime.files.state,islandRequested){visible->
                systemIslandVisible=visible
                reconcileIsland()
            }
        }
        scope.launch {runtime.files.state.map {it.islandProgress()}.distinctUntilChanged().collect {updateIslandLabel()}}
        runtime.backgroundStarted(true)
        scope.launch {combine(runtime.controller.state,runtime.chat.state,runtime.clipboard.state) {pairing,chat,clipboard->Triple(pairing,chat,clipboard)}.collect {(pairing,_,_)->
            if(!runtime.clipboard.ready() && clipboardTapPending)cancelClipboardTap()
            val nextPhase=when {pairing.busy->IslandConnectionPhase.CONNECTING;pairing.connectedId!=null->IslandConnectionPhase.CONNECTED;else->IslandConnectionPhase.IDLE}
            if(nextPhase!=connectionPhase){connectionPhase=nextPhase;islandBackground?.setPhase(nextPhase)}
            header?.text=panelTitle()
            header?.stateDescription=panelTitle().removePrefix("L  ")
            updateIslandLabel()
            updateHistory()
        }}
    }
    override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
        if(intent?.action=="stop"){runtime.controller.disconnect();runtime.setBackgroundEnabled(false);stopSelf();return START_NOT_STICKY}
        if(!runtime.backgroundEnabled.value){stopSelf();return START_NOT_STICKY}
        islandRequested.value=true
        reconcileIsland(showOverlay=intent?.action=="show")
        return START_STICKY
    }
    private fun reconcileIsland(showOverlay:Boolean=false){
        if(!islandRequested.value)return
        if(systemIslandVisible && !showOverlay){
            // An open editor or a clipboard operation keeps its current window until it ends.
            if(!expanded && !clipboardTapPending && !showingClipboardFeedback && panel!=null)removePanel()
        }else if(panel==null && Settings.canDrawOverlays(this))showPanel()
        updateIslandLabel()
    }
    private fun dp(value:Int)=(value*resources.displayMetrics.density).toInt()
    private fun text(value:String,size:Float=14f)=TextView(this).apply {text=value;setTextColor(Color.WHITE);textSize=size;setPadding(dp(12),dp(10),dp(12),dp(10))}
    private fun panelTitle():String {
        val pairing=runtime.controller.state.value
        val last=runtime.chat.state.value.messages.lastOrNull {it.peerId==pairing.connectedId && !it.outgoing}
        return when {pairing.busy->"L  正在连接…";pairing.connectedId==null->"L  等待连接";last!=null->"L  ${last.text.take(20)}";else->"L  设备已连接"}
    }
    private fun updateIslandLabel(){
        island?.label=when {
            expanded->"L  点击收起"
            showingClipboardFeedback->"L  ${clipboardFeedbackMessage?:when(val detail=runtime.clipboard.state.value.detail){
                "已同步到电脑","已同步到电脑，可以粘贴"->"粘贴成功"
                else->detail
            }}"
            runtime.clipboard.ready()->"L  点击粘贴至电脑"
            !systemIslandVisible->runtime.files.state.value.islandProgress()?.let {"L  ${it.compactLabel}"}?:panelTitle()
            else->panelTitle()
        }
        island?.contentDescription=when {
            expanded->"LinkOS 灵动岛，点击收起聊天，拖动可移至屏幕四边"
            runtime.clipboard.ready()->"LinkOS 灵动岛，点击粘贴至电脑，无新内容时展开聊天，拖动可移至屏幕四边"
            else->"LinkOS 灵动岛，轻点展开聊天，拖动可移至屏幕四边"
        }
    }
    private fun expandOrSyncClipboard(){
        if(expanded){collapsePanel();return}
        if(clipboardTapPending)return
        if(!runtime.clipboard.ready()){expandPanel();return}
        beginClipboardFocus(null)
    }
    private fun expandPanel(){
        if(island==null || !unlocked())return
        cancelClipboardTap()
        clipboardFeedback?.cancel();clipboardFeedback=null
        showingClipboardFeedback=false;clipboardFeedbackMessage=null
        expanded=true;renderPanel()
    }
    private fun unlocked()=getSystemService(PowerManager::class.java).isInteractive && !getSystemService(KeyguardManager::class.java).isKeyguardLocked
    private fun beginClipboardFocus(notBefore:Long?){
        if(clipboardTapPending || !unlocked())return
        val anchor=island?:return
        automaticCopyAfter=notBefore
        automaticCopyEpoch=runtime.clipboard.epoch
        clipboardTapPending=true
        clipboardFocusTimeout=scope.launch {
            delay(1200)
            if(clipboardTapPending){
                val automatic=automaticCopyAfter!=null
                cancelClipboardTap()
                if(!automatic)expandPanel() else reconcileIsland()
            }
        }
        islandWindows?.setCompactFocusable(true)
        anchor.isFocusableInTouchMode=true
        anchor.requestFocus()
        anchor.post {if(clipboardTapPending && anchor.hasWindowFocus())completeClipboardTap()}
    }
    private fun completeClipboardTap(){
        if(!clipboardTapPending)return
        val automatic=automaticCopyAfter!=null
        val sent=try {
            unlocked() && (!automatic || automaticCopyEpoch==runtime.clipboard.epoch) &&
                runtime.clipboardAccess.captureFromFocusedWindow(island?.hasWindowFocus()==true,automaticCopyAfter)
        } catch(_:Exception){false} finally {cancelClipboardTap()}
        if(sent)showClipboardFeedback()
        else if(!automatic)expandPanel()
        else reconcileIsland()
    }
    private fun showClipboardFeedback(message:String?=null){
        clipboardFeedback?.cancel()
        clipboardFeedbackMessage=message;showingClipboardFeedback=true
        updateIslandLabel()
        clipboardFeedback=scope.launch {
            // Focus is already released. Only the original applied ACK/completed
            // media state may become "粘贴成功", never the local read/send result.
            if(message==null)withTimeoutOrNull(11000){runtime.clipboard.state.first {
                it.detail !in setOf("剪贴板同步中","正在准备媒体剪贴板","正在同步媒体剪贴板")
            }}
            delay(1800)
            showingClipboardFeedback=false;clipboardFeedbackMessage=null;reconcileIsland()
        }
    }
    private fun cancelClipboardTap(){
        runtime.clipboardCopyGesture.forgetMenu()
        clipboardTapPending=false
        automaticCopyAfter=null
        clipboardFocusTimeout?.cancel();clipboardFocusTimeout=null
        islandWindows?.setCompactFocusable(false)
    }
    private fun headerGestures(title:View){
        val slop=ViewConfiguration.get(this).scaledTouchSlop
        var pointer=MotionEvent.INVALID_POINTER_ID;var originX=0f;var originY=0f
        var lastX=0;var lastY=0;var dragging=false
        title.setOnTouchListener {view,event->
            when(event.actionMasked){
                MotionEvent.ACTION_DOWN->{
                    pointer=event.getPointerId(0);originX=event.rawX;originY=event.rawY
                    lastX=0;lastY=0;dragging=false;view.isPressed=true
                    islandWindows?.beginDrag()
                }
                MotionEvent.ACTION_MOVE->{
                    val index=event.findPointerIndex(pointer)
                    if(index>=0){
                        val dx=event.getRawX(index)-originX;val dy=event.getRawY(index)-originY
                        if(!dragging && (abs(dx)>slop || abs(dy)>slop)){dragging=true;view.isPressed=false;cancelClipboardTap()}
                        if(dragging){val x=dx.roundToInt();val y=dy.roundToInt();islandWindows?.moveBy(x-lastX,y-lastY);lastX=x;lastY=y}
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
    private fun openChat(pickFile:Boolean=false,pickImage:Boolean=false,showChat:Boolean=true){
        cancelClipboardTap()
        collapsePanel()
        startActivity(Intent(this,MainActivity::class.java).putExtra("chat",showChat).putExtra("pickFile",pickFile).putExtra("pickImage",pickImage)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
    }
    private fun hidePanel(){
        islandRequested.value=false
        panel?.let {getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(it.windowToken,0)}
        removePanel()
    }
    private fun updateHistory(){
        val log=history?:return
        val messages=runtime.chat.state.value.let {state->state.messages.filter {it.peerId==state.connectedId}.takeLast(6)}
        log.text=messages.joinToString("\n\n"){(if(it.outgoing)"我：" else "电脑：")+it.text}
        historyScroll?.visibility=if(messages.isEmpty())View.GONE else View.VISIBLE
        log.post {
            if(history===log){
                log.measure(View.MeasureSpec.makeMeasureSpec((panel?.width?:dp(296)).coerceAtLeast(1),View.MeasureSpec.AT_MOST),
                    View.MeasureSpec.makeMeasureSpec(0,View.MeasureSpec.UNSPECIFIED))
                historyScroll?.layoutParams=historyScroll?.layoutParams?.apply {height=minOf(dp(96),log.measuredHeight)}
                islandWindows?.refresh()
            }
        }
    }
    private fun collapsePanel(){
        if(!expanded)return
        panel?.let {getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(it.windowToken,0)}
        attachmentsExpanded=false;expanded=false;renderPanel();reconcileIsland()
    }
    private fun showPanel(){
        val decoration=ConnectionIslandDrawable(resources.displayMetrics.density)
        val root=LinearLayout(this).apply {orientation=LinearLayout.VERTICAL;setPadding(dp(8),dp(4),dp(8),dp(4))}
        val title=text(panelTitle(),12f).apply {typeface=Typeface.DEFAULT_BOLD;setPadding(dp(8),dp(4),dp(8),dp(4));setSingleLine(true);minHeight=dp(36);ellipsize=android.text.TextUtils.TruncateAt.END;contentDescription="轻点收起 LinkOS 聊天，按住拖动";stateDescription=panelTitle().removePrefix("L  ");accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE;setOnClickListener{collapsePanel()}}
        headerGestures(title)
        root.addView(title);header=title
        val anchor=LongEdgeIslandView(this).apply {
            setCompactBackground(decoration);label=panelTitle()
            onWindowFocus={focused->if(focused)completeClipboardTap() else if(clipboardTapPending){cancelClipboardTap();reconcileIsland()}}
            setOnClickListener{expandOrSyncClipboard()}
        }
        headerGestures(anchor)
        val container=IslandContentView(this).apply {addView(root)}
        panel=root;island=anchor;content=container;islandBackground=decoration
        val manager=IslandWindowManager(this,windows,ScreenGeometryProvider(this,windows),islandPosition) {
            removePanel();runtime.controller.message("悬浮权限不可用，可从通知打开聊天")
        }
        islandWindows=manager
        manager.attach(anchor,container)
        if(panel!=null){decoration.setPhase(connectionPhase);renderPanel();updateIslandLabel()}
    }
    private fun renderPanel(){
        val root=panel?:return;editor?.let {draft=it.text.toString()};editor=null;history=null;historyScroll=null
        if(expanded){
            while(root.childCount>1)root.removeViewAt(1)
            val log=text(runtime.chat.state.value.messages.filter {it.peerId==runtime.chat.state.value.connectedId}.takeLast(6).joinToString("\n\n"){(if(it.outgoing)"我：" else "电脑：")+it.text},13f).apply {setTextIsSelectable(true)}
            history=log
            val logScroll=ScrollView(this).apply {addView(log);visibility=if(log.text.isEmpty())View.GONE else View.VISIBLE}
            historyScroll=logScroll;root.addView(logScroll,LinearLayout.LayoutParams(-1,dp(96)))
            val input=EditText(this).apply {setTextColor(Color.WHITE);setHintTextColor(Color.LTGRAY);hint="发送消息";maxLines=3;filters=arrayOf(android.text.InputFilter.LengthFilter(2048));inputType=android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE;setText(draft)}
            editor=input
            root.addView(input,LinearLayout.LayoutParams(-1,dp(56)))
            val actions=LinearLayout(this)
            fun action(label:String,description:String=label,click:()->Unit){actions.addView(text(label,13f).apply {gravity=Gravity.CENTER;setPadding(dp(4),dp(4),dp(4),dp(4));setSingleLine(true);ellipsize=android.text.TextUtils.TruncateAt.END;isClickable=true;isFocusable=true;contentDescription=description;setOnClickListener{if(expanded)click()}},LinearLayout.LayoutParams(0,dp(44),1f))}
            val attachmentOptions=LinearLayout(this).apply {visibility=if(attachmentsExpanded)View.VISIBLE else View.GONE}
            action("＋","展开图片、视频和文件选项"){
                attachmentsExpanded=!attachmentsExpanded
                attachmentOptions.visibility=if(attachmentsExpanded)View.VISIBLE else View.GONE
                actions.getChildAt(0).apply {
                    stateDescription=if(attachmentsExpanded)"已展开" else "已收起"
                    contentDescription=if(attachmentsExpanded)"收起图片、视频和文件选项" else "展开图片、视频和文件选项"
                }
                islandWindows?.refresh()
            }
            actions.getChildAt(0).stateDescription=if(attachmentsExpanded)"已展开" else "已收起"
            actions.getChildAt(0).contentDescription=if(attachmentsExpanded)"收起图片、视频和文件选项" else "展开图片、视频和文件选项"
            action("发送"){try{runtime.chat.send(input.text.toString());input.setText("")}catch(e:Exception){Toast.makeText(this,e.message,Toast.LENGTH_SHORT).show()}}
            action("打开","打开 LinkOS"){openChat(showChat=false)}
            action("隐藏"){hidePanel()};root.addView(actions)
            fun attachment(label:String,image:Boolean){attachmentOptions.addView(text(label,14f).apply {
                gravity=Gravity.CENTER;minHeight=dp(44);isClickable=true;isFocusable=true
                contentDescription="选择$label"
                setOnClickListener{if(expanded)openChat(pickFile=!image,pickImage=image)}
            },LinearLayout.LayoutParams(0,dp(44),1f))}
            attachment("图片和视频",true);attachment("文件",false);root.addView(attachmentOptions)
            updateHistory()
        }
        islandWindows?.setExpanded(expanded)
        updateIslandLabel()
    }
    override fun onConfigurationChanged(newConfig:Configuration){super.onConfigurationChanged(newConfig);if(panel!=null)renderPanel()}
    private fun removePanel(){cancelClipboardTap();clipboardFeedback?.cancel();clipboardFeedback=null;showingClipboardFeedback=false;clipboardFeedbackMessage=null;editor?.let {draft=it.text.toString()};editor=null;islandBackground?.dispose();islandBackground=null;islandWindows?.let {islandPosition=it.position;it.dispose()};islandWindows=null;panel=null;island=null;content=null;header=null;history=null;historyScroll=null;attachmentsExpanded=false;expanded=false}
    override fun onDestroy(){islandRequested.value=false;scope.cancel();systemIsland.dismiss();if(runtime.clipboardCopyGesture.listener===copyListener)runtime.clipboardCopyGesture.listener=null;unregisterReceiver(screenReceiver);removePanel();runtime.backgroundStarted(false);super.onDestroy()}
}
fun copyMessage(context:Context,text:String){
    val clip=ClipData.newPlainText("LinkOS 消息",text)
    if(android.os.Build.VERSION.SDK_INT>=33)clip.description.extras=android.os.PersistableBundle().apply {putBoolean(android.content.ClipDescription.EXTRA_IS_SENSITIVE,true)}
    context.getSystemService(ClipboardManager::class.java).setPrimaryClip(clip)
}
