package com.example.detection

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import androidx.exifinterface.media.ExifInterface
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.face.FaceContour
import com.google.mlkit.vision.face.FaceDetection
import com.google.mlkit.vision.face.FaceDetectorOptions
import com.google.mlkit.vision.pose.PoseDetection
import com.google.mlkit.vision.pose.PoseLandmark
import com.google.mlkit.vision.pose.defaults.PoseDetectorOptions
import com.google.mlkit.vision.segmentation.Segmentation
import com.google.mlkit.vision.segmentation.selfie.SelfieSegmenterOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

sealed class DetectionOutcome {
    data class Success(val result: ShapeDetectionResult) : DetectionOutcome()
    data class NeedsBetterPhoto(val message: String) : DetectionOutcome()
}

/**
 * Fully on-device shape detector powered by ML Kit Pose Detection, Selfie Segmentation,
 * and Face Detection. All images are decoded into a bounded in-memory Bitmap, analyzed
 * locally on the phone, never uploaded or persisted, and recycled immediately afterwards.
 */
object ShapeDetector {

    private const val MAX_DIMENSION_PX = 1024

    internal const val MIN_AVERAGE_LUMINANCE = 0.15f
    internal const val MIN_FRONT_FACING_SHOULDER_TORSO_RATIO = 0.24f

    suspend fun detectFromUri(
        context: Context,
        uri: Uri,
        mode: DetectionMode,
        gender: String,
        tempFileToDelete: File? = null,
    ): DetectionOutcome = withContext(Dispatchers.Default) {
        var bitmap: Bitmap? = null
        try {
            bitmap = decodeOrientedBitmap(context, uri)
                ?: return@withContext DetectionOutcome.NeedsBetterPhoto(
                    "We couldn't read that photo. Please try another clear photo in good lighting.",
                )
            detectFromBitmapInternal(bitmap, mode, gender)
        } catch (_: Exception) {
            DetectionOutcome.NeedsBetterPhoto(
                "Something got in the way while reading that photo. Try another one or pick your shape manually.",
            )
        } finally {
            bitmap?.let {
                if (!it.isRecycled) it.recycle()
            }
            // Guarantee any temporary camera capture file is deleted immediately after processing.
            if (tempFileToDelete != null) {
                runCatching {
                    if (tempFileToDelete.exists()) tempFileToDelete.delete()
                }
            }
        }
    }

