package com.example.frost

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Reusable zero-allocation drawing helpers for all 9 original pixel-art winter scenes.
 * Every coordinate is mapped into the island rect [originX, originY, islandW, islandH],
 * while the Canvas itself extends slightly above originY so kites & notes can float freely.
 */
internal object FrostSceneDrawers {
    private val ShadowColor = Color(0x3D000000)
    private val TrailColor = Color(0xC8FFFFFF)
    private val PuffColor = Color(0xD8EAF8FF)
    private val ScarfWhite = Color(0xFFFFFFFF)
    private val CampGlowWarm = Color(0x66FFCE6B)
    private val CampGlowSoft = Color(0x2EFF9E44)
    private val StringDark = Color(0xB8213547)
    private val StringLight = Color(0xCCEEF8FF)

    fun drawScene(
        scope: DrawScope,
        plan: ScenePlan,
        sprites: List<CharacterSpriteSet>,
        props: PixelPropSprites,
        islandLeft: Float,
        islandTop: Float,
        islandW: Float,
        islandH: Float,
        sceneElapsed: Float,
        isDark: Boolean,
        spriteH: Float,
    ) {
        val duration = plan.sceneDurationSec.coerceAtLeast(1f)
        val sceneT = (sceneElapsed / duration).coerceIn(0f, 1f)
        val animFrameIdx = ((sceneElapsed * 9f).toInt()) // 9 fps sprite cycles

        when (plan.sceneType) {
            HolidaySceneType.ICE_RUNWAY ->
                drawIceRunway(scope, plan, sprites, islandLeft, islandTop, islandW, islandH, sceneElapsed, animFrameIdx, spriteH)
            HolidaySceneType.SKATERS ->
                drawSkaters(scope, plan, sprites, islandLeft, islandTop, islandW, islandH, sceneElapsed, animFrameIdx, spriteH)
            HolidaySceneType.SCARF_IN_WIND ->
                drawScarfInWind(scope, plan, sprites, islandLeft, islandTop, islandW, islandH, sceneT, sceneElapsed, animFrameIdx, spriteH)
            HolidaySceneType.SNOWMAN_STYLIST ->
                drawSnowmanStylist(scope, plan, sprites, props, islandLeft, islandTop, islandW, islandH, sceneT, animFrameIdx, spriteH)
            HolidaySceneType.GIFT_DELIVERY ->
                drawGiftDelivery(scope, plan, sprites, props, islandLeft, islandTop, islandW, islandH, sceneT, animFrameIdx, spriteH)
            HolidaySceneType.KITE_DAY ->
                drawKiteDay(scope, plan, sprites, props, islandLeft, islandTop, islandW, islandH, sceneT, sceneElapsed, animFrameIdx, isDark, spriteH)
            HolidaySceneType.SNOWBALL_FIGHT ->
                drawSnowballFight(scope, plan, sprites, props, islandLeft, islandTop, islandW, islandH, sceneElapsed, animFrameIdx, spriteH)
            HolidaySceneType.CAMPFIRE_COCOA ->
                drawCampfireCocoa(scope, plan, sprites, props, islandLeft, islandTop, islandW, islandH, sceneT, sceneElapsed, animFrameIdx, spriteH)
            HolidaySceneType.CAROLERS_LANTERN ->
                drawCarolersLantern(scope, plan, sprites, props, islandLeft, islandTop, islandW, islandH, sceneElapsed, animFrameIdx, spriteH)
        }
    }

