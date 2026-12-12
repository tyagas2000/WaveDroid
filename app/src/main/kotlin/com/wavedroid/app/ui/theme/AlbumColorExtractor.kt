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
import androidx.compose.ui.platform.LocalContext
import androidx.palette.graphics.Palette
import coil.ImageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun rememberDominantAlbumColor(
    artworkUri: String?,
    fallback: Color = Color(0xFF2E0A0F)
): Color {
    val context = LocalContext.current
    var dominantColor by remember(artworkUri) { mutableStateOf(fallback) }

    LaunchedEffect(artworkUri) {
        if (artworkUri.isNullOrBlank()) {
            dominantColor = fallback
            return@LaunchedEffect
        }
        val extracted = withContext(Dispatchers.IO) {
            runCatching {
                val loader = ImageLoader(context)
                val request = ImageRequest.Builder(context)
                    .data(artworkUri)
                    .allowHardware(false)
                    .size(128)
                    .build()
                val result = loader.execute(request) as? SuccessResult ?: return@runCatching null
                val bitmap: Bitmap = (result.drawable as? BitmapDrawable)?.bitmap ?: return@runCatching null
                val palette = Palette.from(bitmap).generate()
                val rgb = palette.getDarkVibrantColor(
                    palette.getVibrantColor(
                        palette.getDominantColor(0xFF2E0A0F.toInt())
                    )
                )
                Color(rgb)
            }.getOrNull()
        }
        if (extracted != null) {
            dominantColor = extracted
        }
    }

    return dominantColor
}
