package com.example.data

import java.util.Locale

data class CategoryStat(
    val category: String,
    val count: Int,
    val fraction: Float,
) {
    val percentage: Int
        get() = (fraction * 100f).toInt()
}

data class ColourStat(
    val label: String,
    val count: Int,
    val fraction: Float,
    val isOtherBucket: Boolean = false,
) {
    val percentage: Int
        get() = (fraction * 100f).toInt()
}

data class MostWornStat(
    val itemId: String,
    val name: String,
    val category: String,
    val colour: String,
    val wornCount: Int,
    val fractionOfMax: Float,
)

data class WardrobeAnalytics(
    val totalItems: Int,
    val totalLooks: Int,
    val totalWears: Int,
    val distinctColours: Int,
    val categories: List<CategoryStat>,
    val colours: List<ColourStat>,
    val mostWorn: List<MostWornStat>,
) {
    val topCategory: CategoryStat?
        get() = categories.firstOrNull { it.count > 0 }

    val topColour: ColourStat?
        get() = colours.firstOrNull { !it.isOtherBucket && it.label != UNSPECIFIED_COLOUR_LABEL }
            ?: colours.firstOrNull()
}

internal const val UNSPECIFIED_COLOUR_LABEL = "Unspecified"
private const val MAX_NAMED_COLOURS = 6
private const val MAX_MOST_WORN = 5

/**
 * Computes wardrobe breakdown statistics for category, color, and most worn charts.
 * Pure Kotlin helper with no Android/Compose dependencies for fast JVM testing.
 */
fun computeWardrobeAnalytics(
    items: List<ClothingItem>,
    looksCount: Int,
): WardrobeAnalytics {
    val totalItems = items.size
    val totalWears = items.sumOf { it.wornCount.coerceAtLeast(0) }

    // 1. Category breakdown (include all known categories plus any unexpected custom ones)
    val categoryCounts = LinkedHashMap<String, Int>()
    for (cat in CATEGORIES) {
        categoryCounts[cat] = 0
    }
    for (item in items) {
        val key = item.category.trim().ifEmpty { "Other" }
        categoryCounts[key] = (categoryCounts[key] ?: 0) + 1
    }
    val categoryStats = categoryCounts.entries
        .map { (cat, count) ->
            CategoryStat(
                category = cat,
                count = count,
                fraction = if (totalItems > 0) count.toFloat() / totalItems.toFloat() else 0f,
            )
        }
        .sortedWith(compareByDescending<CategoryStat> { it.count }.thenBy { CATEGORIES.indexOf(it.category).takeIf { idx -> idx >= 0 } ?: Int.MAX_VALUE })

    // 2. Color breakdown (case-insensitive normalized grouping, top 6 named + "Other")
    val colourGroups = LinkedHashMap<String, MutableList<ClothingItem>>()
    for (item in items) {
        val raw = item.colour.trim()
        val normalizedKey = if (raw.isEmpty()) UNSPECIFIED_COLOUR_LABEL.lowercase(Locale.US) else raw.lowercase(Locale.US)
        colourGroups.getOrPut(normalizedKey) { mutableListOf() }.add(item)
    }
    val sortedColours = colourGroups.entries
        .map { (key, list) ->
            val display = if (key == UNSPECIFIED_COLOUR_LABEL.lowercase(Locale.US)) {
                UNSPECIFIED_COLOUR_LABEL
            } else {
                list.first().colour.trim().replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString()
                }
            }
            Triple(key, display, list.size)
        }
        .sortedWith(compareByDescending<Triple<String, String, Int>> { it.third }.thenBy { it.second })

    val distinctNamedColours = sortedColours.count { it.first != UNSPECIFIED_COLOUR_LABEL.lowercase(Locale.US) }

    val colourStats = if (sortedColours.size <= MAX_NAMED_COLOURS) {
        sortedColours.map { (_, display, count) ->
            ColourStat(
                label = display,
                count = count,
                fraction = if (totalItems > 0) count.toFloat() / totalItems.toFloat() else 0f,
            )
        }
    } else {
        val top = sortedColours.take(MAX_NAMED_COLOURS)
        val otherCount = sortedColours.drop(MAX_NAMED_COLOURS).sumOf { it.third }
        buildList {
            for ((_, display, count) in top) {
                add(
                    ColourStat(
                        label = display,
                        count = count,
                        fraction = if (totalItems > 0) count.toFloat() / totalItems.toFloat() else 0f,
                    ),
                )
            }
            if (otherCount > 0) {
                add(
                    ColourStat(
                        label = "Other",
                        count = otherCount,
                        fraction = if (totalItems > 0) otherCount.toFloat() / totalItems.toFloat() else 0f,
                        isOtherBucket = true,
                    ),
                )
            }
        }
    }

    // 3. Most worn items (wornCount > 0, top 5)
    val wornItems = items
        .filter { it.wornCount > 0 }
        .sortedWith(compareByDescending<ClothingItem> { it.wornCount }.thenBy { it.name.lowercase(Locale.US) })
        .take(MAX_MOST_WORN)
    val maxWorn = (wornItems.maxOfOrNull { it.wornCount } ?: 1).coerceAtLeast(1)
    val mostWornStats = wornItems.map { item ->
        MostWornStat(
            itemId = item.id,
            name = item.name.ifBlank { "Untitled piece" },
            category = item.category,
            colour = item.colour,
            wornCount = item.wornCount,
            fractionOfMax = item.wornCount.toFloat() / maxWorn.toFloat(),
        )
    }

    return WardrobeAnalytics(
        totalItems = totalItems,
        totalLooks = looksCount,
        totalWears = totalWears,
        distinctColours = distinctNamedColours,
        categories = categoryStats,
        colours = colourStats,
        mostWorn = mostWornStats,
    )
}