    /**
     * Analyzes an in-memory [bitmap] (for example from the in-app CameraX screen) and
     * recycles it immediately once finished. Nothing is written to disk or uploaded.
     */
    suspend fun detectFromBitmap(
        bitmap: Bitmap,
        mode: DetectionMode,
        gender: String,
    ): DetectionOutcome = withContext(Dispatchers.Default) {
        try {
            detectFromBitmapInternal(bitmap, mode, gender)
        } catch (_: Exception) {
            DetectionOutcome.NeedsBetterPhoto(
                "Something got in the way while reading that photo. Try another one or pick your shape manually.",
            )
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    private suspend fun detectFromBitmapInternal(
        bitmap: Bitmap,
        mode: DetectionMode,
        gender: String,
    ): DetectionOutcome {
        val luminance = computeAverageLuminance(bitmap)
        if (isTooDark(luminance)) {
            return DetectionOutcome.NeedsBetterPhoto(
                "Too dark. Move to brighter, even lighting and try again.",
            )
        }
        return when (mode) {
            DetectionMode.BODY_TYPE -> detectBodyType(bitmap, gender)
            DetectionMode.FACE_SHAPE -> detectFaceShape(bitmap)
        }
    }

    internal fun isTooDark(averageLuminance: Float): Boolean =
        averageLuminance < MIN_AVERAGE_LUMINANCE

    internal fun computeAverageLuminance(bitmap: Bitmap): Float {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return 0f
        val stepX = (w / 24).coerceAtLeast(1)
        val stepY = (h / 24).coerceAtLeast(1)
        var total = 0.0
        var count = 0
        var y = stepY / 2
        while (y < h) {
            var x = stepX / 2
            while (x < w) {
                val pixel = bitmap.getPixel(x, y)
                val r = (pixel shr 16) and 0xFF
                val g = (pixel shr 8) and 0xFF
                val b = pixel and 0xFF
                total += (0.299 * r + 0.587 * g + 0.114 * b) / 255.0
                count++
                x += stepX
            }
            y += stepY
        }
        return if (count == 0) 0f else (total / count).toFloat()
    }

    private suspend fun detectBodyType(bitmap: Bitmap, gender: String): DetectionOutcome {
        val poseOptions = PoseDetectorOptions.Builder()
            .setDetectorMode(PoseDetectorOptions.SINGLE_IMAGE_MODE)
            .build()
        val poseClient = PoseDetection.getClient(poseOptions)
        val inputImage = InputImage.fromBitmap(bitmap, 0)

        return try {
            val pose = awaitTask(poseClient.process(inputImage))
            val allLandmarks = pose.allPoseLandmarks
            if (allLandmarks.isEmpty()) {
                return DetectionOutcome.NeedsBetterPhoto("We can't find a person in this photo.")
            }

            val leftShoulder = pose.getPoseLandmark(PoseLandmark.LEFT_SHOULDER)
            val rightShoulder = pose.getPoseLandmark(PoseLandmark.RIGHT_SHOULDER)
            val leftHip = pose.getPoseLandmark(PoseLandmark.LEFT_HIP)
            val rightHip = pose.getPoseLandmark(PoseLandmark.RIGHT_HIP)
            val leftKnee = pose.getPoseLandmark(PoseLandmark.LEFT_KNEE)
            val rightKnee = pose.getPoseLandmark(PoseLandmark.RIGHT_KNEE)
            val leftAnkle = pose.getPoseLandmark(PoseLandmark.LEFT_ANKLE)
            val rightAnkle = pose.getPoseLandmark(PoseLandmark.RIGHT_ANKLE)

            if (leftShoulder == null || rightShoulder == null || leftHip == null || rightHip == null) {
                val anyCore = leftShoulder != null || rightShoulder != null || leftHip != null || rightHip != null
                return DetectionOutcome.NeedsBetterPhoto(
                    if (anyCore) {
                        "Step back so your whole body is in frame."
                    } else {
                        "We can't find a person in this photo."
                    },
                )
            }

            val coreLikelihood = minOf(
                leftShoulder.inFrameLikelihood,
                rightShoulder.inFrameLikelihood,
                leftHip.inFrameLikelihood,
                rightHip.inFrameLikelihood,
            )
            if (coreLikelihood < 0.35f) {
                return DetectionOutcome.NeedsBetterPhoto("Step back so your whole body is in frame.")
            }

            val lowerBodyVisible = (leftKnee != null && leftKnee.inFrameLikelihood >= 0.25f) ||
                (rightKnee != null && rightKnee.inFrameLikelihood >= 0.25f) ||
                (leftAnkle != null && leftAnkle.inFrameLikelihood >= 0.25f) ||
                (rightAnkle != null && rightAnkle.inFrameLikelihood >= 0.25f)
            if (!lowerBodyVisible) {
                return DetectionOutcome.NeedsBetterPhoto("Step back so your whole body is in frame.")
            }

            val shoulderY = (leftShoulder.position.y + rightShoulder.position.y) / 2f
            val hipY = (leftHip.position.y + rightHip.position.y) / 2f
            val torsoHeight = hipY - shoulderY
            if (torsoHeight < bitmap.height * 0.08f) {
                return DetectionOutcome.NeedsBetterPhoto("Step back so your whole body is in frame.")
            }

            val jointShoulderW = hypot(
                (rightShoulder.position.x - leftShoulder.position.x).toDouble(),
                (rightShoulder.position.y - leftShoulder.position.y).toDouble(),
            ).toFloat()
            if (jointShoulderW / torsoHeight < MIN_FRONT_FACING_SHOULDER_TORSO_RATIO) {
                return DetectionOutcome.NeedsBetterPhoto("Turn to face the camera.")
            }

            val jointHipW = hypot(
                (rightHip.position.x - leftHip.position.x).toDouble(),
                (rightHip.position.y - leftHip.position.y).toDouble(),
            ).toFloat()
            val waistY = shoulderY + torsoHeight * 0.62f
            val centerX = (leftShoulder.position.x + rightShoulder.position.x + leftHip.position.x + rightHip.position.x) / 4f

            // Refine widths using on-device Selfie Segmentation silhouette mask so we measure
            // actual shoulder, waist, and hip proportions rather than skeletal joints alone.
            val silhouette = measureSilhouetteWidths(
                inputImage = inputImage,
                centerX = centerX,
                shoulderY = shoulderY + torsoHeight * 0.08f,
                waistY = waistY,
                hipY = hipY + torsoHeight * 0.04f,
                fallbackShoulder = jointShoulderW * 1.18f,
                fallbackHip = jointHipW * 1.48f,
            )

            val measurements = if (silhouette != null) {
                BodyMeasurements(
                    shoulderWidth = silhouette.first,
                    waistWidth = silhouette.second,
                    hipWidth = silhouette.third,
                    minLandmarkConfidence = coreLikelihood,
                    usedSilhouetteMask = true,
                )
            } else {
                // Fallback when segmentation mask is unavailable: joints only -> lower confidence.
                val estShoulder = jointShoulderW * 1.18f
                val estHip = jointHipW * 1.48f
                BodyMeasurements(
                    shoulderWidth = estShoulder,
                    waistWidth = (estShoulder + estHip) * 0.44f,
                    hipWidth = estHip,
                    minLandmarkConfidence = coreLikelihood,
                    usedSilhouetteMask = false,
                )
            }

            DetectionOutcome.Success(ShapeClassifier.classifyBodyType(measurements, gender))
        } finally {
            runCatching { poseClient.close() }
        }
    }

    /**
     * Measures horizontal foreground mask width across shoulder, waist, and hip scan lines,
     * keeping the contiguous run around [centerX] (ignoring distant background clutter or wide hands).
     */
    private suspend fun measureSilhouetteWidths(
        inputImage: InputImage,
        centerX: Float,
        shoulderY: Float,
        waistY: Float,
        hipY: Float,
        fallbackShoulder: Float,
        fallbackHip: Float,
    ): Triple<Float, Float, Float>? {
        val segOptions = SelfieSegmenterOptions.Builder()
            .setDetectorMode(SelfieSegmenterOptions.SINGLE_IMAGE_MODE)
            .build()
        val segmenter = Segmentation.getClient(segOptions)
        return try {
            val mask = awaitTask(segmenter.process(inputImage))
            val w = mask.width
            val h = mask.height
            val buffer = mask.buffer
            buffer.rewind()
            val floats = FloatArray(w * h)
            buffer.asFloatBuffer().get(floats)

            fun bandWidth(targetY: Float, maxHalfSpan: Float): Float? {
                val yCenter = targetY.toInt().coerceIn(0, h - 1)
                val cx = centerX.toInt().coerceIn(0, w - 1)
                val widths = mutableListOf<Float>()
                for (dy in -2..2) {
                    val y = (yCenter + dy).coerceIn(0, h - 1)
                    val rowOffset = y * w
                    if (floats[rowOffset + cx] < 0.45f) continue
                    var left = cx
                    while (left > 0 && (cx - left) < maxHalfSpan && floats[rowOffset + left - 1] >= 0.55f) {
                        left--
                    }
                    var right = cx
                    while (right < w - 1 && (right - cx) < maxHalfSpan && floats[rowOffset + right + 1] >= 0.55f) {
                        right++
                    }
                    val run = (right - left).toFloat()
                    if (run > 8f) widths.add(run)
                }
                return if (widths.isEmpty()) null else widths.sorted()[widths.size / 2]
            }

            val maxShoulderHalf = max(fallbackShoulder * 0.9f, w * 0.35f)
            val maxWaistHalf = max(max(fallbackShoulder, fallbackHip) * 0.72f, w * 0.28f)
            val maxHipHalf = max(fallbackHip * 0.95f, w * 0.35f)

            val shoulderW = bandWidth(shoulderY, maxShoulderHalf) ?: return null
            val waistW = bandWidth(waistY, maxWaistHalf) ?: return null
            val hipW = bandWidth(hipY, maxHipHalf) ?: return null
            Triple(shoulderW, waistW, hipW)
        } catch (_: Exception) {
            null
        } finally {
            runCatching { segmenter.close() }
        }
    }

    private suspend fun detectFaceShape(bitmap: Bitmap): DetectionOutcome {
        val options = FaceDetectorOptions.Builder()
            .setPerformanceMode(FaceDetectorOptions.PERFORMANCE_MODE_ACCURATE)
            .setContourMode(FaceDetectorOptions.CONTOUR_MODE_ALL)
            .setClassificationMode(FaceDetectorOptions.CLASSIFICATION_MODE_NONE)
            .build()
        val detector = FaceDetection.getClient(options)
        val inputImage = InputImage.fromBitmap(bitmap, 0)

        return try {
            val faces = awaitTask(detector.process(inputImage))
            if (faces.isEmpty()) {
                return DetectionOutcome.NeedsBetterPhoto("We can't find a face in this photo.")
            }
            if (faces.size > 1) {
                return DetectionOutcome.NeedsBetterPhoto("Try a photo with just you in the frame.")
            }

            val face = faces.first()
            if (abs(face.headEulerAngleY) > 25f || abs(face.headEulerAngleX) > 22f) {
                return DetectionOutcome.NeedsBetterPhoto("Turn to face the camera.")
            }

            val ovalPoints = face.getContour(FaceContour.FACE)?.points.orEmpty()
            if (ovalPoints.size < 20) {
                return DetectionOutcome.NeedsBetterPhoto("Step back slightly so your whole face is in frame.")
            }

            val minY = ovalPoints.minOf { it.y }
            val maxY = ovalPoints.maxOf { it.y }
            val faceHeight = (maxY - minY).coerceAtLeast(1f)

            // Sample horizontal width at forehead (~20% down), cheekbones (~48% down), and jaw (~76% down).
            fun widthAtFraction(frac: Float, band: Float): Float {
                val targetY = minY + faceHeight * frac
                val nearPoints = ovalPoints.filter { abs(it.y - targetY) <= faceHeight * band }
                val chosen = if (nearPoints.size >= 2) {
                    nearPoints
                } else {
                    ovalPoints.sortedBy { abs(it.y - targetY) }.take(4)
                }
                val minX = chosen.minOf { it.x }
                val maxX = chosen.maxOf { it.x }
                return (maxX - minX).coerceAtLeast(1f)
            }

            val foreheadW = widthAtFraction(0.18f, 0.08f)
            val cheekW = widthAtFraction(0.46f, 0.10f)
            val jawW = widthAtFraction(0.75f, 0.09f)

            val maxAngle = maxOf(
                abs(face.headEulerAngleX),
                abs(face.headEulerAngleY),
                abs(face.headEulerAngleZ),
            )

            val result = ShapeClassifier.classifyFaceShape(
                FaceMeasurements(
                    faceWidth = cheekW,
                    faceHeight = faceHeight,
                    foreheadWidth = foreheadW,
                    jawWidth = jawW,
                    maxHeadAngleDeg = maxAngle,
                    contourPointCount = ovalPoints.size,
                ),
            )
            DetectionOutcome.Success(result)
        } finally {
            runCatching { detector.close() }
        }
    }

    private fun decodeOrientedBitmap(context: Context, uri: Uri): Bitmap? {
        val resolver = context.contentResolver
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        } ?: return null
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        val largest = max(bounds.outWidth, bounds.outHeight)
        while (largest / sampleSize > MAX_DIMENSION_PX * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val raw = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val orientation = resolver.openInputStream(uri)?.use { stream ->
            runCatching {
                ExifInterface(stream).getAttributeInt(
                    ExifInterface.TAG_ORIENTATION,
                    ExifInterface.ORIENTATION_NORMAL,
                )
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)
        } ?: ExifInterface.ORIENTATION_NORMAL

        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
        }

        val currentMax = max(raw.width, raw.height).toFloat()
        if (currentMax > MAX_DIMENSION_PX) {
            val scale = MAX_DIMENSION_PX / currentMax
            matrix.postScale(scale, scale)
        }

        if (matrix.isIdentity) return raw
        val transformed = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
        if (transformed !== raw) {
            raw.recycle()
        }
        return transformed
    }

    private suspend fun <T> awaitTask(task: com.google.android.gms.tasks.Task<T>): T =
        suspendCancellableCoroutine { cont ->
            task.addOnSuccessListener { result ->
                if (cont.isActive) cont.resume(result)
            }.addOnFailureListener { error ->
                if (cont.isActive) cont.resumeWithException(error)
            }.addOnCanceledListener {
                cont.cancel()
            }
        }
}
