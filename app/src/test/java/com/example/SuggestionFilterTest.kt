package com.example

import com.example.data.ClothingItem
import com.example.data.NewBuySuggestion
import com.example.data.SuggestionFilter
import com.example.data.WorthAdding
import com.example.data.buildShoppingLinks
import com.example.data.resolveShoppingCountryCode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SuggestionFilterTest {

    @Test
    fun duplicateSuggestions_navyBlazerVsClassicNavyBlazer_keepsOnlyOne() {
        val candidates = listOf(
            NewBuySuggestion(
                name = "Navy Blue Blazer",
                why = "Smartens up tees and chinos.",
                priceRange = "₹2,500–₹4,000",
                searchPhrase = "navy blue blazer",
            ),
            NewBuySuggestion(
                name = "Classic Navy Blue Blazer",
                why = "Pairs cleanly with office trousers.",
                priceRange = "₹3,000–₹4,500",
                searchPhrase = "classic navy blazer",
            ),
        )
        val filtered = SuggestionFilter.filterNewBuys(
            candidates = candidates,
            ownedItems = emptyList(),
            outfitItemIds = emptySet(),
        )
        assertEquals(1, filtered.size)
        assertEquals("Navy Blue Blazer", filtered.first().name)
    }

    @Test
    fun ownedWardrobeItem_whiteShirt_filtersOutSuggestedWhiteShirt() {
        val owned = listOf(
            ClothingItem(
                id = "i1",
                name = "White Oxford Shirt",
                category = "Top",
                colour = "White",
            ),
        )
        val candidates = listOf(
            NewBuySuggestion(
                name = "Crisp White Shirt",
                why = "Works under any layer.",
                priceRange = "₹1,200–₹2,000",
                searchPhrase = "white cotton shirt",
            ),
            NewBuySuggestion(
                name = "Tan Suede Loafers",
                why = "Adds warmth to smart casual looks.",
                priceRange = "₹2,500–₹4,000",
                searchPhrase = "tan suede loafers",
            ),
        )
        val filtered = SuggestionFilter.filterNewBuys(
            candidates = candidates,
            ownedItems = owned,
            outfitItemIds = emptySet(),
        )
        assertEquals(1, filtered.size)
        assertEquals("Tan Suede Loafers", filtered.first().name)
    }

    @Test
    fun distinctItemTypes_areAllKept_andNeverPaddedWhenFewerRemain() {
        val candidates = listOf(
            NewBuySuggestion("Navy Blazer", "Great topper.", "₹3,000–₹4,500", "navy blazer"),
            NewBuySuggestion("Brown Leather Loafers", "Sharp footwear.", "₹2,500–₹3,800", "brown loafers"),
            NewBuySuggestion("Espresso Leather Belt", "Pulls looks together.", "₹800–₹1,400", "brown leather belt"),
        )
        val filtered = SuggestionFilter.filterNewBuys(
            candidates = candidates,
            ownedItems = emptyList(),
            outfitItemIds = emptySet(),
        )
        assertEquals(3, filtered.size)

        // When 2 of 3 are owned/duplicate, only 1 remains (never padded).
        val owned = listOf(
            ClothingItem(id = "i1", name = "Dark Brown Belt", category = "Accessories", colour = "Brown"),
        )
        val smaller = SuggestionFilter.filterNewBuys(
            candidates = listOf(
                candidates[0],
                candidates[0].copy(name = "Tailored Navy Blazer"),
                candidates[2],
            ),
            ownedItems = owned,
            outfitItemIds = emptySet(),
        )
        assertEquals(1, smaller.size)
        assertEquals("Navy Blazer", smaller.first().name)
    }

    @Test
    fun worthAdding_dropsWhenAlreadyInOutfitOrOwned() {
        val owned = listOf(
            ClothingItem(id = "i1", name = "Black Chelsea Boots", category = "Shoes", colour = "Black"),
        )
        assertNull(
            SuggestionFilter.filterWorthAdding(
                worthAdding = WorthAdding("Classic Black Boots", "Versatile footwear."),
                ownedItems = owned,
                outfitItemIds = setOf("i1"),
            ),
        )
        val kept = SuggestionFilter.filterWorthAdding(
            worthAdding = WorthAdding("Olive Linen Overshirt", "Great warm-weather layer."),
            ownedItems = owned,
            outfitItemIds = setOf("i1"),
        )
        assertEquals("Olive Linen Overshirt", kept?.name)
    }

    @Test
    fun shoppingCountryPriority_weatherThenSimThenNetworkThenLocale() {
        // 1) Weather city country wins even when SIM/network/locale differ
        assertEquals(
            "IN",
            resolveShoppingCountryCode(
                weatherCityCountry = "India",
                simCountry = "us",
                networkCountry = "gb",
                localeCountry = "AU",
            ),
        )
        // 2) SIM wins when weather city country is blank
        assertEquals(
            "IN",
            resolveShoppingCountryCode(
                weatherCityCountry = "",
                simCountry = "in",
                networkCountry = "us",
                localeCountry = "GB",
            ),
        )
        // 3) Network wins when weather city and SIM are blank
        assertEquals(
            "GB",
            resolveShoppingCountryCode(
                weatherCityCountry = null,
                simCountry = "",
                networkCountry = "gb",
                localeCountry = "US",
            ),
        )
        // 4) Locale used as final fallback
        assertEquals(
            "US",
            resolveShoppingCountryCode(
                weatherCityCountry = "",
                simCountry = "",
                networkCountry = "",
                localeCountry = "us",
            ),
        )

        val indiaLinks = buildShoppingLinks("navy blazer", "India")
        assertEquals(listOf("Myntra", "Amazon.in", "Google Shopping"), indiaLinks.map { it.label })

        val otherLinks = buildShoppingLinks("navy blazer", "US")
        assertEquals(listOf("Amazon", "Google Shopping"), otherLinks.map { it.label })
        assertTrue(indiaLinks.all { !it.url.contains("tag=") && !it.url.contains("aff") })
    }
}
