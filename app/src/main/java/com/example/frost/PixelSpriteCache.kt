package com.example.frost

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap

/**
 * 4-frame crisp pixel-art character sprite set (14×18 px including 1px dark outline):
 * - frame 0: stride A
 * - frame 1: stride B
 * - frame 2: action A (glide / reach / rake / pour / wave)
 * - frame 3: action B (celebrate / jump / sparkler / spin)
 */
data class CharacterSpriteSet(
    val frames: List<ImageBitmap>,
)

/**
 * Cached crisp pixel-art props (all with 1px dark outline for readability over cool frost).
 * Zero allocations happen inside the Canvas draw loop.
 */
data class PixelPropSprites(
    val giftRed: ImageBitmap,
    val giftGold: ImageBitmap,
    val giftGreen: ImageBitmap,
    val sled: ImageBitmap,
    val snowball: ImageBitmap,
    val lantern: ImageBitmap,
    val eidLantern: ImageBitmap,
    val campfireA: ImageBitmap,
    val campfireB: ImageBitmap,
    val mug: ImageBitmap,
    val note: ImageBitmap,
    val snowman: ImageBitmap,
    val pongalPot: ImageBitmap,
    val sugarcane: ImageBitmap,
    val diyaLitA: ImageBitmap,
    val diyaLitB: ImageBitmap,
    val diyaUnlit: ImageBitmap,
    val wateringCan: ImageBitmap,
    val flowerSmall: ImageBitmap,
    val flowerBloom: ImageBitmap,
    val butterflyA: ImageBitmap,
    val butterflyB: ImageBitmap,
    val iceCreamCart: ImageBitmap,
    val rake: ImageBitmap,
    val leafPile: ImageBitmap,
    val leafOrange: ImageBitmap,
    val leafGold: ImageBitmap,
    val crescentMoon: ImageBitmap,
    val christmasTreeA: ImageBitmap,
    val christmasTreeB: ImageBitmap,
    val sparklerA: ImageBitmap,
    val sparklerB: ImageBitmap,
)

/**
 * Generates and caches crisp pixel-art [ImageBitmap] sprites in code.
 * Every character and prop gets a crisp 1px dark outline (#141A24) around its silhouette
 * so warm colours stand out sharply against the cool frost island.
 */
object PixelSpriteCache {
    private const val OUTLINE_COLOR = 0xFF141A24.toInt()
    private val charCache = LinkedHashMap<String, CharacterSpriteSet>(48, 0.75f, true)
    private const val MAX_CACHED_CHARS = 64

    @Volatile
    private var cachedProps: PixelPropSprites? = null

    fun getCharacter(plan: CharacterPlan): CharacterSpriteSet = getCharacterByPalette(
        outfit = plan.outfitColorArgb,
        hatStyle = plan.hatStyle,
        hat = plan.hatColorArgb,
        scarf = plan.scarfColorArgb,
        skin = plan.skinToneArgb,
        hair = plan.hairColorArgb,
    )

    fun getCharacterByPalette(
        outfit: Long,
        hatStyle: HatStyle,
        hat: Long,
        scarf: Long,
        skin: Long,
        hair: Long,
    ): CharacterSpriteSet {
        val key = "${outfit}_${hatStyle.ordinal}_${hat}_${scarf}_${skin}_${hair}"
        synchronized(charCache) {
            charCache[key]?.let { return it }
            val built = CharacterSpriteSet(
                frames = List(4) { frame ->
                    renderCharacterFrame(
                        frame = frame,
                        outfit = outfit.toInt(),
                        hatStyle = hatStyle,
                        hat = hat.toInt(),
                        scarf = scarf.toInt(),
                        skin = skin.toInt(),
                        hair = hair.toInt(),
                    )
                },
            )
            charCache[key] = built
            if (charCache.size > MAX_CACHED_CHARS) {
                val eldest = charCache.entries.iterator().next().key
                charCache.remove(eldest)
            }
            return built
        }
    }

