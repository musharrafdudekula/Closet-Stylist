package com.example

import com.example.data.StyleProfile
import com.example.data.StyleProfileOptions
import com.example.detection.BodyMeasurements
import com.example.detection.DetectionConfidence
import com.example.detection.FaceMeasurements
import com.example.detection.ShapeClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShapeClassifierTest {

    @Test
    fun womenBodyTypes_classifyCoreShapesWithConfidence() {
        val hourglass = ShapeClassifier.classifyBodyType(
            BodyMeasurements(shoulderWidth = 100f, waistWidth = 70f, hipWidth = 101f, minLandmarkConfidence = 0.9f, usedSilhouetteMask = true),
            gender = "Female",
        )
        assertEquals("Hourglass", hourglass.label)
        assertEquals(DetectionConfidence.HIGH, hourglass.confidence)

        val pear = ShapeClassifier.classifyBodyType(
            BodyMeasurements(shoulderWidth = 82f, waistWidth = 78f, hipWidth = 105f, minLandmarkConfidence = 0.88f, usedSilhouetteMask = true),
            gender = "Female",
        )
        assertEquals("Pear", pear.label)

        val inverted = ShapeClassifier.classifyBodyType(
            BodyMeasurements(shoulderWidth = 118f, waistWidth = 82f, hipWidth = 94f, minLandmarkConfidence = 0.88f, usedSilhouetteMask = true),
            gender = "Female",
        )
        assertEquals("Inverted triangle", inverted.label)

        val apple = ShapeClassifier.classifyBodyType(
            BodyMeasurements(shoulderWidth = 100f, waistWidth = 96f, hipWidth = 98f, minLandmarkConfidence = 0.7f, usedSilhouetteMask = true),
            gender = "Female",
        )
        assertEquals("Apple", apple.label)
        assertEquals(DetectionConfidence.MEDIUM, apple.confidence)

        val rectangle = ShapeClassifier.classifyBodyType(
            BodyMeasurements(shoulderWidth = 100f, waistWidth = 86f, hipWidth = 100f, minLandmarkConfidence = 0.45f, usedSilhouetteMask = false),
            gender = "Female",
        )
        assertEquals("Rectangle", rectangle.label)
        assertEquals(DetectionConfidence.LOW, rectangle.confidence)
    }

    @Test
    fun menBodyTypes_classifyCoreShapes() {
        val inverted = ShapeClassifier.classifyBodyType(
            BodyMeasurements(shoulderWidth = 128f, waistWidth = 84f, hipWidth = 96f, minLandmarkConfidence = 0.9f, usedSilhouetteMask = true),
            gender = "Male",
        )
        assertEquals("Inverted triangle", inverted.label)

        val trapezoid = ShapeClassifier.classifyBodyType(
            BodyMeasurements(shoulderWidth = 114f, waistWidth = 90f, hipWidth = 100f, minLandmarkConfidence = 0.9f, usedSilhouetteMask = true),
            gender = "Male",
        )
        assertEquals("Trapezoid", trapezoid.label)

        val triangle = ShapeClassifier.classifyBodyType(
            BodyMeasurements(shoulderWidth = 88f, waistWidth = 94f, hipWidth = 104f, minLandmarkConfidence = 0.9f, usedSilhouetteMask = true),
            gender = "Male",
        )
        assertEquals("Triangle", triangle.label)

        val oval = ShapeClassifier.classifyBodyType(
            BodyMeasurements(shoulderWidth = 100f, waistWidth = 105f, hipWidth = 100f, minLandmarkConfidence = 0.9f, usedSilhouetteMask = true),
            gender = "Male",
        )
        assertEquals("Oval", oval.label)
    }

    @Test
    fun faceShapes_classifyAndRespectHeadTiltConfidence() {
        val oblong = ShapeClassifier.classifyFaceShape(
            FaceMeasurements(faceWidth = 100f, faceHeight = 156f, foreheadWidth = 90f, jawWidth = 84f, maxHeadAngleDeg = 5f, contourPointCount = 36),
        )
        assertEquals("Oblong", oblong.label)
        assertEquals(DetectionConfidence.HIGH, oblong.confidence)

        val diamond = ShapeClassifier.classifyFaceShape(
            FaceMeasurements(faceWidth = 100f, faceHeight = 136f, foreheadWidth = 78f, jawWidth = 76f, maxHeadAngleDeg = 6f, contourPointCount = 36),
        )
        assertEquals("Diamond", diamond.label)

        val heart = ShapeClassifier.classifyFaceShape(
            FaceMeasurements(faceWidth = 100f, faceHeight = 134f, foreheadWidth = 98f, jawWidth = 74f, maxHeadAngleDeg = 6f, contourPointCount = 36),
        )
        assertEquals("Heart", heart.label)

        val square = ShapeClassifier.classifyFaceShape(
            FaceMeasurements(faceWidth = 100f, faceHeight = 122f, foreheadWidth = 92f, jawWidth = 92f, maxHeadAngleDeg = 16f, contourPointCount = 36),
        )
        assertEquals("Square", square.label)
        assertEquals(DetectionConfidence.MEDIUM, square.confidence)

        val round = ShapeClassifier.classifyFaceShape(
            FaceMeasurements(faceWidth = 100f, faceHeight = 114f, foreheadWidth = 84f, jawWidth = 80f, maxHeadAngleDeg = 28f, contourPointCount = 24),
        )
        assertEquals("Round", round.label)
        assertEquals(DetectionConfidence.LOW, round.confidence)

        val oval = ShapeClassifier.classifyFaceShape(
            FaceMeasurements(faceWidth = 100f, faceHeight = 136f, foreheadWidth = 90f, jawWidth = 82f, maxHeadAngleDeg = 4f, contourPointCount = 36),
        )
        assertEquals("Oval", oval.label)
    }

    @Test
    fun allShapeCopy_isPositiveAndBodyNeutral() {
        val bannedTerms = listOf(
            "flaw", "problem area", "hide ", "unflattering", "ugly",
            "defect", "fat", "skinny", "heavy", "bad ", "fix your",
        )
        val allBodies = (StyleProfileOptions.WOMEN_BODY_TYPES + StyleProfileOptions.MEN_BODY_TYPES).distinct()
        val allFaces = StyleProfileOptions.FACE_SHAPES

        val texts = allBodies.flatMap {
            val c = ShapeClassifier.bodyShapeCopy(it)
            listOf(c.summary, c.stylingTips)
        } + allFaces.flatMap {
            val c = ShapeClassifier.faceShapeCopy(it)
            listOf(c.summary, c.stylingTips)
        }

        texts.forEach { text ->
            val lower = text.lowercase()
            bannedTerms.forEach { banned ->
                assertFalse("Found non-neutral term '$banned' in: $text", lower.contains(banned))
            }
        }
    }

    @Test
    fun styleProfile_persistsDetectedAndChosenShapeFields() {
        val profile = StyleProfile(
            bodyType = "Hourglass",
            bodyTypeSource = StyleProfileOptions.SOURCE_DETECTED,
            faceShape = "Oval",
            faceShapeSource = StyleProfileOptions.SOURCE_CHOSEN,
            surveyCompleted = true,
        )
        assertTrue(profile.hasAnyAnswer())
        val map = profile.toFirestoreMap("uid_1")
        assertEquals("Hourglass", map["bodyType"])
        assertEquals("detected", map["bodyTypeSource"])
        assertEquals("Oval", map["faceShape"])
        assertEquals("chosen", map["faceShapeSource"])

        val prompt = profile.toStylistPromptBlock()
        assertTrue(prompt.contains("Body type: Hourglass"))
        assertTrue(prompt.contains("Face shape: Oval"))

        val invalidMap = StyleProfile(
            bodyType = "Pear",
            bodyTypeSource = "invalid",
            faceShape = "Hexagon",
            faceShapeSource = "invalid",
        ).toFirestoreMap("uid_1")
        assertEquals("", invalidMap["bodyTypeSource"])
        assertEquals("", invalidMap["faceShape"])
        assertEquals("", invalidMap["faceShapeSource"])
    }
}
