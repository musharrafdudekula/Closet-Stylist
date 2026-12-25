package com.example.ui.components

import android.os.Build
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.ui.theme.ClosetTheme
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.hazeBlur

val GLASS_TOP_BAR_HEIGHT: Dp = 52.dp
val GLASS_TOP_BAR_TOP_GAP: Dp = 8.dp
val GLASS_TOP_BAR_CORNER_RADIUS: Dp = 30.dp
val GLASS_TOP_BAR_CONTENT_TOP_PADDING: Dp = GLASS_TOP_BAR_TOP_GAP + GLASS_TOP_BAR_HEIGHT + 16.dp
val GLASS_TOP_SCRIM_EXTRA_HEIGHT: Dp = 28.dp

private val GlassDarkBase = Color(0xFF1C1C1F)
private val GlassLightBase = Color(0xFFFFFFFF)
private val GlassDarkBorder = Color(0x0FFFFFFF)
private val HeaderEaseOut = CubicBezierEasing(0.0f, 0.0f, 0.2f, 1.0f)

val LocalHazeState = compositionLocalOf<HazeState?> { null }

/**
 * Shared frosted glass surface layer matching both the floating island bottom navigation
 * bar and the floating [GlassTopBar].
 *
 * - On Android 12+ (`SDK_INT >= S`) with a non-null [hazeState], applies hardware-accelerated
 *   Haze blur behind a translucent surface tint.
 * - On Android below 12 (`SDK_INT < S`) or without a [hazeState], skips blur entirely and
 *   falls back to a crisp ~88% opacity surface.
 */
@Composable
fun GlassPillBackdrop(
    shape: Shape,
    progress: Float = 1f,
    hazeState: HazeState? = LocalHazeState.current,
    modifier: Modifier = Modifier,
) {
    val colors = ClosetTheme.colors
    val clamped = progress.coerceIn(0f, 1f)
    val supportsBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && hazeState != null
    val baseColor = if (colors.isDark) GlassDarkBase else GlassLightBase

    // Keep background nearly transparent at scroll top (0.04f) and fade up smoothly over 48dp
    val targetAlpha = if (supportsBlur) {
        if (colors.isDark) 0.68f else 0.74f
    } else {
        0.88f
    }
    val tintAlpha = 0.04f + (targetAlpha - 0.04f) * clamped

    Box(modifier = modifier.clip(shape)) {
        if (supportsBlur && hazeState != null) {
            val blurStyle = remember {
                HazeBlurStyle {
                    blurRadius(20.dp)
                }
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = clamped }
                    .hazeBlur(
                        input = HazeInput.Sources(hazeState),
                        style = blurStyle,
                    ),
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(baseColor.copy(alpha = tintAlpha)),
        )
    }
}

/**
 * Soft vertical gradient scrim from ~90% app background at the top edge to transparent,
 * covering the status bar height plus 28dp so scrolling content fades cleanly under the header.
 */
@Composable
fun GlassTopScrim(
    modifier: Modifier = Modifier,
) {
    val bgColor = MaterialTheme.colorScheme.background
    androidx.compose.foundation.layout.Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        bgColor.copy(alpha = 0.90f),
                        bgColor.copy(alpha = 0.55f),
                        Color.Transparent,
                    ),
                ),
            ),
    ) {
        Spacer(modifier = Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
        Spacer(modifier = Modifier.height(GLASS_TOP_SCRIM_EXTRA_HEIGHT))
    }
}

@Stable
class HeaderScrollState(
    val scrollProgress: Float,
    val isVisible: Boolean,
)

/**
 * Tracks both:
 * 1. `scrollProgress` (0f..1f over the first 48dp of scroll) to fade the frosted pill in.
 * 2. `isVisible` for directional hide/show: hides when scrolling down fast, immediately
 *    slides back in on upward scroll, and stays visible near the top or while sheets are open.
 */
