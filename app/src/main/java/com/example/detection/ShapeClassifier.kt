package com.example.detection

import kotlin.math.abs

enum class DetectionMode(
    val title: String,
    val shortTitle: String,
) {
    BODY_TYPE(title = "Body type check", shortTitle = "Body type"),
    FACE_SHAPE(title = "Face shape check", shortTitle = "Face shape"),
}

enum class DetectionConfidence(val label: String) {
    HIGH("High"),
    MEDIUM("Medium"),
    LOW("Low"),
}

data class ShapeDetectionResult(
    val mode: DetectionMode,
    val label: String,
    val confidence: DetectionConfidence,
    val summary: String,
    val stylingTips: String,
)

data class BodyMeasurements(
    val shoulderWidth: Float,
    val waistWidth: Float,
    val hipWidth: Float,
    val minLandmarkConfidence: Float,
    val usedSilhouetteMask: Boolean,
)

data class FaceMeasurements(
    val faceWidth: Float,
    val faceHeight: Float,
    val foreheadWidth: Float,
    val jawWidth: Float,
    val maxHeadAngleDeg: Float,
    val contourPointCount: Int,
)

data class ShapeCopy(
    val summary: String,
    val stylingTips: String,
)

/**
 * Pure-Kotlin shape classification using geometric ratios and landmark confidence.
 * All descriptions use warm, positive, body-neutral wording focused on styles that suit you.
 */
object ShapeClassifier {

    fun classifyBodyType(measurements: BodyMeasurements, gender: String): ShapeDetectionResult {
        val shoulder = measurements.shoulderWidth.coerceAtLeast(1f)
        val waist = measurements.waistWidth.coerceAtLeast(1f)
        val hip = measurements.hipWidth.coerceAtLeast(1f)

        val shoulderToHip = shoulder / hip
        val waistToShoulder = waist / shoulder
        val waistToHip = waist / hip
        val waistCurve = minOf(waistToShoulder, waistToHip)

        val isMale = gender.equals("Male", ignoreCase = true)

        val (shape, clarityMargin) = if (isMale) {
            classifyMenBody(shoulderToHip, waistToShoulder, waistToHip)
        } else {
            classifyWomenBody(shoulderToHip, waistToShoulder, waistToHip, waistCurve)
        }

        val confidence = computeBodyConfidence(
            landmarkConfidence = measurements.minLandmarkConfidence,
            usedSilhouetteMask = measurements.usedSilhouetteMask,
            clarityMargin = clarityMargin,
        )

        val copy = bodyShapeCopy(shape)
        return ShapeDetectionResult(
            mode = DetectionMode.BODY_TYPE,
            label = shape,
            confidence = confidence,
            summary = copy.summary,
            stylingTips = copy.stylingTips,
        )
    }

    private fun classifyWomenBody(
        shoulderToHip: Float,
        waistToShoulder: Float,
        waistToHip: Float,
        waistCurve: Float,
    ): Pair<String, Float> {
        // Balanced shoulders and hips with a clearly defined waist -> Hourglass
        val balanceDiff = abs(shoulderToHip - 1.0f)
        return when {
            balanceDiff <= 0.14f && waistCurve <= 0.78f -> {
                val margin = minOf(0.14f - balanceDiff, 0.78f - waistCurve)
                "Hourglass" to (margin + 0.08f)
            }
            // Shoulders noticeably broader than hips -> Inverted triangle
            shoulderToHip >= 1.12f -> {
                "Inverted triangle" to (shoulderToHip - 1.12f)
            }
            // Hips noticeably fuller than shoulders -> Pear
            shoulderToHip <= 0.89f -> {
                "Pear" to (0.89f - shoulderToHip)
            }
            // Midsection proportionally fuller than shoulders and hips -> Apple
            waistToShoulder >= 0.90f && waistToHip >= 0.88f -> {
                val margin = minOf(waistToShoulder - 0.90f, waistToHip - 0.88f)
                "Apple" to (margin + 0.04f)
            }
            // Straight, balanced line through shoulders, waist, and hips -> Rectangle
            else -> {
                val margin = minOf(abs(shoulderToHip - 1.12f), abs(shoulderToHip - 0.89f))
                "Rectangle" to margin
            }
        }
    }