    fun getProps(): PixelPropSprites {
        cachedProps?.let { return it }
        synchronized(this) {
            cachedProps?.let { return it }
            val built = PixelPropSprites(
                giftRed = outlineAndWrap(renderGiftBox(0xFFE04F45.toInt(), 0xFFFFD866.toInt())),
                giftGold = outlineAndWrap(renderGiftBox(0xFFF2B63D.toInt(), 0xFFE04F45.toInt())),
                giftGreen = outlineAndWrap(renderGiftBox(0xFF2FA370.toInt(), 0xFFFFF3DC.toInt())),
                sled = outlineAndWrap(renderSled()),
                snowball = outlineAndWrap(renderSnowball()),
                lantern = outlineAndWrap(renderLantern(0xFFFFD866.toInt())),
                eidLantern = outlineAndWrap(renderEidLantern()),
                campfireA = outlineAndWrap(renderCampfire(0)),
                campfireB = outlineAndWrap(renderCampfire(1)),
                mug = outlineAndWrap(renderMug()),
                note = outlineAndWrap(renderMusicNote()),
                snowman = outlineAndWrap(renderSnowman()),
                pongalPot = outlineAndWrap(renderPongalPot()),
                sugarcane = outlineAndWrap(renderSugarcane()),
                diyaLitA = outlineAndWrap(renderDiya(lit = true, alt = false)),
                diyaLitB = outlineAndWrap(renderDiya(lit = true, alt = true)),
                diyaUnlit = outlineAndWrap(renderDiya(lit = false, alt = false)),
                wateringCan = outlineAndWrap(renderWateringCan()),
                flowerSmall = outlineAndWrap(renderFlower(full = false)),
                flowerBloom = outlineAndWrap(renderFlower(full = true)),
                butterflyA = outlineAndWrap(renderButterfly(up = true)),
                butterflyB = outlineAndWrap(renderButterfly(up = false)),
                iceCreamCart = outlineAndWrap(renderIceCreamCart()),
                rake = outlineAndWrap(renderRake()),
                leafPile = outlineAndWrap(renderLeafPile()),
                leafOrange = outlineAndWrap(renderSingleLeaf(0xFFEB6B34.toInt())),
                leafGold = outlineAndWrap(renderSingleLeaf(0xFFF5B731.toInt())),
                crescentMoon = outlineAndWrap(renderCrescentMoon()),
                christmasTreeA = outlineAndWrap(renderChristmasTree(0)),
                christmasTreeB = outlineAndWrap(renderChristmasTree(1)),
                sparklerA = outlineAndWrap(renderSparkler(0)),
                sparklerB = outlineAndWrap(renderSparkler(1)),
            )
            cachedProps = built
            return built
        }
    }

    /**
     * Wraps any bitmap in a 1px transparent margin and draws a crisp 4-neighbour dark outline
     * around every non-transparent pixel.
     */
    private fun outlineAndWrap(src: Bitmap): ImageBitmap {
        val sw = src.width
        val sh = src.height
        val dw = sw + 2
        val dh = sh + 2
        val out = createBitmap(dw, dh, Bitmap.Config.ARGB_8888)
        for (y in 0 until sh) {
            for (x in 0 until sw) {
                val c = src.getPixel(x, y)
                if ((c ushr 24) > 0) {
                    out.setPixel(x + 1, y + 1, c)
                }
            }
        }
        for (y in 0 until dh) {
            for (x in 0 until dw) {
                if ((out.getPixel(x, y) ushr 24) != 0) continue
                val hasOpaqueNeighbour =
                    isOpaque(src, x - 1, y - 2) ||
                        isOpaque(src, x - 1, y) ||
                        isOpaque(src, x - 2, y - 1) ||
                        isOpaque(src, x, y - 1)
                if (hasOpaqueNeighbour) {
                    out.setPixel(x, y, OUTLINE_COLOR)
                }
            }
        }
        src.recycle()
        return out.asImageBitmap()
    }

    private fun isOpaque(bmp: Bitmap, x: Int, y: Int): Boolean {
        if (x !in 0 until bmp.width || y !in 0 until bmp.height) return false
        return (bmp.getPixel(x, y) ushr 24) > 0
    }

