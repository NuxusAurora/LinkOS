package dev.linkos.gamepad
import org.json.JSONObject

/** One in-flight report. Preserve short presses, bound edges, and never replay stale input. */
class InputWindow(private val now:()->Long=android.os.SystemClock::elapsedRealtime) {
    private var sequence=0
    private var awaiting=0
    private var sentAt=0L
    private val edges=ArrayDeque<Pair<Long,JSONObject>>()
    fun changed(report:JSONObject){check(edges.size<4){"手柄输入拥堵，请重新开始"};edges.addLast(now() to report)}
    fun ack(reply:String){if(reply.isEmpty())return;val seq=JSONObject(reply).getInt("seq");check(seq<=sequence){"手柄回执无效"};if(seq==awaiting)awaiting=0}
    fun next(current:JSONObject):String? {
        if(awaiting!=0){check(now()-sentAt<500){"手柄输入超时"};return null}
        check(sequence<Int.MAX_VALUE){"请重新开始手柄"}
        val pending=edges.removeFirstOrNull();if(pending!=null)check(now()-pending.first<150){"手柄输入过期，请重新开始"}
        val report=pending?.second?:current;report.put("seq",++sequence);awaiting=sequence;sentAt=now();return report.toString()
    }
}
