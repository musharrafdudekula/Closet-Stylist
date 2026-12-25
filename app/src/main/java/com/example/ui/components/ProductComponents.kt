package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.example.ui.components.isReducedMotionEnabled
import kotlin.math.cos
import kotlin.math.sin
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.times
import com.example.data.ClothingItem
import com.example.data.EYEWEAR_SUBTYPES
import com.example.data.ImageUtils
import com.example.data.LocalImageCache
import com.example.data.isDarkGarment
import com.example.data.isLightGarment
import com.example.data.swatchFor
import com.example.ui.theme.ClosetTheme
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.math.abs

private val TileLightNormal = Color(0xFFEFECE7)
private val TileLightCharcoal = Color(0xFF2A292C)
private val TileDarkNormal = Color(0xFF232325)
private val TileDarkElevated = Color(0xFF5A5760) // QA-31: lighter, so dark garments stand out

/**
 * Picks product-tile background from theme and garment lightness (0..1) so white shirts
 * and black tees always maintain crisp figure-ground contrast.
 */
fun productTileBackground(isDarkTheme: Boolean, lightness: Float): Color = when {
    !isDarkTheme && isLightGarment(lightness) -> TileLightCharcoal
    !isDarkTheme -> TileLightNormal
    isDarkGarment(lightness) -> TileDarkElevated
    else -> TileDarkNormal
}

/**
 * Pure-Kotlin placement specification for flat-lay OutfitBoard slots (unit-testable).
 */
data class BoardSlotSpec(
    val item: ClothingItem,
    val leftPct: Float,
    val topPct: Float,
    val widthPct: Float,
    val heightPct: Float,
    val rotationDeg: Float,
    val drawOrder: Int,
)

fun deterministicAccessoryRotation(itemId: String): Float {
    val hash = abs(itemId.hashCode())
    val normalized = (hash % 17) - 8 // integers -8..8
    return normalized.toFloat()
}

private fun isEyewearItem(item: ClothingItem): Boolean {
    val sub = item.subtype.trim().lowercase(Locale.US)
    val name = item.name.trim().lowercase(Locale.US)
    return sub in EYEWEAR_SUBTYPES || "glass" in name || "shade" in name || "eyewear" in name
}

/**
 * Exact Template A (no layer) and Template B (with layer) flat-lay placement.
 * Draw order: bottom (0), shoes (1), top or set (2), layer (3), accessories (4).
 */
fun computeOutfitBoardSlots(items: List<ClothingItem>): List<BoardSlotSpec> {
    if (items.isEmpty()) return emptyList()

    val layer = items.firstOrNull { it.category == "Layer" }
    val hasLayer = layer != null
    val onePiece = items.firstOrNull { it.category == "One-piece / set" }
    val top = items.firstOrNull { it.category == "Top" }
    val bottom = items.firstOrNull { it.category == "Bottom" }
    val shoes = items.firstOrNull { it.category == "Shoes" }
    val accessories = items.filter { it.category == "Accessory" }
        .sortedByDescending { if (isEyewearItem(it)) 1 else 0 }
        .take(3)

    val slots = mutableListOf<BoardSlotSpec>()

    // 1. Bottom (drawOrder = 0)
    if (onePiece == null && bottom != null) {
        if (hasLayer) {
            slots.add(BoardSlotSpec(bottom, 10f, 46f, 30f, 50f, 0f, 0))
        } else {
            slots.add(BoardSlotSpec(bottom, 8f, 34f, 30f, 56f, 0f, 0))
        }
    }

    // 2. Shoes (drawOrder = 1)
    if (shoes != null) {
        if (hasLayer) {
            slots.add(BoardSlotSpec(shoes, 44f, 70f, 34f, 24f, 0f, 1))
        } else {
            slots.add(BoardSlotSpec(shoes, 38f, 66f, 36f, 26f, 0f, 1))
        }
    }

    // 3. One-piece / set OR Top (drawOrder = 2)
    if (onePiece != null) {
        slots.add(BoardSlotSpec(onePiece, 26f, 6f, 44f, 66f, 0f, 2))
    } else if (top != null) {
        if (hasLayer) {
            slots.add(BoardSlotSpec(top, 14f, 8f, 38f, 36f, 0f, 2))
        } else {
            slots.add(BoardSlotSpec(top, 30f, 6f, 42f, 40f, 0f, 2))
        }
    }

    // 4. Layer (drawOrder = 3)
    if (layer != null) {
        slots.add(BoardSlotSpec(layer, 50f, 6f, 40f, 40f, 0f, 3))
    }

    // 5. Accessories up to 3, eyewear first (drawOrder = 4)
    accessories.forEachIndexed { idx, acc ->
        val rot = deterministicAccessoryRotation(acc.id)
        when (idx) {
            0 -> if (hasLayer) {
                slots.add(BoardSlotSpec(acc, 64f, 50f, 28f, 16f, rot, 4))
            } else {
                slots.add(BoardSlotSpec(acc, 62f, 44f, 30f, 16f, rot, 4))
            }
            1 -> if (hasLayer) {
                slots.add(BoardSlotSpec(acc, 38f, 44f, 18f, 26f, rot, 4))
            } else {
                slots.add(BoardSlotSpec(acc, 36f, 46f, 20f, 30f, rot, 4))
            }
            2 -> if (hasLayer) {
                slots.add(BoardSlotSpec(acc, 74f, 58f, 18f, 18f, rot, 4))
            } else {
                slots.add(BoardSlotSpec(acc, 70f, 64f, 20f, 20f, rot, 4))
            }
        }
    }

    return slots.sortedBy { it.drawOrder }
}