    private fun renderCharacterFrame(
        frame: Int,
        outfit: Int,
        hatStyle: HatStyle,
        hat: Int,
        scarf: Int,
        skin: Int,
        hair: Int,
    ): ImageBitmap {
        val w = 12
        val h = 16
        val bmp = createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val ink = 0xFF19222C.toInt()
        val white = 0xFFFFFAF2.toInt()
        val pants = 0xFF28374D.toInt()
        val highlight = 0xFFFFE5B8.toInt()

        fun px(x: Int, y: Int, c: Int) {
            if (x in 0 until w && y in 0 until h) bmp.setPixel(x, y, c)
        }

        fun rect(x: Int, y: Int, rw: Int, rh: Int, c: Int) {
            for (dy in 0 until rh) {
                for (dx in 0 until rw) px(x + dx, y + dy, c)
            }
        }

        val bob = if (frame == 1) 1 else 0

        // Hat / Hair
        when (hatStyle) {
            HatStyle.BEANIE -> {
                rect(4, 1 + bob, 4, 2, hat)
                rect(3, 2 + bob, 6, 1, hat)
                px(5, 0 + bob, white)
                px(6, 0 + bob, white)
            }
            HatStyle.CAP -> {
                rect(3, 2 + bob, 5, 2, hat)
                rect(6, 3 + bob, 4, 1, hat)
            }
            HatStyle.EARMUFFS -> {
                rect(4, 1 + bob, 4, 1, hat)
                rect(3, 3 + bob, 1, 2, hat)
                rect(8, 3 + bob, 1, 2, hat)
                rect(4, 2 + bob, 4, 1, hair)
            }
            HatStyle.NONE -> {
                rect(4, 2 + bob, 4, 2, hair)
                px(3, 3 + bob, hair)
            }
        }

        // Head
        rect(4, 3 + bob, 4, 3, skin)
        px(7, 4 + bob, ink)
        px(6, 5 + bob, 0xFFE58D8D.toInt()) // warm cheek pixel
        if (frame == 3) {
            px(5, 4 + bob, ink)
        }

        // Scarf / collar
        rect(3, 6 + bob, 6, 1, scarf)
        when (frame) {
            0 -> { px(2, 7 + bob, scarf); px(1, 7 + bob, scarf) }
            1 -> { px(2, 6 + bob, scarf); px(1, 6 + bob, scarf) }
            2 -> { px(2, 7 + bob, scarf); px(2, 8 + bob, scarf) }
            else -> { px(9, 7 + bob, scarf); px(2, 7 + bob, scarf) }
        }

        // Warm coat torso
        rect(4, 7 + bob, 4, 4, outfit)
        px(6, 8 + bob, highlight)
        px(6, 10 + bob, highlight)

        // Arms per frame
        when (frame) {
            0 -> {
                rect(3, 8 + bob, 1, 3, outfit)
                rect(8, 7 + bob, 1, 3, outfit)
                px(8, 10 + bob, skin)
            }
            1 -> {
                rect(3, 7 + bob, 1, 3, outfit)
                rect(8, 8 + bob, 1, 3, outfit)
                px(3, 10 + bob, skin)
            }
            2 -> {
                // Reach / pour / rake pose
                px(3, 8 + bob, outfit)
                px(2, 9 + bob, outfit)
                px(3, 10 + bob, skin)
                rect(8, 7 + bob, 2, 1, outfit)
                px(10, 7 + bob, skin)
            }
            else -> {
                // Celebrate / wave / sparkler raised
                rect(3, 7 + bob, 1, 2, outfit)
                px(2, 6 + bob, skin)
                rect(8, 6 + bob, 1, 2, outfit)
                px(9, 5 + bob, skin)
            }
        }

        // Legs + boots / skates
        when (frame) {
            0 -> {
                rect(4, 11, 1, 3, pants)
                rect(7, 11, 1, 3, pants)
                rect(4, 14, 2, 1, ink)
                rect(7, 14, 2, 1, ink)
            }
            1 -> {
                rect(5, 11, 1, 3, pants)
                rect(6, 11, 1, 3, pants)
                rect(5, 14, 2, 1, ink)
                rect(6, 14, 2, 1, ink)
            }
            2 -> {
                // Glide stance with crisp ice-skate blades
                rect(4, 11, 1, 3, pants)
                rect(7, 11, 2, 2, pants)
                rect(3, 14, 3, 1, white)
                rect(8, 13, 2, 1, white)
            }
            else -> {
                rect(3, 11, 2, 3, pants)
                rect(7, 11, 1, 3, pants)
                rect(3, 14, 2, 1, ink)
                rect(7, 14, 2, 1, ink)
            }
        }

        return outlineAndWrap(bmp)
    }

