package com.example.domain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

object FloorPlanProcessor {

    suspend fun compressUriToBase64(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int = 840,
        jpegQuality: Int = 66
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = decodeScaledBitmap(context, uri, maxDimensionPx)
                ?: error("Unable to read selected image")
            bitmapToBase64(bitmap, jpegQuality)
        }
    }

    suspend fun createBlueprintEdgeScanBase64(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int = 640
    ): Result<Pair<String, Bitmap>> = withContext(Dispatchers.IO) {
        runCatching {
            val source = decodeScaledBitmap(context, uri, maxDimensionPx)
                ?: error("Unable to decode floor plan scan")
            val blueprint = applyBlueprintEdgeFilter(source)
            val base64 = bitmapToBase64(blueprint, 72)
            base64 to blueprint
        }
    }

    fun decodeBase64Bitmap(base64: String): Bitmap? {
        if (base64.isBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    suspend fun decodeUriBitmap(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int = 1024
    ): Result<Bitmap> = withContext(Dispatchers.IO) {
        runCatching {
            decodeScaledBitmap(context, uri, maxDimensionPx)
                ?: error("Unable to read selected image")
        }
    }

    suspend fun compressBitmapToBase64(
        bitmap: Bitmap,
        maxDimensionPx: Int = 768,
        jpegQuality: Int = 68,
        maxByteSize: Int = 180_000
    ): String = withContext(Dispatchers.IO) {
        val scale = min(
            maxDimensionPx.toFloat() / bitmap.width.toFloat(),
            maxDimensionPx.toFloat() / bitmap.height.toFloat()
        ).coerceAtMost(1f)
        val scaled = if (scale < 0.99f) {
            Bitmap.createScaledBitmap(
                bitmap,
                (bitmap.width * scale).toInt().coerceAtLeast(1),
                (bitmap.height * scale).toInt().coerceAtLeast(1),
                true
            )
        } else bitmap
        bitmapToBase64(scaled, jpegQuality, maxByteSize)
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri, maxDim: Int): Bitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, bounds)
        }
        val rawW = bounds.outWidth
        val rawH = bounds.outHeight
        if (rawW <= 0 || rawH <= 0) return null

        var sample = 1
        while (max(rawW / sample, rawH / sample) > maxDim * 2) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        val decoded = context.contentResolver.openInputStream(uri)?.use {
            BitmapFactory.decodeStream(it, null, opts)
        } ?: return null

        val scale = min(
            maxDim.toFloat() / decoded.width.toFloat(),
            maxDim.toFloat() / decoded.height.toFloat()
        ).coerceAtMost(1f)

        return if (scale < 0.99f) {
            val targetW = (decoded.width * scale).toInt().coerceAtLeast(1)
            val targetH = (decoded.height * scale).toInt().coerceAtLeast(1)
            Bitmap.createScaledBitmap(decoded, targetW, targetH, true)
        } else {
            decoded
        }
    }

    private fun bitmapToBase64(bitmap: Bitmap, quality: Int, maxByteSize: Int = 220_000): String {
        val out = ByteArrayOutputStream()
        var q = quality
        do {
            out.reset()
            bitmap.compress(Bitmap.CompressFormat.JPEG, q, out)
            q -= 10
        } while (out.size() > maxByteSize && q >= 25)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    /**
     * Converts a snapped room or paper floor plan photo into a crisp
     * architectural blueprint edge-map on-device (100% free, zero network cost).
     */
    fun applyBlueprintEdgeFilter(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        val luma = IntArray(w * h)
        for (i in pixels.indices) {
            val c = pixels[i]
            luma[i] = ((Color.red(c) * 30 + Color.green(c) * 59 + Color.blue(c) * 11) / 100)
        }

        val out = IntArray(w * h)
        val bgColor = Color.rgb(16, 44, 68) // Architectural blueprint navy
        val gridMinor = Color.rgb(24, 60, 90)
        val edgeColor = Color.rgb(235, 245, 255)
        val softEdge = Color.rgb(110, 172, 214)

        for (y in 0 until h) {
            for (x in 0 until w) {
                val idx = y * w + x
                if (x == 0 || y == 0 || x == w - 1 || y == h - 1) {
                    out[idx] = bgColor
                    continue
                }
                val gx = -luma[(y - 1) * w + (x - 1)] + luma[(y - 1) * w + (x + 1)] -
                    2 * luma[y * w + (x - 1)] + 2 * luma[y * w + (x + 1)] -
                    luma[(y + 1) * w + (x - 1)] + luma[(y + 1) * w + (x + 1)]
                val gy = -luma[(y - 1) * w + (x - 1)] - 2 * luma[(y - 1) * w + x] - luma[(y - 1) * w + (x + 1)] +
                    luma[(y + 1) * w + (x - 1)] + 2 * luma[(y + 1) * w + x] + luma[(y + 1) * w + (x + 1)]
                val mag = abs(gx) + abs(gy)

                out[idx] = when {
                    mag > 140 -> edgeColor
                    mag > 75 -> softEdge
                    x % 32 == 0 || y % 32 == 0 -> gridMinor
                    else -> bgColor
                }
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }
}
