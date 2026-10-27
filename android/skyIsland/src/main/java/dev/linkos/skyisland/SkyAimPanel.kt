package dev.linkos.skyisland

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.*

/** Inline settings never create a second window or steal the room's window focus. */
internal class SkyAimPanel(
    context: Context, initial: Int, available: Boolean,
    private val save: (Int) -> Boolean, private val toggle: (Boolean) -> Unit,
    private val done: () -> Unit
) : LinearLayout(context) {
    private val handler = Handler(Looper.getMainLooper())
    private var committed = initial
    private var pending = initial
    private var enabledGyro = true
    private val label = TextView(context).apply { textSize=14f; setTextColor(0xffeee9d8.toInt()) }
    private val slider = SeekBar(context).apply { min=25; max=400; progress=initial; contentDescription="体感灵敏度" }
    private val switch = Button(context).apply { text=if(available)"体感 开"else"体感不可用"; isEnabled=available; setOnClickListener { enabledGyro=!enabledGyro; text=if(enabledGyro)"体感 开"else"体感 关"; toggle(enabledGyro) } }
    private val write = Runnable { commit() }
    init {
        orientation=HORIZONTAL; gravity=Gravity.CENTER_VERTICAL; visibility=View.GONE
        val d=resources.displayMetrics.density
        setPadding((12*d).toInt(),(4*d).toInt(),(12*d).toInt(),(4*d).toInt())
        setBackgroundColor(0xff202a31.toInt())
        minimumHeight=(56*d).toInt()
        label.text="灵敏度 $initial"
        addView(label,LayoutParams(LayoutParams.WRAP_CONTENT,LayoutParams.WRAP_CONTENT))
        addView(slider,LayoutParams(0,(48*d).toInt(),1f))
        for (button in listOf(switch,Button(context).apply { text="收起";setOnClickListener { finishEdit(); done() } })) {
            button.minWidth=0;button.minimumWidth=0;button.minHeight=(48*d).toInt();button.textSize=14f
            button.setPadding((10*d).toInt(),0,(10*d).toInt(),0)
            addView(button,LayoutParams(LayoutParams.WRAP_CONTENT,(48*d).toInt()))
        }
        slider.setOnSeekBarChangeListener(object: SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) {
                pending=value;label.text="灵敏度 $value"
                if(fromUser) { handler.removeCallbacks(write);handler.postDelayed(write,250) }
            }
            override fun onStartTrackingTouch(bar: SeekBar) = Unit
            override fun onStopTrackingTouch(bar: SeekBar) { commit() }
        })
    }
    fun finishEdit() { commit(); visibility=View.GONE }
    private fun commit() {
        handler.removeCallbacks(write)
        if(pending==committed)return
        if(save(pending))committed=pending else { pending=committed;slider.progress=committed;label.text="灵敏度 $committed" }
    }
}
