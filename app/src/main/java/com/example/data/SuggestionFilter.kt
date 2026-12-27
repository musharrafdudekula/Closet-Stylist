package com.example.data

import java.util.Locale

/**
 * Pure-Kotlin deduplication and wardrobe-collision filter for AI outfit suggestions
 * ("One piece worth adding" and "New buys to consider").
 *
 * Enforced in code after Gemini replies so suggestions never repeat each other,
 * contradict what the user already owns, or duplicate items already in the shown outfit.
 */
object SuggestionFilter {

    data class NormalizedDescriptor(
        val rawText: String,
        val normalizedCore: String,
        val itemType: String?,
        val colourFamily: String?,
        val category: String?,
    )

    private val FILLER_WORDS = setOf(
        "a", "an", "the", "of", "for", "with", "and", "in", "on", "to", "by",
        "classic", "minimal", "minimalist", "tailored", "relaxed", "slim", "fit", "fitted",
        "versatile", "essential", "sleek", "casual", "formal", "smart", "basic", "everyday",
        "modern", "structured", "simple", "lightweight", "heavyweight", "cozy", "soft", "crisp",
        "timeless", "chic", "stylish", "elevated", "clean", "sharp", "polished", "regular",
        "oversized", "cropped", "long", "short", "sleeveless", "single", "double", "breasted",
        "button", "down", "up", "neck", "v", "crew", "round", "high", "low", "mid", "rise",
        "waist", "waisted", "straight", "wide", "leg", "tapered", "pleated", "flat", "front",
        "oxford", "poplin", "twill", "chino", "linen", "cotton", "wool", "merino", "cashmere",
        "silk", "satin", "leather", "faux", "suede", "knit", "knitted", "woven", "ribbed",
        "textured", "printed", "solid", "plain", "pair", "new", "piece", "item", "style",
        "summer", "winter", "spring", "autumn", "fall", "monsoon", "warm", "cool", "breathable",
    )

    private val COLOUR_TO_FAMILY: Map<String, String> = mapOf(
        // Blues
        "blue" to "blue", "navy" to "blue", "cobalt" to "blue", "indigo" to "blue",
        "denim" to "blue", "sky" to "blue", "azure" to "blue", "royal" to "blue",
        "cerulean" to "blue", "slate" to "blue", "steel" to "blue", "periwinkle" to "blue",
        "chambray" to "blue", "aqua" to "blue", "cyan" to "blue", "turquoise" to "blue",
        "teal" to "blue",
        // Whites & off-whites
        "white" to "white", "cream" to "white", "ivory" to "white", "ecru" to "white",
        "offwhite" to "white", "bone" to "white", "chalk" to "white", "snow" to "white",
        "pearl" to "white", "eggshell" to "white",
        // Blacks
        "black" to "black", "jet" to "black", "onyx" to "black", "obsidian" to "black",
        "ebony" to "black", "noir" to "black",
        // Greys
        "grey" to "grey", "gray" to "grey", "charcoal" to "grey", "ash" to "grey",
        "graphite" to "grey", "heather" to "grey", "silver" to "grey", "pewter" to "grey",
        "stone" to "grey", "smoke" to "grey",
        // Reds & burgundies
        "red" to "red", "burgundy" to "red", "maroon" to "red", "wine" to "red",
        "crimson" to "red", "scarlet" to "red", "ruby" to "red", "oxblood" to "red",
        "berry" to "red", "cherry" to "red", "garnet" to "red", "brick" to "red",
        "merlot" to "red", "rust" to "red",
        // Greens
        "green" to "green", "olive" to "green", "sage" to "green", "mint" to "green",
        "emerald" to "green", "forest" to "green", "hunter" to "green", "moss" to "green",
        "pine" to "green", "jade" to "green", "lime" to "green", "pistachio" to "green",
        "khaki" to "green",
        // Beiges / tans / neutrals
        "beige" to "beige", "tan" to "beige", "camel" to "beige", "sand" to "beige",
        "taupe" to "beige", "oatmeal" to "beige", "nude" to "beige", "champagne" to "beige",
        "fawn" to "beige", "buff" to "beige", "biscuit" to "beige", "wheat" to "beige",
        // Browns
        "brown" to "brown", "chocolate" to "brown", "espresso" to "brown", "cognac" to "brown",
        "chestnut" to "brown", "mahogany" to "brown", "walnut" to "brown", "mocha" to "brown",
        "coffee" to "brown", "umber" to "brown", "sienna" to "brown", "cocoa" to "brown",
        "caramel" to "brown", "toffee" to "brown", "bronze" to "brown",
        // Yellows & golds
        "yellow" to "yellow", "mustard" to "yellow", "gold" to "yellow", "golden" to "yellow",
        "amber" to "yellow", "ochre" to "yellow", "lemon" to "yellow", "butter" to "yellow",
        "marigold" to "yellow", "saffron" to "yellow", "canary" to "yellow",
        // Oranges
        "orange" to "orange", "terracotta" to "orange", "tangerine" to "orange",
        "peach" to "orange", "apricot" to "orange", "coral" to "orange", "copper" to "orange",
        "burnt" to "orange",
        // Pinks
        "pink" to "pink", "blush" to "pink", "rose" to "pink", "dusty" to "pink",
        "magenta" to "pink", "fuchsia" to "pink", "salmon" to "pink", "mauve" to "pink",
        // Purples
        "purple" to "purple", "lavender" to "purple", "lilac" to "purple", "plum" to "purple",
        "violet" to "purple", "indigo" to "purple", "eggplant" to "purple", "aubergine" to "purple",
        "amethyst" to "purple",
    )

