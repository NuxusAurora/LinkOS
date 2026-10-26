package dev.linkos.gamepad
import android.content.Context
import android.graphics.*
import android.view.MotionEvent
import android.view.View
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeProvider
import org.json.JSONObject
import kotlin.math.*

/** Pointer IDs retain control ownership until UP/CANCEL; moving across controls never rebinds. */
class GamepadView(context:Context,private val changed:()->Unit):View(context) {
    data class Control(val name:String,val box:RectF,val bit:Int=0,val axis:String="")
    private val controls=mutableListOf<Control>()
    private data class Touch(val control:Control,var x:Float,var y:Float)
    private val touches=mutableMapOf<Int,Touch>()
    private var keyState=GamepadKeys.State()
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private var radius=0f
    init{contentDescription="双摇杆游戏手柄";isFocusable=true}
    override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){
        releaseAll();controls.clear();val d=resources.displayMetrics.density
        val b=max(48*d,min(w/13f,h/5.5f));radius=min(w*.08f,h*.20f)
        fun button(name:String,x:Float,y:Float,bit:Int=0,axis:String=""){controls+=Control(name,RectF(x-b/2,y-b/2,x+b/2,y+b/2),bit,axis)}
        controls+=Control("左摇杆",RectF(w*.16f-radius,h*.40f-radius,w*.16f+radius,h*.40f+radius),axis="left")
        controls+=Control("右摇杆",RectF(w*.63f-radius,h*.72f-radius,w*.63f+radius,h*.72f+radius),axis="right")
        button("LB",w*.10f,b*.55f,256);button("LT",w*.27f,b*.55f,axis="lt");button("RB",w*.90f,b*.55f,512);button("RT",w*.73f,b*.55f,axis="rt")
        val dx=w*.35f;val dy=h*.69f
        controls+=Control("方向键",RectF(dx-b*1.35f,dy-b*1.35f,dx+b*1.35f,dy+b*1.35f),axis="dpad")
        val ax=w*.86f;val ay=h*.57f
        button("Y",ax,ay-b*1.12f,32768);button("A",ax,ay+b*1.12f,4096);button("X",ax-b*1.12f,ay,16384);button("B",ax+b*1.12f,ay,8192)
        button("选择",w*.45f,h*.23f,32);button("菜单",w*.55f,h*.23f,16);button("L3",w*.10f,h-b*.6f,64);button("R3",w*.78f,h-b*.6f,128);invalidate()
    }
    fun releaseAll(){touches.clear();keyState=GamepadKeys.State();invalidate()}
    internal fun setKeyState(value:GamepadKeys.State){keyState=value;invalidate()}
    private fun stick(axis:String):Pair<Int,Int>{
        val t=touches.values.firstOrNull{it.control.axis==axis}?:return 0 to 0
        var x=(t.x-t.control.box.centerX())/radius;var y=(t.control.box.centerY()-t.y)/radius
        val length=hypot(x,y);if(length<.12f)return 0 to 0
        val scale=((min(length,1f)-.12f)/.88f)/length;x*=scale;y*=scale
        return (x*32767).roundToInt() to (y*32767).roundToInt()
    }
    fun snapshot(sequence:Int):JSONObject {
        var buttons=touches.values.fold(keyState.buttons){mask,t->mask or t.control.bit}
        touches.values.firstOrNull{it.control.axis=="dpad"}?.let {t->
            val x=(t.x-t.control.box.centerX())/(t.control.box.width()/2);val y=(t.y-t.control.box.centerY())/(t.control.box.height()/2)
            if(x<-.28f)buttons=buttons or 4 else if(x>.28f)buttons=buttons or 8
            if(y<-.28f)buttons=buttons or 1 else if(y>.28f)buttons=buttons or 2
        }
        if(buttons and 3==3)buttons=buttons and 3.inv();if(buttons and 12==12)buttons=buttons and 12.inv()
        val(lx,ly)=stick("left");val(rx,ry)=stick("right")
        fun trigger(axis:String):Int {val key=if(axis=="lt")keyState.lt else keyState.rt;val t=touches.values.firstOrNull{it.control.axis==axis}?:return key;return max(key,((1f-(t.y-t.control.box.top)/t.control.box.height()).coerceIn(0f,1f)*255).roundToInt())}
        return JSONObject().put("v",1).put("seq",sequence).put("buttons",buttons).put("lx",lx).put("ly",ly).put("rx",rx).put("ry",ry).put("lt",trigger("lt")).put("rt",trigger("rt"))
    }
    override fun onTouchEvent(event:MotionEvent):Boolean {
        if(!isEnabled)return false
        when(event.actionMasked){
            MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_DOWN->{val i=event.actionIndex;val x=event.getX(i);val y=event.getY(i);val c=controls.lastOrNull{it.box.contains(x,y)};if(c!=null && touches.values.none{it.control==c})touches[event.getPointerId(i)]=Touch(c,x,y);parent?.requestDisallowInterceptTouchEvent(true);changed()}
            MotionEvent.ACTION_MOVE->{for(i in 0 until event.pointerCount)touches[event.getPointerId(i)]?.let{it.x=event.getX(i);it.y=event.getY(i)}}
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->{touches.remove(event.getPointerId(event.actionIndex));changed();performClick()}
            MotionEvent.ACTION_CANCEL->{releaseAll();changed()}
        };invalidate();return true
    }
    override fun performClick():Boolean {super.performClick();return true}
    override fun getAccessibilityNodeProvider()=object:AccessibilityNodeProvider(){
        override fun createAccessibilityNodeInfo(id:Int):AccessibilityNodeInfo? {
            if(id==HOST_VIEW_ID)return AccessibilityNodeInfo.obtain(this@GamepadView).apply{onInitializeAccessibilityNodeInfo(this);controls.indices.forEach{addChild(this@GamepadView,it)}}
            val c=controls.getOrNull(id)?:return null
            return AccessibilityNodeInfo.obtain().apply{
                setSource(this@GamepadView,id);setParent(this@GamepadView);packageName=context.packageName;className="android.widget.Button";contentDescription=c.name
                isEnabled=this@GamepadView.isEnabled;isVisibleToUser=isShown;isFocusable=true;isClickable=true;isCheckable=true;isChecked=pressed(c)
                val rect=Rect();c.box.roundOut(rect);setBoundsInParent(rect);val xy=IntArray(2);getLocationOnScreen(xy);rect.offset(xy[0],xy[1]);setBoundsInScreen(rect)
                addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK)
                if(c.axis.isNotEmpty())listOf("左","右","上","下","回中").forEachIndexed{n,label->addAction(AccessibilityNodeInfo.AccessibilityAction(0x02000001+n,label))}
            }
        }
        override fun performAction(id:Int,action:Int,args:android.os.Bundle?):Boolean {
            val c=controls.getOrNull(id)?:return false;if(!isEnabled)return false;val key=-1000-id
            when(action){
                AccessibilityNodeInfo.ACTION_CLICK->{if(touches.containsKey(key))touches.remove(key)else touches[key]=Touch(c,c.box.centerX(),c.box.centerY())}
                in 0x02000001..0x02000005->{val direction=action-0x02000001;if(direction==4)touches.remove(key)else{
                    val reach=if(c.axis in setOf("left","right"))radius else c.box.width()*.4f
                    touches[key]=Touch(c,c.box.centerX()+when(direction){0->-reach;1->reach;else->0f},c.box.centerY()+when(direction){2->-reach;3->reach;else->0f})
                }}
                else->return false
            };changed();invalidate();sendAccessibilityEvent(android.view.accessibility.AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);return true
        }
    }
    private fun pressed(c:Control)=touches.values.any{it.control==c} || (c.bit!=0 && keyState.buttons and c.bit!=0) || (c.axis=="lt" && keyState.lt>0) || (c.axis=="rt" && keyState.rt>0)
    override fun onDraw(canvas:Canvas){
        super.onDraw(canvas)
        for(c in controls){
            paint.color=if(pressed(c))0xff315b80.toInt()else 0xff292c33.toInt();paint.style=Paint.Style.FILL
            if(c.axis in setOf("left","right")){
                canvas.drawCircle(c.box.centerX(),c.box.centerY(),radius,paint);val(x,y)=stick(c.axis);paint.color=0xff7794ac.toInt();canvas.drawCircle(c.box.centerX()+x/32767f*radius*.6f,c.box.centerY()-y/32767f*radius*.6f,radius*.38f,paint)
            }else if(c.axis=="dpad"){
                val unit=c.box.width()/2.7f;val x=c.box.centerX();val y=c.box.centerY()
                canvas.drawRoundRect(RectF(x-unit*.45f,c.box.top,x+unit*.45f,c.box.bottom),8f,8f,paint)
                canvas.drawRoundRect(RectF(c.box.left,y-unit*.45f,c.box.right,y+unit*.45f),8f,8f,paint)
                paint.color=0xffeeeeee.toInt();paint.textAlign=Paint.Align.CENTER;paint.textSize=16*resources.displayMetrics.scaledDensity
                for((label,px,py) in listOf(Triple("↑",x,y-unit*.85f),Triple("↓",x,y+unit*.85f),Triple("←",x-unit*.85f,y),Triple("→",x+unit*.85f,y)))canvas.drawText(label,px,py-(paint.ascent()+paint.descent())/2,paint)
            }else{canvas.drawRoundRect(c.box,12f,12f,paint);paint.color=0xffeeeeee.toInt();paint.textAlign=Paint.Align.CENTER;paint.textSize=16*resources.displayMetrics.scaledDensity;canvas.drawText(c.name,c.box.centerX(),c.box.centerY()-(paint.ascent()+paint.descent())/2,paint)}
        }
    }
}