    private fun drawIceRunway(
        scope: DrawScope,
        plan: ScenePlan,
        sprites: List<CharacterSpriteSet>,
        ox: Float,
        oy: Float,
        w: Float,
        h: Float,
        elapsed: Float,
        animFrame: Int,
        spriteH: Float,
    ) {
        val dir = if (plan.direction == FrostDirection.LEFT_TO_RIGHT) 1f else -1f
        val availDur = (plan.sceneDurationSec - 1.2f).coerceAtLeast(3f)

        for (i in plan.characters.indices) {
            val ch = plan.characters[i]
            val local = elapsed - ch.startDelaySec
            if (local <= 0f) continue
            val rawT = (local / (availDur * 0.72f / ch.speedFactor)).coerceIn(0f, 1.2f)
            if (rawT > 1.05f) continue

            // Pause briefly around posePointT to strike a runway pose or spin
            val poseStart = ch.posePointT
            val poseEnd = poseStart + 0.16f
            val isPosing = rawT in poseStart..poseEnd
            val travelT = when {
                rawT < poseStart -> rawT
                rawT <= poseEnd -> poseStart
                else -> (rawT - 0.16f).coerceIn(0f, 1f)
            }

            val (startX, startY) = entryCoords(ch, plan.direction, true)
            val (endX, endY) = exitCoords(ch, plan.direction)
            val (nx, ny) = FrostDirector.samplePath(travelT, startX, startY, endX, endY, ch)
            val cx = ox + nx * w
            val cy = oy + ny * h

            val alpha = computeEdgeAlpha(ch, rawT)
            val facingRight = when {
                isPosing && ch.poseType == RunwayPose.SPIN ->
                    sin((rawT - poseStart) * 38f) >= 0f
                else -> dir > 0f
            }
            val frame = when {
                isPosing && ch.poseType == RunwayPose.HAND_ON_HIP -> 2
                isPosing -> 3
                else -> animFrame and 1
            }

            if (isPosing) {
                scope.drawSparkle(cx, cy - spriteH * 0.65f, elapsed + i, Color(0xFFFFF4C4), alpha)
            }
            if (ch.entry == FrostEdge.PUFF_SPAWN && rawT < 0.12f) {
                scope.drawPuff(cx, cy, rawT / 0.12f, spriteH * 0.7f)
            }
            scope.drawCharacter(sprites[i], frame, cx, cy, spriteH, facingRight, alpha)
        }
    }

    private fun drawSkaters(
        scope: DrawScope,
        plan: ScenePlan,
        sprites: List<CharacterSpriteSet>,
        ox: Float,
        oy: Float,
        w: Float,
        h: Float,
        elapsed: Float,
        animFrame: Int,
        spriteH: Float,
    ) {
        val dur = plan.sceneDurationSec.coerceAtLeast(3f)
        for (i in plan.characters.indices) {
            val ch = plan.characters[i]
            val local = elapsed - ch.startDelaySec
            if (local <= 0f) continue
            val t = ((local * ch.speedFactor) / (dur * 0.92f)).coerceIn(0f, 1f)
            val (sx, sy) = entryCoords(ch, plan.direction, true)
            val (ex, ey) = exitCoords(ch, plan.direction)

            // Fading white skate trails behind each skater
            for (s in 1..14) {
                val backT = (t - s * 0.016f).coerceAtLeast(0f)
                if (backT <= 0f) continue
                val (tx, ty) = FrostDirector.samplePath(backT, sx, sy, ex, ey, ch)
                val trailAlpha = (1f - s / 15f) * 0.52f
                scope.drawCircle(
                    color = TrailColor.copy(alpha = trailAlpha),
                    radius = 1.6f,
                    center = Offset(ox + tx * w, oy + ty * h + 2f),
                )
            }

            val (nx, ny) = FrostDirector.samplePath(t, sx, sy, ex, ey, ch)
            val (prevX, _) = FrostDirector.samplePath((t - 0.01f).coerceAtLeast(0f), sx, sy, ex, ey, ch)
            val wobble = ch.wobbleSpin && abs(t - ch.posePointT) < 0.09f
            val facingRight = if (wobble) {
                sin((t - ch.posePointT) * 75f) >= 0f
            } else {
                nx >= prevX
            }
            val cx = ox + nx * w
            val cy = oy + ny * h
            val frame = if (wobble) 3 else 2
            val alpha = computeEdgeAlpha(ch, t)
            if (wobble) {
                scope.drawPuff(cx, cy + 2f, ((t - (ch.posePointT - 0.09f)) / 0.18f).coerceIn(0f, 1f), spriteH * 0.45f)
            }
            scope.drawCharacter(sprites[i], frame, cx, cy, spriteH, facingRight, alpha)
        }
    }

