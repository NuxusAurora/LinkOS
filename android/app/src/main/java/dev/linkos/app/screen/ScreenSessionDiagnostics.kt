package dev.linkos.app.screen

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.app.ActivityManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.PowerManager
import android.os.SystemClock
import android.util.AtomicFile
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** Bounded local failure metadata. No frames, identity, request IDs, addresses or exception text. */
internal object ScreenSessionDiagnostics {
    private val lock=Any()
    fun record(context:Context,event:String,phase:String="",detail:String="",error:Throwable?=null,locallyClosing:Boolean=false) {
        runCatching {
            synchronized(lock) {
                val file=AtomicFile(File(context.filesDir,"screen-session-diagnostics.json"))
                val previous=runCatching{JSONArray(file.readFully().toString(Charsets.UTF_8))}.getOrElse{JSONArray()}
                val rows=JSONArray()
                for(n in maxOf(0,previous.length()-31) until previous.length())rows.put(previous.getJSONObject(n))
                val causes=generateSequence(error){it.cause}.take(8).toList()
                rows.put(JSONObject().put("elapsedMs",SystemClock.elapsedRealtime()).put("event",event)
                    .put("phase",phase).put("detail",detail.take(160))
                    .put("exceptionTypes",causes.joinToString(","){it.javaClass.simpleName}.take(256))
                    .put("pongTimeout",causes.any{it.message?.contains("pong",ignoreCase=true)==true})
                    .put("networkErrors",causes.mapNotNull(::networkError).distinct().joinToString(","))
                    .put("locallyClosing",locallyClosing).put("environment",environment(context)))
                var stream:java.io.FileOutputStream?=null
                try {stream=file.startWrite();stream.write(rows.toString().toByteArray(Charsets.UTF_8));file.finishWrite(stream)}
                catch(e:Exception){stream?.let(file::failWrite);throw e}
            }
        }
    }
    // Fixed categories only: a socket message may contain a private address or URL.
    private fun networkError(error:Throwable):String? {
        val message=error.message?.lowercase().orEmpty()
        return when {
            "connection reset" in message || "econnreset" in message->"connection_reset"
            "connection abort" in message || "econnaborted" in message->"connection_aborted"
            "network is unreachable" in message || "enetunreach" in message->"network_unreachable"
            "no route to host" in message || "ehostunreach" in message->"host_unreachable"
            "broken pipe" in message || "epipe" in message->"broken_pipe"
            "socket closed" in message || "socket is closed" in message->"socket_closed"
            "timed out" in message || "timeout" in message->"timeout"
            else->null
        }
    }
    private fun environment(context:Context):JSONObject=runCatching {
        val connectivity=context.getSystemService(ConnectivityManager::class.java)
        val capabilities=connectivity.getNetworkCapabilities(connectivity.activeNetwork)
        val power=context.getSystemService(PowerManager::class.java)
        val battery=context.registerReceiver(null,IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val importance=ActivityManager.RunningAppProcessInfo().also(ActivityManager::getMyMemoryState).importance
        JSONObject().put("wifi",capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)==true)
            .put("cellular",capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)==true)
            .put("validated",capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)==true)
            .put("notSuspended",capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_SUSPENDED)==true)
            .put("interactive",power.isInteractive).put("powerSave",power.isPowerSaveMode)
            .put("charging",(battery?.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)?:0)!=0)
            .put("importance",importance)
    }.getOrElse {JSONObject()}
}