    private fun renderGiftBox(boxColor: Int, ribbonColor: Int): Bitmap {
        val bmp = createBitmap(7, 7, Bitmap.Config.ARGB_8888)
        for (y in 2..6) for (x in 1..5) bmp.setPixel(x, y, boxColor)
        for (y in 2..6) bmp.setPixel(3, y, ribbonColor)
        for (x in 1..5) bmp.setPixel(x, 4, ribbonColor)
        bmp.setPixel(2, 1, ribbonColor)
        bmp.setPixel(4, 1, ribbonColor)
        bmp.setPixel(3, 2, ribbonColor)
        return bmp
    }

    private fun renderSled(): Bitmap {
        val bmp = createBitmap(12, 5, Bitmap.Config.ARGB_8888)
        val wood = 0xFFB06D3E.toInt()
        val runner = 0xFFEAF6FF.toInt()
        for (x in 1..9) bmp.setPixel(x, 2, wood)
        for (x in 0..10) bmp.setPixel(x, 4, runner)
        bmp.setPixel(11, 3, runner)
        bmp.setPixel(2, 3, wood)
        bmp.setPixel(8, 3, wood)
        return bmp
    }

    private fun renderSnowball(): Bitmap {
        val bmp = createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        val w = 0xFFFFFFFF.toInt()
        val shade = 0xFFCDE9F8.toInt()
        bmp.setPixel(1, 0, w); bmp.setPixel(2, 0, w)
        bmp.setPixel(0, 1, w); bmp.setPixel(1, 1, w); bmp.setPixel(2, 1, w); bmp.setPixel(3, 1, w)
        bmp.setPixel(0, 2, w); bmp.setPixel(1, 2, w); bmp.setPixel(2, 2, shade); bmp.setPixel(3, 2, shade)
        bmp.setPixel(1, 3, shade); bmp.setPixel(2, 3, shade)
        return bmp
    }

    private fun renderLantern(glow: Int): Bitmap {
        val bmp = createBitmap(5, 7, Bitmap.Config.ARGB_8888)
        val brass = 0xFF8A5A2B.toInt()
        val core = 0xFFFFF8DE.toInt()
        for (x in 1..3) {
            bmp.setPixel(x, 1, brass)
            bmp.setPixel(x, 5, brass)
        }
        bmp.setPixel(2, 0, brass)
        for (y in 2..4) {
            bmp.setPixel(1, y, brass)
            bmp.setPixel(2, y, glow)
            bmp.setPixel(3, y, brass)
        }
        bmp.setPixel(2, 3, core)
        return bmp
    }

    private fun renderEidLantern(): Bitmap {
        val bmp = createBitmap(7, 9, Bitmap.Config.ARGB_8888)
        val gold = 0xFFF2C94C.toInt()
        val glow = 0xFFFFE590.toInt()
        val core = 0xFFFFFFFF.toInt()
        bmp.setPixel(3, 0, gold)
        bmp.setPixel(2, 1, gold); bmp.setPixel(3, 1, gold); bmp.setPixel(4, 1, gold)
        for (y in 2..6) {
            bmp.setPixel(1, y, gold)
            bmp.setPixel(5, y, gold)
            for (x in 2..4) bmp.setPixel(x, y, glow)
        }
        bmp.setPixel(3, 3, core); bmp.setPixel(3, 4, core)
        bmp.setPixel(2, 7, gold); bmp.setPixel(3, 7, gold); bmp.setPixel(4, 7, gold)
        bmp.setPixel(3, 8, gold)
        return bmp
    }