    private fun drawScarfInWind(
        scope: DrawScope,
        plan: ScenePlan,
        sprites: List<CharacterSpriteSet>,
        ox: Float,
        oy: Float,
        w: Float,
        h: Float,
        sceneT: Float,
        elapsed: Float,
        animFrame: Int,
        spriteH: Float,
    ) {
        val ch = plan.characters.firstOrNull() ?: return
        val rightDir = plan.direction == FrostDirection.LEFT_TO_RIGHT
        val catchT = plan.targetT.coerceIn(0.45f, 0.72f)
        val startX = if (rightDir) 0.04f else 0.96f
        val catchX = if (rightDir) 0.74f else 0.26f
        val exitX = if (rightDir) 1.06f else -0.06f
        val scarfColor = Color(ch.scarfColorArgb)

        val charX: Float
        val charY: Float
        val frame: Int
        if (sceneT < catchT) {
            val p = sceneT / catchT
            charX = startX + (catchX - startX) * p
            charY = ch.laneY + sin(p * 3f * PI).toFloat() * ch.waveAmplitude
            frame = animFrame and 1
            // Runaway scarf fluttering ahead along wavy path
            val scarfBaseX = (charX + (if (rightDir) 0.14f else -0.14f) * (1f - p * 0.72f)).coerceIn(0.06f, 0.94f)
            val scarfBaseY = charY - 0.14f + sin(elapsed * 5f).toFloat() * 0.06f
            val sx = ox + scarfBaseX * w
            val sy = oy + scarfBaseY * h
            for (seg in 0..4) {
                val segX = sx + (if (rightDir) 1f else -1f) * seg * 5f
                val segY = sy + sin(elapsed * 11f + seg * 0.9f).toFloat() * 3f
                scope.drawRect(
                    color = if (seg % 2 == 0) scarfColor else ScarfWhite,
                    topLeft = Offset(segX, segY),
                    size = Size(5f, 3.2f),
                )
            }
        } else {
            val p = (sceneT - catchT) / (1f - catchT)
            if (p < 0.28f) {
                // Happy catch moment with puff
                charX = catchX
                charY = ch.laneY
                frame = 3
                scope.drawSparkle(ox + charX * w, oy + charY * h - spriteH * 0.8f, elapsed, Color(0xFFFFF4C4), 1f)
                scope.drawPuff(ox + charX * w, oy + charY * h - spriteH * 0.2f, p / 0.28f, spriteH * 0.6f)
            } else {
                val walkP = (p - 0.28f) / 0.72f
                charX = catchX + (exitX - catchX) * walkP
                charY = ch.laneY
                frame = animFrame and 1
            }
        }

        scope.drawCharacter(
            sprite = sprites[0],
            frameIdx = frame,
            centerX = ox + charX * w,
            bottomY = oy + charY * h,
            spriteH = spriteH,
            facingRight = rightDir,
            alpha = 1f,
        )
    }

    private fun drawSnowmanStylist(
        scope: DrawScope,
        plan: ScenePlan,
        sprites: List<CharacterSpriteSet>,
        props: PixelPropSprites,
        ox: Float,
        oy: Float,
        w: Float,
        h: Float,
        sceneT: Float,
        animFrame: Int,
        spriteH: Float,
    ) {
        val ch = plan.characters.firstOrNull() ?: return
        val rightDir = plan.direction == FrostDirection.LEFT_TO_RIGHT
        val buildX = ox + (if (rightDir) 0.56f else 0.44f) * w
        val groundY = oy + (ch.laneY.coerceIn(0.62f, 0.78f)) * h
        val startX = ox + (if (rightDir) 0.08f else 0.92f) * w
        val stopX = buildX + (if (rightDir) -spriteH * 0.9f else spriteH * 0.9f)

        val charX: Float
        val frame: Int
        when {
            sceneT < 0.36f -> {
                // Roll growing snowball toward spot
                val p = sceneT / 0.36f
                charX = startX + (stopX - startX) * p
                val ballR = 4f + p * 6f
                val ballX = charX + (if (rightDir) ballR + 4f else -ballR - 4f)
                scope.drawCircle(ShadowColor, ballR * 0.95f, Offset(ballX, groundY - 1f))
                scope.drawCircle(Color.White, ballR, Offset(ballX, groundY - ballR))
                frame = animFrame and 1
            }
            sceneT < 0.72f -> {
                // Stack snowman body & head
                charX = stopX
                val p = (sceneT - 0.36f) / 0.36f
                scope.drawSnowman(buildX, groundY, p, plan, false)
                frame = if (p > 0.5f) 3 else 2
            }
            else -> {
                // Styled snowman wearing festive hat & scarf!
                charX = stopX
                scope.drawSnowman(buildX, groundY, 1f, plan, true)
                scope.drawSparkle(buildX, groundY - 26f, sceneT * 10f, Color(0xFFFFF4C4), 1f)
                frame = 3
            }
        }
        scope.drawCharacter(sprites[0], frame, charX, groundY, spriteH, rightDir, 1f)
        // Small snowball puff near base
        if (sceneT in 0.36f..0.52f) {
            scope.drawPuff(buildX, groundY - 8f, (sceneT - 0.36f) / 0.16f, 14f)
        }
        // Keep props ref clean (used in other scenes)
        @Suppress("UNUSED_VARIABLE") val _ignore = props.snowball
    }

