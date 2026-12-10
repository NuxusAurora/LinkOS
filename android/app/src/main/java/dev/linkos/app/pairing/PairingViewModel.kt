package dev.linkos.app.pairing

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.linkos.app.LinkApplication
import dev.linkos.app.transfer.MediaSendBatch

class PairingViewModel(application: Application) : AndroidViewModel(application) {
    val runtime=(application as LinkApplication).runtime
    val fileAccess=runtime.fileAccess
    val files=runtime.files
    val controller=runtime.controller
    val chat=runtime.chat
    internal val mediaBatch=MediaSendBatch(runtime, viewModelScope)
    val state = controller.state
}
