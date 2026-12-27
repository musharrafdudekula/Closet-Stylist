package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.IgnoreExtraProperties
import kotlin.math.roundToInt

@Keep
@IgnoreExtraProperties
data class StyleProfile(
    val userId: String = "",
    val gender: String = "",
    val ageRange: String = "",
    val heightCm: Int? = null,
    val heightUnit: String = "cm",
    val bodyType: String = "",
    val bodyTypeSource: String = "",
    val faceShape: String = "",
    val faceShapeSource: String = "",
    val preferredFit: String = "",
    val styles: List<String> = emptyList(),
    val lovedColours: List<String> = emptyList(),
    val avoidedColours: List<String> = emptyList(),
    val purposes: List<String> = emptyList(),
    val budget: String = "",
    val hairLength: String = "",
    val wantHairstyleSuggestions: Boolean? = null,
    val surveyCompleted: Boolean = false,
    val updatedAt: Timestamp? = null,
) {
    /** True when the user answered at least one substantive preference. */
    fun hasAnyAnswer(): Boolean =
        gender.isNotBlank() ||
            ageRange.isNotBlank() ||
            heightCm != null ||
            bodyType.isNotBlank() ||
            faceShape.isNotBlank() ||
            preferredFit.isNotBlank() ||
            styles.isNotEmpty() ||
            lovedColours.isNotEmpty() ||
            avoidedColours.isNotEmpty() ||
            purposes.isNotEmpty() ||
            budget.isNotBlank() ||
            hairLength.isNotBlank() ||
            wantHairstyleSuggestions != null

    /**
     * Formats answered style profile fields for Gemini. Skipped, "Prefer not to say",
     * and "Not sure" answers are omitted. Hair preferences are stored for a future feature.
     */
    fun toStylistPromptBlock(): String = buildList {
        if (gender.isNotBlank() && !gender.equals("Prefer not to say", ignoreCase = true)) {
            add("Gender: $gender")
        }
        if (ageRange.isNotBlank()) {
            add("Age range: $ageRange")
        }
        heightCm?.takeIf { it in StyleProfileOptions.MIN_HEIGHT_CM..StyleProfileOptions.MAX_HEIGHT_CM }?.let { cm ->
            val formatted = if (heightUnit == "ft") {
                val (ft, inch) = cmToFeetInches(cm)
                "$ft'$inch\" ($cm cm)"
            } else {
                "$cm cm"
            }
            add("Height: $formatted")
        }
        if (bodyType.isNotBlank() && !bodyType.equals("Not sure", ignoreCase = true)) {
            add("Body type: $bodyType")
        }
        if (faceShape.isNotBlank() && !faceShape.equals("Not sure", ignoreCase = true)) {
            add("Face shape: $faceShape")
        }
        if (preferredFit.isNotBlank()) {
            add("Preferred fit: $preferredFit")
        }
        if (styles.isNotEmpty()) {
            add("Styles they wear: ${styles.joinToString(", ")}")
        }
        if (lovedColours.isNotEmpty()) {
            add("Colours they love: ${lovedColours.joinToString(", ")}")
        }
        if (avoidedColours.isNotEmpty()) {
            add("Colours to avoid: ${avoidedColours.joinToString(", ")}")
        }
        if (purposes.isNotEmpty()) {
            add("Main uses for the app: ${purposes.joinToString(", ")}")
        }
        if (budget.isNotBlank()) {
            add("Budget for new buys (INR): $budget")
        }
    }.joinToString("\n")

    /** Short one-line summary for Profile > Style profile card. */
    fun summaryLine(): String {
        val parts = mutableListOf<String>()
        if (bodyType.isNotBlank() && bodyType != "Not sure") parts.add(bodyType)
        if (faceShape.isNotBlank() && faceShape != "Not sure") parts.add("$faceShape face")
        if (preferredFit.isNotBlank() && parts.size < 2) parts.add("$preferredFit fit")
        if (styles.isNotEmpty() && parts.size < 2) parts.add(styles.take(2).joinToString(", "))
        if (budget.isNotBlank() && parts.size < 3) parts.add(budget)
        return when {
            parts.isNotEmpty() -> parts.joinToString(" · ")
            surveyCompleted -> "Skipped for now — tap to personalize"
            else -> "Tell Momo your fit, styles & colours"
        }
    }

    fun toFirestoreMap(uid: String): Map<String, Any> {
        val map = mutableMapOf<String, Any>(
            "userId" to uid,
            "gender" to gender.take(32),
            "ageRange" to ageRange.take(20),
            "heightUnit" to if (heightUnit == "ft") "ft" else "cm",
            "bodyType" to bodyType.take(32),
            "bodyTypeSource" to bodyTypeSource.takeIf { it in StyleProfileOptions.SHAPE_SOURCES }.orEmpty(),
            "faceShape" to faceShape.takeIf { it.isEmpty() || it in StyleProfileOptions.FACE_SHAPES }.orEmpty(),
            "faceShapeSource" to faceShapeSource.takeIf { it in StyleProfileOptions.SHAPE_SOURCES }.orEmpty(),
            "preferredFit" to preferredFit.take(32),
            "styles" to styles.take(12).map { it.take(32) },
            "lovedColours" to lovedColours.take(20).map { it.take(24) },
            "avoidedColours" to avoidedColours.take(20).map { it.take(24) },
            "purposes" to purposes.take(12).map { it.take(32) },
            "budget" to budget.take(32),
            "hairLength" to hairLength.take(20),
            "surveyCompleted" to surveyCompleted,
        )
        heightCm?.takeIf { it in StyleProfileOptions.MIN_HEIGHT_CM..StyleProfileOptions.MAX_HEIGHT_CM }?.let {
            map["heightCm"] = it
        }
        wantHairstyleSuggestions?.let {
            map["wantHairstyleSuggestions"] = it
        }
        return map
    }
}

