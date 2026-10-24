package dev.linkos.app.update

import android.content.res.AssetManager
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class ReleaseNote(val version:String,val text:String)
internal fun releaseNoteText(source:String):String=source.removePrefix("\uFEFF").trim()
    .replace(Regex("^# LinkOS [^\\n]+\\n?"),"").trim()
    .replace(Regex("\\[([^\\]]+)\\]\\([^\\s)]+\\)"),"$1")
    .replace(Regex("(?m)^#{1,6}\\s+"),"").replace(Regex("(?m)^- "),"• ")

/** Local, read-only assets. Update/install state and network are deliberately independent. */
internal fun readReleaseNotes(assets:AssetManager):List<ReleaseNote> =
    assets.list("releases").orEmpty().mapNotNull { name ->
        val version=Regex("([0-9]+\\.[0-9]+\\.[0-9]+)\\.md").matchEntire(name)?.groupValues?.get(1) ?: return@mapNotNull null
        val source=assets.open("releases/$name").bufferedReader(Charsets.UTF_8).use {it.readText()}.removePrefix("\uFEFF").trim()
        val lines=source.lines()
        val title=lines.firstOrNull()?.trim().orEmpty()
        if(title!="# LinkOS $version" && !title.startsWith("# LinkOS $version · "))return@mapNotNull null
        val text=releaseNoteText(lines.drop(1).joinToString("\n"))
        if(text.isEmpty())null else ReleaseNote(version,text)
    }.sortedWith {a,b ->
        val av=a.version.split('.').map(String::toLong);val bv=b.version.split('.').map(String::toLong)
        (0..2).firstNotNullOfOrNull {index -> bv[index].compareTo(av[index]).takeIf {it!=0}} ?: 0
    }

@Composable internal fun ReleaseNotesSection(){
    val assets=LocalContext.current.assets
    val notes by produceState<List<ReleaseNote>?>(null,assets){value=withContext(Dispatchers.IO){runCatching {readReleaseNotes(assets)}.getOrDefault(emptyList())}}
    HorizontalDivider()
    Text("更新公告",style=MaterialTheme.typography.titleMedium,modifier=Modifier.semantics {heading()})
    when(val entries=notes){
        null -> Text("正在读取公告",style=MaterialTheme.typography.bodyMedium)
        else -> if(entries.isEmpty())Text("暂无更新公告",style=MaterialTheme.typography.bodyMedium)else entries.forEachIndexed {index,note ->
            key(note.version){
                var expanded by remember {mutableStateOf(index==0)}
                TextButton(onClick={expanded=!expanded},modifier=Modifier.fillMaxWidth().heightIn(min=48.dp).semantics {stateDescription=if(expanded)"已展开"else"已收起"},contentPadding=PaddingValues(vertical=12.dp)){
                    Text("LinkOS ${note.version}",Modifier.weight(1f),style=MaterialTheme.typography.titleSmall)
                    Text(if(expanded)"收起"else"展开")
                }
                if(expanded)Text(note.text,style=MaterialTheme.typography.bodyMedium)
                HorizontalDivider()
            }
        }
    }
}
