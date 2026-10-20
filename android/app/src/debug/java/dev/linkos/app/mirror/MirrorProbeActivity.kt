package dev.linkos.app.mirror

import android.app.Activity
import android.os.Bundle
import android.view.MotionEvent
import android.view.inputmethod.*
import android.widget.*

/** Debug-only visible receiver. Production permission/session checks are not replaced. */
class MirrorProbeActivity:Activity() {
    lateinit var editor:EditText
    lateinit var target:TextView
    @Volatile var downs=0;@Volatile var moves=0;@Volatile var ups=0;@Volatile var contentRead=0
    override fun onCreate(state:Bundle?) {
        super.onCreate(state)
        val layout=LinearLayout(this).apply {orientation=LinearLayout.VERTICAL;setPadding(24,120,24,24)}
        editor=object:EditText(this){
            override fun onCreateInputConnection(info:EditorInfo):InputConnection? {
                val original=super.onCreateInputConnection(info)?:return null
                info.contentMimeTypes=arrayOf("image/png")
                return object:InputConnectionWrapper(original,false){
                    override fun commitContent(content:InputContentInfo,flags:Int,opts:Bundle?):Boolean {
                        if(flags and InputConnection.INPUT_CONTENT_GRANT_READ_URI_PERMISSION!=0)content.requestPermission()
                        try {contentResolver.openInputStream(content.contentUri)!!.use {contentRead=it.readBytes().size};return contentRead>0}
                        finally {content.releasePermission()}
                    }
                }
            }
        }.apply {hint="镜像输入测试";isSingleLine=false;minLines=3}
        target=TextView(this).apply {text="连续拖动测试";textSize=24f;minHeight=400;setBackgroundColor(0xffdddddd.toInt());setOnTouchListener {_,e->when(e.actionMasked){MotionEvent.ACTION_DOWN->downs++;MotionEvent.ACTION_MOVE->moves++;MotionEvent.ACTION_UP->ups++};true}}
        layout.addView(editor);layout.addView(target);setContentView(layout);editor.requestFocus()
    }
}