    // Ordered so specific/multi-word phrases match before generic single words.
    private val ITEM_TYPE_KEYWORDS: List<Pair<String, Pair<String, String>>> = listOf(
        // Multi-word aliases -> (canonicalType, category)
        "t shirt" to ("tshirt" to "Top"),
        "tshirt" to ("tshirt" to "Top"),
        "tee shirt" to ("tshirt" to "Top"),
        "polo shirt" to ("polo" to "Top"),
        "tank top" to ("tank" to "Top"),
        "crop top" to ("crop_top" to "Top"),
        "sports bra" to ("sports_bra" to "Top"),
        "dress shirt" to ("shirt" to "Top"),
        "casual shirt" to ("shirt" to "Top"),
        "formal shirt" to ("shirt" to "Top"),
        "button down" to ("shirt" to "Top"),
        "sport coat" to ("blazer" to "Layer"),
        "sports jacket" to ("blazer" to "Layer"),
        "suit jacket" to ("blazer" to "Layer"),
        "trench coat" to ("coat" to "Layer"),
        "overcoat" to ("coat" to "Layer"),
        "peacoat" to ("coat" to "Layer"),
        "denim jacket" to ("jacket" to "Layer"),
        "bomber jacket" to ("jacket" to "Layer"),
        "leather jacket" to ("jacket" to "Layer"),
        "chelsea boots" to ("boots" to "Shoes"),
        "ankle boots" to ("boots" to "Shoes"),
        "running shoes" to ("sneakers" to "Shoes"),
        "tote bag" to ("bag" to "Accessories"),
        "crossbody bag" to ("bag" to "Accessories"),
        "shoulder bag" to ("bag" to "Accessories"),
        "sling bag" to ("bag" to "Accessories"),
        "bucket hat" to ("hat" to "Accessories"),
        "baseball cap" to ("cap" to "Accessories"),
        "bow tie" to ("tie" to "Accessories"),
        "pocket square" to ("pocket_square" to "Accessories"),
        "maxi dress" to ("dress" to "One-piece / set"),
        "midi dress" to ("dress" to "One-piece / set"),
        "mini dress" to ("dress" to "One-piece / set"),
        "co ord" to ("set" to "One-piece / set"),
        "coord" to ("set" to "One-piece / set"),
        // Single words -> (canonicalType, category)
        "blazer" to ("blazer" to "Layer"),
        "jacket" to ("jacket" to "Layer"),
        "coat" to ("coat" to "Layer"),
        "trench" to ("coat" to "Layer"),
        "shacket" to ("jacket" to "Layer"),
        "cardigan" to ("cardigan" to "Layer"),
        "sweater" to ("sweater" to "Layer"),
        "jumper" to ("sweater" to "Layer"),
        "pullover" to ("sweater" to "Layer"),
        "hoodie" to ("hoodie" to "Layer"),
        "sweatshirt" to ("sweatshirt" to "Layer"),
        "gilet" to ("vest" to "Layer"),
        "vest" to ("vest" to "Layer"),
        "waistcoat" to ("vest" to "Layer"),
        "nehru" to ("vest" to "Layer"),
        "bomber" to ("jacket" to "Layer"),
        "windbreaker" to ("jacket" to "Layer"),
        "parka" to ("coat" to "Layer"),
        "shirt" to ("shirt" to "Top"),
        "shirts" to ("shirt" to "Top"),
        "tee" to ("tshirt" to "Top"),
        "tees" to ("tshirt" to "Top"),
        "polo" to ("polo" to "Top"),
        "blouse" to ("blouse" to "Top"),
        "tunic" to ("tunic" to "Top"),
        "kurta" to ("kurta" to "Top"),
        "kurti" to ("kurta" to "Top"),
        "camisole" to ("tank" to "Top"),
        "cami" to ("tank" to "Top"),
        "tank" to ("tank" to "Top"),
        "henley" to ("tshirt" to "Top"),
        "top" to ("top" to "Top"),
        "jeans" to ("jeans" to "Bottom"),
        "jean" to ("jeans" to "Bottom"),
        "chinos" to ("chinos" to "Bottom"),
        "chino" to ("chinos" to "Bottom"),
        "trousers" to ("trousers" to "Bottom"),
        "trouser" to ("trousers" to "Bottom"),
        "pants" to ("trousers" to "Bottom"),
        "pant" to ("trousers" to "Bottom"),
        "slacks" to ("trousers" to "Bottom"),
        "joggers" to ("joggers" to "Bottom"),
        "jogger" to ("joggers" to "Bottom"),
        "leggings" to ("leggings" to "Bottom"),
        "shorts" to ("shorts" to "Bottom"),
        "skirt" to ("skirt" to "Bottom"),
        "palazzo" to ("trousers" to "Bottom"),
        "culottes" to ("trousers" to "Bottom"),
        "dhoti" to ("trousers" to "Bottom"),
        "dress" to ("dress" to "One-piece / set"),
        "gown" to ("dress" to "One-piece / set"),
        "jumpsuit" to ("jumpsuit" to "One-piece / set"),
        "romper" to ("romper" to "One-piece / set"),
        "saree" to ("saree" to "One-piece / set"),
        "sari" to ("saree" to "One-piece / set"),
        "lehenga" to ("lehenga" to "One-piece / set"),
        "anarkali" to ("dress" to "One-piece / set"),
        "sherwani" to ("sherwani" to "One-piece / set"),
        "suit" to ("suit" to "One-piece / set"),
        "sneakers" to ("sneakers" to "Shoes"),
        "sneaker" to ("sneakers" to "Shoes"),
        "trainers" to ("sneakers" to "Shoes"),
        "loafers" to ("loafers" to "Shoes"),
        "loafer" to ("loafers" to "Shoes"),
        "oxfords" to ("oxfords" to "Shoes"),
        "derbies" to ("derbies" to "Shoes"),
        "derby" to ("derbies" to "Shoes"),
        "brogues" to ("brogues" to "Shoes"),
        "brogue" to ("brogues" to "Shoes"),
        "boots" to ("boots" to "Shoes"),
        "boot" to ("boots" to "Shoes"),
        "heels" to ("heels" to "Shoes"),
        "heel" to ("heels" to "Shoes"),
        "pumps" to ("heels" to "Shoes"),
        "flats" to ("flats" to "Shoes"),
        "ballet" to ("flats" to "Shoes"),
        "mules" to ("mules" to "Shoes"),
        "mule" to ("mules" to "Shoes"),
        "sandals" to ("sandals" to "Shoes"),
        "sandal" to ("sandals" to "Shoes"),
        "kolhapuri" to ("sandals" to "Shoes"),
        "juttis" to ("flats" to "Shoes"),
        "jutti" to ("flats" to "Shoes"),
        "mojari" to ("flats" to "Shoes"),
        "slides" to ("sandals" to "Shoes"),
        "slippers" to ("sandals" to "Shoes"),
        "espadrilles" to ("flats" to "Shoes"),
        "shoes" to ("shoes" to "Shoes"),
        "shoe" to ("shoes" to "Shoes"),
        "footwear" to ("shoes" to "Shoes"),
        "belt" to ("belt" to "Accessories"),
        "belts" to ("belt" to "Accessories"),
        "watch" to ("watch" to "Accessories"),
        "watches" to ("watch" to "Accessories"),
        "bag" to ("bag" to "Accessories"),
        "tote" to ("bag" to "Accessories"),
        "purse" to ("bag" to "Accessories"),
        "handbag" to ("bag" to "Accessories"),
        "clutch" to ("bag" to "Accessories"),
        "backpack" to ("bag" to "Accessories"),
        "satchel" to ("bag" to "Accessories"),
        "scarf" to ("scarf" to "Accessories"),
        "stole" to ("scarf" to "Accessories"),
        "shawl" to ("scarf" to "Accessories"),
        "dupatta" to ("scarf" to "Accessories"),
        "sunglasses" to ("sunglasses" to "Accessories"),
        "shades" to ("sunglasses" to "Accessories"),
        "glasses" to ("sunglasses" to "Accessories"),
        "cap" to ("cap" to "Accessories"),
        "hat" to ("hat" to "Accessories"),
        "beanie" to ("hat" to "Accessories"),
        "tie" to ("tie" to "Accessories"),
        "necklace" to ("necklace" to "Accessories"),
        "chain" to ("necklace" to "Accessories"),
        "pendant" to ("necklace" to "Accessories"),
        "earrings" to ("earrings" to "Accessories"),
        "earring" to ("earrings" to "Accessories"),
        "jhumkas" to ("earrings" to "Accessories"),
        "bracelet" to ("bracelet" to "Accessories"),
        "bangle" to ("bracelet" to "Accessories"),
        "bangles" to ("bracelet" to "Accessories"),
        "cuff" to ("bracelet" to "Accessories"),
        "ring" to ("ring" to "Accessories"),
        "brooch" to ("brooch" to "Accessories"),
        "anklet" to ("anklet" to "Accessories"),
        "socks" to ("socks" to "Accessories"),
        "wallet" to ("wallet" to "Accessories"),
    )