/**
 * Loads an item's cached WebP image (thumb for grids, full cutout for hero/detail),
 * fetching from Firestore itemImages/{id} at most once per (itemId, imageVersion).
 */
@Composable
fun rememberItemBitmap(
    item: ClothingItem,
    preferFullCutout: Boolean,
    imageCache: LocalImageCache?,
    loadImageDoc: (suspend (String) -> com.example.data.ItemImage?)?,
): Bitmap? {
    val state by produceState<Bitmap?>(
        initialValue = remember(item.id, item.imageVersion, item.photoBase64, preferFullCutout) {
            when {
                item.hasImage && imageCache != null -> {
                    if (preferFullCutout) {
                        imageCache.getMemoryCutout(item.id, item.imageVersion)
                            ?: imageCache.getMemoryThumb(item.id, item.imageVersion)
                    } else {
                        imageCache.getMemoryThumb(item.id, item.imageVersion)
                    }
                }
                !item.photoBase64.isNullOrBlank() -> ImageUtils.getCachedBitmap(item.id, item.photoBase64)
                else -> null
            }
        },
        key1 = item.id,
        key2 = "${item.imageVersion}_${item.hasImage}_$preferFullCutout",
    ) {
        if (item.hasImage && imageCache != null) {
            val bmp = if (preferFullCutout) {
                imageCache.getOrDecodeCutout(item.id, item.imageVersion) {
                    val doc = loadImageDoc?.invoke(item.id)
                    doc?.also {
                        imageCache.putItemImages(item.id, item.imageVersion, it.cutout, it.thumb)
                    }?.cutout
                }
            } else {
                imageCache.getOrDecodeThumb(item.id, item.imageVersion) {
                    val doc = loadImageDoc?.invoke(item.id)
                    doc?.also {
                        imageCache.putItemImages(item.id, item.imageVersion, it.cutout, it.thumb)
                    }?.thumb
                }
            }
            if (bmp != null) {
                value = bmp
                return@produceState
            }
        }
        if (!item.photoBase64.isNullOrBlank()) {
            value = ImageUtils.getCachedBitmap(item.id, item.photoBase64)
        }
    }
    return state
}

/**
 * Clean garment silhouette with a soft grounded drop shadow beneath it.
 */
@Composable
fun CutoutWithShadow(
    bitmap: Bitmap,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    shadowOffsetY: Dp = 6.dp,
    shadowAlpha: Float = 0.25f,
) {
    val imageBmp = remember(bitmap) { bitmap.asImageBitmap() }
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Image(
            bitmap = imageBmp,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            colorFilter = ColorFilter.tint(Color.Black.copy(alpha = shadowAlpha)),
            modifier = Modifier
                .fillMaxSize()
                .offset(y = shadowOffsetY)
                .alpha(0.65f),
        )
        Image(
            bitmap = imageBmp,
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier.fillMaxSize(),
        )
    }
}

/**
 * Standard square product tile used everywhere a garment is shown.
 * Zero sparkle or AI badges. Adapts background to theme & garment lightness.
 */