    private fun drawGiftDelivery(
        scope: DrawScope,
        plan: ScenePlan,
        sprites: List<CharacterSpriteSet>,
        props: PixelPropSprites,
        ox: Float,
        oy: Float,
        w: Float,
        h: Float,
        sceneT: Float,
        animFrame: Int,
        spriteH: Float,
    ) {
        val ch = plan.characters.firstOrNull() ?: return
        val dir = if (plan.direction == FrostDirection.LEFT_TO_RIGHT) 1f else -1f
        val groundY = oy + ch.laneY.coerceIn(0.60f, 0.76f) * h
        val startX = if (dir > 0f) 0.08f else 0.92f
        val dropT = plan.targetT.coerceIn(0.36f, 0.52f)
        val dropX = startX + dir * 0.34f
        val noticeX = dropX + dir * 0.18f
        val endX = if (dir > 0f) 1.06f else -0.06f

        val charNx: Float
        val sledOffset = -dir * 0.075f
        var giftOnGround = false
        var facingRight = dir > 0f
        var frame = animFrame and 1

        when {
            sceneT < dropT -> {
                val p = sceneT / dropT
                charNx = startX + (dropX - startX) * p
            }
            sceneT < dropT + 0.14f -> {
                val p = (sceneT - dropT) / 0.14f
                charNx = dropX + (noticeX - dropX) * p
                giftOnGround = true
            }
            sceneT < dropT + 0.28f -> {
                // Run back to pick up fallen box!
                val p = (sceneT - (dropT + 0.14f)) / 0.14f
                charNx = noticeX + (dropX - noticeX) * p
                facingRight = dir < 0f
                giftOnGround = true
                frame = animFrame and 1
            }
            else -> {
                val p = (sceneT - (dropT + 0.28f)) / (1f - (dropT + 0.28f)).coerceAtLeast(0.1f)
                charNx = dropX + (endX - dropX) * p
            }
        }

        val cx = ox + charNx * w
        val sx = ox + (charNx + sledOffset) * w
        // Tow line
        scope.drawLine(
            color = Color(0xCCFFFFFF),
            start = Offset(cx, groundY - spriteH * 0.42f),
            end = Offset(sx, groundY - 5f),
            strokeWidth = 1.4f,
        )
        // Sled & stacked wrapped boxes
        scope.drawProp(props.sled, sx, groundY, spriteH * 0.36f, dir > 0f)
        scope.drawProp(props.giftRed, sx - dir * 5f, groundY - 5f, spriteH * 0.34f, true)
        if (!giftOnGround) {
            scope.drawProp(props.giftGold, sx + dir * 4f, groundY - 5f, spriteH * 0.34f, true)
        } else {
            val gx = ox + (dropX - dir * 0.04f) * w
            scope.drawProp(props.giftGold, gx, groundY, spriteH * 0.34f, true)
        }
        scope.drawCharacter(sprites[0], frame, cx, groundY, spriteH, facingRight, 1f)
    }

