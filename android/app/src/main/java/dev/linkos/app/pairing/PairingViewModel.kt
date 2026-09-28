package dev.linkos.app.pairing

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import dev.linkos.core.PairingController
import dev.linkos.core.TransferController
import dev.linkos.app.transfer.AndroidFileAccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class PairingViewModel(application: Application) : AndroidViewModel(application) {
    private val db = Room.databaseBuilder(application, TrustDatabase::class.java, "linkos-trust.db").openHelperFactory(PreserveTrustOnCorruption()).build()
    val fileAccess=AndroidFileAccess(application)
    val files=TransferController(fileAccess,viewModelScope)
    val controller = PairingController(RoomComputerStore(db.computers()), PhoneKey(), PairingClient(), viewModelScope,extension=files)
    init {viewModelScope.launch(Dispatchers.IO) {try {fileAccess.cleanAbandoned()} catch(_:Exception) {files.message("未完成收件无法清理，请检查存储权限与空间")}}}
    val state = controller.state
    override fun onCleared() { controller.disconnect(); db.close() }
}
