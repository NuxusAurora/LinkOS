package dev.linkos.skyisland
import android.content.Context
import android.graphics.*
import android.view.*
import org.json.JSONObject
import kotlin.math.*

internal class SkyControls(context:Context,private val changed:()->Unit):View(context){
 var move=0f;private set
 private val point=SkyAimPoint()
 val aim get()=point.angle
 val aimX get()=point.x
 val aimY get()=point.y
 var jump=0;private set
 var use=0;private set
 var reload=0;private set
 var drop=0;private set
 private val touches=mutableMapOf<Int,String>();private var lx=0f;private var ly=0f
 private var firePress=0
 private var up=false;private var down=false
 private var stickJump=false
 private var stickDrop=false
 var active=false;set(value){field=value;if(!value)releaseAll();invalidate()}
 private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
 private val d=resources.displayMetrics.density
 private fun radius()=min(width*.115f,height*.29f)
 private fun center(name:String):Pair<Float,Float> { val point=when(name){"left"->width*.17f to height*.54f;"right"->width*.61f to height*.54f;"A"->width*.84f to height*.76f;"B"->width*.94f to height*.46f;else->width*.82f to height*.2f}; val margin=(if(name=="left"||name=="right")radius()else buttonRadius())+2*d; return point.first.coerceIn(margin.coerceAtMost(width/2f),(width-margin).coerceAtLeast(width/2f)) to point.second.coerceIn(margin.coerceAtMost(height/2f),(height-margin).coerceAtLeast(height/2f)) }
 private fun buttonRadius()=max(24*d,min(32*d,height*.14f))
 fun packet(seq:Int,team:Int,allowDrop:Boolean=false)=JSONObject().put("seq",seq).put("move",move.toDouble()).put("aim",aim.toDouble().coerceIn(-Math.PI,Math.PI)).put("aimX",aimX.toDouble()).put("aimY",aimY.toDouble()).put("fire",up).put("firePress",firePress).put("jump",jump).put("use",use).put("reload",reload).put("team",team).apply{if(allowDrop)put("drop",drop)}.toString()
 fun gyro(dx:Float,dy:Float){if(!active)return;point.move(dx,dy);invalidate()}
 fun shake(){if(!active)return;jump++;changed()}
 fun calibrate(){point.zero();invalidate();changed()}
 fun key(event:KeyEvent):Boolean{if(!active||event.keyCode !in listOf(KeyEvent.KEYCODE_VOLUME_UP,KeyEvent.KEYCODE_VOLUME_DOWN)||event.action !in listOf(KeyEvent.ACTION_DOWN,KeyEvent.ACTION_UP))return false;val pressed=event.action==KeyEvent.ACTION_DOWN;if((if(event.keyCode==KeyEvent.KEYCODE_VOLUME_UP)up else down)==pressed)return true;if(event.keyCode==KeyEvent.KEYCODE_VOLUME_UP){up=pressed;if(pressed)firePress++}else{down=pressed;if(pressed)use++};changed();return true}
 fun releaseAll(){touches.clear();move=0f;up=false;down=false;stickJump=false;stickDrop=false;lx=0f;ly=0f;invalidate()}
 override fun onTouchEvent(e:MotionEvent):Boolean{if(!active)return true;val index=e.actionIndex;val id=e.getPointerId(index);when(e.actionMasked){MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_DOWN->{val x=e.getX(index);val y=e.getY(index);val target=listOf("A","B","Y","left","right").firstOrNull{name->val(cyX,cyY)=center(name);hypot(x-cyX,y-cyY)<if(name in listOf("left","right"))radius()*1.35f else buttonRadius()*1.2f};if(target!=null&&!touches.containsValue(target)){touches[id]=target;when(target){"A"->jump++;"B"->use++;"Y"->reload++};update(id,x,y)}}
MotionEvent.ACTION_MOVE->{for(i in 0 until e.pointerCount)update(e.getPointerId(i),e.getX(i),e.getY(i))}
MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->{if(touches.remove(id)=="left"){move=0f;lx=0f;ly=0f;stickJump=false;stickDrop=false};performClick()}
MotionEvent.ACTION_CANCEL->releaseAll()};invalidate();changed();return true}
 private fun update(id:Int,x:Float,y:Float){val target=touches[id]?:return;val(cx,cy)=center(target);val dx=x-cx;val dy=y-cy;if(target=="left"){val r=radius();if(r<=0f)return;val length=hypot(dx,dy);val scale=if(length>r)r/length else 1f;lx=dx*scale;ly=dy*scale;val raw=(lx/r).coerceIn(-1f,1f);move=if(abs(raw)<.12f)0f else sign(raw)*(abs(raw)-.12f)/.88f;val vertical=ly/r;if(!stickJump&&vertical<=-.55f){stickJump=true;jump++}else if(stickJump&&vertical>=-.3f)stickJump=false;if(!stickDrop&&vertical>=.55f){stickDrop=true;drop++}else if(stickDrop&&vertical<=.3f)stickDrop=false}else if(target=="right")point.touch(dx,dy,radius())}
 override fun performClick():Boolean{super.performClick();return true}
 override fun onDraw(c:Canvas){super.onDraw(c);c.drawColor(Color.rgb(22,29,34));paint.typeface=Typeface.create("sans-serif",Typeface.BOLD);paint.textAlign=Paint.Align.CENTER;for(name in listOf("left","right","A","B","Y")){val(cx,cy)=center(name);val stick=name=="left"||name=="right";val r=if(stick)radius()else buttonRadius();paint.style=Paint.Style.FILL;paint.color=if(touches.containsValue(name))Color.rgb(81,112,111)else Color.rgb(39,52,59);paint.alpha=if(active)255 else 110;c.drawCircle(cx,cy,r,paint);paint.style=Paint.Style.STROKE;paint.strokeWidth=2*d;paint.color=Color.rgb(116,148,148);c.drawCircle(cx,cy,r,paint);paint.style=Paint.Style.FILL;if(stick){val x=if(name=="left")lx else point.x.coerceIn(-.35f,.35f)/.35f*r*.65f;val y=if(name=="left")ly else point.y.coerceIn(-.622f,.622f)/.622f*r*.65f;paint.color=Color.rgb(224,184,125);c.drawCircle(cx+x,cy+y,r*.28f,paint);paint.color=Color.rgb(190,204,201);paint.textSize=13*resources.displayMetrics.scaledDensity;c.drawText(if(name=="left")"移动"else"瞄准",cx,min(height-4*d,cy+r+23*d),paint)}else{paint.color=Color.rgb(239,233,216);paint.textSize=20*resources.displayMetrics.scaledDensity;c.drawText(name,cx,cy+7*d,paint)}};paint.alpha=255}
}