    private fun renderCampfire(frame: Int): Bitmap {
        val bmp = createBitmap(9, 8, Bitmap.Config.ARGB_8888)
        val log = 0xFF8B542E.toInt()
        val orange = 0xFFFF822E.toInt()
        val yellow = 0xFFFFDC66.toInt()
        for (x in 1..7) bmp.setPixel(x, 6, log)
        bmp.setPixel(2, 5, log); bmp.setPixel(6, 5, log)
        val peak = if (frame == 0) 3 else 5
        bmp.setPixel(peak, 1, yellow)
        for (x in 3..5) bmp.setPixel(x, 2, orange)
        for (x in 2..6) bmp.setPixel(x, 3, orange)
        for (x in 3..5) bmp.setPixel(x, 3, yellow)
        for (x in 2..6) bmp.setPixel(x, 4, orange)
        bmp.setPixel(4, 4, yellow)
        bmp.setPixel(4, 5, yellow)
        return bmp
    }

    private fun renderMug(): Bitmap {
        val bmp = createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        val cup = 0xFFE04F45.toInt()
        val cream = 0xFFFFF5E0.toInt()
        bmp.setPixel(0, 1, cup); bmp.setPixel(1, 1, cream); bmp.setPixel(2, 1, cup)
        bmp.setPixel(0, 2, cup); bmp.setPixel(1, 2, cup); bmp.setPixel(2, 2, cup); bmp.setPixel(3, 2, cup)
        bmp.setPixel(0, 3, cup); bmp.setPixel(1, 3, cup); bmp.setPixel(2, 3, cup)
        return bmp
    }

    private fun renderMusicNote(): Bitmap {
        val bmp = createBitmap(5, 6, Bitmap.Config.ARGB_8888)
        val c = 0xFFFFDF73.toInt()
        bmp.setPixel(2, 0, c); bmp.setPixel(3, 0, c)
        bmp.setPixel(2, 1, c); bmp.setPixel(4, 1, c)
        bmp.setPixel(2, 2, c)
        bmp.setPixel(2, 3, c)
        bmp.setPixel(1, 4, c); bmp.setPixel(2, 4, c)
        bmp.setPixel(1, 5, c)
        return bmp
    }

    private fun renderSnowman(): Bitmap {
        val bmp = createBitmap(10, 14, Bitmap.Config.ARGB_8888)
        val snow = 0xFFFFFFFF.toInt()
        val shade = 0xFFD9EEFA.toInt()
        val red = 0xFFE04F45.toInt()
        val carrot = 0xFFF28C28.toInt()
        val coal = 0xFF222A36.toInt()
        // Base ball
        for (x in 2..7) bmp.setPixel(x, 13, shade)
        for (x in 1..8) for (y in 10..12) bmp.setPixel(x, y, if (x >= 7) shade else snow)
        // Mid ball
        for (x in 2..7) for (y in 6..9) bmp.setPixel(x, y, if (x == 7) shade else snow)
        bmp.setPixel(4, 7, coal); bmp.setPixel(4, 9, coal)
        // Scarf
        for (x in 2..7) bmp.setPixel(x, 6, red)
        bmp.setPixel(7, 7, red)
        // Head
        for (x in 3..6) for (y in 2..5) bmp.setPixel(x, y, snow)
        bmp.setPixel(3, 3, coal); bmp.setPixel(5, 3, coal)
        bmp.setPixel(6, 4, carrot); bmp.setPixel(7, 4, carrot)
        // Hat
        for (x in 2..7) bmp.setPixel(x, 2, coal)
        for (x in 3..6) bmp.setPixel(x, 0, red)
        for (x in 3..6) bmp.setPixel(x, 1, red)
        return bmp
    }

    private fun renderPongalPot(): Bitmap {
        val bmp = createBitmap(10, 10, Bitmap.Config.ARGB_8888)
        val clay = 0xFFD16436.toInt()
        val band = 0xFFFFE6A8.toInt()
        val rim = 0xFFE8814D.toInt()
        val froth = 0xFFFFFBF0.toInt()
        // Boiling milk froth overflowing rim
        bmp.setPixel(3, 0, froth); bmp.setPixel(4, 0, froth); bmp.setPixel(5, 0, froth); bmp.setPixel(6, 0, froth)
        bmp.setPixel(2, 1, froth); bmp.setPixel(3, 1, froth); bmp.setPixel(4, 1, froth); bmp.setPixel(5, 1, froth); bmp.setPixel(6, 1, froth); bmp.setPixel(7, 1, froth)
        // Rim
        for (x in 2..7) bmp.setPixel(x, 2, rim)
        // Overflow drips
        bmp.setPixel(2, 3, froth); bmp.setPixel(7, 3, froth); bmp.setPixel(7, 4, froth)
        // Pot body
        for (x in 1..8) for (y in 3..8) {
            if (x == 2 && y == 3) continue
            if (x == 7 && (y == 3 || y == 4)) continue
            bmp.setPixel(x, y, if (y == 6) band else clay)
        }
        for (x in 2..7) bmp.setPixel(x, 9, clay)
        return bmp
    }

