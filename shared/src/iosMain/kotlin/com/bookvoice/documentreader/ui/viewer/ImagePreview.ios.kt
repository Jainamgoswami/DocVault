package com.bookvoice.documentreader.ui.viewer

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.ImageBitmap

@Composable
actual fun rememberImageBitmap(bytes: ByteArray?): ImageBitmap? {
    // In-app image decoding on iOS is not available in common code yet;
    // use Share to open images in the system viewer.
    return remember(bytes) { null }
}