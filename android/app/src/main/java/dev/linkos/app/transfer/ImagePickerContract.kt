package dev.linkos.app.transfer

import android.content.Context
import android.content.Intent
import android.provider.MediaStore
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts

/** Keep the image entry in a photo picker or gallery, including older OEM devices. */
class ImagePickerContract : ActivityResultContracts.PickVisualMedia() {
    override fun createIntent(context: Context, input: PickVisualMediaRequest): Intent {
        if (isPhotoPickerAvailable(context)) return super.createIntent(context, input)
        // PickVisualMedia's default fallback is the document browser, not an album.
        return Intent(Intent.ACTION_PICK).setDataAndType(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*"
        )
    }
}
