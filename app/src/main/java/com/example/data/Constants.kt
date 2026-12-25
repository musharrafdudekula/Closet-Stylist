package com.example.data

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BusinessCenter
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Handshake
import androidx.compose.material.icons.rounded.LocalBar
import androidx.compose.material.icons.rounded.LocalFlorist
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.Watch
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import java.util.Calendar
import java.util.Locale

const val MASCOT_NAME = "Momo"

val CATEGORIES: List<String> = listOf(
    "Top",
    "Bottom",
    "Layer",
    "One-piece / set",
    "Shoes",
    "Accessory",
)

val COLLAGE_ORDER: List<String> = listOf(
    "Top",
    "One-piece / set",
    "Bottom",
    "Layer",
    "Shoes",
    "Accessory",
)

val MAIN_CATEGORIES: Set<String> = setOf("Top", "One-piece / set", "Bottom")

val SUBTYPES: List<String> = listOf(
    "shirt", "t-shirt", "polo", "kurta", "hoodie", "sweater", "jacket",
    "jeans", "trousers", "joggers", "shorts", "dress", "saree",
    "sneakers", "sandals", "formal shoes",
    "eyewear", "sunglasses", "watch", "chain", "bracelet", "ring",
    "cap", "hat", "bag", "backpack", "belt", "scarf", "other",
)

val PATTERNS: List<String> = listOf(
    "solid", "checked", "striped", "printed", "denim wash", "other",
)

val HAT_SUBTYPES: Set<String> = setOf("hat", "cap", "beanie")
val EYEWEAR_SUBTYPES: Set<String> = setOf("eyewear", "sunglasses", "glasses", "spectacles")
val BAG_SUBTYPES: Set<String> = setOf("bag", "backpack", "tote", "purse", "clutch")
val JEWELRY_FALLBACK_SUBTYPES: Set<String> = setOf("watch", "chain", "necklace", "bracelet", "ring", "earrings", "jewellery", "jewelry")

enum class WardrobeCategoryTab(val label: String, val categoryValue: String?) {
    ALL("All", null),
    TOPS("Tops", "Top"),
    BOTTOMS("Bottoms", "Bottom"),
    LAYERS("Layers", "Layer"),
    SETS("Sets", "One-piece / set"),
    SHOES("Shoes", "Shoes"),
    ACCESSORIES("Accessories", "Accessory"),
}

enum class WardrobeAccessorySubFilter(val label: String) {
    ALL("All"),
    HATS("Hats"),
    EYEWEAR("Eyewear"),
    BAGS("Bags"),
    OTHER("Other"),
}

enum class WardrobeWearFilter(val label: String) {
    ALL("All"),
    WORN("Worn"),
    UNWORN("Unworn"),
}

enum class WardrobeFilterChip(val label: String) {
    ALL("All"),
    TOPS("Tops"),
    BOTTOMS("Bottoms"),
    LAYERS("Layers"),
    SETS("Sets"),
    FOOTWEAR("Footwear"),
    ACCESSORIES("Accessories"),
    HATS("Hats"),
    EYEWEAR("Eyewear"),
    BAGS("Bags"),
}

fun itemMatchesCategoryTab(item: ClothingItem, tab: WardrobeCategoryTab): Boolean =
    tab.categoryValue == null || item.category == tab.categoryValue

fun itemMatchesAccessorySubFilter(item: ClothingItem, subFilter: WardrobeAccessorySubFilter): Boolean {
    if (subFilter == WardrobeAccessorySubFilter.ALL) return true
    if (item.category != "Accessory") return false
    val sub = item.subtype.trim().lowercase(Locale.US)
    val name = item.name.trim().lowercase(Locale.US)
    val isHat = sub in HAT_SUBTYPES || "hat" in name || "cap" in name || "beanie" in name
    val isEyewear = sub in EYEWEAR_SUBTYPES || "glass" in name || "shade" in name || "eyewear" in name
    val isBag = sub in BAG_SUBTYPES || "bag" in name || "backpack" in name || "tote" in name
    return when (subFilter) {
        WardrobeAccessorySubFilter.ALL -> true
        WardrobeAccessorySubFilter.HATS -> isHat
        WardrobeAccessorySubFilter.EYEWEAR -> isEyewear
        WardrobeAccessorySubFilter.BAGS -> isBag
        WardrobeAccessorySubFilter.OTHER -> !isHat && !isEyewear && !isBag
    }
}

