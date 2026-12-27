package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppTab
import com.example.data.COLLAGE_ORDER
import com.example.data.ClothingItem
import com.example.data.ImageUtils
import com.example.data.MAIN_CATEGORIES
import com.example.data.ToastMessage
import com.example.data.ToastType
import com.example.data.avatarPresetFor
import com.example.data.swatchFor
import com.example.ui.theme.ClosetTheme

@Composable
fun ShimmerBox(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
) {
    val colors = ClosetTheme.colors
    val infinite = rememberInfiniteTransition(label = "shimmer")
    val translate by infinite.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmerTranslate",
    )
    val base = colors.muted
    val highlight = colors.card.copy(alpha = 0.7f)
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    colors = listOf(base, highlight, base),
                    start = Offset(x = translate * 400f, y = 0f),
                    end = Offset(x = (translate + 0.8f) * 400f, y = 0f),
                ),
            ),
    )
}

@Composable
fun ClosetChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    count: Int? = null,
) {
    val colors = ClosetTheme.colors
    val haptics = com.example.ui.LocalHapticsManager.current
    val bg = if (selected) MaterialTheme.colorScheme.primary else colors.card
    val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else colors.border

    Box(
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(44.dp)
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, borderColor, CircleShape)
            .clickable(role = Role.Button) {
                haptics?.tick()
                onClick()
            }
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                maxLines = 1,
            )
            if (count != null) {
                Text(
                    text = count.toString(),
                    style = MaterialTheme.typography.labelMedium,
                    color = fg.copy(alpha = 0.7f),
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
fun ItemVisual(
    item: ClothingItem,
    showName: Boolean = true,
    transparentBackdrop: Boolean = false,
    contentPadding: Dp = 0.dp,
    modifier: Modifier = Modifier,
) {
    val colors = ClosetTheme.colors
    val bitmap = remember(item.id, item.photoBase64) {
        ImageUtils.getCachedBitmap(item.id, item.photoBase64)
    }

    if (bitmap != null) {
        val isCutout = item.cutout
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(if (transparentBackdrop) Color.Transparent else colors.card)
                .padding(if (isCutout) maxOf(contentPadding, 8.dp) else contentPadding),
            contentAlignment = Alignment.Center,
        ) {
            Image(
                bitmap = bitmap.asImageBitmap(),
                contentDescription = item.name,
                contentScale = if (isCutout) ContentScale.Fit else ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxSize()
                .background(if (transparentBackdrop) Color.Transparent else colors.card)
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically),
        ) {
            val swatch = remember(item.colour, item.name) {
                swatchFor(item.colour.ifBlank { item.name })
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth(0.44f)
                    .widthIn(max = 80.dp)
                    .aspectRatio(1f)
                    .shadow(
                        elevation = 4.dp,
                        shape = CircleShape,
                        ambientColor = Color.Black.copy(alpha = 0.08f),
                        spotColor = Color.Black.copy(alpha = 0.12f),
                    )
                    .clip(CircleShape)
                    .background(swatch)
                    .border(1.dp, colors.border, CircleShape),
            )
            if (showName) {
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.labelSmall.copy(
                        lineHeight = 13.75.sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun Collage(
    items: List<ClothingItem>,
    showNames: Boolean = true,
    tileRadius: Dp = 24.dp,
    outerRadius: Dp = 28.dp,
    modifier: Modifier = Modifier,
) {
    val colors = ClosetTheme.colors
    if (items.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(outerRadius))
                .background(colors.muted),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Checkroom,
                contentDescription = null,
                tint = colors.mutedForeground,
                modifier = Modifier.size(32.dp),
            )
        }
        return
    }

    val sorted = remember(items) {
        items.sortedBy { item ->
            val idx = COLLAGE_ORDER.indexOf(item.category)
            if (idx >= 0) idx else COLLAGE_ORDER.size
        }
    }
    val mainRaw = sorted.filter { it.category in MAIN_CATEGORIES }
    val sideRaw = sorted.filterNot { it.category in MAIN_CATEGORIES }
    val main = if (mainRaw.isEmpty()) sideRaw else mainRaw
    val side = if (mainRaw.isEmpty()) emptyList() else sideRaw

    Row(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(outerRadius))
            .background(colors.muted)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(3f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            main.forEach { item ->
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(tileRadius))
                        .background(colors.card),
                ) {
                    ItemVisual(item = item, showName = showNames)
                }
            }
        }
        if (side.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .weight(2f)
                    .fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                side.forEach { item ->
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(tileRadius))
                            .background(colors.card),
                    ) {
                        ItemVisual(item = item, showName = showNames)
                    }
                }
            }
        }
    }
}

