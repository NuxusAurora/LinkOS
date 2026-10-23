package dev.linkos.app.clipboard

import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent

/** A transient signal, never a clipboard value or a retained request. Main thread only. */
class ClipboardCopyGesture {
    interface Listener {
        fun copied(notBefore:Long)
        fun cancel()
    }
    var listener:Listener?=null
    private var lastEvent=0L

    fun recognize(event:AccessibilityEvent,ownPackage:String):Long? {
        val now=SystemClock.uptimeMillis()
        if(event.eventType!=AccessibilityEvent.TYPE_VIEW_CLICKED || event.isPassword ||
            event.packageName.isNullOrEmpty() || event.packageName.toString()==ownPackage ||
            event.eventTime<=0 || now-event.eventTime !in 0..1000 || event.eventTime<=lastEvent)return null
        // Only explicit copy controls. Selection changes, clipboard toasts and page text
        // are not copy signals. No node tree/content retrieval permission is requested.
        val type=event.className?.toString()?:return null
        if(type !in setOf("android.widget.TextView","android.widget.Button","android.view.View",
                "androidx.appcompat.view.menu.ListMenuItemView"))return null
        val labels=(event.text.map {it.toString()}+listOfNotNull(event.contentDescription?.toString()))
            .map {it.trim()}.filter {it.isNotEmpty()}
        if(labels.isEmpty() || labels.any {it !in setOf("复制","複製","Copy","COPY","copy")})return null
        if(lastEvent>0 && event.eventTime-lastEvent<500)return null
        lastEvent=event.eventTime
        // Clipboard timestamps use wall time, accessibility events use uptime.
        return System.currentTimeMillis()-(now-event.eventTime)-300
    }
}
