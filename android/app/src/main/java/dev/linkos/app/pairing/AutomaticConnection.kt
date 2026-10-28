package dev.linkos.app.pairing

import android.Manifest
import android.app.Application
import android.content.*
import android.content.pm.PackageManager
import android.net.*
import androidx.core.content.ContextCompat
import dev.linkos.app.chat.ChatService
import dev.linkos.core.PairingController

/** App-lifetime network subscription; PairingController retains all security and pause decisions. */
class AutomaticConnection(app:Application,controller:PairingController,onNetworkChanged:()->Unit={}){
    private val main=android.os.Handler(android.os.Looper.getMainLooper())
    private val callback=object:ConnectivityManager.NetworkCallback(){
        private fun changed(){main.post {onNetworkChanged();controller.networkAvailable()}}
        override fun onAvailable(network:Network){changed()}
        override fun onLost(network:Network){changed()}
        override fun onLinkPropertiesChanged(network:Network,linkProperties:LinkProperties){changed()}
    }
    init {runCatching {app.getSystemService(ConnectivityManager::class.java).registerNetworkCallback(NetworkRequest.Builder().addTransportType(NetworkCapabilities.TRANSPORT_WIFI).build(),callback)}}
}

class ConnectionBootReceiver:BroadcastReceiver(){
    override fun onReceive(context:Context,intent:Intent){
        if(intent.action !in setOf(Intent.ACTION_BOOT_COMPLETED,Intent.ACTION_MY_PACKAGE_REPLACED))return
        if(!context.getSharedPreferences("linkos-chat",0).getBoolean("background-enabled",true))return
        if(ContextCompat.checkSelfPermission(context,Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED)return
        // No activity, permission dialog, capture, pairing or user data reset at boot.
        runCatching {ContextCompat.startForegroundService(context,Intent(context,ChatService::class.java))}
    }
}