fun itemMatchesWearFilter(item: ClothingItem, wearFilter: WardrobeWearFilter): Boolean {
    val count = maxOf(item.wornCount, item.allPhotoIds.size)
    return when (wearFilter) {
        WardrobeWearFilter.ALL -> true
        WardrobeWearFilter.WORN -> count > 0
        WardrobeWearFilter.UNWORN -> count == 0
    }
}

fun itemMatchesFilterChip(item: ClothingItem, chip: WardrobeFilterChip): Boolean {
    val sub = item.subtype.trim().lowercase(Locale.US)
    val name = item.name.trim().lowercase(Locale.US)
    fun isHat() = sub in HAT_SUBTYPES || (item.category == "Accessory" && ("hat" in name || "cap" in name || "beanie" in name))
    fun isEyewear() = sub in EYEWEAR_SUBTYPES || (item.category == "Accessory" && ("glass" in name || "shade" in name || "eyewear" in name))
    fun isBag() = sub in BAG_SUBTYPES || (item.category == "Accessory" && ("bag" in name || "backpack" in name || "tote" in name))
    return when (chip) {
        WardrobeFilterChip.ALL -> true
        WardrobeFilterChip.TOPS -> item.category == "Top"
        WardrobeFilterChip.BOTTOMS -> item.category == "Bottom"
        WardrobeFilterChip.LAYERS -> item.category == "Layer"
        WardrobeFilterChip.SETS -> item.category == "One-piece / set"
        WardrobeFilterChip.FOOTWEAR -> item.category == "Shoes"
        WardrobeFilterChip.HATS -> isHat()
        WardrobeFilterChip.EYEWEAR -> isEyewear()
        WardrobeFilterChip.BAGS -> isBag()
        WardrobeFilterChip.ACCESSORIES -> item.category == "Accessory" && !isHat() && !isEyewear() && !isBag()
    }
}

fun isLightGarment(lightness: Float): Boolean = lightness > 0.78f
// QA-31: was 0.18. Black and charcoal cutouts measured around 0.2–0.3 and still sank into dark tiles.
fun isDarkGarment(lightness: Float): Boolean = lightness < 0.32f

data class OccasionOption(
    val label: String,
    val icon: ImageVector,
)

val OCCASIONS: List<OccasionOption> = listOf(
    OccasionOption("Office", Icons.Rounded.BusinessCenter),
    OccasionOption("Casual day out", Icons.Rounded.Coffee),
    OccasionOption("Date night", Icons.Rounded.LocalBar),
    OccasionOption("Party", Icons.Rounded.Celebration),
    OccasionOption("Wedding / festive", Icons.Rounded.Diamond),
    OccasionOption("Family function", Icons.Rounded.Groups),
    OccasionOption("Interview", Icons.Rounded.Handshake),
    OccasionOption("Travel", Icons.Rounded.Flight),
    OccasionOption("Gym", Icons.Rounded.FitnessCenter),
)

val OCCASION_LABELS: List<String> = OCCASIONS.map { it.label }

data class WeatherOption(
    val label: String,
    val icon: ImageVector,
)

val WEATHERS: List<WeatherOption> = listOf(
    WeatherOption("Hot & humid", Icons.Rounded.LocalFireDepartment),
    WeatherOption("Warm", Icons.Rounded.WbSunny),
    WeatherOption("Mild", Icons.Rounded.WbCloudy),
    WeatherOption("Cool", Icons.Rounded.Cloud),
    WeatherOption("Rainy", Icons.Rounded.WaterDrop),
)

val WEATHER_LABELS: List<String> = WEATHERS.map { it.label }

val LOADING_MESSAGES: List<String> = listOf(
    "Checking your colours…",
    "Matching the occasion…",
    "Finding your best pieces…",
    "Balancing the fits…",
)

