package dev.linkos.core

/** Fixed device-side ADB reverse endpoint. This route never establishes trust. */
object UsbTransport {
    const val ENDPOINT = "usb://127.0.0.1:53319/linkos"
    fun isUsb(endpoint:String) = endpoint == ENDPOINT
    fun kind(endpoint:String) = when { isUsb(endpoint)->2; endpoint.startsWith("bt://")->1; else->0 }
    fun label(endpoint:String) = when(kind(endpoint)){2->"USB";1->"蓝牙";else->"Wi-Fi"}
    fun websocket(endpoint:String):String {
        PairingProtocol.validateEndpoint(endpoint)
        return if(isUsb(endpoint))endpoint.replaceFirst("usb://","wss://") else endpoint
    }
}
