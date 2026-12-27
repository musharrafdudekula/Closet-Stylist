package com.example.ui.components

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.data.AppTab
import com.example.frost.IslandFrostController
import com.example.frost.IslandFrostOverlay
import com.example.ui.LocalHapticsManager
import com.example.ui.theme.ClosetTheme
import dev.chrisbanes.haze.HazeState
import kotlinx.coroutines.withTimeoutOrNull

val NAV_BAR_HEIGHT: Dp = 60.dp
val NAV_BAR_GAP: Dp = 8.dp
val NAV_ISLAND_CLEARANCE_BASE: Dp = NAV_BAR_GAP + NAV_BAR_HEIGHT + 24.dp
val SCREEN_BOTTOM_EXTRA_PADDING: Dp = NAV_ISLAND_CLEARANCE_BASE
val NAV_CTA_BOTTOM_VISIBLE: Dp = NAV_BAR_GAP + NAV_BAR_HEIGHT + 12.dp
val NAV_CTA_BOTTOM_HIDDEN: Dp = 16.dp

/**
 * Single shared bottom clearance for every scrollable screen under the floating nav island:
 * island height + bottom margin + breathing room + optional bottom action height + system nav bar inset.
 * Kept constant even when the island slides away on scroll so layouts never jump.
 */
@Composable
fun navIslandBottomPadding(extra: Dp = 0.dp): Dp {
    val systemNavBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return NAV_ISLAND_CLEARANCE_BASE + extra + systemNavBottom
}

/**
 * Single shared bottom clearance for modal bottom sheets (breathing room + system nav bar inset).
 */
@Composable
fun sheetBottomPadding(extra: Dp = 24.dp): Dp {
    val systemNavBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    return extra + systemNavBottom
}

private val BadgeRed = Color(0xFFE5484D)
private val DarkBarBg = Color(0xEB1C1C1F)       // rgb(28 28 31 / 0.92)
private val LightBarBg = Color(0xEBFFFFFF)      // rgb(255 255 255 / 0.92)
private val DarkBarBorder = Color(0x0FFFFFFF)   // rgb(255 255 255 / 0.06)
private val DarkActivePill = Color(0x14FFFFFF)  // rgb(255 255 255 / 0.08)

fun isReducedMotionEnabled(context: Context): Boolean = try {
    val scale = Settings.Global.getFloat(
        context.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    )
    scale == 0f
} catch (_: Exception) {
    false
}

/**
 * Instagram-style scroll listener for the floating island navigation bar.
 * - Always visible within 80dp of top, while any bottom sheet is open, or with reduced motion.
 * - Scrolling down by more than 12dp hides the bar.
 * - Any upward scroll immediately shows it again.
 */
@Composable
fun ObserveNavBarScrollVisibility(
    scrollState: ScrollState,
    sheetOpen: Boolean,
    onVisibilityChange: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val topThresholdPx = with(density) { 80.dp.toPx() }
    val hideDeltaThresholdPx = with(density) { 12.dp.toPx() }
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }

    LaunchedEffect(scrollState, sheetOpen, reducedMotion) {
        if (sheetOpen || reducedMotion) {
            onVisibilityChange(true)
            return@LaunchedEffect
        }
        var lastScroll = scrollState.value
        var accumulatedDown = 0f
        var currentlyVisible = true
        snapshotFlow { scrollState.value }.collect { current ->
            val delta = current - lastScroll
            lastScroll = current
            when {
                current <= topThresholdPx -> {
                    accumulatedDown = 0f
                    if (!currentlyVisible) {
                        currentlyVisible = true
                        onVisibilityChange(true)
                    }
                }
                delta < -1 -> {
                    accumulatedDown = 0f
                    if (!currentlyVisible) {
                        currentlyVisible = true
                        onVisibilityChange(true)
                    }
                }
                delta > 0 -> {
                    accumulatedDown += delta
                    if (accumulatedDown > hideDeltaThresholdPx && currentlyVisible) {
                        currentlyVisible = false
                        onVisibilityChange(false)
                    }
                }
            }
        }
    }
}