    fun normalizeColourFamily(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val tokens = tokenize(raw)
        for (token in tokens) {
            COLOUR_TO_FAMILY[token]?.let { return it }
        }
        return null
    }

    fun normalize(name: String, explicitColour: String? = null, explicitCategory: String? = null): NormalizedDescriptor {
        val cleaned = normalizePhrase(name)
        val tokens = tokenize(cleaned)

        var matchedType: String? = null
        var inferredCategory: String? = null
        for ((phrase, meta) in ITEM_TYPE_KEYWORDS) {
            if (phrase.contains(' ')) {
                if (" $cleaned ".contains(" $phrase ")) {
                    matchedType = meta.first
                    inferredCategory = meta.second
                    break
                }
            } else if (tokens.contains(phrase)) {
                matchedType = meta.first
                inferredCategory = meta.second
                break
            }
        }

        val colourFamily = normalizeColourFamily(explicitColour)
            ?: normalizeColourFamily(name)

        val coreTokens = tokens
            .filterNot { it in FILLER_WORDS }
            .map { COLOUR_TO_FAMILY[it] ?: it }
            .distinct()

        return NormalizedDescriptor(
            rawText = name,
            normalizedCore = coreTokens.joinToString(" "),
            itemType = matchedType,
            colourFamily = colourFamily,
            category = explicitCategory?.trim()?.takeIf { it.isNotBlank() } ?: inferredCategory,
        )
    }