    private fun renderSugarcane(): Bitmap {
        val bmp = createBitmap(6, 14, Bitmap.Config.ARGB_8888)
        val green = 0xFF3E9C4B.toInt()
        val node = 0xFFD4EC9C.toInt()
        val leaf = 0xFF66C25A.toInt()
        // Leaves
        bmp.setPixel(0, 0, leaf); bmp.setPixel(1, 1, leaf); bmp.setPixel(2, 2, leaf)
        bmp.setPixel(5, 0, leaf); bmp.setPixel(4, 1, leaf); bmp.setPixel(3, 2, leaf)
        // Stalk
        for (y in 2..13) {
            val c = if (y % 3 == 0) node else green
            bmp.setPixel(2, y, c)
            bmp.setPixel(3, y, c)
        }
        return bmp
    }

    private fun renderDiya(lit: Boolean, alt: Boolean): Bitmap {
        val bmp = createBitmap(7, 7, Bitmap.Config.ARGB_8888)
        val clay = 0xFFD16436.toInt()
        val rim = 0xFFFFC97A.toInt()
        val orange = 0xFFFF8C26.toInt()
        val yellow = 0xFFFFEA70.toInt()
        if (lit) {
            val tipX = if (alt) 4 else 3
            bmp.setPixel(tipX, 0, yellow)
            bmp.setPixel(3, 1, orange); bmp.setPixel(4, 1, yellow)
            bmp.setPixel(2, 2, orange); bmp.setPixel(3, 2, yellow); bmp.setPixel(4, 2, orange)
            bmp.setPixel(3, 3, yellow)
        }
        // Bowl
        for (x in 0..6) bmp.setPixel(x, 4, rim)
        for (x in 1..5) bmp.setPixel(x, 5, clay)
        for (x in 2..4) bmp.setPixel(x, 6, clay)
        return bmp
    }

    private fun renderWateringCan(): Bitmap {
        val bmp = createBitmap(8, 6, Bitmap.Config.ARGB_8888)
        val teal = 0xFF39A9A0.toInt()
        val spout = 0xFF6CD3C6.toInt()
        // Handle
        bmp.setPixel(0, 1, teal); bmp.setPixel(1, 0, teal); bmp.setPixel(2, 0, teal)
        // Body
        for (x in 1..4) for (y in 2..5) bmp.setPixel(x, y, teal)
        // Spout
        bmp.setPixel(5, 3, spout); bmp.setPixel(6, 2, spout); bmp.setPixel(7, 1, spout); bmp.setPixel(7, 2, spout)
        return bmp
    }

    private fun renderFlower(full: Boolean): Bitmap {
        val bmp = createBitmap(7, 9, Bitmap.Config.ARGB_8888)
        val stem = 0xFF3FA657.toInt()
        val petal = 0xFFFF7AA2.toInt()
        val core = 0xFFFFE066.toInt()
        for (y in 4..8) bmp.setPixel(3, y, stem)
        bmp.setPixel(2, 6, stem); bmp.setPixel(4, 7, stem)
        if (full) {
            bmp.setPixel(3, 0, petal); bmp.setPixel(2, 1, petal); bmp.setPixel(4, 1, petal)
            bmp.setPixel(1, 2, petal); bmp.setPixel(5, 2, petal)
            bmp.setPixel(2, 3, petal); bmp.setPixel(4, 3, petal); bmp.setPixel(3, 4, petal)
            bmp.setPixel(3, 2, core); bmp.setPixel(2, 2, core); bmp.setPixel(4, 2, core)
            bmp.setPixel(3, 1, core); bmp.setPixel(3, 3, core)
        } else {
            bmp.setPixel(3, 3, petal); bmp.setPixel(2, 4, petal); bmp.setPixel(4, 4, petal)
            bmp.setPixel(3, 4, core)
        }
        return bmp
    }

