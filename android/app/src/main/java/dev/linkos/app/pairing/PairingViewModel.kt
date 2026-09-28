package dev.linkos.app.pairing

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import dev.linkos.app.LinkApplication

class PairingViewModel(application: Application) : AndroidViewModel(application) {
    val runtime=(application as LinkApplication).runtime
    val fileAccess=runtime.fileAccess
    val files=runtime.files
    val controller=runtime.controller
    val chat=runtime.chat
    val state = controller.state
}
