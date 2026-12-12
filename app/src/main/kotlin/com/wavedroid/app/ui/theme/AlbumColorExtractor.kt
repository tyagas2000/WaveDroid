package com.wavedroid.app.ui.theme

import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class AlbumGradientColors(
    val topColor: Color,
    val midColor: Color
)

@Composable
fun rememberDominantAlbumColors(
    artworkUri: String?,
    enabled: Boolean = true,
    fallbackTop: Color = Color(0xFF2E0A0F),
    fallbackMid: Color = Color(0xFF140D12)
): AlbumGradientColors {
    val context = LocalContext.current
    val fallback = remember(fallbackTop, fallbackMid) {
        AlbumGradientColors(fallbackTop, fallbackMid)
    }
    var colors by remember(artworkUri, enabled, fallback) { mutableStateOf(fallback) }

    LaunchedEffect(artworkUri, enabled, fallback) {
        if (!enabled || artworkUri.isNullOrBlank()) {
            colors = fallback
            return@LaunchedEffect
        }
        val extracted = withContext(Dispatchers.IO) {
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(artworkUri)
                    .allowHardware(false)
                    .size(128)
                    .build()
                val result = context.imageLoader.execute(request) as? SuccessResult ?: return@runCatching null
                val bitmap: Bitmap = (result.drawable as? BitmapDrawable)?.bitmap ?: return@runCatching null
                val palette = Palette.from(bitmap).generate()
                val defaultTopInt = fallbackTop.toArgb()
                val topRgb = palette.getDarkVibrantColor(
                    palette.getVibrantColor(
                        palette.getDominantColor(defaultTopInt)
                    )
                )
                val midRgb = palette.getDarkMutedColor(
                    palette.getMutedColor(topRgb)
                )
                AlbumGradientColors(
                    topColor = Color(topRgb),
                    midColor = Color(midRgb).copy(alpha = 0.55f)
                )
            }.getOrNull()
        }
        colors = extracted ?: fallback
    }

    return colors
}