@Composable
fun rememberHeaderScrollState(
    scrollState: ScrollState,
    sheetOpen: Boolean = false,
    hideOnFastScroll: Boolean = true,
): HeaderScrollState {
    val context = LocalContext.current
    val density = LocalDensity.current
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }
    val fadeDistancePx = with(density) { 48.dp.toPx() }.coerceAtLeast(1f)
    val topPinPx = with(density) { 72.dp.toPx() }
    val fastDeltaPx = with(density) { 10.dp.toPx() }
    val accumulatedHidePx = with(density) { 28.dp.toPx() }

    val progress by remember(scrollState, fadeDistancePx) {
        derivedStateOf { (scrollState.value / fadeDistancePx).coerceIn(0f, 1f) }
    }
    var isVisible by remember { mutableStateOf(true) }

    LaunchedEffect(scrollState, sheetOpen, reducedMotion, hideOnFastScroll) {
        if (sheetOpen || reducedMotion || !hideOnFastScroll) {
            isVisible = true
            return@LaunchedEffect
        }
        var lastScroll = scrollState.value
        var accumulatedDown = 0f
        snapshotFlow { scrollState.value }.collect { current ->
            val delta = current - lastScroll
            lastScroll = current
            when {
                current <= topPinPx -> {
                    accumulatedDown = 0f
                    isVisible = true
                }
                delta < -1 -> {
                    accumulatedDown = 0f
                    isVisible = true
                }
                delta > 0 -> {
                    if (delta >= fastDeltaPx) {
                        isVisible = false
                        accumulatedDown = 0f
                    } else {
                        accumulatedDown += delta
                        if (accumulatedDown >= accumulatedHidePx) {
                            isVisible = false
                        }
                    }
                }
            }
        }
    }

    return HeaderScrollState(scrollProgress = progress, isVisible = isVisible)
}

/**
 * Shared floating frosted-glass top header pill matching the bottom navigation island.
 *
 * Renders:
 * - A soft top gradient scrim behind the status bar + 28dp.
 * - A floating 52dp pill positioned 8dp below the status bar with 16dp horizontal margins,
 *   30dp corner radius, subtle 1dp border, matching shadow, and Haze frosted blur (API 31+)
 *   with an 88% opaque fallback below API 31.
 * - A 40dp circular back button (with >=48dp interactive touch target) when [onBack] is provided.
 * - Centered [title] (`titleMedium`, SemiBold) with an optional muted [subtitle] beside it
 *   (e.g. `"Outfits"` + `"8 outfits"`), ellipsizing cleanly on long strings.
 * - Optional trailing [actions] slot.
 */
