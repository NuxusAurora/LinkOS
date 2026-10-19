package dev.linkos.app.update

import androidx.core.content.FileProvider

/** Keep installer access independent from the system camera's photo provider. */
class UpdateFileProvider:FileProvider()