    private fun drawKiteDay(
        scope: DrawScope,
        plan: ScenePlan,
        sprites: List<CharacterSpriteSet>,
        props: PixelPropSprites,
        ox: Float,
        oy: Float,
        w: Float,
        h: Float,
        sceneT: Float,
        elapsed: Float,
        animFrame: Int,
        isDark: Boolean,
        spriteH: Float,
    ) {
        val stringColor = if (isDark) StringLight else StringDark
        val count = plan.characters.size
        for (i in 0 until count) {
            val ch = plan.characters[i]
            val baseNx = if (count == 1) 0.50f else if (i == 0) 0.30f else 0.70f
            val cx = ox + (baseNx + sin(elapsed * 0.55f + i * 1.9f).toFloat() * 0.04f) * w
            val cy = oy + ch.laneY.coerceIn(0.60f, 0.78f) * h
            val handX = cx + 5f
            val handY = cy - spriteH * 0.6f

            // Kite drifts above the island top edge in an unclipped upper zone!
            val kx = cx + sin(elapsed * (1.2f + i * 0.25f) + i * 2.1f).toFloat() * 28f + (if (i == 0) 14f else -14f)
            val ky = oy - 18f + cos(elapsed * 1.5f + i * 1.4f).toFloat() * 10f
            val alpha = ((sceneT / 0.1f).coerceIn(0f, 1f) * ((1f - sceneT) / 0.1f).coerceIn(0f, 1f))

            scope.drawLine(
                color = stringColor.copy(alpha = stringColor.alpha * alpha),
                start = Offset(handX, handY),
                end = Offset(kx, ky + 6f),
                strokeWidth = 1.2f,
            )
            val kiteSprite = if (i % 2 == 0) props.kiteA else props.kiteB
            scope.drawProp(kiteSprite, kx, ky + 8f, 18f, true, alpha)
            scope.drawCharacter(sprites[i], if (animFrame % 4 < 2) 2 else 0, cx, cy, spriteH, kx >= cx, alpha)
        }
    }

    private fun drawSnowballFight(
        scope: DrawScope,
        plan: ScenePlan,
        sprites: List<CharacterSpriteSet>,
        props: PixelPropSprites,
        ox: Float,
        oy: Float,
        w: Float,
        h: Float,
        elapsed: Float,
        animFrame: Int,
        spriteH: Float,
    ) {
        val leftGroup = plan.characters.filter { it.groupSide == 0 }
        val rightGroup = plan.characters.filter { it.groupSide == 1 }

        leftGroup.forEachIndexed { idx, ch ->
            val cx = ox + (0.10f + idx * 0.08f) * w
            val cy = oy + (0.48f + (idx % 2) * 0.22f) * h
            val throwPhase = ((elapsed * (0.75f + ch.speedFactor * 0.35f) + idx * 0.41f) % 1f)
            val frame = when {
                throwPhase < 0.15f -> 2
                throwPhase < 0.32f -> 3
                else -> animFrame and 1
            }
            scope.drawCharacter(sprites[ch.id], frame, cx, cy, spriteH, true, 1f)
            if (throwPhase in 0.18f..0.88f) {
                val p = (throwPhase - 0.18f) / 0.70f
                val targetX = ox + (0.86f - (idx % 2) * 0.08f) * w
                val bx = cx + (targetX - cx) * p
                val by = cy - spriteH * 0.6f - sin(p * PI).toFloat() * 26f
                scope.drawProp(props.snowball, bx, by, 7f, true)
                if (p > 0.90f) {
                    scope.drawPuff(targetX, cy - spriteH * 0.5f, (p - 0.90f) / 0.10f, 15f)
                }
            }
        }

        rightGroup.forEachIndexed { idx, ch ->
            val cx = ox + (0.90f - idx * 0.08f) * w
            val cy = oy + (0.50f + (idx % 2) * 0.20f) * h
            val throwPhase = ((elapsed * (0.75f + ch.speedFactor * 0.35f) + 0.52f + idx * 0.37f) % 1f)
            val frame = when {
                throwPhase < 0.15f -> 2
                throwPhase < 0.32f -> 3
                else -> animFrame and 1
            }
            scope.drawCharacter(sprites[ch.id], frame, cx, cy, spriteH, false, 1f)
            if (throwPhase in 0.18f..0.88f) {
                val p = (throwPhase - 0.18f) / 0.70f
                val targetX = ox + (0.14f + (idx % 2) * 0.08f) * w
                val bx = cx + (targetX - cx) * p
                val by = cy - spriteH * 0.6f - sin(p * PI).toFloat() * 26f
                scope.drawProp(props.snowball, bx, by, 7f, false)
                if (p > 0.90f) {
                    scope.drawPuff(targetX, cy - spriteH * 0.5f, (p - 0.90f) / 0.10f, 15f)
                }
            }
        }
    }