    fun descriptorForItem(item: ClothingItem): NormalizedDescriptor {
        val combinedName = listOf(item.name, item.subtype)
            .filter { it.isNotBlank() }
            .joinToString(" ")
        return normalize(
            name = combinedName,
            explicitColour = item.colour.takeIf { it.isNotBlank() },
            explicitCategory = item.category.takeIf { it.isNotBlank() },
        )
    }

    /**
     * Returns true when [candidate] conflicts with an owned item (same category, item type,
     * and colour family — or identical normalized core description).
     */
    fun matchesOwnedItem(candidate: NormalizedDescriptor, owned: NormalizedDescriptor): Boolean {
        if (candidate.normalizedCore.isNotBlank() &&
            candidate.normalizedCore == owned.normalizedCore
        ) {
            return true
        }
        val candType = candidate.itemType ?: return false
        val ownedType = owned.itemType ?: return false
        if (candType != ownedType) return false

        val categoriesCompatible =
            candidate.category.isNullOrBlank() ||
                owned.category.isNullOrBlank() ||
                candidate.category.equals(owned.category, ignoreCase = true)
        if (!categoriesCompatible) return false

        // Same category & item type: match when colour families match (or when colour is unspecified on candidate)
        return when {
            candidate.colourFamily != null && owned.colourFamily != null ->
                candidate.colourFamily == owned.colourFamily
            candidate.colourFamily == null && owned.colourFamily == null -> true
            else -> false
        }
    }