/**
 * Artistic overlapping flat-lay board inspired by modern studio wardrobe apps.
 * Used when an outfit contains real photos/cutouts; gracefully falls back to [Collage]
 * for sample swatch items with no photos.
 */
@Composable
fun OutfitBoardCollage(
    items: List<ClothingItem>,
    outerRadius: Dp = 28.dp,
    modifier: Modifier = Modifier,
) {
    val colors = ClosetTheme.colors
    val hasAnyPhoto = remember(items) { items.any { !it.photoBase64.isNullOrBlank() } }
    if (!hasAnyPhoto || items.isEmpty()) {
        Collage(
            items = items,
            showNames = true,
            outerRadius = outerRadius,
            modifier = modifier,
        )
        return
    }

    val tops = remember(items) {
        items.filter { it.category == "Top" || it.category == "One-piece / set" }
    }
    val bottoms = remember(items) { items.filter { it.category == "Bottom" } }
    val layers = remember(items) { items.filter { it.category == "Layer" } }
    val shoes = remember(items) { items.filter { it.category == "Shoes" } }
    val accessories = remember(items) { items.filter { it.category == "Accessory" } }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1.02f)
            .clip(RoundedCornerShape(outerRadius))
            .background(colors.card)
            .padding(12.dp),
    ) {
        // Primary top / one-piece anchored upper-center
        val primaryTop = tops.firstOrNull() ?: layers.firstOrNull() ?: items.firstOrNull()
        primaryTop?.let { piece ->
            FlatLayPiece(
                item = piece,
                modifier = Modifier
                    .fillMaxWidth(0.50f)
                    .aspectRatio(0.92f)
                    .align(Alignment.TopCenter)
                    .offset(x = if (bottoms.isNotEmpty()) 10.dp else 0.dp, y = 2.dp),
            )
        }

        // Extra layer tucked upper-left
        val extraLayer = layers.firstOrNull { it.id != primaryTop?.id }
        extraLayer?.let { piece ->
            FlatLayPiece(
                item = piece,
                rotationDeg = -5f,
                modifier = Modifier
                    .fillMaxWidth(0.36f)
                    .aspectRatio(0.88f)
                    .align(Alignment.TopStart)
                    .offset(x = (-2).dp, y = 18.dp),
            )
        }

        // Bottoms anchored mid-left
        bottoms.firstOrNull()?.let { piece ->
            FlatLayPiece(
                item = piece,
                rotationDeg = -3f,
                modifier = Modifier
                    .fillMaxWidth(0.36f)
                    .aspectRatio(0.62f)
                    .align(Alignment.CenterStart)
                    .offset(x = 8.dp, y = 16.dp),
            )
        }

        // Shoes placed lower-center-right
        shoes.firstOrNull()?.let { piece ->
            FlatLayPiece(
                item = piece,
                rotationDeg = -6f,
                modifier = Modifier
                    .fillMaxWidth(0.42f)
                    .aspectRatio(1.22f)
                    .align(Alignment.BottomCenter)
                    .offset(x = 18.dp, y = (-12).dp),
            )
        }

        // Up to 2 accessories layered cleanly around foreground edges
        accessories.getOrNull(0)?.let { piece ->
            FlatLayPiece(
                item = piece,
                rotationDeg = 4f,
                modifier = Modifier
                    .fillMaxWidth(0.34f)
                    .aspectRatio(1.2f)
                    .align(Alignment.CenterEnd)
                    .offset(x = (-4).dp, y = 2.dp),
            )
        }
        accessories.getOrNull(1)?.let { piece ->
            FlatLayPiece(
                item = piece,
                rotationDeg = -6f,
                modifier = Modifier
                    .fillMaxWidth(0.30f)
                    .aspectRatio(0.82f)
                    .align(Alignment.BottomStart)
                    .offset(x = 26.dp, y = (-6).dp),
            )
        }
        accessories.getOrNull(2)?.let { piece ->
            FlatLayPiece(
                item = piece,
                rotationDeg = 5f,
                modifier = Modifier
                    .fillMaxWidth(0.24f)
                    .aspectRatio(1f)
                    .align(Alignment.TopEnd)
                    .offset(x = (-6).dp, y = 24.dp),
            )
        }
    }
}

