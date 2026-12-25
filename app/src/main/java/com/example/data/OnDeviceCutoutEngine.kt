package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.util.Log
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import com.google.mlkit.vision.segmentation.subject.SubjectSegmentation
import com.google.mlkit.vision.segmentation.subject.SubjectSegmenterOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.nio.FloatBuffer
import java.util.ArrayDeque
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

data class CutoutResult(
    val cutoutBitmap: Bitmap,
    val thumbBitmap: Bitmap,
    val cutoutDataUrl: String,
    val thumbDataUrl: String,
    val lightness: Float,
)

/**
 * Pure-Kotlin mask math & composition helpers (unit-testable on the JVM without Android bitmaps).
 */
object CutoutMaskMath {

    /**
     * Fills interior holes (background components not touching the border) whose area is below
     * [maxHoleFractionOfFg] of the foreground pixel count.
     */
    fun fillSmallHoles(binaryMask: BooleanArray, width: Int, height: Int, maxHoleFractionOfFg: Float = 0.04f): BooleanArray {
        val total = width * height
        if (total == 0) return binaryMask
        val out = binaryMask.copyOf()
        val visited = BooleanArray(total)
        val queue = ArrayDeque<Int>(width * 2)

        // Mark exterior background connected to the 4 edges
        fun seed(x: Int, y: Int) {
            val idx = y * width + x
            if (!out[idx] && !visited[idx]) {
                visited[idx] = true
                queue.add(idx)
            }
        }
        for (x in 0 until width) {
            seed(x, 0)
            seed(x, height - 1)
        }
        for (y in 0 until height) {
            seed(0, y)
            seed(width - 1, y)
        }
        while (queue.isNotEmpty()) {
            val idx = queue.removeFirst()
            val x = idx % width
            val y = idx / width
            if (x > 0 && !out[idx - 1] && !visited[idx - 1]) { visited[idx - 1] = true; queue.add(idx - 1) }
            if (x < width - 1 && !out[idx + 1] && !visited[idx + 1]) { visited[idx + 1] = true; queue.add(idx + 1) }
            if (y > 0 && !out[idx - width] && !visited[idx - width]) { visited[idx - width] = true; queue.add(idx - width) }
            if (y < height - 1 && !out[idx + width] && !visited[idx + width]) { visited[idx + width] = true; queue.add(idx + width) }
        }

        val fgCount = out.count { it }.coerceAtLeast(1)
        val maxHolePixels = (fgCount * maxHoleFractionOfFg).roundToInt().coerceAtLeast(4)

        for (i in 0 until total) {
            if (out[i] || visited[i]) continue
            // Interior hole component
            val comp = ArrayList<Int>(64)
            visited[i] = true
            queue.add(i)
            while (queue.isNotEmpty()) {
                val idx = queue.removeFirst()
                comp.add(idx)
                val x = idx % width
                val y = idx / width
                if (x > 0 && !out[idx - 1] && !visited[idx - 1]) { visited[idx - 1] = true; queue.add(idx - 1) }
                if (x < width - 1 && !out[idx + 1] && !visited[idx + 1]) { visited[idx + 1] = true; queue.add(idx + 1) }
                if (y > 0 && !out[idx - width] && !visited[idx - width]) { visited[idx - width] = true; queue.add(idx - width) }
                if (y < height - 1 && !out[idx + width] && !visited[idx + width]) { visited[idx + width] = true; queue.add(idx + width) }
            }
            if (comp.size <= maxHolePixels) {
                for (p in comp) out[p] = true
            }
        }
        return out
    }

