package dev.linkos.app.peripherals

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioRecord

/** Android source preference, separate from the Windows output endpoint. */
internal object MicrophoneSource {
    private val types = mapOf(
        AudioDeviceInfo.TYPE_BUILTIN_MIC to "内置麦克风",
        AudioDeviceInfo.TYPE_WIRED_HEADSET to "有线耳机麦克风",
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO to "蓝牙麦克风",
        AudioDeviceInfo.TYPE_BLE_HEADSET to "低功耗蓝牙麦克风",
        AudioDeviceInfo.TYPE_USB_DEVICE to "USB 麦克风",
        AudioDeviceInfo.TYPE_USB_HEADSET to "USB 耳机麦克风",
        AudioDeviceInfo.TYPE_USB_ACCESSORY to "USB 音频输入",
        AudioDeviceInfo.TYPE_LINE_ANALOG to "模拟音频输入",
        AudioDeviceInfo.TYPE_LINE_DIGITAL to "数字音频输入"
    )

    fun inputs(context: Context): List<AudioDeviceInfo> =
        context.getSystemService(AudioManager::class.java).getDevices(AudioManager.GET_DEVICES_INPUTS)
            .filter { it.type in types }.distinctBy(::key)

    fun label(device: AudioDeviceInfo, inputs: List<AudioDeviceInfo>): String {
        val kind = types.getValue(device.type)
        val base = if (device.type == AudioDeviceInfo.TYPE_BUILTIN_MIC) kind else "${device.productName} · $kind"
        val same = inputs.filter { it.type == device.type && it.productName == device.productName }
        return if (same.size > 1) "$base ${same.indexOf(device) + 1}" else base
    }

    fun key(device: AudioDeviceInfo) = "${device.type}:${device.address}:${device.productName}"
    private fun preferences(context: Context) = context.getSharedPreferences("microphone-source", Context.MODE_PRIVATE)
    fun selected(context: Context) = preferences(context).getString("input", null)
    fun select(context: Context, key: String?) = preferences(context).edit().putString("input", key).apply()

    fun apply(context: Context, record: AudioRecord) {
        val selected = selected(context) ?: return
        val input = inputs(context).firstOrNull { key(it) == selected } ?: error("所选麦克风已断开，请重新选择")
        check(record.setPreferredDevice(input)) { "系统无法使用所选麦克风" }
    }
}
