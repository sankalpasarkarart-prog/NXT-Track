package com.purpleglass.music.ui.player

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.toArgb
import coil.Coil
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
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
    private val blurredBitmapCache = LruCache<String, ImageBitmap>(24)

    fun getCachedBlurredBackdrop(imageUrl: String?): ImageBitmap? {
        if (imageUrl.isNullOrBlank()) return null
        return blurredBitmapCache.get(imageUrl)
    }

    suspend fun getOrCreateBlurredBackdrop(
        context: Context,
        imageUrl: String?
    ): ImageBitmap? {
        if (imageUrl.isNullOrBlank()) return null
        blurredBitmapCache.get(imageUrl)?.let { return it }

        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                val dir = File(context.cacheDir, "blurred_art").apply { if (!exists()) mkdirs() }
                val keyHash = imageUrl.hashCode().toUInt().toString(16)
                val diskFile = File(dir, "blur_$keyHash.jpg")
                if (diskFile.exists() && diskFile.length() > 500L) {
                    BitmapFactory.decodeFile(diskFile.absolutePath)?.let { bmp ->
                        return@runCatching bmp.asImageBitmap()
                    }
                }

                val request = ImageRequest.Builder(context)
                    .data(imageUrl)
                    .size(128)
                    .allowHardware(false)
                    .build()
                val result = Coil.imageLoader(context).execute(request) as? SuccessResult
                val drawable = result?.drawable ?: return@runCatching null
                val raw = bitmapFromDrawable(drawable, maxDim = 128) ?: return@runCatching null
                val scaled = if (raw.width != 128 || raw.height != 128) {
                    Bitmap.createScaledBitmap(raw, 128, 128, true)
                } else {
                    raw.copy(Bitmap.Config.ARGB_8888, true)
                }
                val blurred = fastStackBlur(scaled, radius = 22)
                runCatching {
                    FileOutputStream(diskFile).use { out ->
                        blurred.compress(Bitmap.CompressFormat.JPEG, 88, out)
                    }
                }
                blurred.asImageBitmap()
            }.getOrNull()
        }
        if (loaded != null) {
            blurredBitmapCache.put(imageUrl, loaded)
        }
        return loaded
    }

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

    private fun bitmapFromDrawable(drawable: android.graphics.drawable.Drawable, maxDim: Int = 64): Bitmap? {
        if (drawable is android.graphics.drawable.BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap
        }
        val w = drawable.intrinsicWidth.coerceIn(16, maxDim)
        val h = drawable.intrinsicHeight.coerceIn(16, maxDim)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bmp)
        drawable.setBounds(0, 0, w, h)
        drawable.draw(canvas)
        return bmp
    }

    /**
     * Fast 3-pass separable box blur on a small 128x128 bitmap (approximates silky Gaussian blur
     * in ~2ms off the UI thread so the expanded player renders pre-blurred textures at 120fps).
     */
    private fun fastStackBlur(src: Bitmap, radius: Int): Bitmap {
        val w = src.width
        val h = src.height
        val pix = IntArray(w * h)
        src.getPixels(pix, 0, w, 0, 0, w, h)
        val tmp = IntArray(w * h)
        val r = radius.coerceIn(2, 32)
        val div = r * 2 + 1

        repeat(3) {
            // Horizontal pass
            for (y in 0 until h) {
                val rowOff = y * w
                var sumR = 0
                var sumG = 0
                var sumB = 0
                for (i in -r..r) {
                    val c = pix[rowOff + i.coerceIn(0, w - 1)]
                    sumR += (c ushr 16) and 0xFF
                    sumG += (c ushr 8) and 0xFF
                    sumB += c and 0xFF
                }
                for (x in 0 until w) {
                    tmp[rowOff + x] = (0xFF shl 24) or ((sumR / div) shl 16) or ((sumG / div) shl 8) or (sumB / div)
                    val addX = (x + r + 1).coerceAtMost(w - 1)
                    val remX = (x - r).coerceAtLeast(0)
                    val cAdd = pix[rowOff + addX]
                    val cRem = pix[rowOff + remX]
                    sumR += ((cAdd ushr 16) and 0xFF) - ((cRem ushr 16) and 0xFF)
                    sumG += ((cAdd ushr 8) and 0xFF) - ((cRem ushr 8) and 0xFF)
                    sumB += (cAdd and 0xFF) - (cRem and 0xFF)
                }
            }
            // Vertical pass
            for (x in 0 until w) {
                var sumR = 0
                var sumG = 0
                var sumB = 0
                for (i in -r..r) {
                    val c = tmp[i.coerceIn(0, h - 1) * w + x]
                    sumR += (c ushr 16) and 0xFF
                    sumG += (c ushr 8) and 0xFF
                    sumB += c and 0xFF
                }
                for (y in 0 until h) {
                    pix[y * w + x] = (0xFF shl 24) or ((sumR / div) shl 16) or ((sumG / div) shl 8) or (sumB / div)
                    val addY = (y + r + 1).coerceAtMost(h - 1)
                    val remY = (y - r).coerceAtLeast(0)
                    val cAdd = tmp[addY * w + x]
                    val cRem = tmp[remY * w + x]
                    sumR += ((cAdd ushr 16) and 0xFF) - ((cRem ushr 16) and 0xFF)
                    sumG += ((cAdd ushr 8) and 0xFF) - ((cRem ushr 8) and 0xFF)
                    sumB += (cAdd and 0xFF) - (cRem and 0xFF)
                }
            }
        }
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pix, 0, w, 0, 0, w, h)
        return out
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