    private fun classifyMenBody(
        shoulderToHip: Float,
        waistToShoulder: Float,
        waistToHip: Float,
    ): Pair<String, Float> {
        return when {
            // Broad shoulders with tapered waist and hips -> Inverted triangle
            shoulderToHip >= 1.24f && waistToShoulder <= 0.82f -> {
                "Inverted triangle" to minOf(shoulderToHip - 1.24f, 0.82f - waistToShoulder)
            }
            // Shoulders gently broader than hips with natural taper -> Trapezoid
            shoulderToHip >= 1.09f && waistToShoulder <= 0.92f -> {
                "Trapezoid" to minOf(shoulderToHip - 1.09f, 0.92f - waistToShoulder)
            }
            // Hips slightly broader than shoulders -> Triangle
            shoulderToHip <= 0.92f -> {
                "Triangle" to (0.92f - shoulderToHip)
            }
            // Fuller, softly rounded midsection relative to shoulders/hips -> Oval
            waistToShoulder >= 0.95f && waistToHip >= 0.96f -> {
                "Oval" to minOf(waistToShoulder - 0.95f, waistToHip - 0.96f)
            }
            // Straight, balanced shoulders, waist, and hips -> Rectangle
            else -> {
                val margin = minOf(abs(shoulderToHip - 1.09f), abs(shoulderToHip - 0.92f))
                "Rectangle" to margin
            }
        }
    }

    private fun computeBodyConfidence(
        landmarkConfidence: Float,
        usedSilhouetteMask: Boolean,
        clarityMargin: Float,
    ): DetectionConfidence {
        return when {
            usedSilhouetteMask && landmarkConfidence >= 0.80f && clarityMargin >= 0.06f -> DetectionConfidence.HIGH
            landmarkConfidence >= 0.55f && (usedSilhouetteMask || clarityMargin >= 0.04f) -> DetectionConfidence.MEDIUM
            else -> DetectionConfidence.LOW
        }
    }

    fun classifyFaceShape(measurements: FaceMeasurements): ShapeDetectionResult {
        val cheekWidth = measurements.faceWidth.coerceAtLeast(1f)
        val height = measurements.faceHeight.coerceAtLeast(1f)
        val forehead = measurements.foreheadWidth.coerceAtLeast(1f)
        val jaw = measurements.jawWidth.coerceAtLeast(1f)

        val lengthToWidth = height / cheekWidth
        val foreheadToCheek = forehead / cheekWidth
        val jawToCheek = jaw / cheekWidth
        val foreheadToJaw = forehead / jaw

        val (shape, margin) = when {
            // Elongated with balanced forehead, cheeks, and jaw -> Oblong
            lengthToWidth >= 1.46f -> {
                "Oblong" to (lengthToWidth - 1.46f)
            }
            // Cheekbones noticeably wider than both forehead and jaw -> Diamond
            lengthToWidth >= 1.25f && foreheadToCheek <= 0.86f && jawToCheek <= 0.84f -> {
                "Diamond" to minOf(0.86f - foreheadToCheek, 0.84f - jawToCheek)
            }
            // Forehead noticeably broader than jawline -> Heart
            foreheadToJaw >= 1.18f && jawToCheek <= 0.88f -> {
                "Heart" to minOf(foreheadToJaw - 1.18f, 0.88f - jawToCheek)
            }
            // Strong, even width across forehead, cheeks, and jaw with shorter ratio -> Square
            jawToCheek >= 0.86f && lengthToWidth <= 1.32f -> {
                "Square" to minOf(jawToCheek - 0.86f, 1.32f - lengthToWidth)
            }
            // Soft curves with similar length and width -> Round
            lengthToWidth <= 1.24f -> {
                "Round" to (1.24f - lengthToWidth)
            }
            // Gently balanced curves with length slightly greater than width -> Oval
            else -> {
                val ovalMargin = minOf(1.46f - lengthToWidth, lengthToWidth - 1.24f)
                "Oval" to ovalMargin
            }
        }

        val confidence = when {
            measurements.contourPointCount >= 30 && measurements.maxHeadAngleDeg <= 12f && margin >= 0.05f ->
                DetectionConfidence.HIGH
            measurements.contourPointCount >= 20 && measurements.maxHeadAngleDeg <= 22f ->
                DetectionConfidence.MEDIUM
            else -> DetectionConfidence.LOW
        }

        val copy = faceShapeCopy(shape)
        return ShapeDetectionResult(
            mode = DetectionMode.FACE_SHAPE,
            label = shape,
            confidence = confidence,
            summary = copy.summary,
            stylingTips = copy.stylingTips,
        )
    }