    /**
     * Drops disconnected foreground specks smaller than [minAreaFraction] of total crop area.
     */
    fun removeSmallSpecks(binaryMask: BooleanArray, width: Int, height: Int, minAreaFraction: Float = 0.005f): BooleanArray {
        val total = width * height
        if (total == 0) return binaryMask
        val out = BooleanArray(total)
        val visited = BooleanArray(total)
        val queue = ArrayDeque<Int>(width * 2)
        val minPixels = max(1, (total * minAreaFraction).roundToInt())

        for (i in 0 until total) {
            if (!binaryMask[i] || visited[i]) continue
            val comp = ArrayList<Int>(128)
            visited[i] = true
            queue.add(i)
            while (queue.isNotEmpty()) {
                val idx = queue.removeFirst()
                comp.add(idx)
                val x = idx % width
                val y = idx / width
                if (x > 0 && binaryMask[idx - 1] && !visited[idx - 1]) { visited[idx - 1] = true; queue.add(idx - 1) }
                if (x < width - 1 && binaryMask[idx + 1] && !visited[idx + 1]) { visited[idx + 1] = true; queue.add(idx + 1) }
                if (y > 0 && binaryMask[idx - width] && !visited[idx - width]) { visited[idx - width] = true; queue.add(idx - width) }
                if (y < height - 1 && binaryMask[idx + width] && !visited[idx + width]) { visited[idx + width] = true; queue.add(idx + width) }
            }
            if (comp.size >= minPixels) {
                for (p in comp) out[p] = true
            }
        }
        return out
    }

    /**
     * Smooths binary mask edges by ~1.5px using a separable 3-tap Gaussian approximation.
     * Returns soft alpha values in 0f..1f.
     */
    fun smoothEdgeAlpha(binaryMask: BooleanArray, width: Int, height: Int): FloatArray {
        val total = width * height
        val horiz = FloatArray(total)
        for (y in 0 until height) {
            val row = y * width
            for (x in 0 until width) {
                val c = if (binaryMask[row + x]) 1f else 0f
                val l = if (x > 0 && binaryMask[row + x - 1]) 1f else c
                val r = if (x < width - 1 && binaryMask[row + x + 1]) 1f else c
                horiz[row + x] = 0.25f * l + 0.5f * c + 0.25f * r
            }
        }
        val out = FloatArray(total)
        for (y in 0 until height) {
            for (x in 0 until width) {
                val c = horiz[y * width + x]
                val u = if (y > 0) horiz[(y - 1) * width + x] else c
                val d = if (y < height - 1) horiz[(y + 1) * width + x] else c
                out[y * width + x] = (0.25f * u + 0.5f * c + 0.25f * d).coerceIn(0f, 1f)
            }
        }
        return out
    }

    /**
     * Computes average HSL lightness (0..1) over opaque pixels (alpha >= 128).
     */
    fun computeAverageLightness(argbPixels: IntArray): Float {
        var sum = 0.0
        var count = 0
        for (c in argbPixels) {
            val a = (c ushr 24) and 0xFF
            if (a < 128) continue
            val r = ((c ushr 16) and 0xFF) / 255.0
            val g = ((c ushr 8) and 0xFF) / 255.0
            val b = (c and 0xFF) / 255.0
            val mx = max(r, max(g, b))
            val mn = min(r, min(g, b))
            sum += (mx + mn) * 0.5
            count++
        }
        if (count == 0) return 0.5f
        return (sum / count).toFloat().coerceIn(0f, 1f)
    }

    /**
     * Computes target rect (left, top, right, bottom) to center a trimmed image of size
     * (srcW x srcH) inside a square canvas of [canvasSize] with [paddingFraction] margin on each side.
     */
    fun centeredSquarePlacement(
        srcW: Int,
        srcH: Int,
        canvasSize: Int = 600,
        paddingFraction: Float = 0.10f,
    ): IntArray {
        val inner = canvasSize * (1f - 2f * paddingFraction)
        val safeW = srcW.coerceAtLeast(1).toFloat()
        val safeH = srcH.coerceAtLeast(1).toFloat()
        val scale = min(inner / safeW, inner / safeH)
        val drawW = (safeW * scale).roundToInt().coerceAtLeast(1)
        val drawH = (safeH * scale).roundToInt().coerceAtLeast(1)
        val left = ((canvasSize - drawW) / 2f).roundToInt()
        val top = ((canvasSize - drawH) / 2f).roundToInt()
        return intArrayOf(left, top, left + drawW, top + drawH)
    }
}