    private fun renderButterfly(up: Boolean): Bitmap {
        val bmp = createBitmap(7, 5, Bitmap.Config.ARGB_8888)
        val wing = 0xFFFFA94D.toInt()
        val dot = 0xFFFFF3BF.toInt()
        val body = 0xFF3B2820.toInt()
        if (up) {
            bmp.setPixel(1, 0, wing); bmp.setPixel(2, 1, wing); bmp.setPixel(1, 1, dot); bmp.setPixel(2, 2, wing)
            bmp.setPixel(5, 0, wing); bmp.setPixel(4, 1, wing); bmp.setPixel(5, 1, dot); bmp.setPixel(4, 2, wing)
        } else {
            bmp.setPixel(0, 2, wing); bmp.setPixel(1, 2, dot); bmp.setPixel(2, 2, wing); bmp.setPixel(1, 3, wing)
            bmp.setPixel(6, 2, wing); bmp.setPixel(5, 2, dot); bmp.setPixel(4, 2, wing); bmp.setPixel(5, 3, wing)
        }
        bmp.setPixel(3, 1, body); bmp.setPixel(3, 2, body); bmp.setPixel(3, 3, body)
        return bmp
    }

    private fun renderIceCreamCart(): Bitmap {
        val bmp = createBitmap(14, 12, Bitmap.Config.ARGB_8888)
        val stripeA = 0xFFFF6B6B.toInt()
        val stripeB = 0xFFFFF9EC.toInt()
        val body = 0xFFF7D794.toInt()
        val wood = 0xFF8A5A2B.toInt()
        val wheel = 0xFF2F3640.toInt()
        // Striped umbrella awning
        for (x in 1..12) {
            val c = if ((x / 2) % 2 == 0) stripeA else stripeB
            bmp.setPixel(x, 0, c); bmp.setPixel(x, 1, c); bmp.setPixel(x, 2, c)
        }
        // Poles
        bmp.setPixel(2, 3, wood); bmp.setPixel(2, 4, wood)
        bmp.setPixel(11, 3, wood); bmp.setPixel(11, 4, wood)
        // Cart box
        for (x in 1..11) for (y in 5..9) bmp.setPixel(x, y, body)
        for (x in 1..11) bmp.setPixel(x, 5, stripeA)
        // Handle
        bmp.setPixel(12, 6, wood); bmp.setPixel(13, 5, wood)
        // Wheels
        bmp.setPixel(3, 10, wheel); bmp.setPixel(4, 10, wheel); bmp.setPixel(3, 11, wheel); bmp.setPixel(4, 11, wheel)
        bmp.setPixel(8, 10, wheel); bmp.setPixel(9, 10, wheel); bmp.setPixel(8, 11, wheel); bmp.setPixel(9, 11, wheel)
        return bmp
    }

    private fun renderRake(): Bitmap {
        val bmp = createBitmap(7, 9, Bitmap.Config.ARGB_8888)
        val wood = 0xFFB07240.toInt()
        val metal = 0xFFE6EEF5.toInt()
        for (y in 0..6) bmp.setPixel(3, y, wood)
        for (x in 1..5) bmp.setPixel(x, 7, metal)
        bmp.setPixel(1, 8, metal); bmp.setPixel(3, 8, metal); bmp.setPixel(5, 8, metal)
        return bmp
    }

    private fun renderLeafPile(): Bitmap {
        val bmp = createBitmap(12, 6, Bitmap.Config.ARGB_8888)
        val a = 0xFFD9532F.toInt()
        val b = 0xFFF2992E.toInt()
        val c = 0xFFF5C842.toInt()
        val rows = listOf(
            4..7,
            3..8,
            2..9,
            1..10,
            0..11,
            0..11,
        )
        rows.forEachIndexed { y, xr ->
            for (x in xr) {
                val color = when ((x + y) % 3) {
                    0 -> a
                    1 -> b
                    else -> c
                }
                bmp.setPixel(x, y, color)
            }
        }
        return bmp
    }

