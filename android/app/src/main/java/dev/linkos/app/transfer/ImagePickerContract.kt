package dev.linkos.app.transfer

import android.content.Context
import android.content.Intent
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts

/** Select images and videos through the system picker, including older media providers. */
class ImagePickerContract : ActivityResultContracts.PickVisualMedia() {
    override fun createIntent(context: Context, input: PickVisualMediaRequest): Intent {
        val intent = super.createIntent(context, input)
        // Keep AndroidX's image/video MIME filters while allowing older gallery providers.
        if (intent.action == Intent.ACTION_OPEN_DOCUMENT) {
            intent.action = Intent.ACTION_GET_CONTENT
            intent.addCategory(Intent.CATEGORY_OPENABLE)
        }
        return intent
    }
}
