package com.example

import com.example.data.buildShoppingLinks
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShoppingLinksTest {

    @Test
    fun indiaReturnsMyntraAmazonInAndGoogleShopping() {
        val links = buildShoppingLinks("navy linen blazer", "IN")
        assertEquals(listOf("Myntra", "Amazon.in", "Google Shopping"), links.map { it.label })
        assertEquals("https://www.myntra.com/navy%20linen%20blazer", links[0].url)
        assertEquals("https://www.amazon.in/s?k=navy+linen+blazer", links[1].url)
        assertEquals("https://www.google.com/search?tbm=shop&q=navy+linen+blazer", links[2].url)
    }

    @Test
    fun nonIndiaReturnsAmazonAndGoogleShoppingOnly() {
        val links = buildShoppingLinks("white leather sneakers", "US")
        assertEquals(listOf("Amazon", "Google Shopping"), links.map { it.label })
        assertEquals("https://www.amazon.com/s?k=white+leather+sneakers", links[0].url)
        assertEquals("https://www.google.com/search?tbm=shop&q=white+leather+sneakers", links[1].url)
    }

    @Test
    fun linksContainNoAffiliateParamsAndEncodeSpecialCharacters() {
        val allLinks = buildShoppingLinks("cream & beige cotton kurta", "in") +
            buildShoppingLinks("cream & beige cotton kurta", "GB")
        allLinks.forEach { link ->
            val lower = link.url.lowercase()
            assertFalse("Unexpected affiliate tag in ${link.url}", "tag=" in lower)
            assertFalse("Unexpected aff param in ${link.url}", "aff" in lower)
            assertFalse("Unexpected utm param in ${link.url}", "utm_" in lower)
            assertTrue("Should use https: ${link.url}", lower.startsWith("https://"))
            assertFalse("Raw ampersand space should be encoded: ${link.url}", " & " in link.url)
        }
    }

    @Test
    fun blankSearchPhraseReturnsEmptyList() {
        assertTrue(buildShoppingLinks("   ", "IN").isEmpty())
    }
}