/**
 * Free, fully on-device foreground/garment cutout engine:
 * - Primary: ML Kit Subject Segmentation (Google Play Services, one-time on-device model download).
 * - Fallback 1: Bundled ML Kit Selfie Segmentation (when person crop is present and Subject Seg unavailable).
 * - Fallback 2: Pure-Kotlin border-sampled foreground extraction for jewelry/flat-lay/small accessories.
 */
class OnDeviceCutoutEngine(private val context: Context) {

    private var subjectSegmenterReady = false

    private val subjectSegmenter by lazy {
        SubjectSegmentation.getClient(
            SubjectSegmenterOptions.Builder()
                .enableForegroundConfidenceMask()
                .build(),
        )
    }

    private val selfieSegmenter by lazy {
        Segmentation.getClient(
            SelfieSegmenterOptions.Builder()
                .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
                .build(),
        )
    }

    suspend fun createCutout(
        cropBitmap: Bitmap,
        category: String,
        subtype: String,
        isFlatLay: Boolean,
        onModelProgress: ((String, Float?) -> Unit)? = null,
    ): Result<CutoutResult> = withContext(Dispatchers.Default) {
        try {
            val working = scaleDown(cropBitmap, 640).copy(Bitmap.Config.ARGB_8888, false)
            val w = working.width
            val h = working.height
            val pixels = IntArray(w * h)
            working.getPixels(pixels, 0, w, 0, 0, w, h)

            val preferBorderRemoval = isFlatLay || subtype.lowercase() in JEWELRY_FALLBACK_SUBTYPES

            var rawMask: BooleanArray? = null

            // 1. Try ML Kit Subject Segmentation (handles garments, flat-lays, shoes, bags, hats, people)
            if (!preferBorderRemoval || isFlatLay) {
                if (!subjectSegmenterReady) {
                    onModelProgress?.invoke("Getting the cutout tool ready… (one-time download)", 0.35f)
                }
                rawMask = runSubjectSegmentation(working, w, h)
                if (rawMask != null) {
                    subjectSegmenterReady = true
                }
            }

            val areaFraction = rawMask?.let { m -> m.count { it }.toFloat() / (w * h).coerceAtLeast(1) } ?: 0f

            // 2. Fallback for tiny accessories / jewelry / when Subject Seg mask is <3% or unavailable
            if (rawMask == null || areaFraction < 0.03f || areaFraction > 0.96f) {
                val borderMask = computeBorderForegroundMask(pixels, w, h)
                val borderArea = borderMask.count { it }.toFloat() / (w * h).coerceAtLeast(1)
                if (borderArea in 0.03f..0.95f) {
                    rawMask = borderMask
                } else if (!isFlatLay && category != "Accessory") {
                    rawMask = runSelfieSegmentation(working, w, h)
                }
            }

            val finalBinary = rawMask ?: computeBorderForegroundMask(pixels, w, h)
            val noHoles = CutoutMaskMath.fillSmallHoles(finalBinary, w, h, maxHoleFractionOfFg = 0.04f)
            val noSpecks = CutoutMaskMath.removeSmallSpecks(noHoles, w, h, minAreaFraction = 0.005f)
            val fgCount = noSpecks.count { it }
            if (fgCount < (w * h) * 0.015f) {
                return@withContext Result.failure(IllegalStateException("Couldn't isolate item cleanly."))
            }

            val softAlpha = CutoutMaskMath.smoothEdgeAlpha(noSpecks, w, h)
            val maskedPixels = IntArray(w * h)
            var minX = w
            var minY = h
            var maxX = -1
            var maxY = -1

            for (i in 0 until w * h) {
                val a = (softAlpha[i] * 255f).roundToInt().coerceIn(0, 255)
                val orig = pixels[i]
                maskedPixels[i] = Color.argb(a, Color.red(orig), Color.green(orig), Color.blue(orig))
                if (a > 16) {
                    val x = i % w
                    val y = i / w
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }

            if (maxX <= minX + 4 || maxY <= minY + 4) {
                return@withContext Result.failure(IllegalStateException("Couldn't isolate item bounds."))
            }

            val maskedBmp = createBitmap(w, h)
            maskedBmp.setPixels(maskedPixels, 0, w, 0, 0, w, h)
            val trimmed = Bitmap.createBitmap(maskedBmp, minX, minY, maxX - minX + 1, maxY - minY + 1)

            // Center onto transparent 600x600 canvas with 10% padding on every side
            val cutout600 = createBitmap(600, 600)
            val rectArr = CutoutMaskMath.centeredSquarePlacement(
                srcW = trimmed.width,
                srcH = trimmed.height,
                canvasSize = 600,
                paddingFraction = 0.10f,
            )
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            Canvas(cutout600).drawBitmap(
                trimmed,
                null,
                Rect(rectArr[0], rectArr[1], rectArr[2], rectArr[3]),
                paint,
            )

            // 300x300 thumbnail for fast wardrobe grids
            val thumb300 = cutout600.scale(300, 300)

            val outPixels = IntArray(600 * 600)
            cutout600.getPixels(outPixels, 0, 600, 0, 0, 600, 600)
            val lightness = CutoutMaskMath.computeAverageLightness(outPixels)

            val cutoutDataUrl = ImageUtils.compressWebpDataUrl(
                bitmap = cutout600,
                maxBytes = 120 * 1024,
                initialQuality = 85,
            )
            val thumbDataUrl = ImageUtils.compressWebpDataUrl(
                bitmap = thumb300,
                maxBytes = 25 * 1024,
                initialQuality = 80,
            )

            onModelProgress?.invoke("", null)
            Result.success(
                CutoutResult(
                    cutoutBitmap = cutout600,
                    thumbBitmap = thumb300,
                    cutoutDataUrl = cutoutDataUrl,
                    thumbDataUrl = thumbDataUrl,
                    lightness = lightness,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "On-device cutout failed", e)
            Result.failure(e)
        }
    }

    private suspend fun runSubjectSegmentation(bitmap: Bitmap, w: Int, h: Int): BooleanArray? {
        return try {
            val image = InputImage.fromBitmap(bitmap, 0)
            val result = subjectSegmenter.process(image).await()
            val maskBuffer: FloatBuffer = result.foregroundConfidenceMask ?: return null
            maskBuffer.rewind()
            val out = BooleanArray(w * h)
            val limit = min(w * h, maskBuffer.remaining())
            for (i in 0 until limit) {
                out[i] = maskBuffer.get() >= 0.45f
            }
            out
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "ML Kit Subject Segmentation unavailable, falling back", e)
            null
        }
    }

    private suspend fun runSelfieSegmentation(bitmap: Bitmap, w: Int, h: Int): BooleanArray? {
        return try {
            val image = InputImage.fromBitmap(bitmap, 0)
            val segMask = selfieSegmenter.process(image).await()
            val mw = segMask.width
            val mh = segMask.height
            val buf = segMask.buffer
            buf.rewind()
            val raw = FloatArray(mw * mh)
            for (i in 0 until min(mw * mh, buf.remaining() / 4)) {
                raw[i] = buf.float
            }
            val out = BooleanArray(w * h)
            for (y in 0 until h) {
                val sy = (y * mh / h).coerceIn(0, mh - 1)
                for (x in 0 until w) {
                    val sx = (x * mw / w).coerceIn(0, mw - 1)
                    out[y * w + x] = raw[sy * mw + sx] >= 0.50f
                }
            }
            out
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "ML Kit Selfie Segmentation unavailable", e)
            null
        }
    }

