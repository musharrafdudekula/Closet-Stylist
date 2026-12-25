package com.example.frost

import android.graphics.Bitmap
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.createBitmap

/**
 * 4-frame crisp pixel-art character sprite set (12×16 px per frame):
 * - frame 0: stride A
 * - frame 1: stride B
 * - frame 2: pose A (hand-on-hip / skate glide / arm back throw / waving)
 * - frame 3: pose B (spin profile / arm forward throw / celebrate)
 */
data class CharacterSpriteSet(
    val frames: List<ImageBitmap>,
)

data class PixelPropSprites(
    val giftRed: ImageBitmap,
    val giftGold: ImageBitmap,
    val giftGreen: ImageBitmap,
    val sled: ImageBitmap,
    val kiteA: ImageBitmap,
    val kiteB: ImageBitmap,
    val snowball: ImageBitmap,
    val lantern: ImageBitmap,
    val campfireA: ImageBitmap,
    val campfireB: ImageBitmap,
    val mug: ImageBitmap,
    val note: ImageBitmap,
)

/**
 * Generates and caches crisp pixel-art [ImageBitmap] sprites in code.
 * Zero allocations happen during the per-frame Canvas draw loop.
 */
object PixelSpriteCache {
    private val charCache = LinkedHashMap<String, CharacterSpriteSet>(48, 0.75f, true)
    private const val MAX_CACHED_CHARS = 64

    @Volatile
    private var cachedProps: PixelPropSprites? = null