    fun bodyShapeCopy(shape: String): ShapeCopy = when (shape) {
        "Hourglass" -> ShapeCopy(
            summary = "Balanced shoulders and hips with a naturally defined waist.",
            stylingTips = "Styles that suit you: wrap tops, tailored blazers, fitted knits, and clean high-rise lines.",
        )
        "Pear" -> ShapeCopy(
            summary = "A graceful upper frame with fuller curves through the hips.",
            stylingTips = "Styles that suit you: structured jackets, boat-neck or detailed tops, and fluid A-line bottoms.",
        )
        "Apple" -> ShapeCopy(
            summary = "A lovely, open shoulder line with soft fullness through the midsection.",
            stylingTips = "Styles that suit you: V-necks, relaxed draped shirts, straight-leg trousers, and longer open layers.",
        )
        "Rectangle" -> ShapeCopy(
            summary = "Evenly balanced proportions across your shoulders, waist, and hips.",
            stylingTips = "Styles that suit you: layered looks, crisp shirting, belted styles, and textured jackets.",
        )
        "Inverted triangle" -> ShapeCopy(
            summary = "Strong, expressive shoulders with a streamlined lower silhouette.",
            stylingTips = "Styles that suit you: soft crew or V-necks, relaxed wide-leg trousers, and pleated skirts.",
        )
        "Triangle" -> ShapeCopy(
            summary = "A comfortable, grounded lower frame paired with softer shoulders.",
            stylingTips = "Styles that suit you: structured overshirts, crisp collars, and dark clean-cut straight trousers.",
        )
        "Oval" -> ShapeCopy(
            summary = "Smooth, approachable proportions centered through your torso.",
            stylingTips = "Styles that suit you: tonal layering, sharp lapels, straight-leg trousers, and breathable structured fabrics.",
        )
        "Trapezoid" -> ShapeCopy(
            summary = "Classic, well-proportioned shoulders with a subtle natural taper.",
            stylingTips = "Styles that suit you: tailored shirts, clean polos, tapered chinos, and simple minimal layers.",
        )
        else -> ShapeCopy(
            summary = "Every silhouette brings its own energy — pick whatever feels most like you.",
            stylingTips = "Styles that suit you: pieces that feel effortless, comfortable, and true to your personal style.",
        )
    }

    fun faceShapeCopy(shape: String): ShapeCopy = when (shape) {
        "Oval" -> ShapeCopy(
            summary = "Softly balanced proportions with a gently rounded chin and forehead.",
            stylingTips = "Styles that suit you: almost any neckline, collar, or earring style — especially clean crews and open shirts.",
        )
        "Round" -> ShapeCopy(
            summary = "Gentle, symmetrical curves with softly blended cheek and jawlines.",
            stylingTips = "Styles that suit you: V-necks, crisp open collars, vertical details, and structured jackets.",
        )
        "Square" -> ShapeCopy(
            summary = "A confident, well-defined jawline paired with balanced forehead width.",
            stylingTips = "Styles that suit you: scoop and round necklines, draped scarves, and relaxed soft fabrics.",
        )
        "Heart" -> ShapeCopy(
            summary = "An expressive upper face that tapers gracefully toward the chin.",
            stylingTips = "Styles that suit you: crew necks, boat necks, button-ups, and balanced collar silhouettes.",
        )
        "Diamond" -> ShapeCopy(
            summary = "Sculpted cheekbones with a refined forehead and tapered chin.",
            stylingTips = "Styles that suit you: open collars, V-necks, off-the-shoulder lines, and statement earrings.",
        )
        "Oblong" -> ShapeCopy(
            summary = "Refined, elongated proportions with an even, harmonious profile.",
            stylingTips = "Styles that suit you: crew necks, turtlenecks, wide collars, and layered horizontal accents.",
        )
        else -> ShapeCopy(
            summary = "Every face has its own character — choose what feels closest to you.",
            stylingTips = "Styles that suit you: necklines and frames that highlight your smile and feel effortless.",
        )
    }
}
