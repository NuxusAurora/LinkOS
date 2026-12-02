package dev.linkos.app.clipboard

import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent

/** A transient signal, never a clipboard value or a retained request. Main thread only. */
class ClipboardCopyGesture {
    private val copyControls = setOf(
        "android.widget.TextView", "android.widget.Button", "android.view.View",
        "androidx.appcompat.view.menu.ListMenuItemView", "android.widget.LinearLayout",
        "android.widget.ImageButton"
    )
    private fun isCopyLabel(label: String) =
        label == "复制" || label == "複製" || label.equals("Copy", ignoreCase = true) ||
            label == android.content.res.Resources.getSystem().getString(android.R.string.copy)

    interface Listener {
        fun available():Boolean
        fun copied(notBefore:Long)
        fun cancel()
    }
    var listener:Listener?=null
        set(value) { forgetMenu(); field=value }
    private var lastEvent=0L
    private var menuPackage:String?=null
    private var menuTime=0L
    private var menuClosedAt:Long?=null
    private var menuEpoch=0L

    fun forgetMenu() { menuPackage=null; menuClosedAt=null }

    fun recognize(event:AccessibilityEvent,ownPackage:String,epoch:Long=0L,
                  systemCopyNotice:()->String?={null}):Long? {
        val now=SystemClock.uptimeMillis()
        val pkg=event.packageName?.toString()
        if (pkg.isNullOrEmpty() || pkg==ownPackage || event.isPassword) { forgetMenu(); return null }
        if (menuEpoch!=epoch || now-menuTime !in 0..10000) forgetMenu()
        if(event.eventTime<=0 || now-event.eventTime !in 0..1000 || event.eventTime<=lastEvent)return null
        when(event.eventType) {
            AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED -> {
                if(pkg!=menuPackage || event.className!="android.widget.FrameLayout") forgetMenu()
                // The native floating toolbar announces its actions on opening; it can
                // disappear without delivering a click. Never retain its text or nodes.
                if(pkg!=SYSTEM_UI && event.className=="android.widget.FrameLayout" &&
                    event.text.any {isCopyLabel(it.toString().trim())}) {
                    menuPackage=pkg; menuTime=event.eventTime; menuEpoch=epoch; menuClosedAt=null
                } else if(menuPackage==pkg && event.text.isEmpty()) {
                    if(menuClosedAt==null) menuClosedAt=event.eventTime
                } else forgetMenu()
                return null
            }
            AccessibilityEvent.TYPE_ANNOUNCEMENT -> {
                val closed=menuClosedAt?:return null
                if(menuPackage==null || pkg!=SYSTEM_UI || event.eventTime-closed !in 0..1200 ||
                    event.className!="android.view.ViewGroup" || event.text.size!=1 ||
                    event.text.single().toString()!=systemCopyNotice())return null
            }
            AccessibilityEvent.TYPE_VIEW_CLICKED -> {
                if(pkg==SYSTEM_UI || event.className?.toString() !in copyControls) return null
                val labels=(event.text.map {it.toString()}+listOfNotNull(event.contentDescription?.toString()))
                    .map {it.trim()}.filter {it.isNotEmpty()}
                if(labels.isEmpty() || !labels.all(::isCopyLabel)){ forgetMenu(); return null }
            }
            else -> return null
        }
        forgetMenu()
        if(lastEvent>0 && event.eventTime-lastEvent<500)return null
        lastEvent=event.eventTime
        // Clipboard timestamps use wall time, accessibility events use uptime.
        return System.currentTimeMillis()-(now-event.eventTime)-300
    }
    companion object { const val SYSTEM_UI="com.android.systemui" }
}