    /**
     * Border-sampled flood-fill foreground extractor for flat-lay/hanger items, shoes, and
     * small accessories (watches, chains, eyewear) with adaptive RGB Euclidean distance.
     */
    private fun computeBorderForegroundMask(pixels: IntArray, w: Int, h: Int): BooleanArray {
        val rs = ArrayList<Int>(160)
        val gs = ArrayList<Int>(160)
        val bs = ArrayList<Int>(160)
        val stepX = max(1, w / 36)
        val stepY = max(1, h / 36)
        fun sample(c: Int) {
            rs.add(Color.red(c))
            gs.add(Color.green(c))
            bs.add(Color.blue(c))
        }
        var x = 0
        while (x < w) {
            sample(pixels[x])
            sample(pixels[(h - 1) * w + x])
            x += stepX
        }
        var y = 0
        while (y < h) {
            sample(pixels[y * w])
            sample(pixels[y * w + (w - 1)])
            y += stepY
        }
        val bgR = rs.sorted()[rs.size / 2]
        val bgG = gs.sorted()[gs.size / 2]
        val bgB = bs.sorted()[bs.size / 2]

        // Estimate background spread so noisy studio/room walls get a smart threshold
        val dists = rs.indices.map { i ->
            val dr = rs[i] - bgR
            val dg = gs[i] - bgG
            val db = bs[i] - bgB
            sqrt((dr * dr + dg * dg + db * db).toDouble())
        }.sorted()
        val p75 = dists.getOrElse((dists.size * 0.75).toInt()) { 24.0 }
        val threshold = (p75 + 28.0).coerceIn(26.0, 74.0)

        fun isBg(c: Int): Boolean {
            val dr = Color.red(c) - bgR
            val dg = Color.green(c) - bgG
            val db = Color.blue(c) - bgB
            val dist = sqrt((dr * dr + dg * dg + db * db).toDouble())
            return dist <= threshold || (abs(dr) + abs(dg) + abs(db) <= threshold * 1.15)
        }

        val visited = BooleanArray(w * h)
        val queue = ArrayDeque<Int>(w * 2)
        fun seed(px: Int, py: Int) {
            val idx = py * w + px
            if (!visited[idx] && isBg(pixels[idx])) {
                visited[idx] = true
                queue.add(idx)
            }
        }
        for (px in 0 until w) { seed(px, 0); seed(px, h - 1) }
        for (py in 0 until h) { seed(0, py); seed(w - 1, py) }

        while (queue.isNotEmpty()) {
            val idx = queue.removeFirst()
            val px = idx % w
            val py = idx / w
            if (px > 0 && !visited[idx - 1] && isBg(pixels[idx - 1])) { visited[idx - 1] = true; queue.add(idx - 1) }
            if (px < w - 1 && !visited[idx + 1] && isBg(pixels[idx + 1])) { visited[idx + 1] = true; queue.add(idx + 1) }
            if (py > 0 && !visited[idx - w] && isBg(pixels[idx - w])) { visited[idx - w] = true; queue.add(idx - w) }
            if (py < h - 1 && !visited[idx + w] && isBg(pixels[idx + w])) { visited[idx + w] = true; queue.add(idx + w) }
        }

        val fg = BooleanArray(w * h)
        for (i in 0 until w * h) fg[i] = !visited[i]
        return fg
    }

    private fun scaleDown(bitmap: Bitmap, maxLongSide: Int): Bitmap {
        val longSide = max(bitmap.width, bitmap.height)
        if (longSide <= maxLongSide) return bitmap
        val scale = maxLongSide.toFloat() / longSide.toFloat()
        return bitmap.scale(
            (bitmap.width * scale).roundToInt().coerceAtLeast(1),
            (bitmap.height * scale).roundToInt().coerceAtLeast(1),
        )
    }

    companion object {
        private const val TAG = "OnDeviceCutoutEngine"
    }
}