@Composable
private fun FlatLayPiece(
    item: ClothingItem,
    rotationDeg: Float = 0f,
    modifier: Modifier = Modifier,
) {
    val colors = ClosetTheme.colors
    val shape = RoundedCornerShape(18.dp)
    if (item.cutout) {
        ItemVisual(
            item = item,
            showName = false,
            transparentBackdrop = true,
            contentPadding = 2.dp,
            modifier = modifier.rotate(rotationDeg),
        )
    } else {
        Box(
            modifier = modifier
                .rotate(rotationDeg)
                .shadow(
                    elevation = 8.dp,
                    shape = shape,
                    ambientColor = Color.Black.copy(alpha = 0.16f),
                    spotColor = Color.Black.copy(alpha = 0.22f),
                )
                .clip(shape)
                .background(colors.muted)
                .border(1.dp, colors.border, shape),
        ) {
            ItemVisual(item = item, showName = false)
        }
    }
}

@Composable
fun CollageSkeleton(modifier: Modifier = Modifier) {
    val colors = ClosetTheme.colors
    Row(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(28.dp))
            .background(colors.muted)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(3f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ShimmerBox(modifier = Modifier.weight(1f).fillMaxWidth())
            ShimmerBox(modifier = Modifier.weight(1f).fillMaxWidth())
        }
        Column(
            modifier = Modifier
                .weight(2f)
                .fillMaxHeight(),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            ShimmerBox(modifier = Modifier.weight(1f).fillMaxWidth())
            ShimmerBox(modifier = Modifier.weight(1f).fillMaxWidth())
            ShimmerBox(modifier = Modifier.weight(1f).fillMaxWidth())
        }
    }
}

@Composable
fun ClosetAvatar(
    styleIndex: Int,
    avatarBase64: String? = null,
    size: Dp = 64.dp,
    modifier: Modifier = Modifier,
) {
    val preset = remember(styleIndex) { avatarPresetFor(styleIndex) }
    val bmp = remember(avatarBase64) {
        ImageUtils.getCachedBitmap("avatar", avatarBase64)
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    colors = listOf(preset.startColor, preset.endColor),
                ),
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Profile photo",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(
                imageVector = preset.icon,
                contentDescription = preset.label,
                tint = Color.White,
                modifier = Modifier.size(size * 0.46f),
            )
        }
    }
}

@Composable
fun ScreenScaffold(
    title: String,
    eyebrow: String? = null,
    subtitle: String? = null,
    onBack: (() -> Unit)? = null,
    showLargeHeader: Boolean = onBack == null,
    showGlassTopBar: Boolean = onBack != null,
    scrollState: ScrollState = rememberScrollState(),
    topExtraPadding: Dp = if (showGlassTopBar) GLASS_TOP_BAR_CONTENT_TOP_PADDING else 20.dp,
    bottomExtraPadding: Dp = SCREEN_BOTTOM_EXTRA_PADDING,
    sheetOpen: Boolean = false,
    backTestTag: String = "glass_top_bar_back",
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = ClosetTheme.colors
    val headerScroll = rememberHeaderScrollState(
        scrollState = scrollState,
        sheetOpen = sheetOpen,
        hideOnFastScroll = showGlassTopBar,
    )
    val screenHazeState = rememberHazeState()

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        val systemNavBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Column(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(screenHazeState)
                // QA-25: shrink the scroll area above the keyboard so focused fields stay visible.
                .imePadding()
                .verticalScroll(scrollState)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(top = topExtraPadding, bottom = bottomExtraPadding + systemNavBottom),
        ) {
            if (showLargeHeader) {
                // Large header
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, bottom = 12.dp),
                ) {
                    if (!eyebrow.isNullOrBlank()) {
                        Text(
                            text = eyebrow,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.mutedForeground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Spacer(Modifier.height(2.dp))
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                }
            }

            content()
        }

        if (showGlassTopBar) {
            GlassTopBar(
                title = title,
                subtitle = subtitle,
                onBack = onBack,
                scrollProgress = headerScroll.scrollProgress,
                isVisible = headerScroll.isVisible,
                hazeState = screenHazeState,
                backTestTag = backTestTag,
                actions = actions,
                modifier = Modifier.align(Alignment.TopCenter),
            )
        } else {
            // Soft top scrim for home screens without a floating pill header
            GlassTopScrim(modifier = Modifier.align(Alignment.TopCenter))
        }
    }
}

