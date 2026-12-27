package com.example

import com.example.data.StyleProfile
import com.example.data.StyleProfileOptions
import com.example.data.cmToFeetInches
import com.example.data.feetInchesToCm
import com.example.data.formatHeightDisplay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StyleProfileTest {

    @Test
    fun bodyTypesForGender_returnsExpectedListsWithNotSure() {
        val women = StyleProfileOptions.bodyTypesForGender("Female")
        assertEquals(
            listOf("Hourglass", "Pear", "Apple", "Rectangle", "Inverted triangle", "Not sure"),
            women,
        )

        val men = StyleProfileOptions.bodyTypesForGender("Male")
        assertEquals(
            listOf("Rectangle", "Triangle", "Inverted triangle", "Oval", "Trapezoid", "Not sure"),
            men,
        )

        val other = StyleProfileOptions.bodyTypesForGender("Prefer not to say")
        assertTrue(other.contains("Not sure"))
        assertTrue(other.contains("Hourglass"))
        assertTrue(other.contains("Trapezoid"))
    }

    @Test
    fun heightConversion_roundTripsAccurately() {
        val cm = feetInchesToCm(5, 8)
        assertEquals(173, cm)
        val (ft, inch) = cmToFeetInches(173)
        assertEquals(5, ft)
        assertEquals(8, inch)
        assertEquals("173 cm", formatHeightDisplay(173, "cm"))
        assertEquals("5 ft 8 in (173 cm)", formatHeightDisplay(173, "ft"))
        assertEquals("Not set", formatHeightDisplay(null, "cm"))
    }

    @Test
    fun stylistPromptBlock_omitsSkippedPreferNotToSayNotSureAndHairFields() {
        val sparse = StyleProfile(
            gender = "Prefer not to say",
            ageRange = "",
            heightCm = null,
            bodyType = "Not sure",
            preferredFit = "",
            styles = emptyList(),
            lovedColours = emptyList(),
            avoidedColours = emptyList(),
            purposes = emptyList(),
            budget = "",
            hairLength = "Long",
            wantHairstyleSuggestions = true,
            surveyCompleted = true,
        )
        assertEquals("", sparse.toStylistPromptBlock())

        val rich = StyleProfile(
            gender = "Female",
            ageRange = "25–34",
            heightCm = 165,
            heightUnit = "cm",
            bodyType = "Pear",
            preferredFit = "Regular",
            styles = listOf("Smart casual", "Minimal"),
            lovedColours = listOf("Navy", "Beige"),
            avoidedColours = listOf("Orange"),
            purposes = listOf("Work/office", "Travel"),
            budget = "₹1,000–3,000",
            hairLength = "Medium",
            wantHairstyleSuggestions = false,
            surveyCompleted = true,
        )
        val prompt = rich.toStylistPromptBlock()
        assertTrue(prompt.contains("Gender: Female"))
        assertTrue(prompt.contains("Age range: 25–34"))
        assertTrue(prompt.contains("Height: 165 cm"))
        assertTrue(prompt.contains("Body type: Pear"))
        assertTrue(prompt.contains("Preferred fit: Regular"))
        assertTrue(prompt.contains("Smart casual, Minimal"))
        assertTrue(prompt.contains("Colours they love: Navy, Beige"))
        assertTrue(prompt.contains("Colours to avoid: Orange"))
        assertTrue(prompt.contains("Work/office, Travel"))
        assertTrue(prompt.contains("₹1,000–3,000"))
        assertFalse("Hair fields should stay saved for future hairstyle feature", prompt.contains("Hair"))
        assertFalse(prompt.contains("Medium"))
    }

    @Test
    fun toFirestoreMap_omitsNullOptionalFields() {
        val map = StyleProfile(
            gender = "Male",
            heightCm = null,
            wantHairstyleSuggestions = null,
            surveyCompleted = true,
        ).toFirestoreMap("user123")

        assertEquals("user123", map["userId"])
        assertEquals("Male", map["gender"])
        assertEquals(true, map["surveyCompleted"])
        assertFalse(map.containsKey("heightCm"))
        assertFalse(map.containsKey("wantHairstyleSuggestions"))
    }
}