    fun getCharacter(plan: CharacterPlan): CharacterSpriteSet {
        val key = "${plan.outfitColorArgb}_${plan.hatStyle.ordinal}_${plan.hatColorArgb}_" +
            "${plan.scarfColorArgb}_${plan.skinToneArgb}_${plan.hairColorArgb}"
        synchronized(charCache) {
            charCache[key]?.let { return it }
            val built = CharacterSpriteSet(
                frames = List(4) { frame ->
                    renderCharacterFrame(
                        frame = frame,
                        outfit = plan.outfitColorArgb.toInt(),
                        hatStyle = plan.hatStyle,
                        hat = plan.hatColorArgb.toInt(),
                        scarf = plan.scarfColorArgb.toInt(),
                        skin = plan.skinToneArgb.toInt(),
                        hair = plan.hairColorArgb.toInt(),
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
                giftRed = renderGiftBox(0xFFD63B4B.toInt(), 0xFFF7D560.toInt()),
                giftGold = renderGiftBox(0xFFDCA63A.toInt(), 0xFFD63B4B.toInt()),
                giftGreen = renderGiftBox(0xFF2B6E4E.toInt(), 0xFFF2E8D5.toInt()),
                sled = renderSled(),
                kiteA = renderKite(0xFFFB7185.toInt(), 0xFFF6C163.toInt()),
                kiteB = renderKite(0xFF56C9EE.toInt(), 0xFFF2E8D5.toInt()),
                snowball = renderSnowball(),
                lantern = renderLantern(),
                campfireA = renderCampfire(frame = 0),
                campfireB = renderCampfire(frame = 1),
                mug = renderMug(),
                note = renderMusicNote(),
            )
            cachedProps = built
            return built
        }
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
        val white = 0xFFFFFFFF.toInt()
        val pants = 0xFF263344.toInt()

        fun px(x: Int, y: Int, c: Int) {
            if (x in 0 until w && y in 0 until h) bmp.setPixel(x, y, c)
        }

        fun rect(x: Int, y: Int, rw: Int, rh: Int, c: Int) {
            for (dy in 0 until rh) {
                for (dx in 0 until rw) {
                    px(x + dx, y + dy, c)
                }
            }
        }

        // Bob on stride frame 1
        val bob = if (frame == 1) 1 else 0

        // Hat
        when (hatStyle) {
            HatStyle.BEANIE -> {
                rect(4, 1 + bob, 4, 2, hat)
                rect(3, 2 + bob, 6, 1, hat)
                px(5, 0 + bob, white)
                px(6, 0 + bob, white)
            }
            HatStyle.CAP -> {
                rect(3, 2 + bob, 5, 2, hat)
                rect(6, 3 + bob, 4, 1, hat) // brim facing right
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

        // Head facing right
        rect(4, 3 + bob, 4, 3, skin)
        px(7, 4 + bob, ink) // eye
        if (frame == 3) {
            // Spin profile shows slightly narrower head with glint
            px(5, 4 + bob, ink)
        }

        // Scarf
        rect(3, 6 + bob, 6, 1, scarf)
        when (frame) {
            0 -> { px(2, 7 + bob, scarf); px(1, 7 + bob, scarf) }
            1 -> { px(2, 6 + bob, scarf); px(1, 6 + bob, scarf) }
            2 -> { px(2, 7 + bob, scarf); px(2, 8 + bob, scarf) }
            else -> { px(9, 7 + bob, scarf); px(2, 7 + bob, scarf) }
        }

        // Coat torso
        rect(4, 7 + bob, 4, 4, outfit)
        // Subtle coat buttons
        px(6, 8 + bob, white)
        px(6, 10 + bob, white)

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
                // Hand on hip / arm raised slightly back
                px(3, 8 + bob, outfit)
                px(2, 9 + bob, outfit)
                px(3, 10 + bob, skin)
                rect(8, 7 + bob, 1, 2, outfit)
                px(9, 6 + bob, skin)
            }
            else -> {
                // Arm forward throw / wave
                rect(3, 8 + bob, 1, 2, outfit)
                rect(8, 7 + bob, 2, 1, outfit)
                px(10, 6 + bob, skin)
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
                // Skate glide pose
                rect(4, 11, 1, 3, pants)
                rect(7, 11, 2, 2, pants)
                rect(3, 14, 3, 1, white)
                rect(8, 13, 2, 1, white)
            }
            else -> {
                // Dynamic stance
                rect(3, 11, 2, 3, pants)
                rect(7, 11, 1, 3, pants)
                rect(3, 14, 2, 1, ink)
                rect(7, 14, 2, 1, ink)
            }
        }

        return bmp.asImageBitmap()
    }

    private fun renderGiftBox(boxColor: Int, ribbonColor: Int): ImageBitmap {
        val bmp = createBitmap(7, 7, Bitmap.Config.ARGB_8888)
        for (y in 2..6) for (x in 1..5) bmp.setPixel(x, y, boxColor)
        for (y in 2..6) bmp.setPixel(3, y, ribbonColor)
        for (x in 1..5) bmp.setPixel(x, 4, ribbonColor)
        bmp.setPixel(2, 1, ribbonColor)
        bmp.setPixel(4, 1, ribbonColor)
        bmp.setPixel(3, 2, ribbonColor)
        return bmp.asImageBitmap()
    }

    private fun renderSled(): ImageBitmap {
        val bmp = createBitmap(12, 5, Bitmap.Config.ARGB_8888)
        val wood = 0xFF8C5A34.toInt()
        val runner = 0xFFD9ECF7.toInt()
        for (x in 1..9) bmp.setPixel(x, 2, wood)
        for (x in 0..10) bmp.setPixel(x, 4, runner)
        bmp.setPixel(11, 3, runner)
        bmp.setPixel(2, 3, wood)
        bmp.setPixel(8, 3, wood)
        return bmp.asImageBitmap()
    }

    private fun renderKite(mainColor: Int, stripeColor: Int): ImageBitmap {
        val bmp = createBitmap(9, 9, Bitmap.Config.ARGB_8888)
        val white = 0xFFFFFFFF.toInt()
        val pts = listOf(
            4 to 0, 3 to 1, 4 to 1, 5 to 1,
            2 to 2, 3 to 2, 4 to 2, 5 to 2, 6 to 2,
            1 to 3, 2 to 3, 3 to 3, 4 to 3, 5 to 3, 6 to 3, 7 to 3,
            2 to 4, 3 to 4, 4 to 4, 5 to 4, 6 to 4,
            3 to 5, 4 to 5, 5 to 5,
            4 to 6, 4 to 7, 3 to 8,
        )
        for ((x, y) in pts) {
            val c = when {
                y >= 7 -> stripeColor
                x == 4 || y == 3 -> white
                (x + y) % 2 == 0 -> mainColor
                else -> stripeColor
            }
            bmp.setPixel(x, y, c)
        }
        return bmp.asImageBitmap()
    }

    private fun renderSnowball(): ImageBitmap {
        val bmp = createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        val w = 0xFFFFFFFF.toInt()
        val shade = 0xFFCDE9F8.toInt()
        bmp.setPixel(1, 0, w); bmp.setPixel(2, 0, w)
        bmp.setPixel(0, 1, w); bmp.setPixel(1, 1, w); bmp.setPixel(2, 1, w); bmp.setPixel(3, 1, w)
        bmp.setPixel(0, 2, w); bmp.setPixel(1, 2, w); bmp.setPixel(2, 2, shade); bmp.setPixel(3, 2, shade)
        bmp.setPixel(1, 3, shade); bmp.setPixel(2, 3, shade)
        return bmp.asImageBitmap()
    }

    private fun renderLantern(): ImageBitmap {
        val bmp = createBitmap(5, 7, Bitmap.Config.ARGB_8888)
        val brass = 0xFF2B241E.toInt()
        val glow = 0xFFFFDC73.toInt()
        val core = 0xFFFFFFFF.toInt()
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
        return bmp.asImageBitmap()
    }

    private fun renderCampfire(frame: Int): ImageBitmap {
        val bmp = createBitmap(9, 8, Bitmap.Config.ARGB_8888)
        val log = 0xFF6B4226.toInt()
        val orange = 0xFFFF8C32.toInt()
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
        return bmp.asImageBitmap()
    }

    private fun renderMug(): ImageBitmap {
        val bmp = createBitmap(4, 4, Bitmap.Config.ARGB_8888)
        val cup = 0xFFD63B4B.toInt()
        val cream = 0xFFF2E8D5.toInt()
        bmp.setPixel(0, 1, cup); bmp.setPixel(1, 1, cream); bmp.setPixel(2, 1, cup)
        bmp.setPixel(0, 2, cup); bmp.setPixel(1, 2, cup); bmp.setPixel(2, 2, cup); bmp.setPixel(3, 2, cup)
        bmp.setPixel(0, 3, cup); bmp.setPixel(1, 3, cup); bmp.setPixel(2, 3, cup)
        return bmp.asImageBitmap()
    }

    private fun renderMusicNote(): ImageBitmap {
        val bmp = createBitmap(5, 6, Bitmap.Config.ARGB_8888)
        val c = 0xFFFFE599.toInt()
        bmp.setPixel(2, 0, c); bmp.setPixel(3, 0, c)
        bmp.setPixel(2, 1, c); bmp.setPixel(4, 1, c)
        bmp.setPixel(2, 2, c)
        bmp.setPixel(2, 3, c)
        bmp.setPixel(1, 4, c); bmp.setPixel(2, 4, c)
        bmp.setPixel(1, 5, c)
        return bmp.asImageBitmap()
    }
}
