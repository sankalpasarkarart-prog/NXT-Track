package com.purpleglass.music.ui.player

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import coil.Coil
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.min

data class AlbumArtPalette(
    val spotPrimary: Color,
    val spotSecondary: Color,
    val spotTertiary: Color,
    val pageBase: Color
)

/**
 * Extracts vibrant spot & atmospheric backdrop colors directly from song cover artwork,
 * cached smoothly per cover URL so switching songs crossfades palette colors effortlessly.
 */
object AlbumColorExtractor {
    private val cache = LruCache<String, AlbumArtPalette>(40)

    suspend fun extractPalette(
        context: Context,
        imageUrl: String?,
        isDarkTheme: Boolean,
        fallbackPrimary: Color,
        fallbackBackground: Color
    ): AlbumArtPalette {
        val key = "${imageUrl.orEmpty()}|dark=$isDarkTheme"
        cache.get(key)?.let { return it }

        if (imageUrl.isNullOrBlank()) {
            return defaultPalette(isDarkTheme, fallbackPrimary, fallbackBackground)
        }

        val extracted = withContext(Dispatchers.IO) {
            runCatching {
                val request = ImageRequest.Builder(context)
                    .data(imageUrl)
                    .size(56)
                    .allowHardware(false)
                    .build()
                val result = Coil.imageLoader(context).execute(request) as? SuccessResult
                val drawable = result?.drawable ?: return@runCatching null
                val bitmap = bitmapFromDrawable(drawable) ?: return@runCatching null
                quantizeBitmap(bitmap, isDarkTheme, fallbackPrimary, fallbackBackground)
            }.getOrNull()
        } ?: defaultPalette(isDarkTheme, fallbackPrimary, fallbackBackground)

        cache.put(key, extracted)
        return extracted
    }

    private fun defaultPalette(
        isDarkTheme: Boolean,
        fallbackPrimary: Color,
        fallbackBackground: Color
    ): AlbumArtPalette {
        return AlbumArtPalette(
            spotPrimary = fallbackPrimary,
            spotSecondary = fallbackPrimary.copy(alpha = 0.72f),
            spotTertiary = if (isDarkTheme) Color(0xFF4CC990) else Color(0xFF3E8E63),
            pageBase = fallbackBackground
        )
    }

    private fun bitmapFromDrawable(drawable: android.graphics.drawable.Drawable): Bitmap? {
        if (drawable is android.graphics.drawable.BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap
        }
        val w = drawable.intrinsicWidth.coerceIn(16, 64)
        val h = drawable.intrinsicHeight.coerceIn(16, 64)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        drawable.setBounds(0, 0, w, h)
        drawable.draw(canvas)
        return bmp
    }

    private fun quantizeBitmap(
        bitmap: Bitmap,
        isDarkTheme: Boolean,
        fallbackPrimary: Color,
        fallbackBackground: Color
    ): AlbumArtPalette {
        val w = bitmap.width
        val h = bitmap.height
        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        // Bucket colors into coarse 12-hue + 3-saturation/value bins to pick distinct cover accents
        class Bucket(var sumR: Long = 0, var sumG: Long = 0, var sumB: Long = 0, var score: Float = 0f, var count: Int = 0)
        val buckets = HashMap<Int, Bucket>()

        val hsv = FloatArray(3)
        var avgR = 0L
        var avgG = 0L
        var avgB = 0L
        var n = 0

        for (argb in pixels) {
            val a = (argb ushr 24) and 0xFF
            if (a < 180) continue
            val r = (argb ushr 16) and 0xFF
            val g = (argb ushr 8) and 0xFF
            val b = argb and 0xFF
            avgR += r
            avgG += g
            avgB += b
            n++

            android.graphics.Color.RGBToHSV(r, g, b, hsv)
            val sat = hsv[1]
            val valBr = hsv[2]
            if (valBr < 0.14f) continue

            val hueBin = ((hsv[0] / 30f).toInt()).coerceIn(0, 11)
            val satBin = if (sat > 0.45f) 1 else 0
            val binKey = hueBin * 2 + satBin
            val weight = 0.25f + sat * 1.9f + (1f - kotlin.math.abs(valBr - 0.62f)) * 0.6f

            val bucket = buckets.getOrPut(binKey) { Bucket() }
            bucket.sumR += r
            bucket.sumG += g
            bucket.sumB += b
            bucket.score += weight
            bucket.count++
        }

        if (n == 0 || buckets.isEmpty()) {
            return defaultPalette(isDarkTheme, fallbackPrimary, fallbackBackground)
        }

        val ranked = buckets.values
            .filter { it.count >= 2 }
            .sortedByDescending { it.score }
            .map { b ->
                val r = (b.sumR / b.count).toInt().coerceIn(0, 255)
                val g = (b.sumG / b.count).toInt().coerceIn(0, 255)
                val bl = (b.sumB / b.count).toInt().coerceIn(0, 255)
                tuneForBackdrop(android.graphics.Color.rgb(r, g, bl), isDarkTheme)
            }

        val spot1 = ranked.getOrElse(0) { fallbackPrimary }
        val spot2 = ranked.getOrElse(1) { shiftHue(spot1, 34f, isDarkTheme) }
        val spot3 = ranked.getOrElse(2) { shiftHue(spot1, -38f, isDarkTheme) }

        val meanColor = android.graphics.Color.rgb(
            (avgR / n).toInt().coerceIn(0, 255),
            (avgG / n).toInt().coerceIn(0, 255),
            (avgB / n).toInt().coerceIn(0, 255)
        )
        val tintedBase = computePageTint(Color(meanColor), spot1, isDarkTheme, fallbackBackground)

        return AlbumArtPalette(
            spotPrimary = spot1,
            spotSecondary = spot2,
            spotTertiary = spot3,
            pageBase = tintedBase
        )
    }

    private fun tuneForBackdrop(rgb: Int, isDarkTheme: Boolean): Color {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(rgb, hsv)
        if (isDarkTheme) {
            hsv[1] = max(hsv[1], 0.42f).coerceAtMost(0.92f)
            hsv[2] = hsv[2].coerceIn(0.55f, 0.92f)
        } else {
            hsv[1] = max(hsv[1], 0.35f).coerceAtMost(0.84f)
            hsv[2] = hsv[2].coerceIn(0.45f, 0.80f)
        }
        return Color(android.graphics.Color.HSVToColor(hsv))
    }

    private fun shiftHue(base: Color, deltaDeg: Float, isDarkTheme: Boolean): Color {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(base.toArgb(), hsv)
        hsv[0] = ((hsv[0] + deltaDeg) % 360f + 360f) % 360f
        hsv[1] = (hsv[1] * 0.95f).coerceIn(0.35f, 0.9f)
        hsv[2] = if (isDarkTheme) hsv[2].coerceIn(0.50f, 0.88f) else hsv[2].coerceIn(0.45f, 0.78f)
        return Color(android.graphics.Color.HSVToColor(hsv))
    }

    private fun computePageTint(
        mean: Color,
        accent: Color,
        isDarkTheme: Boolean,
        fallbackBackground: Color
    ): Color {
        val targetWeight = if (isDarkTheme) 0.24f else 0.16f
        val base = if (isDarkTheme) Color(0xFF070908) else fallbackBackground
        val mix = androidx.compose.ui.graphics.lerp(mean, accent, 0.55f)
        return androidx.compose.ui.graphics.lerp(base, mix, targetWeight)
    }
}