data class StyleColourSwatch(
    val name: String,
    val colorHex: Long,
    val needsLightCheck: Boolean = true,
)

object StyleProfileOptions {
    const val MIN_HEIGHT_CM = 90
    const val MAX_HEIGHT_CM = 250

    val GENDERS = listOf("Male", "Female", "Prefer not to say")

    val AGE_RANGES = listOf("Under 18", "18–24", "25–34", "35–44", "45–54", "55+")

    val WOMEN_BODY_TYPES = listOf(
        "Hourglass",
        "Pear",
        "Apple",
        "Rectangle",
        "Inverted triangle",
        "Not sure",
    )

    val MEN_BODY_TYPES = listOf(
        "Rectangle",
        "Triangle",
        "Inverted triangle",
        "Oval",
        "Trapezoid",
        "Not sure",
    )

    fun bodyTypesForGender(gender: String): List<String> = when (gender) {
        "Male" -> MEN_BODY_TYPES
        "Female" -> WOMEN_BODY_TYPES
        else -> (WOMEN_BODY_TYPES.dropLast(1) + MEN_BODY_TYPES.dropLast(1)).distinct() + "Not sure"
    }

    val FACE_SHAPES = listOf(
        "Oval",
        "Round",
        "Square",
        "Heart",
        "Diamond",
        "Oblong",
        "Not sure",
    )

    const val SOURCE_DETECTED = "detected"
    const val SOURCE_CHOSEN = "chosen"
    val SHAPE_SOURCES = setOf("", SOURCE_DETECTED, SOURCE_CHOSEN)

    val FITS = listOf("Slim", "Regular", "Relaxed/oversized")

    val STYLES = listOf(
        "Casual",
        "Smart casual",
        "Formal",
        "Ethnic/traditional",
        "Streetwear",
        "Sporty",
        "Minimal",
        "Party",
    )

    val COLOURS = listOf(
        StyleColourSwatch("Black", 0xFF18181B, needsLightCheck = true),
        StyleColourSwatch("White", 0xFFF8F8F5, needsLightCheck = false),
        StyleColourSwatch("Grey", 0xFF8C8C91, needsLightCheck = true),
        StyleColourSwatch("Beige", 0xFFD9C5A3, needsLightCheck = false),
        StyleColourSwatch("Brown", 0xFF6B442A, needsLightCheck = true),
        StyleColourSwatch("Navy", 0xFF1E3252, needsLightCheck = true),
        StyleColourSwatch("Blue", 0xFF3E7CB1, needsLightCheck = true),
        StyleColourSwatch("Green", 0xFF2E6E4E, needsLightCheck = true),
        StyleColourSwatch("Olive", 0xFF6E7742, needsLightCheck = true),
        StyleColourSwatch("Red", 0xFFB83232, needsLightCheck = true),
        StyleColourSwatch("Maroon", 0xFF6D1E2E, needsLightCheck = true),
        StyleColourSwatch("Pink", 0xFFE58BA8, needsLightCheck = false),
        StyleColourSwatch("Yellow", 0xFFE9C440, needsLightCheck = false),
        StyleColourSwatch("Orange", 0xFFD9722E, needsLightCheck = true),
        StyleColourSwatch("Purple", 0xFF6F4E8C, needsLightCheck = true),
        StyleColourSwatch("Pastels", 0xFFC5DFF0, needsLightCheck = false),
    )

    val PURPOSES = listOf(
        "Work/office",
        "College",
        "Daily wear",
        "Events and weddings",
        "Dates",
        "Travel",
        "Gym",
    )

    val BUDGETS = listOf(
        "Under ₹1,000",
        "₹1,000–3,000",
        "₹3,000–7,000",
        "₹7,000+",
    )

    val HAIR_LENGTHS = listOf("Short", "Medium", "Long")
}

fun feetInchesToCm(feet: Int, inches: Int): Int {
    val totalInches = feet.coerceIn(3, 8) * 12 + inches.coerceIn(0, 11)
    return (totalInches * 2.54).roundToInt().coerceIn(
        StyleProfileOptions.MIN_HEIGHT_CM,
        StyleProfileOptions.MAX_HEIGHT_CM,
    )
}

fun cmToFeetInches(cm: Int): Pair<Int, Int> {
    val totalInches = (cm / 2.54).roundToInt()
    val ft = totalInches / 12
    val inch = totalInches % 12
    return ft to inch
}

fun formatHeightDisplay(cm: Int?, unit: String): String {
    if (cm == null) return "Not set"
    return if (unit == "ft") {
        val (ft, inch) = cmToFeetInches(cm)
        "$ft ft $inch in ($cm cm)"
    } else {
        "$cm cm"
    }
}