@Composable
fun ClosetFloatingNavBar(
    currentTab: AppTab,
    isVisible: Boolean,
    pendingPhotoCount: Int,
    profileNeedsSetup: Boolean,
    avatarStyleIndex: Int,
    avatarBase64: String?,
    onSelectTab: (AppTab) -> Unit,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier,
    frostController: IslandFrostController = remember { IslandFrostController() },
    holidayAnimationsEnabled: Boolean = true,
    hazeState: HazeState? = LocalHazeState.current,
) {
    val colors = ClosetTheme.colors
    val context = LocalContext.current
    val haptics = LocalHapticsManager.current
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }
    val effectivelyVisible = isVisible || reducedMotion

    val barBg = if (colors.isDark) DarkBarBg else LightBarBg
    val barBorder = if (colors.isDark) DarkBarBorder else colors.border
    val pillBg = if (colors.isDark) DarkActivePill else colors.muted
    val shadowAlpha = if (colors.isDark) 0.45f else 0.18f
    val fgColor = MaterialTheme.colorScheme.onBackground
    val cutoutDetailColor = if (colors.isDark) Color(0xFF303034) else colors.muted

    val translateY by animateDpAsState(
        targetValue = if (effectivelyVisible) 0.dp else (NAV_BAR_HEIGHT + 24.dp + NAV_BAR_GAP),
        animationSpec = if (reducedMotion) tween(0) else tween(220, easing = FastOutSlowInEasing),
        label = "islandTranslateY",
    )
    val barAlpha by animateFloatAsState(
        targetValue = if (effectivelyVisible) 1f else 0f,
        animationSpec = if (reducedMotion) tween(0) else tween(220, easing = FastOutSlowInEasing),
        label = "islandAlpha",
    )

    // Slot indices: 0 = TODAY, 1 = WARDROBE, 2 = ADD (never active), 3 = LOOKS, 4 = PROFILE
    val activeSlot = when (currentTab) {
        AppTab.TODAY -> 0
        AppTab.WARDROBE -> 1
        AppTab.LOOKS -> 3
        AppTab.PROFILE -> 4
    }

    val badgeScale = remember { Animatable(if (pendingPhotoCount > 0) 1f else 0f) }
    LaunchedEffect(pendingPhotoCount > 0) {
        if (pendingPhotoCount > 0) {
            badgeScale.snapTo(0f)
            badgeScale.animateTo(1f, spring(stiffness = 500f, dampingRatio = 0.40f))
        } else {
            badgeScale.animateTo(0f, tween(140))
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .zIndex(40f)
            .navigationBarsPadding()
            .padding(start = 16.dp, end = 16.dp, bottom = NAV_BAR_GAP)
            .graphicsLayer {
                translationY = translateY.toPx()
                alpha = barAlpha
            },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 448.dp)
                .height(NAV_BAR_HEIGHT + 44.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(NAV_BAR_HEIGHT)
                    .shadow(
                        elevation = if (colors.isDark) 20.dp else 18.dp,
                        shape = RoundedCornerShape(30.dp),
                        ambientColor = Color.Black.copy(alpha = shadowAlpha),
                        spotColor = Color.Black.copy(alpha = shadowAlpha),
                    )
                    .clip(RoundedCornerShape(30.dp))
                    .border(1.dp, barBorder, RoundedCornerShape(30.dp))
                    .pointerInput(frostController) {
                        val longPressMs = viewConfiguration.longPressTimeoutMillis
                        awaitPointerEventScope {
                            while (true) {
                                val down = awaitPointerEvent(PointerEventPass.Initial)
                                if (down.changes.any { it.pressed && !it.previousPressed }) {
                                    val stillHeld = withTimeoutOrNull(longPressMs) {
                                        while (true) {
                                            val ev = awaitPointerEvent(PointerEventPass.Initial)
                                            if (ev.changes.none { it.pressed }) return@withTimeoutOrNull false
                                        }
                                        @Suppress("UNREACHABLE_CODE") true
                                    }
                                    if (stillHeld == null) {
                                        haptics?.contextClick()
                                        frostController.triggerManualMoment()
                                    }
                                }
                            }
                        }
                    }
                    .semantics { contentDescription = "Main" },
            ) {
                GlassPillBackdrop(
                    shape = RoundedCornerShape(30.dp),
                    progress = 1f,
                    hazeState = hazeState,
                    modifier = Modifier.fillMaxSize(),
                )
                // Seasonal frost scene drawn directly behind the nav icons (35% frost tint; icons stay at 100% opacity)
                IslandFrostOverlay(
                    controller = frostController,
                    holidayAnimationsEnabled = holidayAnimationsEnabled && effectivelyVisible,
                    islandHeight = NAV_BAR_HEIGHT,
                    isDark = colors.isDark,
                    modifier = Modifier.fillMaxSize(),
                )
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 6.dp),
                ) {
                    val colWidth = maxWidth / 5f
                    val pillWidth = 64.dp.coerceAtMost(colWidth - 4.dp)
                    val pillHeight = 44.dp
                    val targetPillX = colWidth * activeSlot + (colWidth - pillWidth) / 2f
                    val pillX by animateDpAsState(
                        targetValue = targetPillX,
                        animationSpec = if (reducedMotion) {
                            tween(0)
                        } else {
                            spring(stiffness = 500f, dampingRatio = 0.85f)
                        },
                        label = "sharedHighlightPill",
                    )

                    // Shared sliding highlight pill behind the active tab icon
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .offset { IntOffset(pillX.roundToPx(), 0) }
                            .width(pillWidth)
                            .height(pillHeight)
                            .clip(RoundedCornerShape(22.dp))
                            .background(pillBg),
                    )

                // 5 equal flex columns: Today, Wardrobe, Add, Looks, Profile
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // 1. Today — Momo cat glyph
                    IslandTabButton(
                        label = "Today",
                        isActive = currentTab == AppTab.TODAY,
                        role = Role.Tab,
                        testTag = "tab_today",
                        onClick = {
                            haptics?.tick()
                            frostController.triggerEarlyThaw()
                            onSelectTab(AppTab.TODAY)
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        MascotGlyph(
                            size = 26.dp,
                            tint = fgColor,
                            strokeWidth = 2.0f,
                            filled = currentTab == AppTab.TODAY,
                            innerColor = cutoutDetailColor,
                        )
                    }

                    // 2. Wardrobe — Lucide Shirt
                    IslandTabButton(
                        label = "Wardrobe",
                        isActive = currentTab == AppTab.WARDROBE,
                        role = Role.Tab,
                        testTag = "tab_wardrobe",
                        onClick = {
                            haptics?.tick()
                            frostController.triggerEarlyThaw()
                            onSelectTab(AppTab.WARDROBE)
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        ShirtGlyph(
                            size = 26.dp,
                            tint = fgColor,
                            filled = currentTab == AppTab.WARDROBE,
                        )
                    }

                    // 3. Add — Lucide PlusSquare (never becomes active)
                    val addDesc = if (pendingPhotoCount > 0) {
                        "Add clothes, $pendingPhotoCount waiting"
                    } else {
                        "Add clothes"
                    }
                    IslandTabButton(
                        label = addDesc,
                        isActive = false,
                        role = Role.Button,
                        testTag = "add_clothes_fab",
                        onClick = {
                            haptics?.tick()
                            frostController.triggerEarlyThaw()
                            onAddClick()
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center,
                        ) {
                            PlusSquareGlyph(
                                size = 26.dp,
                                tint = fgColor,
                            )
                            if (badgeScale.value > 0.01f && pendingPhotoCount > 0) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopCenter)
                                        .offset(x = 12.dp, y = 8.dp)
                                        .scale(badgeScale.value)
                                        .clip(CircleShape)
                                        .background(barBg)
                                        .padding(2.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .height(20.dp)
                                            .widthIn(min = 20.dp)
                                            .clip(CircleShape)
                                            .background(BadgeRed)
                                            .padding(horizontal = 5.dp),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            text = if (pendingPhotoCount > 99) "99+" else pendingPhotoCount.toString(),
                                            color = Color.White,
                                            fontSize = 12.sp /* QA-14: 12 sp minimum */,
                                            fontWeight = FontWeight.SemiBold,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFeatureSettings = "tnum",
                                                lineHeight = 12.sp,
                                            ),
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 4. Looks — Lucide Heart
                    IslandTabButton(
                        label = "Looks",
                        isActive = currentTab == AppTab.LOOKS,
                        role = Role.Tab,
                        testTag = "tab_looks",
                        onClick = {
                            haptics?.tick()
                            frostController.triggerEarlyThaw()
                            onSelectTab(AppTab.LOOKS)
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        HeartGlyph(
                            size = 26.dp,
                            tint = fgColor,
                            filled = currentTab == AppTab.LOOKS,
                        )
                    }

                    // 5. Profile — 30dp user avatar with ring & incomplete-profile dot
                    val profileActive = currentTab == AppTab.PROFILE
                    IslandTabButton(
                        label = if (profileNeedsSetup) "Profile, finish setup" else "Profile",
                        isActive = profileActive,
                        role = Role.Tab,
                        testTag = "tab_profile",
                        onClick = {
                            haptics?.tick()
                            frostController.triggerEarlyThaw()
                            onSelectTab(AppTab.PROFILE)
                        },
                        modifier = Modifier.weight(1f),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .clip(CircleShape)
                                    .border(
                                        width = if (profileActive) 2.dp else 1.5.dp,
                                        color = if (profileActive) fgColor else fgColor.copy(alpha = 0.15f),
                                        shape = CircleShape,
                                    )
                                    .padding(if (profileActive) 2.dp else 1.5.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                ClosetAvatar(
                                    styleIndex = avatarStyleIndex,
                                    avatarBase64 = avatarBase64,
                                    size = 27.dp,
                                )
                            }
                            if (profileNeedsSetup) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.BottomEnd)
                                        .offset(x = 2.dp, y = 2.dp)
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(barBg)
                                        .padding(2.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clip(CircleShape)
                                            .background(BadgeRed),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun IslandTabButton(
    label: String,
    isActive: Boolean,
    role: Role,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = spring(stiffness = 600f, dampingRatio = 0.41f),
        label = "tabPressScale",
    )

    Box(
        modifier = modifier
            .fillMaxHeight()
            .widthIn(min = 44.dp)
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(22.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                role = role,
                onClick = onClick,
            )
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .semantics {
                contentDescription = label
                if (role == Role.Tab) {
                    selected = isActive
                    if (isActive) stateDescription = "current page"
                }
            }
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/**
 * Lucide Shirt icon (24x24 viewBox, strokeWidth 2, round cap/join).
 */
@Composable
private fun ShirtGlyph(
    size: Dp = 26.dp,
    tint: Color,
    filled: Boolean = false,
) {
    Canvas(modifier = Modifier.size(size)) {
        val s = this.size.minDimension / 24f
        withTransform({ scale(s, s, Offset.Zero) }) {
            val shirtPath = Path().apply {
                // Matches Lucide Shirt path closely
                moveTo(20.38f, 3.46f)
                lineTo(16f, 2f)
                cubicTo(15.6f, 3.7f, 14f, 5f, 12f, 5f)
                cubicTo(10f, 5f, 8.4f, 3.7f, 8f, 2f)
                lineTo(3.62f, 3.46f)
                cubicTo(2.68f, 3.78f, 2.04f, 4.66f, 2.04f, 5.66f)
                lineTo(2.04f, 9f)
                cubicTo(2.04f, 10.1f, 2.94f, 11f, 4.04f, 11f)
                lineTo(6f, 11f)
                lineTo(6f, 20f)
                cubicTo(6f, 21.1f, 6.9f, 22f, 8f, 22f)
                lineTo(16f, 22f)
                cubicTo(17.1f, 22f, 18f, 21.1f, 18f, 20f)
                lineTo(18f, 11f)
                lineTo(19.96f, 11f)
                cubicTo(21.06f, 11f, 21.96f, 10.1f, 21.96f, 9f)
                lineTo(21.96f, 5.66f)
                cubicTo(21.96f, 4.66f, 21.32f, 3.78f, 20.38f, 3.46f)
                close()
            }
            if (filled) {
                drawPath(shirtPath, color = tint)
                drawPath(
                    shirtPath,
                    color = tint,
                    style = Stroke(width = 1.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            } else {
                drawPath(
                    shirtPath,
                    color = tint,
                    style = Stroke(width = 2.0f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        }
    }
}

/**
 * Lucide PlusSquare icon (24x24 viewBox, strokeWidth 2, round cap/join).
 */
@Composable
private fun PlusSquareGlyph(
    size: Dp = 26.dp,
    tint: Color,
) {
    Canvas(modifier = Modifier.size(size)) {
        val s = this.size.minDimension / 24f
        withTransform({ scale(s, s, Offset.Zero) }) {
            drawRoundRect(
                color = tint,
                topLeft = Offset(3f, 3f),
                size = Size(18f, 18f),
                cornerRadius = CornerRadius(4.2f, 4.2f),
                style = Stroke(width = 2.0f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawLine(
                color = tint,
                start = Offset(12f, 8f),
                end = Offset(12f, 16f),
                strokeWidth = 2.0f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = tint,
                start = Offset(8f, 12f),
                end = Offset(16f, 12f),
                strokeWidth = 2.0f,
                cap = StrokeCap.Round,
            )
        }
    }
}

/**
 * Lucide Heart icon (24x24 viewBox, strokeWidth 2, round cap/join).
 */
@Composable
private fun HeartGlyph(
    size: Dp = 26.dp,
    tint: Color,
    filled: Boolean = false,
) {
    Canvas(modifier = Modifier.size(size)) {
        val s = this.size.minDimension / 24f
        withTransform({ scale(s, s, Offset.Zero) }) {
            val heartPath = Path().apply {
                moveTo(19f, 14f)
                cubicTo(20.49f, 12.54f, 22f, 10.79f, 22f, 8.5f)
                cubicTo(22f, 5.46f, 19.54f, 3f, 16.5f, 3f)
                cubicTo(14.74f, 3f, 13.19f, 3.81f, 12f, 5.09f)
                cubicTo(10.81f, 3.81f, 9.26f, 3f, 7.5f, 3f)
                cubicTo(4.46f, 3f, 2f, 5.46f, 2f, 8.5f)
                cubicTo(2f, 10.8f, 3.5f, 12.55f, 5f, 14f)
                lineTo(12f, 21f)
                lineTo(19f, 14f)
                close()
            }
            if (filled) {
                drawPath(heartPath, color = tint)
                drawPath(
                    heartPath,
                    color = tint,
                    style = Stroke(width = 1.2f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            } else {
                drawPath(
                    heartPath,
                    color = tint,
                    style = Stroke(width = 2.0f, cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
        }
    }
}
