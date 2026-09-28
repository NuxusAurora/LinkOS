package dev.linkos.app.pairing

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import dev.linkos.core.PairingController

class PairingViewModel(application: Application) : AndroidViewModel(application) {
    private val db = Room.databaseBuilder(application, TrustDatabase::class.java, "linkos-trust.db").openHelperFactory(PreserveTrustOnCorruption()).build()
    val controller = PairingController(RoomComputerStore(db.computers()), PhoneKey(), PairingClient(), viewModelScope)
    val state = controller.state
    override fun onCleared() { controller.disconnect(); db.close() }
}
