package com.example

import com.example.data.buildStudioGarmentPrompt
import com.example.data.shouldUseDarkStudioBackdrop
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StudioGarmentPromptTest {

    @Test
    fun lightGarmentsAndEyewearOrChainsUseDarkBackdrop() {
        assertTrue(shouldUseDarkStudioBackdrop("White", "Oxford Shirt", "Top"))
        assertTrue(shouldUseDarkStudioBackdrop("Cream", "Knit Sweater", "Layer"))
        assertTrue(shouldUseDarkStudioBackdrop("Light Blue", "White Checkered Shirt", "Top"))
        assertTrue(shouldUseDarkStudioBackdrop("Black", "Sunglasses", "Accessory"))
        assertTrue(shouldUseDarkStudioBackdrop("Metallic", "Silver Chain", "Accessory"))
    }

    @Test
    fun darkAndSaturatedGarmentsUseWhiteBackdrop() {
        assertFalse(shouldUseDarkStudioBackdrop("Black", "Crewneck Tee", "Top"))
        assertFalse(shouldUseDarkStudioBackdrop("Navy", "Cargo Joggers", "Bottom"))
        assertFalse(shouldUseDarkStudioBackdrop("Black", "Leather Sneakers", "Shoes"))
        assertFalse(shouldUseDarkStudioBackdrop("Olive", "Bomber Jacket", "Layer"))
    }

    @Test
    fun promptSelectsContrastBackdropAndCategoryGhostMannequinCopy() {
        val whiteShirtPrompt = buildStudioGarmentPrompt(
            pieceName = "Button-Up Shirt",
            category = "Top",
            colour = "White",
            useDarkBackdrop = true,
        )
        assertTrue(whiteShirtPrompt.contains("#232326"))
        assertFalse(whiteShirtPrompt.contains("#FFFFFF"))
        assertTrue(whiteShirtPrompt.contains("ghost-mannequin"))
        assertTrue(whiteShirtPrompt.contains("NOT a rough photo crop"))

        val darkJeansPrompt = buildStudioGarmentPrompt(
            pieceName = "Slim Jeans",
            category = "Bottom",
            colour = "Indigo",
            useDarkBackdrop = false,
        )
        assertTrue(darkJeansPrompt.contains("#FFFFFF"))
        assertFalse(darkJeansPrompt.contains("#232326"))
        assertTrue(darkJeansPrompt.contains("Both legs stand straight"))

        val shoesPrompt = buildStudioGarmentPrompt(
            pieceName = "Low-Top Sneakers",
            category = "Shoes",
            colour = "Black",
            useDarkBackdrop = false,
        )
        assertTrue(shoesPrompt.contains("matched pair of shoes"))
    }
}
