package dev.linkos.skyisland

import kotlin.math.*

/** Character-relative target in half-arena units (800 x 450), shared game-v1 contract. */
internal class SkyAimPoint {
    var x=.35f;private set
    var y=0f;private set
    var angle=0f;private set
    fun zero(){x=.35f;y=0f;angle=0f}
    fun move(dx:Float,dy:Float){
        if(!dx.isFinite()||!dy.isFinite())return
        x=(x+dx).coerceIn(-1f,1f);y=(y+dy).coerceIn(-1f,1f)
        if(hypot(x*800f,y*450f)>=8f)angle=atan2(y*450f,x*800f)
    }
    fun touch(dx:Float,dy:Float,radius:Float){
        if(radius<=0f||!dx.isFinite()||!dy.isFinite())return
        val length=hypot(dx,dy);if(length<radius*.15f)return
        val scale=min(1f,radius/length)
        x=(dx*scale/radius*.35f).coerceIn(-1f,1f)
        y=(dy*scale/radius*.35f*800f/450f).coerceIn(-1f,1f)
        angle=atan2(dy,dx)
    }
}
