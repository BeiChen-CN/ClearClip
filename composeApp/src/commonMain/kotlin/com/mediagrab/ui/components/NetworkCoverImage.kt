package com.mediagrab.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mediagrab.ui.LocalUiStyle
import com.mediagrab.ui.UiStyle
import androidx.compose.material3.Icon as Md3Icon
import top.yukonga.miuix.kmp.basic.Icon as MiuixIcon

expect suspend fun loadRemoteImageBitmap(
    url: String,
    headers: Map<String, String> = emptyMap()
): ImageBitmap?

@Composable
fun NetworkCoverImage(
    url: String?,
    headers: Map<String, String> = emptyMap(),
    contentDescription: String? = null,
    cornerRadius: Dp = 14.dp,
    modifier: Modifier = Modifier
) {
    var bitmap by remember(url) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(url) {
        bitmap = null
        if (!url.isNullOrBlank()) {
            bitmap = loadRemoteImageBitmap(url, headers)
        }
    }

    val shape = RoundedCornerShape(cornerRadius)
    Box(
        modifier = modifier
            .clip(shape)
            .background(Color(0x18888888)),
        contentAlignment = Alignment.Center
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            PlatformIcon(
                imageVector = Icons.Rounded.VideoLibrary,
                contentDescription = null,
                tint = Color(0x66888888)
            )
        }
    }
}