    /**
     * Returns true when [candidate] repeats an already-accepted suggestion
     * (e.g. "Navy Blue Blazer" and "Classic Navy Blue Blazer").
     */
    fun duplicatesSuggestion(candidate: NormalizedDescriptor, existing: NormalizedDescriptor): Boolean {
        if (candidate.normalizedCore.isNotBlank() &&
            candidate.normalizedCore == existing.normalizedCore
        ) {
            return true
        }
        val candType = candidate.itemType
        val existType = existing.itemType
        if (candType != null && existType != null && candType == existType) {
            // Same item type AND same/similar colour family (or either omitted colour)
            if (candidate.colourFamily == existing.colourFamily) return true
            if (candidate.colourFamily == null || existing.colourFamily == null) return true
        }
        return false
    }

    /**
     * Filters the single "One piece worth adding" suggestion for "My wardrobe only" mode.
     * Drops it if it matches any owned wardrobe item or any item already in the shown outfits.
     */
    fun filterWorthAdding(
        worthAdding: WorthAdding?,
        ownedItems: List<ClothingItem>,
        outfitItemIds: Set<String>,
    ): WorthAdding? {
        if (worthAdding == null || worthAdding.name.isBlank() || worthAdding.reason.isBlank()) {
            return null
        }
        val ownedDescriptors = ownedItems.map { descriptorForItem(it) }
        val outfitDescriptors = ownedItems
            .filter { it.id in outfitItemIds }
            .map { descriptorForItem(it) }
        val cand = normalize(worthAdding.name)
        if (outfitDescriptors.any { matchesOwnedItem(cand, it) }) return null
        if (ownedDescriptors.any { matchesOwnedItem(cand, it) }) return null
        return worthAdding
    }

    /**
     * Filters up to [maxCount] "New buys to consider" suggestions.
     * Drops any suggestion that:
     *  - matches an owned wardrobe item (category + item type + colour family),
     *  - matches an item already in the outfits shown on the card,
     *  - repeats another kept suggestion (same item type & colour family or normalized name).
     * Never pads with near-duplicates if fewer remain.
     */
    fun filterNewBuys(
        candidates: List<NewBuySuggestion>,
        ownedItems: List<ClothingItem>,
        outfitItemIds: Set<String>,
        maxCount: Int = 3,
    ): List<NewBuySuggestion> {
        if (candidates.isEmpty() || maxCount <= 0) return emptyList()
        val ownedDescriptors = ownedItems.map { descriptorForItem(it) }
        val outfitDescriptors = ownedItems
            .filter { it.id in outfitItemIds }
            .map { descriptorForItem(it) }

        val kept = mutableListOf<NewBuySuggestion>()
        val keptDescriptors = mutableListOf<NormalizedDescriptor>()

        for (candidate in candidates) {
            if (kept.size >= maxCount) break
            if (candidate.name.isBlank() || candidate.why.isBlank()) continue
            val desc = normalize(candidate.name)
            if (outfitDescriptors.any { matchesOwnedItem(desc, it) }) continue
            if (ownedDescriptors.any { matchesOwnedItem(desc, it) }) continue
            if (keptDescriptors.any { duplicatesSuggestion(desc, it) }) continue
            kept.add(candidate)
            keptDescriptors.add(desc)
        }
        return kept
    }

    private fun normalizePhrase(raw: String): String =
        raw.lowercase(Locale.US)
            .replace("off-white", "offwhite")
            .replace("t-shirt", "t shirt")
            .replace("tee-shirt", "tee shirt")
            .replace("button-down", "button down")
            .replace("co-ord", "co ord")
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun tokenize(raw: String): List<String> =
        normalizePhrase(raw)
            .split(' ')
            .filter { it.isNotBlank() }
}
