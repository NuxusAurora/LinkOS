package dev.linkos.app.desktop

import android.graphics.Color as AndroidColor
import android.text.InputFilter
import android.text.InputType
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.widget.doAfterTextChanged
import dev.linkos.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal enum class DesktopKeyboard { Closed, Compact, System }

private fun validDraft(text:String)=text.toByteArray().size<=1024 && text.none(Char::isISOControl)

@Composable internal fun DesktopCompactInput(
    draft:String,onDraft:(String)->Unit,submit:()->Unit,remoteBackspace:()->Unit,
    system:()->Unit,close:()->Unit,modifier:Modifier,enabled:Boolean
){
    val resources=LocalResources.current
    var numbers by rememberSaveable { mutableStateOf(false) }
    var shift by rememberSaveable { mutableStateOf(false) }
    var chinese by rememberSaveable { mutableStateOf(false) }
    var pinyin by rememberSaveable { mutableStateOf("") }
    val dictionary by produceState<DesktopPinyin?>(null,chinese,resources) {
        if(chinese && value==null) {
            value=withContext(Dispatchers.IO) {
                resources.openRawResource(R.raw.desktop_pinyin).bufferedReader().use(DesktopPinyin::read)
            }
        }
    }
    val candidates=remember(dictionary,pinyin) { dictionary?.candidates(pinyin).orEmpty() }
    val rows=if(numbers)listOf("1234567890","@#%&*()-+",",.!?/:_") else listOf("qwertyuiop","asdfghjkl","zxcvbnm")
    fun append(value:String):Boolean {
        val next=draft+value
        if(!validDraft(next))return false
        onDraft(next)
        return true
    }
    fun choose(candidate:DesktopPinyin.Candidate) {
        if(append(candidate.text))pinyin=pinyin.drop(candidate.letters)
    }
    fun keepUnconvertedLetters():Boolean {
        if(pinyin.isNotEmpty() && !append(pinyin))return false
        pinyin=""
        return true
    }
    Column(modifier.background(Color(0xff181a20)).verticalScroll(rememberScrollState()).padding(4.dp),
        verticalArrangement=Arrangement.spacedBy(3.dp)){
        Row(horizontalArrangement=Arrangement.spacedBy(3.dp)){
            Key(if(chinese)"英文" else "中文",Modifier.weight(1f)){
                if(keepUnconvertedLetters()){chinese=!chinese;numbers=false;shift=false}
            }
            Key("系统输入法",Modifier.weight(1.5f)){if(keepUnconvertedLetters())system()}
            Key("关闭键盘",Modifier.weight(1.5f)){if(keepUnconvertedLetters())close()}
        }
        val preview=draft+pinyin
        Text(preview.ifEmpty {"输入到电脑"},Modifier.fillMaxWidth().padding(5.dp),maxLines=1,overflow=TextOverflow.Ellipsis,
            style=MaterialTheme.typography.bodyMedium,color=if(preview.isEmpty())Color.LightGray else Color.White)
        if(chinese){
            Box(Modifier.fillMaxWidth().height(42.dp),contentAlignment=Alignment.CenterStart){
                if(candidates.isNotEmpty()){
                    LazyRow(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(3.dp)){
                        items(candidates){candidate->
                            Key(candidate.text,Modifier.widthIn(min=48.dp).padding(horizontal=1.dp)){choose(candidate)}
                        }
                    }
                }else if(pinyin.isNotEmpty()){
                    Text(if(dictionary==null)"正在加载拼音" else "无候选",Modifier.padding(horizontal=5.dp),
                        style=MaterialTheme.typography.labelLarge,color=Color.LightGray)
                }
            }
        }
        for(row in rows)Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(2.dp)){
            for(char in row){
                val value=if(shift && !numbers)char.uppercase() else char.toString()
                Key(value,Modifier.weight(1f)){
                    if(chinese && !numbers){
                        if(pinyin.length<DesktopPinyin.MAX_LETTERS)pinyin+=value
                    }else append(value)
                    shift=false
                }
            }
        }
        Row(horizontalArrangement=Arrangement.spacedBy(3.dp)){
            Key(if(numbers)"ABC" else "123",Modifier.weight(1f),pinyin.isEmpty()){numbers=!numbers}
            Key(if(shift)"小写" else "大写",Modifier.weight(1f),!chinese){shift=!shift;numbers=false}
            Key("空格",Modifier.weight(1f),pinyin.isEmpty() || candidates.isNotEmpty()){
                if(pinyin.isEmpty())append(" ") else candidates.firstOrNull()?.let(::choose)
            }
            Key("退格",Modifier.weight(1f),enabled || preview.isNotEmpty()){
                when {
                    pinyin.isNotEmpty() -> pinyin=pinyin.dropLast(1)
                    draft.isNotEmpty() -> onDraft(draft.substring(0,draft.offsetByCodePoints(draft.length,-1)))
                    else -> remoteBackspace()
                }
            }
            Key("输入",Modifier.weight(1f),enabled && draft.isNotEmpty() && pinyin.isEmpty(),submit)
        }
    }
}

@Composable private fun Key(label:String,modifier:Modifier,enabled:Boolean=true,onClick:()->Unit){
    Box(modifier.height(42.dp).background(Color(0xff2b2e37),RoundedCornerShape(5.dp))
        .clickable(enabled=enabled,role=Role.Button,onClick=onClick),contentAlignment=Alignment.Center){
        Text(label,Modifier.padding(horizontal=3.dp),color=if(enabled)Color.White else Color.Gray,
            style=MaterialTheme.typography.labelLarge,maxLines=1)
    }
}

@Composable internal fun DesktopSystemInput(draft:String,onDraft:(String)->Unit,submit:()->Unit,compact:()->Unit,modifier:Modifier){
    val change by rememberUpdatedState(onDraft)
    val send by rememberUpdatedState(submit)
    Row(modifier.height(48.dp).background(Color(0xff21242c)).padding(horizontal=4.dp),
        horizontalArrangement=Arrangement.spacedBy(4.dp),verticalAlignment=Alignment.CenterVertically){
        AndroidView(modifier=Modifier.weight(1f).fillMaxHeight(),factory={context->
            EditText(context).apply {
                setSingleLine(true)
                inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
                imeOptions=EditorInfo.IME_ACTION_DONE or EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_FULLSCREEN
                hint="输入到电脑";setTextColor(AndroidColor.WHITE);setHintTextColor(AndroidColor.LTGRAY)
                filters=arrayOf(InputFilter{src,start,end,dest,from,to->
                    val next=dest.subSequence(0,from).toString()+src.subSequence(start,end)+dest.subSequence(to,dest.length)
                    if(validDraft(next))null else dest.subSequence(from,to)
                })
                setText(draft);setSelection(length())
                doAfterTextChanged {change(it.toString())}
                setOnEditorActionListener {_,action,_->if(action==EditorInfo.IME_ACTION_DONE){send();true}else false}
                post {
                    if(isAttachedToWindow && requestFocus())
                        context.getSystemService(InputMethodManager::class.java).showSoftInput(this,InputMethodManager.SHOW_IMPLICIT)
                }
            }
        },onReset=null,update={if(it.text.toString()!=draft){it.setText(draft);it.setSelection(it.length())}},
            onRelease={view->view.context.getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(view.windowToken,0);view.clearFocus()})
        Key("紧凑键盘",Modifier.width(76.dp),onClick=compact)
        Key("输入",Modifier.width(54.dp),draft.isNotEmpty(),submit)
    }
}
