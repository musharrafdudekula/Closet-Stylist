package com.example.data

import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Locale

data class ShoppingLink(
    val label: String,
    val url: String,
)

/**
 * Resolves the country ISO code for shopping links with strict priority:
 * 1) Country of the city shown in the weather card
 * 2) SIM country (TelephonyManager.simCountryIso)
 * 3) Network country (TelephonyManager.networkCountryIso)
 * 4) Device locale country
 */
fun resolveShoppingCountryCode(
    weatherCityCountry: String?,
    simCountry: String?,
    networkCountry: String?,
    localeCountry: String?,
): String {
    val candidates = listOf(weatherCityCountry, simCountry, networkCountry, localeCountry)
    for (raw in candidates) {
        val normalized = normalizeCountryToIso(raw)
        if (normalized.isNotBlank()) return normalized
    }
    return Locale.getDefault().country.uppercase(Locale.US)
}

internal fun normalizeCountryToIso(raw: String?): String {
    val trimmed = raw?.trim().orEmpty()
    if (trimmed.isEmpty()) return ""
    val lower = trimmed.lowercase(Locale.US)
    if (trimmed.length == 2 && trimmed.all { it.isLetter() }) {
        return trimmed.uppercase(Locale.US)
    }
    return when {
        lower == "india" || lower == "bharat" -> "IN"
        lower == "united states" || lower == "united states of america" || lower == "usa" -> "US"
        lower == "united kingdom" || lower == "uk" || lower == "great britain" -> "GB"
        lower == "canada" -> "CA"
        lower == "australia" -> "AU"
        lower == "new zealand" -> "NZ"
        lower == "singapore" -> "SG"
        lower == "malaysia" -> "MY"
        lower == "united arab emirates" || lower == "uae" -> "AE"
        lower == "germany" -> "DE"
        lower == "france" -> "FR"
        lower == "japan" -> "JP"
        else -> ""
    }
}

/**
 * Builds direct, URL-encoded browser search links for a suggested new buy.
 * Strictly zero affiliate parameters.
 * - India ("IN"): Myntra, Amazon.in, Google Shopping
 * - Elsewhere: Amazon, Google Shopping
 */
fun buildShoppingLinks(searchPhrase: String, countryCode: String): List<ShoppingLink> {
    val cleaned = cleanSearchPhrase(searchPhrase)
    if (cleaned.isEmpty()) return emptyList()

    val queryEncoded = URLEncoder.encode(cleaned, StandardCharsets.UTF_8.name())
    val pathEncoded = URLEncoder.encode(cleaned, StandardCharsets.UTF_8.name()).replace("+", "%20")
    val isIndia = normalizeCountryToIso(countryCode) == "IN"

    return if (isIndia) {
        listOf(
            ShoppingLink(
                label = "Myntra",
                url = "https://www.myntra.com/$pathEncoded",
            ),
            ShoppingLink(
                label = "Amazon.in",
                url = "https://www.amazon.in/s?k=$queryEncoded",
            ),
            ShoppingLink(
                label = "Google Shopping",
                url = "https://www.google.com/search?tbm=shop&q=$queryEncoded",
            ),
        )
    } else {
        listOf(
            ShoppingLink(
                label = "Amazon",
                url = "https://www.amazon.com/s?k=$queryEncoded",
            ),
            ShoppingLink(
                label = "Google Shopping",
                url = "https://www.google.com/search?tbm=shop&q=$queryEncoded",
            ),
        )
    }
}

private fun cleanSearchPhrase(raw: String): String =
    raw.trim()
        .replace(Regex("https?://\\S+", RegexOption.IGNORE_CASE), "")
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(60)
