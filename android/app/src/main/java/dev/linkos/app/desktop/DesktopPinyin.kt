package dev.linkos.app.desktop

import java.io.BufferedReader

internal class DesktopPinyin private constructor(private val words:Map<String,List<String>>) {
    data class Candidate(val text:String, val letters:Int)

    fun candidates(pinyin:String):List<Candidate> = buildList {
        for (length in pinyin.length downTo 1) {
            val matches=words[pinyin.substring(0,length)] ?: continue
            val visible=if(length==pinyin.length) matches else matches.take(8)
            for (word in visible) add(Candidate(word,length))
        }
    }

    companion object {
        const val MAX_LETTERS=24

        fun read(source:BufferedReader):DesktopPinyin {
            val words=source.lineSequence()
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .associate { line -> line.substringBefore('\t') to line.substringAfter('\t').split('\t') }
            return DesktopPinyin(words)
        }
    }
}