    /**
     * Extra Scene #1: Cozy winter campfire with warm pulsing glow and friends holding steaming cocoa mugs.
     */
    private fun drawCampfireCocoa(
        scope: DrawScope,
        plan: ScenePlan,
        sprites: List<CharacterSpriteSet>,
        props: PixelPropSprites,
        ox: Float,
        oy: Float,
        w: Float,
        h: Float,
        sceneT: Float,
        elapsed: Float,
        animFrame: Int,
        spriteH: Float,
    ) {
        val fireX = ox + 0.50f * w
        val fireY = oy + 0.72f * h
        val flicker = 0.88f + 0.14f * sin(elapsed * 9f).toFloat()
        val alpha = ((sceneT / 0.1f).coerceIn(0f, 1f) * ((1f - sceneT) / 0.1f).coerceIn(0f, 1f))

        scope.drawCircle(CampGlowSoft.copy(alpha = 0.22f * flicker * alpha), 44f * flicker, Offset(fireX, fireY - 8f))
        scope.drawCircle(CampGlowWarm.copy(alpha = 0.36f * flicker * alpha), 24f * flicker, Offset(fireX, fireY - 8f))

        val fireSprite = if ((animFrame / 2) % 2 == 0) props.campfireA else props.campfireB
        scope.drawProp(fireSprite, fireX, fireY, 16f, true, alpha)

        // Warm sparks drifting up
        for (m in 0..2) {
            val mp = (elapsed * 0.7f + m * 0.33f) % 1f
            scope.drawRect(
                color = Color(0xFFFFDE7A).copy(alpha = (1f - mp) * 0.85f * alpha),
                topLeft = Offset(fireX + sin(mp * 6f + m).toFloat() * 7f, fireY - 16f - mp * 26f),
                size = Size(2.4f, 2.4f),
            )
        }

        val count = plan.characters.size
        for (i in 0 until count) {
            val offsetPx = when {
                count == 2 -> if (i == 0) -30f else 30f
                else -> when (i) {
                    0 -> -40f
                    1 -> 34f
                    else -> 64f
                }
            }
            val cx = fireX + offsetPx
            val cy = oy + (0.70f + (i % 2) * 0.05f) * h
            val facingRight = cx < fireX
            scope.drawCharacter(sprites[i], if (animFrame % 6 < 3) 0 else 2, cx, cy, spriteH, facingRight, alpha)
            val mugX = cx + (if (facingRight) 8f else -8f)
            scope.drawProp(props.mug, mugX, cy - spriteH * 0.34f, 7f, facingRight, alpha)
        }
    }

    /**
     * Extra Scene #2: Tiny lantern carolers walking together with floating pixel music notes.
     */
    private fun drawCarolersLantern(
        scope: DrawScope,
        plan: ScenePlan,
        sprites: List<CharacterSpriteSet>,
        props: PixelPropSprites,
        ox: Float,
        oy: Float,
        w: Float,
        h: Float,
        elapsed: Float,
        animFrame: Int,
        spriteH: Float,
    ) {
        val dir = if (plan.direction == FrostDirection.LEFT_TO_RIGHT) 1f else -1f
        val dur = plan.sceneDurationSec.coerceAtLeast(3f)
        val groupT = (elapsed / dur).coerceIn(0f, 1f)
        val leaderNx = if (dir > 0f) -0.06f + 1.16f * groupT else 1.06f - 1.16f * groupT

        for (i in plan.characters.indices) {
            val ch = plan.characters[i]
            val cx = ox + (leaderNx - dir * i * 0.095f) * w
            val cy = oy + (0.58f + (i % 2) * 0.12f) * h
            val facingRight = dir > 0f

            if (i == 0) {
                val lanternX = cx + dir * 10f
                val lanternY = cy - spriteH * 0.38f
                scope.drawCircle(CampGlowWarm.copy(alpha = 0.28f), 20f, Offset(lanternX, lanternY - 5f))
                scope.drawProp(props.lantern, lanternX, lanternY, 12f, true)
            }
            scope.drawCharacter(sprites[i], animFrame and 1, cx, cy, spriteH, facingRight, 1f)

            // Floating music notes drifting above each caroler
            val np = (elapsed * 0.9f + i * 0.35f) % 1f
            val noteX = cx + sin(np * 6f + i).toFloat() * 5f
            val noteY = cy - spriteH - 4f - np * 22f
            scope.drawProp(props.note, noteX, noteY, 9f, true, (1f - np) * 0.92f)
        }
    }

