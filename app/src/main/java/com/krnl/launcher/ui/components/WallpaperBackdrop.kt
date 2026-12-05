package com.krnl.launcher.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import com.krnl.launcher.R
import com.krnl.launcher.data.model.WallpaperPreset
import com.krnl.launcher.ui.theme.LocalKrnlColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Renders either a built-in curated anime wallpaper or a user-picked Wallhaven/gallery photo,
 * decoded safely off the main thread with downsampling to keep memory low and frame times locked.
 */
@Composable
fun WallpaperBackdrop(
    preset: WallpaperPreset,
    customUri: String,
    scrimAlpha: Float,
    modifier: Modifier = Modifier
) {
    val colors = LocalKrnlColors.current
    val context = LocalContext.current

    if (preset == WallpaperPreset.NONE) {
        Box(modifier = modifier.fillMaxSize().background(colors.bg))
        return
    }

    val imageBitmap = produceState<ImageBitmap?>(
        initialValue = null,
        key1 = preset,
        key2 = customUri
    ) {
        value = withContext(Dispatchers.IO) {
            when (preset) {
                WallpaperPreset.TOKYO_RAIN -> decodeResourceScaled(context, R.drawable.wp_tokyo_rain)
                WallpaperPreset.ROOFTOP_DUSK -> decodeResourceScaled(context, R.drawable.wp_rooftop_dusk)
                WallpaperPreset.SAKURA_MOON -> decodeResourceScaled(context, R.drawable.wp_sakura_moon)
                WallpaperPreset.CUSTOM -> {
                    if (customUri.isNotBlank()) decodeUriScaled(context, customUri) else null
                }
                WallpaperPreset.NONE -> null
            }?.asImageBitmap()
        }
    }.value

    Box(modifier = modifier.fillMaxSize().background(colors.bg)) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Theme-matched atmospheric scrim + vertical vignette so typography stays razor-sharp
            val baseAlpha = scrimAlpha.coerceIn(0.20f, 0.92f)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                colors.bg.copy(alpha = (baseAlpha + 0.12f).coerceAtMost(0.95f)),
                                colors.bg.copy(alpha = baseAlpha),
                                colors.bg.copy(alpha = (baseAlpha + 0.16f).coerceAtMost(0.96f))
                            )
                        )
                    )
            )
        } else {
            // Clean atmospheric gradient fallback if custom URI is unset/unavailable
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(colors.bg, colors.surface, colors.bg)
                        )
                    )
            )
        }
    }
}

private fun decodeResourceScaled(context: Context, resId: Int, maxDim: Int = 1600): Bitmap? {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeResource(context.resources, resId, bounds)
        val sample = computeSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        BitmapFactory.decodeResource(context.resources, resId, opts)
    }.getOrNull()
}

private fun decodeUriScaled(context: Context, uriStr: String, maxDim: Int = 1600): Bitmap? {
    return runCatching {
        val uri = Uri.parse(uriStr)
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val sample = computeSampleSize(bounds.outWidth, bounds.outHeight, maxDim)
        val opts = BitmapFactory.Options().apply {
            inSampleSize = sample
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, opts)
        }
    }.getOrNull()
}

private fun computeSampleSize(w: Int, h: Int, maxDim: Int): Int {
    var sample = 1
    var width = w
    var height = h
    while (width > maxDim || height > maxDim) {
        width /= 2
        height /= 2
        sample *= 2
    }
    return sample.coerceAtLeast(1)
}
