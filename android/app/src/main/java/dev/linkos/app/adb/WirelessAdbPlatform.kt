package dev.linkos.app.adb

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.provider.Settings
import java.net.Inet4Address
import java.net.InetAddress

data class WirelessAdbInfo(val addresses:List<String> = emptyList(),val status:String = "正在读取 Wi-Fi 地址")
enum class AdbSettingsDestination { Wireless, Developer, Settings, Unavailable }

/** Read-only network metadata and explicit system navigation; no ADB or pairing authority. */
object WirelessAdbPlatform {
    fun read(context:Context):WirelessAdbInfo = try {
        val manager=context.getSystemService(ConnectivityManager::class.java)
        val networks=manager.allNetworks.mapNotNull {network->
            val capabilities=manager.getNetworkCapabilities(network) ?: return@mapNotNull null
            // A VPN/cellular default must not replace the local Wi-Fi address.
            if(!capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) || capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN))return@mapNotNull null
            manager.getLinkProperties(network)?.linkAddresses?.map {it.address} ?: emptyList()
        }
        select(networks)
    }catch(_:SecurityException){WirelessAdbInfo(status="无法读取 Wi-Fi 地址")}

    internal fun select(networks:List<List<InetAddress>>):WirelessAdbInfo {
        val addresses=networks.flatten().filterIsInstance<Inet4Address>()
            .filterNot {it.isLoopbackAddress || it.isLinkLocalAddress || it.isAnyLocalAddress || it.isMulticastAddress}
            .mapNotNull {it.hostAddress}.distinct().sorted()
        return WirelessAdbInfo(addresses,when {
            networks.isEmpty()->"未连接 Wi-Fi"
            addresses.isEmpty()->"当前 Wi-Fi 没有 IPv4 地址"
            else->"配对码和端口在系统无线调试页查看"
        })
    }

    fun open(context:Context,launch:(Intent)->Unit):AdbSettingsDestination {
        val enabled=try {Settings.Global.getInt(context.contentResolver,Settings.Global.DEVELOPMENT_SETTINGS_ENABLED,0)!=0}
            catch(_:SecurityException){false}
        return open(enabled,launch)
    }

    internal fun open(developerEnabled:Boolean=true,launch:(Intent)->Unit):AdbSettingsDestination {
        // Some vendors export a direct wireless-debugging action; AOSP can fall back
        // to its public developer-settings action with the wireless row highlighted.
        val wireless=Intent("android.settings.WIRELESS_DEBUGGING_SETTINGS")
        val developer=Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
            .putExtra(":settings:fragment_args_key","toggle_adb_wireless")
            .putExtra(":settings:show_fragment_args",Bundle().apply {putString(":settings:fragment_args_key","toggle_adb_wireless")})
        val destinations=if(developerEnabled)listOf(wireless to AdbSettingsDestination.Wireless,
            developer to AdbSettingsDestination.Developer,Intent(Settings.ACTION_SETTINGS) to AdbSettingsDestination.Settings)
            else listOf(Intent(Settings.ACTION_SETTINGS) to AdbSettingsDestination.Settings)
        for((intent,destination) in destinations) {
            try {launch(intent);return destination}
            catch(_:ActivityNotFoundException) { }
            catch(_:SecurityException) { }
        }
        return AdbSettingsDestination.Unavailable
    }
}
