package com.bookvoice.documentreader.ui.viewer

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.ImageBitmap

@Composable
expect fun rememberImageBitmap(bytes: ByteArray?): ImageBitmap?