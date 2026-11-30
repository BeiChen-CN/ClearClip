package com.mediagrab.ui

import androidx.compose.ui.graphics.ImageBitmap

expect fun decodeBase64ImageBitmap(base64Data: String): ImageBitmap?

expect fun decodeImageBytes(bytes: ByteArray): ImageBitmap?