    private fun DrawScope.drawCharacter(
        sprite: CharacterSpriteSet,
        frameIdx: Int,
        centerX: Float,
        bottomY: Float,
        spriteH: Float,
        facingRight: Boolean,
        alpha: Float,
    ) {
        if (alpha <= 0.02f) return
        val img = sprite.frames[frameIdx.coerceIn(0, sprite.frames.lastIndex)]
        val spriteW = spriteH * (12f / 16f)
        // Soft ground shadow
        drawOval(
            color = ShadowColor.copy(alpha = ShadowColor.alpha * alpha),
            topLeft = Offset(centerX - spriteW * 0.48f, bottomY - 2.5f),
            size = Size(spriteW * 0.96f, 4.5f),
        )
        val dstW = spriteW.roundToInt().coerceAtLeast(1)
        val dstH = spriteH.roundToInt().coerceAtLeast(1)
        val left = (centerX - spriteW / 2f).roundToInt()
        val top = (bottomY - spriteH).roundToInt()

        if (facingRight) {
            drawImage(
                image = img,
                dstOffset = IntOffset(left, top),
                dstSize = IntSize(dstW, dstH),
                alpha = alpha,
                filterQuality = FilterQuality.None,
            )
        } else {
            withTransform({
                scale(scaleX = -1f, scaleY = 1f, pivot = Offset(centerX, bottomY - spriteH * 0.5f))
            }) {
                drawImage(
                    image = img,
                    dstOffset = IntOffset(left, top),
                    dstSize = IntSize(dstW, dstH),
                    alpha = alpha,
                    filterQuality = FilterQuality.None,
                )
            }
        }
    }

    private fun DrawScope.drawProp(
        img: androidx.compose.ui.graphics.ImageBitmap,
        centerX: Float,
        bottomY: Float,
        heightPx: Float,
        facingRight: Boolean,
        alpha: Float = 1f,
    ) {
        if (alpha <= 0.02f) return
        val wPx = heightPx * (img.width.toFloat() / img.height.toFloat().coerceAtLeast(1f))
        val dstW = wPx.roundToInt().coerceAtLeast(1)
        val dstH = heightPx.roundToInt().coerceAtLeast(1)
        val left = (centerX - wPx / 2f).roundToInt()
        val top = (bottomY - heightPx).roundToInt()
        if (facingRight) {
            drawImage(
                image = img,
                dstOffset = IntOffset(left, top),
                dstSize = IntSize(dstW, dstH),
                alpha = alpha,
                filterQuality = FilterQuality.None,
            )
        } else {
            withTransform({
                scale(-1f, 1f, Offset(centerX, bottomY - heightPx * 0.5f))
            }) {
                drawImage(
                    image = img,
                    dstOffset = IntOffset(left, top),
                    dstSize = IntSize(dstW, dstH),
                    alpha = alpha,
                    filterQuality = FilterQuality.None,
                )
            }
        }
    }

