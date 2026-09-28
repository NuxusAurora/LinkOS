package dev.linkos.app.discovery

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.linkos.app.bluetooth.AndroidBleScanner
import dev.linkos.core.DiscoveryController

class DiscoveryViewModel(application: Application) : AndroidViewModel(application) {
    private val controller = DiscoveryController(AndroidBleScanner(application), viewModelScope, SystemClock::elapsedRealtime)
    val state = controller.state
    fun start() = controller.start()
    fun stop() = controller.stop()
    fun fail(message: String) = controller.fail(message)
    override fun onCleared() { controller.close() }
}
