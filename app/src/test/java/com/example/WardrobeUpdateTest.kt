package com.example

import androidx.compose.ui.graphics.Color
import com.example.data.AiStylistService
import com.example.data.ClothingItem
import com.example.data.CutoutMaskMath
import com.example.data.WardrobeAccessorySubFilter
import com.example.data.WardrobeCategoryTab
import com.example.data.WardrobeFilterChip
import com.example.data.WardrobeWearFilter
import com.example.data.itemMatchesAccessorySubFilter
import com.example.data.itemMatchesCategoryTab
import com.example.data.itemMatchesFilterChip
import com.example.data.itemMatchesWearFilter
import com.example.ui.components.computeOutfitBoardSlots
import com.example.ui.components.deterministicAccessoryRotation
import com.example.ui.components.productTileBackground
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class WardrobeUpdateTest {

    @Test
    fun tileBackgroundMatchesContrastRules() {
        assertEquals(Color(0xFF2A292C), productTileBackground(isDarkTheme = false, lightness = 0.90f))
        assertEquals(Color(0xFFEFECE7), productTileBackground(isDarkTheme = false, lightness = 0.50f))
        assertEquals(Color(0xFF5A5760), productTileBackground(isDarkTheme = true, lightness = 0.10f))
        assertEquals(Color(0xFF232325), productTileBackground(isDarkTheme = true, lightness = 0.50f))
    }

    @Test
    fun outfitBoardTemplateAWithoutLayerOrdersProperlyAndCapsAccessoriesEyewearFirst() {
        val items = listOf(
            ClothingItem(id = "top1", name = "White Shirt", category = "Top"),
            ClothingItem(id = "bot1", name = "Blue Jeans", category = "Bottom"),
            ClothingItem(id = "shoe1", name = "Sneakers", category = "Shoes"),
            ClothingItem(id = "watch1", name = "Watch", category = "Accessory", subtype = "watch"),
            ClothingItem(id = "chain1", name = "Silver Chain", category = "Accessory", subtype = "chain"),
            ClothingItem(id = "bag1", name = "Tote Bag", category = "Accessory", subtype = "bag"),
            ClothingItem(id = "glass1", name = "Round Glasses", category = "Accessory", subtype = "eyewear"),
        )

        val slots = computeOutfitBoardSlots(items)
        assertEquals(6, slots.size)
        // Draw order: bottom(0), shoes(1), top(2), accessories(4)
        assertEquals(listOf("bot1", "shoe1", "top1"), slots.take(3).map { it.item.id })
        // Eyewear prioritized into slot 0 of accessories, max 3 kept
        assertEquals("glass1", slots[3].item.id)
        assertEquals(62f, slots[3].leftPct, 0.01f)
        assertEquals(44f, slots[3].topPct, 0.01f)
        // Deterministic rotation within -8..8 degrees
        val rot = deterministicAccessoryRotation("glass1")
        assertTrue(rot in -8f..8f)
        assertEquals(rot, deterministicAccessoryRotation("glass1"), 0.001f)
    }

    @Test
    fun outfitBoardTemplateBWithLayerPositionsLayerAndTopSideBySide() {
        val items = listOf(
            ClothingItem(id = "top1", name = "White Tee", category = "Top"),
            ClothingItem(id = "lay1", name = "Denim Jacket", category = "Layer"),
            ClothingItem(id = "bot1", name = "Chinos", category = "Bottom"),
            ClothingItem(id = "shoe1", name = "Loafers", category = "Shoes"),
        )

        val slots = computeOutfitBoardSlots(items)
        assertEquals(listOf("bot1", "shoe1", "top1", "lay1"), slots.map { it.item.id })
        val topSlot = slots.first { it.item.id == "top1" }
        val layerSlot = slots.first { it.item.id == "lay1" }
        assertEquals(14f, topSlot.leftPct, 0.01f)
        assertEquals(50f, layerSlot.leftPct, 0.01f)
    }

    @Test
    fun filterChipsSplitHatsEyewearBagsFromGeneralAccessories() {
        val cap = ClothingItem(id = "1", name = "Navy Cap", category = "Accessory", subtype = "cap")
        val shades = ClothingItem(id = "2", name = "Aviators", category = "Accessory", subtype = "sunglasses")
        val bag = ClothingItem(id = "3", name = "Canvas Tote", category = "Accessory", subtype = "tote")
        val watch = ClothingItem(id = "4", name = "Steel Watch", category = "Accessory", subtype = "watch")

        assertTrue(itemMatchesFilterChip(cap, WardrobeFilterChip.HATS))
        assertFalse(itemMatchesFilterChip(cap, WardrobeFilterChip.ACCESSORIES))
        assertTrue(itemMatchesFilterChip(shades, WardrobeFilterChip.EYEWEAR))
        assertFalse(itemMatchesFilterChip(shades, WardrobeFilterChip.ACCESSORIES))
        assertTrue(itemMatchesFilterChip(bag, WardrobeFilterChip.BAGS))
        assertFalse(itemMatchesFilterChip(bag, WardrobeFilterChip.ACCESSORIES))
        assertTrue(itemMatchesFilterChip(watch, WardrobeFilterChip.ACCESSORIES))
        assertTrue(itemMatchesFilterChip(watch, WardrobeFilterChip.ALL))
    }

    @Test
    fun categoryTabsIncludeAllAccessoriesAndWearFiltersWork() {
        val top = ClothingItem(id = "t1", name = "White Tee", category = "Top", wornCount = 3)
        val shoes = ClothingItem(id = "s1", name = "Sneakers", category = "Shoes", wornCount = 0)
        val shades = ClothingItem(id = "a1", name = "Aviators", category = "Accessory", subtype = "sunglasses", wornCount = 1)
        val watch = ClothingItem(id = "a2", name = "Steel Watch", category = "Accessory", subtype = "watch", wornCount = 0)

        assertTrue(itemMatchesCategoryTab(top, WardrobeCategoryTab.TOPS))
        assertFalse(itemMatchesCategoryTab(top, WardrobeCategoryTab.BOTTOMS))
        assertTrue(itemMatchesCategoryTab(shoes, WardrobeCategoryTab.SHOES))
        // Accessories tab includes eyewear too so nothing is hidden
        assertTrue(itemMatchesCategoryTab(shades, WardrobeCategoryTab.ACCESSORIES))
        assertTrue(itemMatchesCategoryTab(watch, WardrobeCategoryTab.ACCESSORIES))
        assertTrue(itemMatchesAccessorySubFilter(shades, WardrobeAccessorySubFilter.EYEWEAR))
        assertFalse(itemMatchesAccessorySubFilter(shades, WardrobeAccessorySubFilter.OTHER))
        assertTrue(itemMatchesAccessorySubFilter(watch, WardrobeAccessorySubFilter.OTHER))
        // Wear filter
        assertTrue(itemMatchesWearFilter(top, WardrobeWearFilter.WORN))
        assertFalse(itemMatchesWearFilter(top, WardrobeWearFilter.UNWORN))
        assertTrue(itemMatchesWearFilter(shoes, WardrobeWearFilter.UNWORN))
    }

    @Test
    fun cutoutMaskMathFillsHolesDropsSpecksAndComputesLightness() {
        // 20x20 mask with a 10x10 solid block containing a 2x2 interior hole + a 1px speck
        val w = 20
        val h = 20
        val mask = BooleanArray(w * h)
        for (y in 4 until 14) {
            for (x in 4 until 14) {
                mask[y * w + x] = true
            }
        }
        // Interior hole
        mask[8 * w + 8] = false
        mask[8 * w + 9] = false
        mask[9 * w + 8] = false
        mask[9 * w + 9] = false
        // Tiny disconnected speck
        mask[1 * w + 1] = true

        val filled = CutoutMaskMath.fillSmallHoles(mask, w, h, maxHoleFractionOfFg = 0.08f)
        assertTrue(filled[8 * w + 8])
        assertTrue(filled[9 * w + 9])

        val cleaned = CutoutMaskMath.removeSmallSpecks(filled, w, h, minAreaFraction = 0.01f)
        assertFalse(cleaned[1 * w + 1])
        assertTrue(cleaned[6 * w + 6])

        val whitePixels = IntArray(4) { 0xFFFFFFFF.toInt() }
        val blackPixels = IntArray(4) { 0xFF000000.toInt() }
        assertTrue(CutoutMaskMath.computeAverageLightness(whitePixels) > 0.95f)
        assertTrue(CutoutMaskMath.computeAverageLightness(blackPixels) < 0.05f)
    }

    @Test
    fun parseDetectionJsonValidatesMatchIdsAndPeopleBoxes() {
        val rawJson = """
            {
              "outfit_title": "Beach Trip Look",
              "people": [
                { "box_2d": [50, 100, 950, 500] }
              ],
              "items": [
                {
                  "person": 0,
                  "box_2d": [150, 150, 520, 450],
                  "category": "Top",
                  "subtype": "shirt",
                  "name": "White Linen Shirt",
                  "colour": "White",
                  "pattern": "solid",
                  "tags": ["casual", "linen"],
                  "visibility": "full",
                  "match_id": "existing_1"
                },
                {
                  "person": 0,
                  "box_2d": [520, 160, 900, 440],
                  "category": "Bottom",
                  "subtype": "jeans",
                  "name": "Light Blue Jeans",
                  "colour": "Light blue",
                  "pattern": "denim wash",
                  "tags": ["casual"],
                  "visibility": "full",
                  "match_id": "bogus_id"
                }
              ]
            }
        """.trimIndent()

        val result = AiStylistService().parseDetectionJson(rawJson, setOf("existing_1"))
        assertEquals("White Linen Shirt and Light Blue Jeans", result.outfitTitle)
        assertEquals(1, result.people.size)
        assertEquals(2, result.pieces.size)
        assertEquals("existing_1", result.pieces[0].matchId)
        assertNull(result.pieces[1].matchId)
    }
}