@Composable
fun ProductTile(
    item: ClothingItem,
    imageCache: LocalImageCache? = null,
    loadImageDoc: (suspend (String) -> com.example.data.ItemImage?)? = null,
    cornerRadius: Dp = 24.dp,
    innerPaddingFraction: Float = 0.10f,
    preferFullCutout: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = ClosetTheme.colors
    val hasVisual = item.hasImage || !item.photoBase64.isNullOrBlank()
    val tileBg = if (hasVisual) {
        productTileBackground(colors.isDark, item.lightness)
    } else {
        productTileBackground(colors.isDark, 0.5f)
    }
    val bmp = rememberItemBitmap(
        item = item,
        preferFullCutout = preferFullCutout,
        imageCache = imageCache,
        loadImageDoc = loadImageDoc,
    )
    val shape = RoundedCornerShape(cornerRadius)

    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(tileBg),
        contentAlignment = Alignment.Center,
    ) {
        if (bmp != null) {
            val pad = maxWidth * innerPaddingFraction
            CutoutWithShadow(
                bitmap = bmp,
                contentDescription = item.name,
                shadowOffsetY = 6.dp,
                shadowAlpha = if (colors.isDark) 0.34f else 0.22f,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad),
            )
        } else if (hasVisual) {
            val pad = maxWidth * innerPaddingFraction
            ShimmerBox(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(pad),
                shape = RoundedCornerShape(cornerRadius / 2),
            )
        } else {
            // No image yet: keep colour swatch circle + name
            Column(
                modifier = Modifier
                    .fillMaxSize()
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
                        .shadow(4.dp, CircleShape)
                        .clip(CircleShape)
                        .background(swatch)
                        .border(1.dp, colors.border, CircleShape),
                )
                Text(
                    text = item.name,
                    style = MaterialTheme.typography.labelSmall.copy(lineHeight = 13.75.sp),
                    color = if (tileBg == TileLightCharcoal) Color.White else MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * Raw cutout tile preview used in review cards (from local Bitmap before upload).
 */
@Composable
fun LocalCutoutPreviewTile(
    bitmap: Bitmap?,
    lightness: Float,
    isLoading: Boolean,
    cornerRadius: Dp = 24.dp,
    isRoundedCropFallback: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = ClosetTheme.colors
    val tileBg = productTileBackground(colors.isDark, lightness)
    val shape = RoundedCornerShape(cornerRadius)
    BoxWithConstraints(
        modifier = modifier
            .aspectRatio(1f)
            .clip(shape)
            .background(tileBg),
        contentAlignment = Alignment.Center,
    ) {
        when {
            isLoading -> {
                ShimmerBox(modifier = Modifier.fillMaxSize(), shape = shape)
            }
            bitmap != null && !isRoundedCropFallback -> {
                CutoutWithShadow(
                    bitmap = bitmap,
                    contentDescription = "Detected garment cutout",
                    shadowOffsetY = 5.dp,
                    shadowAlpha = if (colors.isDark) 0.34f else 0.22f,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(maxWidth * 0.10f),
                )
            }
            bitmap != null -> {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = "Original cropped garment",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
            else -> {
                Icon(
                    imageVector = Icons.Rounded.Checkroom,
                    contentDescription = null,
                    tint = colors.mutedForeground,
                    modifier = Modifier.size(28.dp),
                )
            }
        }
    }
}

/**
 * Flat-lay Outfit Board using exact Template A (no layer) and Template B (with layer)
 * percentage placements, deterministic accessory rotation, and optional drop-in animation.
 */
@Composable
fun OutfitBoard(
    items: List<ClothingItem>,
    imageCache: LocalImageCache? = null,
    loadImageDoc: (suspend (String) -> com.example.data.ItemImage?)? = null,
    outerRadius: Dp = 32.dp,
    animateDropIn: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val colors = ClosetTheme.colors
    val bg = productTileBackground(colors.isDark, 0.5f)
    val shape = RoundedCornerShape(outerRadius)

    if (items.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(shape)
                .background(bg),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Checkroom,
                contentDescription = null,
                tint = colors.mutedForeground,
                modifier = Modifier.size(36.dp),
            )
        }
        return
    }

    val slots = remember(items) { computeOutfitBoardSlots(items) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(shape)
            .background(bg),
    ) {
        val boardW = maxWidth
        val boardH = maxHeight

        slots.forEachIndexed { idx, slot ->
            val dropAnim = remember(slot.item.id, animateDropIn) {
                Animatable(if (animateDropIn) 0f else 1f)
            }
            LaunchedEffect(slot.item.id, animateDropIn) {
                if (animateDropIn) {
                    delay(idx * 60L)
                    dropAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = spring(stiffness = 380f, dampingRatio = 0.67f),
                    )
                }
            }
            val progress = dropAnim.value
            val slotW = boardW * (slot.widthPct / 100f)
            val slotH = boardH * (slot.heightPct / 100f)
            val xOff = boardW * (slot.leftPct / 100f)
            val yOff = boardH * (slot.topPct / 100f)

            val bmp = rememberItemBitmap(
                item = slot.item,
                preferFullCutout = false,
                imageCache = imageCache,
                loadImageDoc = loadImageDoc,
            )

            Box(
                modifier = Modifier
                    .offset(x = xOff, y = yOff)
                    .size(width = slotW, height = slotH)
                    .graphicsLayer {
                        translationY = (1f - progress) * 12.dp.toPx()
                        alpha = progress
                        rotationZ = slot.rotationDeg
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (bmp != null) {
                    CutoutWithShadow(
                        bitmap = bmp,
                        contentDescription = slot.item.name,
                        shadowOffsetY = 5.dp,
                        shadowAlpha = if (colors.isDark) 0.36f else 0.22f,
                        modifier = Modifier.fillMaxSize(),
                    )
                } else {
                    val swatch = remember(slot.item.colour, slot.item.name) {
                        swatchFor(slot.item.colour.ifBlank { slot.item.name })
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(0.56f)
                            .aspectRatio(1f)
                            .shadow(4.dp, CircleShape)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(1.dp, colors.border, CircleShape),
                    )
                }
            }
        }
    }
}

val FavoriteStarGold = Color(0xFFF5B400)

/**
 * Reusable favorite star button (36dp visual circle inside a 48dp minimum touch target)
 * with spring pop animation (0.5 -> 1, stiffness 520, damping 0.24) and 4-star burst.
 */
@Composable
fun FavoriteStarButton(
    isFavorite: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    visualSize: Dp = 36.dp,
    iconSize: Dp = 20.dp,
    containerColor: Color = ClosetTheme.colors.card.copy(alpha = 0.80f),
    testTag: String = "favorite_star_button",
) {
    val colors = ClosetTheme.colors
    val context = LocalContext.current
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }

    val popScale = remember { Animatable(1f) }
    val burstProgress = remember { Animatable(0f) }

    LaunchedEffect(isFavorite) {
        if (isFavorite && !reducedMotion) {
            popScale.snapTo(0.5f)
            burstProgress.snapTo(0f)
            popScale.animateTo(
                targetValue = 1f,
                animationSpec = spring(stiffness = 520f, dampingRatio = 0.24f),
            )
            burstProgress.animateTo(
                targetValue = 1f,
                animationSpec = androidx.compose.animation.core.tween(durationMillis = 360),
            )
            burstProgress.snapTo(0f)
        } else {
            popScale.snapTo(1f)
            burstProgress.snapTo(0f)
        }
    }

    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics {
                contentDescription = if (isFavorite) "Remove from favorites" else "Add to favorites"
            }
            .testTag(testTag),
        contentAlignment = Alignment.Center,
    ) {
        // 4-star micro burst on activation
        val bp = burstProgress.value
        if (bp > 0f && bp < 1f && !reducedMotion) {
            val angles = listOf(45.0, 135.0, 225.0, 315.0)
            angles.forEach { deg ->
                val rad = Math.toRadians(deg)
                val dist = (14.dp + 12.dp * bp)
                val ox = dist * cos(rad).toFloat()
                val oy = dist * sin(rad).toFloat()
                Box(
                    modifier = Modifier
                        .offset(x = ox, y = oy)
                        .size(6.dp)
                        .graphicsLayer {
                            alpha = 1f - bp
                            scaleX = 1f - (bp * 0.4f)
                            scaleY = 1f - (bp * 0.4f)
                        }
                        .clip(CircleShape)
                        .background(FavoriteStarGold),
                )
            }
        }

        Box(
            modifier = Modifier
                .size(visualSize)
                .clip(CircleShape)
                .background(containerColor),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                contentDescription = null,
                tint = if (isFavorite) FavoriteStarGold else colors.mutedForeground,
                modifier = Modifier
                    .size(iconSize)
                    .graphicsLayer {
                        scaleX = popScale.value
                        scaleY = popScale.value
                    },
            )
        }
    }
}

/**
 * 24dp round selection checkbox placed top-right inset 8dp on tiles and outfit boards.
 */
@Composable
fun SelectionCheckboxOverlay(
    selected: Boolean,
    modifier: Modifier = Modifier,
) {
    val primary = MaterialTheme.colorScheme.primary
    val onPrimary = MaterialTheme.colorScheme.onPrimary
    Box(
        modifier = modifier
            .size(24.dp)
            .clip(CircleShape)
            .background(if (selected) primary else Color.Black.copy(alpha = 0.25f))
            .border(
                width = 2.dp,
                color = if (selected) primary else Color.White,
                shape = CircleShape,
            ),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = "Selected",
                tint = onPrimary,
                modifier = Modifier.size(14.dp),
            )
        }
    }
}