    private fun DrawScope.drawSnowman(
        centerX: Float,
        bottomY: Float,
        buildP: Float,
        plan: ScenePlan,
        dressed: Boolean,
    ) {
        // Base ball
        drawOval(ShadowColor, Offset(centerX - 8f, bottomY - 2f), Size(16f, 4f))
        drawCircle(Color.White, 7f, Offset(centerX, bottomY - 7f))
        if (buildP > 0.35f) {
            val midA = ((buildP - 0.35f) / 0.25f).coerceIn(0f, 1f)
            drawCircle(Color.White.copy(alpha = midA), 5.2f, Offset(centerX, bottomY - 15f))
        }
        if (buildP > 0.65f) {
            val headA = ((buildP - 0.65f) / 0.25f).coerceIn(0f, 1f)
            drawCircle(Color.White.copy(alpha = headA), 4f, Offset(centerX, bottomY - 22f))
            // Coal eyes + carrot nose
            drawRect(Color(0xFF1A222B).copy(alpha = headA), Offset(centerX - 2f, bottomY - 23f), Size(1.6f, 1.6f))
            drawRect(Color(0xFF1A222B).copy(alpha = headA), Offset(centerX + 0.8f, bottomY - 23f), Size(1.6f, 1.6f))
            drawRect(Color(0xFFE87A24).copy(alpha = headA), Offset(centerX, bottomY - 21f), Size(3.2f, 1.4f))
        }
        if (dressed) {
            drawRect(Color(plan.secondaryColorArgb), Offset(centerX - 4.5f, bottomY - 18f), Size(9f, 2.2f))
            drawRect(Color(plan.accentColorArgb), Offset(centerX - 4.5f, bottomY - 28f), Size(9f, 3.6f))
            drawCircle(Color.White, 1.8f, Offset(centerX, bottomY - 29.5f))
        }
    }

    private fun DrawScope.drawPuff(cx: Float, cy: Float, progress: Float, maxR: Float) {
        val p = progress.coerceIn(0f, 1f)
        val alpha = (1f - p) * 0.8f
        val r = 2f + p * maxR * 0.45f
        for (k in 0..4) {
            val ang = k * (2f * PI / 5f).toFloat()
            drawCircle(
                color = PuffColor.copy(alpha = alpha),
                radius = r * 0.55f,
                center = Offset(cx + cos(ang) * p * maxR * 0.55f, cy + sin(ang) * p * maxR * 0.35f),
            )
        }
    }

    private fun DrawScope.drawSparkle(cx: Float, cy: Float, t: Float, color: Color, alpha: Float) {
        val pulse = 0.55f + 0.45f * sin(t * 14f).toFloat()
        val len = 4f + pulse * 3f
        drawLine(color.copy(alpha = alpha * pulse), Offset(cx - len, cy), Offset(cx + len, cy), 1.4f)
        drawLine(color.copy(alpha = alpha * pulse), Offset(cx, cy - len), Offset(cx, cy + len), 1.4f)
    }

    private fun entryCoords(ch: CharacterPlan, dir: FrostDirection, usePuffX: Boolean): Pair<Float, Float> =
        when (ch.entry) {
            FrostEdge.LEFT -> -0.05f to ch.laneY
            FrostEdge.RIGHT -> 1.05f to ch.laneY
            FrostEdge.TOP -> (if (dir == FrostDirection.LEFT_TO_RIGHT) 0.14f else 0.86f) to -0.10f
            FrostEdge.BOTTOM -> (if (dir == FrostDirection.LEFT_TO_RIGHT) 0.14f else 0.86f) to 1.15f
            FrostEdge.PUFF_SPAWN -> (if (usePuffX) ch.puffSpawnX else 0.50f) to ch.laneY
        }

    private fun exitCoords(ch: CharacterPlan, dir: FrostDirection): Pair<Float, Float> =
        when (ch.exit) {
            FrostExit.LEFT -> -0.06f to ch.laneY
            FrostExit.RIGHT -> 1.06f to ch.laneY
            FrostExit.TOP -> (if (dir == FrostDirection.LEFT_TO_RIGHT) 0.86f else 0.14f) to -0.10f
            FrostExit.BOTTOM -> (if (dir == FrostDirection.LEFT_TO_RIGHT) 0.86f else 0.14f) to 1.15f
            FrostExit.FADE -> (if (dir == FrostDirection.LEFT_TO_RIGHT) 0.84f else 0.16f) to ch.laneY
        }

    private fun computeEdgeAlpha(ch: CharacterPlan, t: Float): Float {
        var a = 1f
        if (ch.entry == FrostEdge.PUFF_SPAWN && t < 0.08f) a *= (t / 0.08f).coerceIn(0f, 1f)
        if (ch.exit == FrostExit.FADE && t > 0.84f) a *= ((1f - t) / 0.16f).coerceIn(0f, 1f)
        return a.coerceIn(0f, 1f)
    }
}