@Composable
fun GlassTopBar(
    title: String,
    onBack: (() -> Unit)?,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    scrollProgress: Float = 1f,
    isVisible: Boolean = true,
    hazeState: HazeState? = LocalHazeState.current,
    backContentDescription: String = "Back",
    backTestTag: String = "glass_top_bar_back",
    titleEndReserve: Dp? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val colors = ClosetTheme.colors
    val context = LocalContext.current
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }
    val effectivelyVisible = isVisible || reducedMotion

    val pillShape = RoundedCornerShape(GLASS_TOP_BAR_CORNER_RADIUS)
    val borderColor = if (colors.isDark) GlassDarkBorder else colors.border
    val shadowAlpha = if (colors.isDark) 0.45f else 0.18f
    val clampedProgress = scrollProgress.coerceIn(0f, 1f)
    val fgColor = MaterialTheme.colorScheme.onBackground

    val translateY by animateDpAsState(
        targetValue = if (effectivelyVisible) 0.dp else -(GLASS_TOP_BAR_HEIGHT + GLASS_TOP_BAR_TOP_GAP + 56.dp),
        animationSpec = if (reducedMotion) tween(0) else tween(200, easing = HeaderEaseOut),
        label = "glassHeaderTranslateY",
    )
    val headerAlpha by animateFloatAsState(
        targetValue = if (effectivelyVisible) 1f else 0f,
        animationSpec = if (reducedMotion) tween(0) else tween(200, easing = HeaderEaseOut),
        label = "glassHeaderAlpha",
    )

    val startPadding = if (onBack != null) 54.dp else 20.dp
    val endPadding = titleEndReserve ?: if (onBack != null) 54.dp else 20.dp

    Box(
        modifier = modifier
            .fillMaxWidth()
            .zIndex(40f),
        contentAlignment = Alignment.TopCenter,
    ) {
        // Soft vertical top scrim covering status bar height + 28dp
        GlassTopScrim(modifier = Modifier.align(Alignment.TopCenter))

        // Floating glass pill
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(start = 16.dp, end = 16.dp, top = GLASS_TOP_BAR_TOP_GAP)
                .graphicsLayer {
                    translationY = translateY.toPx()
                    alpha = headerAlpha
                },
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 448.dp)
                    .height(GLASS_TOP_BAR_HEIGHT)
                    .shadow(
                        elevation = if (colors.isDark) (20f * (0.25f + 0.75f * clampedProgress)).dp
                        else (18f * (0.25f + 0.75f * clampedProgress)).dp,
                        shape = pillShape,
                        ambientColor = Color.Black.copy(alpha = shadowAlpha * (0.25f + 0.75f * clampedProgress)),
                        spotColor = Color.Black.copy(alpha = shadowAlpha * (0.25f + 0.75f * clampedProgress)),
                    )
                    .clip(pillShape)
                    .border(1.dp, borderColor, pillShape),
            ) {
                GlassPillBackdrop(
                    shape = pillShape,
                    progress = clampedProgress,
                    hazeState = hazeState,
                    modifier = Modifier.fillMaxSize(),
                )

                // Back button (40dp circular visual, >=48dp touch target)
                if (onBack != null) {
                    GlassBackIconButton(
                        enabled = effectivelyVisible,
                        onClick = onBack,
                        tint = fgColor,
                        contentDescriptionText = backContentDescription,
                        testTag = backTestTag,
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .padding(start = 2.dp),
                    )
                }

                // Centered title + optional muted subtitle
                Row(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(start = startPadding, end = endPadding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = fgColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false),
                    )
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.mutedForeground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            softWrap = false,
                        )
                    }
                }

                // Optional trailing actions slot
                Row(
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    content = actions,
                )
            }
        }
    }
}

@Composable
private fun GlassBackIconButton(
    enabled: Boolean,
    onClick: () -> Unit,
    tint: Color,
    contentDescriptionText: String,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    val colors = ClosetTheme.colors
    val context = LocalContext.current
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.88f else 1f,
        animationSpec = if (reducedMotion) tween(0) else spring(stiffness = 600f, dampingRatio = 0.41f),
        label = "glassBackPressScale",
    )
    val circleFill = if (colors.isDark) Color(0x14FFFFFF) else colors.muted.copy(alpha = 0.72f)

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .size(48.dp)
            .clip(CircleShape)
            .clickable(
                enabled = enabled,
                interactionSource = interactionSource,
                indication = null,
                role = Role.Button,
                onClick = onClick,
            )
            .semantics { contentDescription = contentDescriptionText }
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .clip(CircleShape)
                .background(circleFill),
            contentAlignment = Alignment.Center,
        ) {
            GlassArrowLeftGlyph(size = 20.dp, tint = tint)
        }
    }
}

/**
 * Lucide ArrowLeft icon (24x24 viewBox, strokeWidth 2, round cap/join) matching the nav bar glyphs.
 */
@Composable
private fun GlassArrowLeftGlyph(
    size: Dp = 20.dp,
    tint: Color,
) {
    Canvas(modifier = Modifier.size(size)) {
        val s = this.size.minDimension / 24f
        withTransform({ scale(s, s, Offset.Zero) }) {
            val chevron = Path().apply {
                moveTo(12f, 19f)
                lineTo(5f, 12f)
                lineTo(12f, 5f)
            }
            drawPath(
                chevron,
                color = tint,
                style = Stroke(width = 2.0f, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawLine(
                color = tint,
                start = Offset(19f, 12f),
                end = Offset(5f, 12f),
                strokeWidth = 2.0f,
                cap = StrokeCap.Round,
            )
        }
    }
}