    private fun renderSingleLeaf(color: Int): Bitmap {
        val bmp = createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        bmp.setPixel(1, 0, color); bmp.setPixel(2, 1, color)
        bmp.setPixel(0, 1, color); bmp.setPixel(1, 1, color); bmp.setPixel(2, 2, color); bmp.setPixel(3, 2, color)
        bmp.setPixel(1, 2, color); bmp.setPixel(2, 3, color)
        return bmp
    }

    private fun renderCrescentMoon(): Bitmap {
        val bmp = createBitmap(9, 10, Bitmap.Config.ARGB_8888)
        val gold = 0xFFFFE585.toInt()
        val bright = 0xFFFFF8CC.toInt()
        val pts = listOf(
            4 to 0, 5 to 0, 6 to 0,
            2 to 1, 3 to 1, 4 to 1,
            1 to 2, 2 to 2, 3 to 2,
            1 to 3, 2 to 3,
            0 to 4, 1 to 4, 2 to 4,
            0 to 5, 1 to 5, 2 to 5,
            1 to 6, 2 to 6,
            1 to 7, 2 to 7, 3 to 7,
            2 to 8, 3 to 8, 4 to 8, 5 to 8,
            4 to 9, 5 to 9, 6 to 9,
        )
        for ((x, y) in pts) {
            bmp.setPixel(x, y, if (x <= 1 || y == 0) bright else gold)
        }
        return bmp
    }

    private fun renderChristmasTree(frame: Int): Bitmap {
        val bmp = createBitmap(11, 13, Bitmap.Config.ARGB_8888)
        val green = 0xFF288A52.toInt()
        val darkGreen = 0xFF1E6E42.toInt()
        val trunk = 0xFF7D4E2A.toInt()
        val star = 0xFFFFE066.toInt()
        val red = 0xFFFF5A5F.toInt()
        val gold = 0xFFFFD859.toInt()
        val cyan = 0xFF6BE5FF.toInt()

        // Star
        bmp.setPixel(5, 0, star); bmp.setPixel(4, 1, star); bmp.setPixel(5, 1, star); bmp.setPixel(6, 1, star)
        // Tiers
        for (y in 2..10) {
            val half = when {
                y <= 4 -> y - 1
                y <= 7 -> y - 3
                else -> y - 5
            }.coerceIn(1, 5)
            for (x in (5 - half)..(5 + half)) {
                bmp.setPixel(x, y, if (y % 2 == 0) green else darkGreen)
            }
        }
        // Trunk
        bmp.setPixel(4, 11, trunk); bmp.setPixel(5, 11, trunk); bmp.setPixel(6, 11, trunk)
        bmp.setPixel(4, 12, trunk); bmp.setPixel(5, 12, trunk); bmp.setPixel(6, 12, trunk)
        // Twinkling ornaments
        if (frame == 0) {
            bmp.setPixel(4, 4, red); bmp.setPixel(6, 6, gold); bmp.setPixel(3, 9, cyan); bmp.setPixel(7, 9, red)
        } else {
            bmp.setPixel(6, 4, cyan); bmp.setPixel(4, 6, red); bmp.setPixel(5, 8, gold); bmp.setPixel(2, 10, gold)
        }
        return bmp
    }

    private fun renderSparkler(frame: Int): Bitmap {
        val bmp = createBitmap(7, 7, Bitmap.Config.ARGB_8888)
        val gold = 0xFFFFE066.toInt()
        val white = 0xFFFFFFFF.toInt()
        bmp.setPixel(3, 3, white)
        if (frame == 0) {
            bmp.setPixel(3, 0, gold); bmp.setPixel(3, 1, gold); bmp.setPixel(3, 5, gold); bmp.setPixel(3, 6, gold)
            bmp.setPixel(0, 3, gold); bmp.setPixel(1, 3, gold); bmp.setPixel(5, 3, gold); bmp.setPixel(6, 3, gold)
        } else {
            bmp.setPixel(1, 1, gold); bmp.setPixel(2, 2, gold); bmp.setPixel(4, 4, gold); bmp.setPixel(5, 5, gold)
            bmp.setPixel(5, 1, gold); bmp.setPixel(4, 2, gold); bmp.setPixel(2, 4, gold); bmp.setPixel(1, 5, gold)
        }
        return bmp
    }
}