val BOOP_LINES: List<String> = listOf(
    "Mrrp!",
    "That tickles.",
    "I'm on it, promise.",
    "Nice scarf, right?",
    "Purr.",
)

data class SampleItemSeed(
    val name: String,
    val category: String,
    val colour: String,
    val tags: List<String>,
)

val SAMPLE_WARDROBE: List<SampleItemSeed> = listOf(
    SampleItemSeed("White oxford shirt", "Top", "White", listOf("smart casual", "solid", "cotton", "regular fit")),
    SampleItemSeed("Light blue linen shirt", "Top", "Light blue", listOf("smart casual", "solid", "linen", "relaxed fit")),
    SampleItemSeed("Black crew-neck tee", "Top", "Black", listOf("casual", "solid", "cotton", "regular fit")),
    SampleItemSeed("Maroon cotton kurta", "One-piece / set", "Maroon", listOf("festive", "solid", "cotton", "straight fit")),
    SampleItemSeed("Dark indigo jeans", "Bottom", "Dark indigo", listOf("casual", "solid", "denim", "slim fit")),
    SampleItemSeed("Navy slim chinos", "Bottom", "Navy", listOf("smart casual", "solid", "cotton twill", "slim fit")),
    SampleItemSeed("Beige linen trousers", "Bottom", "Beige", listOf("smart casual", "solid", "linen", "relaxed fit")),
    SampleItemSeed("Light denim jacket", "Layer", "Light blue", listOf("casual", "solid", "denim", "regular fit")),
    SampleItemSeed("White sneakers", "Shoes", "White", listOf("casual", "solid", "leather", "low-top")),
    SampleItemSeed("Brown loafers", "Shoes", "Brown", listOf("smart", "solid", "leather", "slip-on")),
    SampleItemSeed("Tan leather belt", "Accessory", "Tan", listOf("smart casual", "solid", "leather")),
    SampleItemSeed("Steel strap watch", "Accessory", "Steel", listOf("smart", "metal", "classic")),
)

// Exact ordered swatch map from §9
private val SWATCH_ENTRIES: List<Pair<String, Long>> = listOf(
    "light blue" to 0xFFA9C7E8,
    "sky" to 0xFFA9C7E8,
    "indigo" to 0xFF27325C,
    "navy" to 0xFF1E2A4A,
    "denim" to 0xFF5B7BA6,
    "cobalt" to 0xFF2340D6,
    "blue" to 0xFF3B63C4,
    "teal" to 0xFF1F7A7A,
    "turquoise" to 0xFF3BB8B0,
    "off-white" to 0xFFF1EDE4,
    "off white" to 0xFFF1EDE4,
    "ivory" to 0xFFF3EEDD,
    "cream" to 0xFFF1E8D2,
    "white" to 0xFFFAFAF7,
    "charcoal" to 0xFF3A3D42,
    "black" to 0xFF17181B,
    "steel" to 0xFFA9AEB5,
    "silver" to 0xFFBFC3C8,
    "grey" to 0xFF8C9097,
    "gray" to 0xFF8C9097,
    "maroon" to 0xFF6E1F2B,
    "burgundy" to 0xFF6B1A2C,
    "wine" to 0xFF6B1A2C,
    "coral" to 0xFFFF6A4D,
    "rust" to 0xFFA8492B,
    "red" to 0xFFC5302F,
    "pink" to 0xFFEFA3B4,
    "peach" to 0xFFF6BFA0,
    "orange" to 0xFFE9822F,
    "mustard" to 0xFFD1A12C,
    "gold" to 0xFFC9A24A,
    "yellow" to 0xFFEDCB4A,
    "beige" to 0xFFDCCDB2,
    "khaki" to 0xFFB8A77E,
    "tan" to 0xFFB98A5E,
    "camel" to 0xFFBE9462,
    "brown" to 0xFF6B4630,
    "olive" to 0xFF6D7242,
    "sage" to 0xFFA9B79A,
    "mint" to 0xFFB5DFC8,
    "green" to 0xFF3F7D4E,
    "lavender" to 0xFFBCAEE0,
    "lilac" to 0xFFC4B2E0,
    "purple" to 0xFF6A459C,
    "violet" to 0xFF6A459C,
)