@Composable
fun OfflineBanner(isOnline: Boolean, modifier: Modifier = Modifier) {
    val colors = ClosetTheme.colors
    AnimatedVisibility(
        visible = !isOnline,
        enter = slideInVertically { -it } + fadeIn(),
        exit = slideOutVertically { -it } + fadeOut(),
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(colors.accent)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                // QA-34: one short line, so the banner covers less of the screen heading.
                text = "You're offline · showing saved copies",
                style = MaterialTheme.typography.labelMedium,
                maxLines = 1,
                color = colors.accentForeground,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
fun ClosetToastHost(
    toast: ToastMessage?,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ClosetTheme.colors
    AnimatedVisibility(
        visible = toast != null,
        enter = slideInVertically { -it } + fadeIn(tween(180)),
        exit = slideOutVertically { -it } + fadeOut(tween(160)),
        modifier = modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(top = 12.dp, start = 20.dp, end = 20.dp),
    ) {
        if (toast != null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 440.dp)
                    .shadow(12.dp, RoundedCornerShape(24.dp))
                    .clickable(onClick = onDismiss),
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.background,
                border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (toast.type) {
                        ToastType.SUCCESS -> Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        ToastType.ERROR -> Icon(
                            imageVector = Icons.Rounded.ErrorOutline,
                            contentDescription = null,
                            tint = colors.destructive,
                            modifier = Modifier.size(20.dp),
                        )
                        ToastType.INFO -> Unit
                    }
                    Text(
                        text = toast.text,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f),
                    )
                    if (!toast.actionLabel.isNullOrBlank() && toast.onAction != null) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable(role = Role.Button) {
                                    val act = toast.onAction
                                    onDismiss()
                                    act.invoke()
                                }
                                .padding(horizontal = 12.dp, vertical = 6.dp)
                                .testTag("toast_action_button"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = toast.actionLabel,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// QA-23: runtime-permission helpers shared by the camera and microphone flows.
// ---------------------------------------------------------------------------------------------

/** Walks the ContextWrapper chain to the hosting Activity, if any. */
fun android.content.Context.findHostActivity(): android.app.Activity? {
    var ctx: android.content.Context? = this
    while (ctx is android.content.ContextWrapper) {
        if (ctx is android.app.Activity) return ctx
        ctx = ctx.baseContext
    }
    return null
}

/**
 * True when [permission] is denied and Android will no longer show its prompt
 * ("Don't allow" twice, or "Don't ask again"). Only meaningful right after a denial.
 */
fun isPermissionPermanentlyDenied(context: android.content.Context, permission: String): Boolean {
    val activity = context.findHostActivity() ?: return false
    val granted = androidx.core.content.ContextCompat.checkSelfPermission(context, permission) ==
        android.content.pm.PackageManager.PERMISSION_GRANTED
    return !granted &&
        !androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(activity, permission)
}

/** Opens this app's page in system Settings so the user can turn a permission back on. */
fun openAppPermissionSettings(context: android.content.Context) {
    val intent = android.content.Intent(
        android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        android.net.Uri.fromParts("package", context.packageName, null),
    ).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}
