package com.example

import com.example.data.ClothingItem
import com.example.data.computeWardrobeAnalytics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WardrobeAnalyticsTest {

    @Test
    fun emptyWardrobeReturnsZeroStatsAndNoTopItems() {
        val result = computeWardrobeAnalytics(emptyList(), looksCount = 0)
        assertEquals(0, result.totalItems)
        assertEquals(0, result.totalLooks)
        assertEquals(0, result.totalWears)
        assertEquals(0, result.distinctColours)
        assertNull(result.topCategory)
        assertNull(result.topColour)
        assertTrue(result.mostWorn.isEmpty())
        assertTrue(result.colours.isEmpty())
    }

    @Test
    fun categoryAndColorBreakdownGroupAndFoldOverflow() {
        val items = listOf(
            ClothingItem(id = "1", name = "White Tee", category = "Top", colour = "white", wornCount = 4),
            ClothingItem(id = "2", name = "Oxford Shirt", category = "Top", colour = "White", wornCount = 2),
            ClothingItem(id = "3", name = "Blue Jeans", category = "Bottom", colour = "navy", wornCount = 6),
            ClothingItem(id = "4", name = "Black Chinos", category = "Bottom", colour = "black", wornCount = 1),
            ClothingItem(id = "5", name = "Olive Jacket", category = "Layer", colour = "olive", wornCount = 0),
            ClothingItem(id = "6", name = "Red Sneakers", category = "Shoes", colour = "red", wornCount = 3),
            ClothingItem(id = "7", name = "Beige Scarf", category = "Accessory", colour = "beige", wornCount = 0),
            ClothingItem(id = "8", name = "Brown Belt", category = "Accessory", colour = "brown", wornCount = 0),
            ClothingItem(id = "9", name = "Mystery Hat", category = "Accessory", colour = "", wornCount = 0),
        )

        val result = computeWardrobeAnalytics(items, looksCount = 5)
        assertEquals(9, result.totalItems)
        assertEquals(5, result.totalLooks)
        assertEquals(16, result.totalWears)
        assertEquals(7, result.distinctColours)

        // Category top bucket is Accessory (3 items)
        assertEquals("Accessory", result.topCategory?.category)
        assertEquals(3, result.topCategory?.count)

        // Colors: top 6 named + 1 "Other" bucket (since 7 named + 1 unspecified = 8 groups)
        assertEquals(7, result.colours.size)
        assertEquals("White", result.colours.first().label)
        assertEquals(2, result.colours.first().count)
        assertTrue(result.colours.last().isOtherBucket)
        assertEquals("Other", result.colours.last().label)
        assertEquals(2, result.colours.last().count)
    }

    @Test
    fun mostWornFiltersZeroWearsSortsDescendingAndCapsAtFive() {
        val items = listOf(
            ClothingItem(id = "a", name = "Item A", category = "Top", wornCount = 0),
            ClothingItem(id = "b", name = "Item B", category = "Top", wornCount = 2),
            ClothingItem(id = "c", name = "Item C", category = "Top", wornCount = 10),
            ClothingItem(id = "d", name = "Item D", category = "Top", wornCount = 7),
            ClothingItem(id = "e", name = "Item E", category = "Top", wornCount = 5),
            ClothingItem(id = "f", name = "Item F", category = "Top", wornCount = 8),
            ClothingItem(id = "g", name = "Item G", category = "Top", wornCount = 1),
        )

        val result = computeWardrobeAnalytics(items, looksCount = 0)
        assertEquals(listOf("c", "f", "d", "e", "b"), result.mostWorn.map { it.itemId })
        assertEquals(1f, result.mostWorn.first().fractionOfMax, 0.001f)
        assertEquals(0.2f, result.mostWorn.last().fractionOfMax, 0.001f)
    }
}