fun swatchFor(text: String): Color {
    val normalized = text.lowercase(Locale.US)
    val match = SWATCH_ENTRIES.firstOrNull { (key, _) -> normalized.contains(key) }
    return Color(match?.second ?: 0xFFB9B4AA)
}

data class AvatarPreset(
    val index: Int,
    val label: String,
    val icon: ImageVector,
    val startColor: Color,
    val endColor: Color,
)

// 12 avatar presets matching hues from §6.4
val AVATAR_PRESETS: List<AvatarPreset> = listOf(
    AvatarPreset(0, "Red shirt", Icons.Rounded.Checkroom, Color(0xFFF37A89), Color(0xFFB51B3A)),
    AvatarPreset(1, "Orange crown", Icons.Rounded.WorkspacePremium, Color(0xFFF5A45C), Color(0xFFC24C12)),
    AvatarPreset(2, "Gold star", Icons.Rounded.Star, Color(0xFFE7C552), Color(0xFF9C7611)),
    AvatarPreset(3, "Green flower", Icons.Rounded.LocalFlorist, Color(0xFF6FD08E), Color(0xFF1F7D56)),
    AvatarPreset(4, "Teal glasses", Icons.Rounded.Visibility, Color(0xFF53CFCF), Color(0xFF15768C)),
    AvatarPreset(5, "Sky gem", Icons.Rounded.Diamond, Color(0xFF68B6F3), Color(0xFF1B5BB5)),
    AvatarPreset(6, "Blue watch", Icons.Rounded.Watch, Color(0xFF839AF6), Color(0xFF3E35B8)),
    AvatarPreset(7, "Violet sparkles", Icons.Rounded.AutoAwesome, Color(0xFFB58BF5), Color(0xFF7129A6)),
    AvatarPreset(8, "Pink heart", Icons.Rounded.Favorite, Color(0xFFF282C6), Color(0xFFA82067)),
    AvatarPreset(9, "Rose scissors", Icons.Rounded.ContentCut, Color(0xFFF47F9F), Color(0xFFB31A41)),
    AvatarPreset(10, "Lime footprints", Icons.AutoMirrored.Rounded.DirectionsWalk, Color(0xFFA5D767), Color(0xFF3E8521)),
    AvatarPreset(11, "Amber palette", Icons.Rounded.Palette, Color(0xFFF4B75B), Color(0xFFB35F17)),
)

fun avatarPresetFor(index: Int): AvatarPreset =
    AVATAR_PRESETS.getOrElse(index) { AVATAR_PRESETS.first() }

fun outfitKey(ids: List<String>): String =
    ids.distinct().sorted().joinToString("|")

fun greetingForNow(nickname: String): String {
    val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
    val base = when {
        hour < 12 -> "Good morning"
        hour < 17 -> "Good afternoon"
        else -> "Good evening"
    }
    return if (nickname.isNotBlank()) "$base, $nickname" else base
}

fun cleanNickname(raw: String): String {
    val cleaned = raw
        .map { if (it.isISOControl()) ' ' else it }
        .joinToString("")
        .replace(Regex("\\s+"), " ")
        .trim()
    return cleaned.take(30).trim()
}

fun cleanItemName(raw: String, fallback: String = ""): String {
    val words = raw.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.take(5)
    val joined = words.joinToString(" ").take(60).trim()
    return joined.ifBlank { fallback }
}

fun cleanTags(raw: List<String>, maxCount: Int = 8): List<String> =
    raw.map { it.trim().lowercase(Locale.US) }
        .filter { it.isNotBlank() }
        .distinct()
        .take(maxCount)

fun cleanTagsFromCsv(csv: String, maxCount: Int = 8): List<String> =
    cleanTags(csv.split(","), maxCount)

fun categoryCountLabel(count: Int): String = if (count == 1) "1 piece" else "$count pieces"
