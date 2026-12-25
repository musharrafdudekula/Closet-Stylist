package com.example.data

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.util.Base64
import android.util.LruCache
import androidx.core.content.FileProvider
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import androidx.exifinterface.media.ExifInterface
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.roundToInt

data class PreparedPhoto(
    val analysisBitmap: Bitmap,
    val photoThumbDataUrl: String,
    val takenAtMillis: Long,
)

object ImageUtils {
    private val memoryCache = LruCache<String, Bitmap>(96)

    fun createCameraCaptureUri(context: Context): Uri {
        val dir = File(context.cacheDir, "camera_photos").apply { mkdirs() }
        val file = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    /**
     * Decodes a gallery/camera URI with EXIF orientation applied and returns:
     * - analysis copy (long side <= 1600px)
     * - photo thumbnail (long side 480px, JPEG quality 0.80, <= 60 KB data URL)
     * - takenAt timestamp from EXIF (or current time fallback)
     */
    suspend fun preparePhoto(context: Context, uri: Uri): PreparedPhoto = withContext(Dispatchers.IO) {
        val takenAt = extractTakenAtMillis(context, uri)
        val analysis = decodeOrientedBitmap(context, uri, maxLongSide = 1600)
        val thumbBmp = scaleDownIfNeeded(analysis, 480)
        val thumbDataUrl = compressJpegDataUrl(thumbBmp, initialQuality = 80, maxBytes = 60 * 1024)
        PreparedPhoto(
            analysisBitmap = analysis,
            photoThumbDataUrl = thumbDataUrl,
            takenAtMillis = takenAt,
        )
    }

    private fun extractTakenAtMillis(context: Context, uri: Uri): Long {
        return try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                val raw = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                    ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
                if (!raw.isNullOrBlank()) {
                    val sdf = SimpleDateFormat("yyyy:MM:dd HH:mm:ss", Locale.US).apply {
                        timeZone = TimeZone.getDefault()
                    }
                    sdf.parse(raw)?.time ?: System.currentTimeMillis()
                } else {
                    System.currentTimeMillis()
                }
            } ?: System.currentTimeMillis()
        } catch (_: Exception) {
            System.currentTimeMillis()
        }
    }

    suspend fun decodeOrientedBitmap(context: Context, uri: Uri, maxLongSide: Int = 1024): Bitmap =
        withContext(Dispatchers.IO) {
            val decoded = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                    val w = info.size.width
                    val h = info.size.height
                    val longSide = max(w, h)
                    if (longSide > maxLongSide) {
                        val scale = maxLongSide.toFloat() / longSide.toFloat()
                        decoder.setTargetSize(
                            (w * scale).roundToInt().coerceAtLeast(1),
                            (h * scale).roundToInt().coerceAtLeast(1),
                        )
                    }
                }
            } else {
                val orientation = runCatching {
                    context.contentResolver.openInputStream(uri)?.use {
                        ExifInterface(it).getAttributeInt(
                            ExifInterface.TAG_ORIENTATION,
                            ExifInterface.ORIENTATION_NORMAL,
                        )
                    } ?: ExifInterface.ORIENTATION_NORMAL
                }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                var sampleSize = 1
                val longSide = max(bounds.outWidth, bounds.outHeight)
                while (longSide / (sampleSize * 2) >= maxLongSide) {
                    sampleSize *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                val raw = context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                } ?: throw IllegalStateException("Could not decode selected image")
                rotateForExif(raw, orientation)
            }

            val scaled = scaleDownIfNeeded(decoded, maxLongSide)
            val result = createBitmap(scaled.width, scaled.height)
            val canvas = Canvas(result)
            canvas.drawColor(Color.WHITE)
            canvas.drawBitmap(scaled, 0f, 0f, null)
            result
        }

    private fun rotateForExif(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
            else -> return bitmap
        }
        return runCatching {
            Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
        }.getOrDefault(bitmap)
    }

    fun cropNormalizedBox(
        bitmap: Bitmap,
        box2d: List<Int>?,
        paddingFraction: Float = 0.08f,
    ): Bitmap {
        if (box2d == null || box2d.size != 4) return bitmap
        val ymin = box2d[0].coerceIn(0, 1000)
        val xmin = box2d[1].coerceIn(0, 1000)
        val ymax = box2d[2].coerceIn(0, 1000)
        val xmax = box2d[3].coerceIn(0, 1000)
        if (ymax <= ymin + 12 || xmax <= xmin + 12) return bitmap

        val bw = bitmap.width
        val bh = bitmap.height
        val rawLeft = (xmin / 1000f) * bw
        val rawTop = (ymin / 1000f) * bh
        val rawRight = (xmax / 1000f) * bw
        val rawBottom = (ymax / 1000f) * bh

        val padX = (rawRight - rawLeft) * paddingFraction
        val padY = (rawBottom - rawTop) * paddingFraction

        val left = (rawLeft - padX).roundToInt().coerceIn(0, bw - 1)
        val top = (rawTop - padY).roundToInt().coerceIn(0, bh - 1)
        val right = (rawRight + padX).roundToInt().coerceIn(left + 1, bw)
        val bottom = (rawBottom + padY).roundToInt().coerceIn(top + 1, bh)

        return Bitmap.createBitmap(bitmap, left, top, (right - left).coerceAtLeast(1), (bottom - top).coerceAtLeast(1))
    }

    fun scaleDownIfNeeded(bitmap: Bitmap, maxLongSide: Int): Bitmap {
        val longSide = max(bitmap.width, bitmap.height)
        if (longSide <= maxLongSide) return bitmap
        val scale = maxLongSide.toFloat() / longSide.toFloat()
        val targetW = (bitmap.width * scale).roundToInt().coerceAtLeast(1)
        val targetH = (bitmap.height * scale).roundToInt().coerceAtLeast(1)
        return bitmap.scale(targetW, targetH)
    }

    suspend fun compressWebpDataUrl(
        bitmap: Bitmap,
        maxBytes: Int = 120 * 1024,
        initialQuality: Int = 85,
    ): String = withContext(Dispatchers.Default) {
        val format = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Bitmap.CompressFormat.WEBP_LOSSY
        } else {
            @Suppress("DEPRECATION")
            Bitmap.CompressFormat.WEBP
        }
        val qualities = listOf(initialQuality, 75, 65, 55, 45, 35)
        for (q in qualities) {
            val out = ByteArrayOutputStream()
            bitmap.compress(format, q, out)
            val bytes = out.toByteArray()
            if (bytes.size <= maxBytes) {
                return@withContext "data:image/webp;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
            }
        }
        val smaller = scaleDownIfNeeded(bitmap, (max(bitmap.width, bitmap.height) * 0.72f).roundToInt().coerceAtLeast(160))
        val out = ByteArrayOutputStream()
        smaller.compress(format, 40, out)
        "data:image/webp;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    suspend fun compressJpegDataUrl(
        bitmap: Bitmap,
        initialQuality: Int = 80,
        maxBytes: Int = 60 * 1024,
    ): String = withContext(Dispatchers.Default) {
        val qualities = listOf(initialQuality, 68, 56, 44, 34)
        for (q in qualities) {
            val out = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, q, out)
            val bytes = out.toByteArray()
            if (bytes.size <= maxBytes) {
                return@withContext "data:image/jpeg;base64," + Base64.encodeToString(bytes, Base64.NO_WRAP)
            }
        }
        val smaller = scaleDownIfNeeded(bitmap, 340)
        val out = ByteArrayOutputStream()
        smaller.compress(Bitmap.CompressFormat.JPEG, 40, out)
        "data:image/jpeg;base64," + Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }

    /**
     * Used exclusively for optional Blaze-only studio render post-processing.
     */
    suspend fun isolateStudioCutoutToTransparent(
        rawBitmap: Bitmap,
        expectDarkBackdrop: Boolean? = null,
    ): Bitmap = withContext(Dispatchers.Default) {
        val working = scaleDownIfNeeded(rawBitmap, 680).copy(Bitmap.Config.ARGB_8888, true)
        val w = working.width
        val h = working.height
        val pixels = IntArray(w * h)
        working.getPixels(pixels, 0, w, 0, 0, w, h)

        val borderRs = ArrayList<Int>(160)
        val borderGs = ArrayList<Int>(160)
        val borderBs = ArrayList<Int>(160)
        val stepX = max(1, w / 40)
        val stepY = max(1, h / 40)
        fun addSample(c: Int) {
            if (Color.alpha(c) < 20) return
            borderRs.add(Color.red(c)); borderGs.add(Color.green(c)); borderBs.add(Color.blue(c))
        }
        var sx = 0
        while (sx < w) { addSample(pixels[sx]); addSample(pixels[(h - 1) * w + sx]); sx += stepX }
        var sy = 0
        while (sy < h) { addSample(pixels[sy * w]); addSample(pixels[sy * w + (w - 1)]); sy += stepY }
        val bgR = if (borderRs.isNotEmpty()) borderRs.sorted()[borderRs.size / 2] else 255
        val bgG = if (borderGs.isNotEmpty()) borderGs.sorted()[borderGs.size / 2] else 255
        val bgB = if (borderBs.isNotEmpty()) borderBs.sorted()[borderBs.size / 2] else 255
        val isDarkBg = expectDarkBackdrop ?: (((bgR + bgG + bgB) / 3) < 110)

        fun isBg(c: Int): Boolean {
            if (Color.alpha(c) < 20) return true
            val r = Color.red(c); val g = Color.green(c); val b = Color.blue(c)
            val diff = kotlin.math.abs(r - bgR) + kotlin.math.abs(g - bgG) + kotlin.math.abs(b - bgB)
            val maxCh = max(r, max(g, b)); val minCh = kotlin.math.min(r, kotlin.math.min(g, b))
            val sat = maxCh - minCh
            return if (isDarkBg) {
                (diff <= 44 && sat <= 20 && maxCh <= 96) || (maxCh <= 42 && sat <= 14)
            } else {
                (diff <= 34 && sat <= 16 && minCh >= 205) || (minCh >= 246 && sat <= 10)
            }
        }

        val visited = BooleanArray(w * h)
        val queue = java.util.ArrayDeque<Int>(w * 2)
        fun seed(x: Int, y: Int) {
            val idx = y * w + x
            if (!visited[idx] && isBg(pixels[idx])) { visited[idx] = true; queue.add(idx) }
        }
        for (x in 0 until w) { seed(x, 0); seed(x, h - 1) }
        for (y in 0 until h) { seed(0, y); seed(w - 1, y) }
        while (queue.isNotEmpty()) {
            val idx = queue.removeFirst()
            pixels[idx] = Color.TRANSPARENT
            val x = idx % w; val y = idx / w
            if (x > 0 && !visited[idx - 1] && isBg(pixels[idx - 1])) { visited[idx - 1] = true; queue.add(idx - 1) }
            if (x < w - 1 && !visited[idx + 1] && isBg(pixels[idx + 1])) { visited[idx + 1] = true; queue.add(idx + 1) }
            if (y > 0 && !visited[idx - w] && isBg(pixels[idx - w])) { visited[idx - w] = true; queue.add(idx - w) }
            if (y < h - 1 && !visited[idx + w] && isBg(pixels[idx + w])) { visited[idx + w] = true; queue.add(idx + w) }
        }

        val fg = BooleanArray(w * h) { pixels[it] != Color.TRANSPARENT }
        val clean = CutoutMaskMath.removeSmallSpecks(fg, w, h, 0.005f)
        var minX = w; var minY = h; var maxX = -1; var maxY = -1
        for (i in 0 until w * h) {
            if (!clean[i]) {
                pixels[i] = Color.TRANSPARENT
            } else {
                val x = i % w; val y = i / w
                if (x < minX) minX = x; if (x > maxX) maxX = x
                if (y < minY) minY = y; if (y > maxY) maxY = y
            }
        }
        if (maxX <= minX + 8 || maxY <= minY + 8) return@withContext scaleDownIfNeeded(rawBitmap, 600)
        working.setPixels(pixels, 0, w, 0, 0, w, h)
        val trimmed = Bitmap.createBitmap(working, minX, minY, maxX - minX + 1, maxY - minY + 1)
        val canvasBmp = createBitmap(600, 600)
        val p = CutoutMaskMath.centeredSquarePlacement(trimmed.width, trimmed.height, 600, 0.10f)
        Canvas(canvasBmp).drawBitmap(trimmed, null, android.graphics.Rect(p[0], p[1], p[2], p[3]), android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG))
        canvasBmp
    }

    suspend fun compressToBase64(
        bitmap: Bitmap,
        initialMaxSide: Int = 560,
        maxBase64Chars: Int = 360_000,
    ): String = withContext(Dispatchers.Default) {
        val sizes = listOf(initialMaxSide, (initialMaxSide * 0.78f).roundToInt(), 360, 260)
        val qualities = listOf(76, 64, 52, 42)
        for (size in sizes) {
            val resized = scaleDownIfNeeded(bitmap, size.coerceAtLeast(160))
            for (q in qualities) {
                val out = ByteArrayOutputStream()
                resized.compress(Bitmap.CompressFormat.JPEG, q, out)
                val encoded = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                if (encoded.length <= maxBase64Chars) {
                    return@withContext encoded
                }
            }
        }
        val tiny = scaleDownIfNeeded(bitmap, 200)
        val out = ByteArrayOutputStream()
        tiny.compress(Bitmap.CompressFormat.JPEG, 35, out)
        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP).take(maxBase64Chars)
    }

    suspend fun shareCutoutPng(context: Context, itemName: String, bitmap: Bitmap) {
        val file = withContext(Dispatchers.IO) {
            val dir = File(context.cacheDir, "shared_cutouts").apply { mkdirs() }
            val safe = itemName.lowercase(Locale.US).replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "garment" }
            val outFile = File(dir, "$safe.png")
            outFile.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            outFile
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, itemName)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share $itemName"))
    }

    fun getCachedBitmap(cacheKey: String, base64OrDataUrl: String?): Bitmap? {
        if (base64OrDataUrl.isNullOrBlank()) return null
        val key = "$cacheKey:${base64OrDataUrl.hashCode()}"
        memoryCache.get(key)?.let { return it }
        return try {
            val bytes = LocalImageCache.decodeDataUrlBytes(base64OrDataUrl) ?: return null
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (bmp != null) memoryCache.put(key, bmp)
            bmp
        } catch (_: Exception) {
            null
        }
    }

    fun clearCache() {
        memoryCache.evictAll()
    }
}
