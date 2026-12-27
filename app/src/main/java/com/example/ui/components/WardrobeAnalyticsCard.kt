package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ClothingItem
import com.example.data.MostWornStat
import com.example.data.WardrobeAnalytics
import com.example.data.computeWardrobeAnalytics
import com.example.data.swatchFor
import com.example.ui.LocalHapticsManager
import com.example.ui.theme.ClosetTheme
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.hypot
import kotlin.math.min

private enum class AnalyticsChartTab(
    val label: String,
    val icon: ImageVector,
    val testTag: String,
) {
    CATEGORY("Category", Icons.Rounded.DonutLarge, "analytics_tab_category"),
    COLOR("Color", Icons.Rounded.Palette, "analytics_tab_color"),
    MOST_WORN("Most worn", Icons.Rounded.BarChart, "analytics_tab_most_worn"),
}

private data class DonutSlice(
    val key: String,
    val label: String,
    val value: Int,
    val fraction: Float,
    val color: Color,
    val needsOutline: Boolean = false,
)

@Composable
fun WardrobeAnalyticsCard(
    items: List<ClothingItem>,
    looksCount: Int,
    onRemoveSampleItems: () -> Unit,
    onItemClick: (String) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val colors = ClosetTheme.colors
    val haptics = LocalHapticsManager.current
    val analytics = remember(items, looksCount) { computeWardrobeAnalytics(items, looksCount) }
    val sampleCount = remember(items) { items.count { it.sampleItem } }
    var activeTabName by rememberSaveable { mutableStateOf(AnalyticsChartTab.CATEGORY.name) }
    val activeTab = remember(activeTabName) {
        AnalyticsChartTab.entries.firstOrNull { it.name == activeTabName } ?: AnalyticsChartTab.CATEGORY
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(28.dp))
            .testTag("wardrobe_analytics_card"),
        shape = RoundedCornerShape(28.dp),
        color = colors.card,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Wardrobe breakdown",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${analytics.totalItems} ${if (analytics.totalItems == 1) "piece" else "pieces"} · ${analytics.totalLooks} ${if (analytics.totalLooks == 1) "look" else "looks"}",
                        style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                        color = colors.mutedForeground,
                    )
                }
            }

            if (analytics.totalItems == 0) {
                EmptyAnalyticsState(
                    icon = Icons.Rounded.Checkroom,
                    title = "No pieces to chart yet",
                    body = "Add clothes to your wardrobe to see your category mix, color palette, and most-worn favourites.",
                )
            } else {
                // Compact summary KPI strip
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AnalyticsStatPill(
                        label = "Total wears",
                        value = analytics.totalWears.toString(),
                        modifier = Modifier.weight(1f),
                    )
                    AnalyticsStatPill(
                        label = "Top group",
                        value = analytics.topCategory?.category?.substringBefore(" /") ?: "—",
                        modifier = Modifier.weight(1f),
                    )
                    AnalyticsStatPill(
                        label = "Colors",
                        value = analytics.distinctColours.toString(),
                        modifier = Modifier.weight(1f),
                    )
                }

                // 3-tab segmented switcher
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(colors.muted)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    AnalyticsChartTab.entries.forEach { tab ->
                        val selected = tab == activeTab
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                )
                                .clickable(role = Role.Tab) {
                                    if (!selected) {
                                        haptics?.tick()
                                        activeTabName = tab.name
                                    }
                                }
                                .semantics {
                                    contentDescription = "${tab.label} chart"
                                }
                                .testTag(tab.testTag),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                ),
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 6.dp),
                            )
                        }
                    }
                }

                // Animated chart body
                AnimatedContent(
                    targetState = activeTab,
                    transitionSpec = {
                        fadeIn(tween(200)) togetherWith fadeOut(tween(140))
                    },
                    label = "wardrobeAnalyticsChart",
                ) { tab ->
                    when (tab) {
                        AnalyticsChartTab.CATEGORY -> CategoryBreakdownSection(analytics = analytics)
                        AnalyticsChartTab.COLOR -> ColorBreakdownSection(analytics = analytics)
                        AnalyticsChartTab.MOST_WORN -> MostWornSection(
                            mostWorn = analytics.mostWorn,
                            onItemClick = onItemClick,
                        )
                    }
                }
            }

            if (sampleCount > 0) {
                Button(
                    onClick = onRemoveSampleItems,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.muted,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                ) {
                    val label = if (sampleCount == 1) "Remove 1 sample item" else "Remove $sampleCount sample items"
                    Text(label, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun AnalyticsStatPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    val colors = ClosetTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(colors.muted.copy(alpha = 0.65f))
            .padding(horizontal = 10.dp, vertical = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = colors.mutedForeground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun CategoryBreakdownSection(
    analytics: WardrobeAnalytics,
) {
    val colors = ClosetTheme.colors
    val haptics = LocalHapticsManager.current
    var selectedCategory by remember { mutableStateOf<String?>(null) }

    val palette = listOf(
        MaterialTheme.colorScheme.primary,
        colors.coral,
        Color(0xFF4A7C6F),
        Color(0xFFD49A3A),
        Color(0xFF5D6FA3),
        Color(0xFF9C7A63),
        colors.mutedForeground,
    )

    val slices = remember(analytics.categories, palette) {
        analytics.categories
            .filter { it.count > 0 }
            .mapIndexed { idx, stat ->
                DonutSlice(
                    key = stat.category,
                    label = stat.category,
                    value = stat.count,
                    fraction = stat.fraction,
                    color = palette[idx % palette.size],
                )
            }
    }

    val selectedSlice = slices.firstOrNull { it.key == selectedCategory }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            InteractiveDonutChart(
                slices = slices,
                selectedKey = selectedCategory,
                centerPrimary = selectedSlice?.value?.toString() ?: analytics.totalItems.toString(),
                centerSecondary = selectedSlice?.let { "${it.label.substringBefore(" /")} · ${(it.fraction * 100f).toInt()}%" }
                    ?: if (analytics.totalItems == 1) "piece" else "pieces",
                onSliceTap = { key ->
                    haptics?.tick()
                    selectedCategory = if (selectedCategory == key) null else key
                },
                contentDescription = "Wardrobe breakdown donut chart by category",
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            analytics.categories.forEachIndexed { idx, stat ->
                val sliceColor = if (stat.count > 0) {
                    slices.firstOrNull { it.key == stat.category }?.color ?: palette[idx % palette.size]
                } else {
                    colors.muted
                }
                val isSelected = selectedCategory == stat.category && stat.count > 0
                AnalyticsLegendRow(
                    swatchColor = sliceColor,
                    needsOutline = false,
                    label = stat.category,
                    count = stat.count,
                    fraction = stat.fraction,
                    selected = isSelected,
                    enabled = stat.count > 0,
                    onClick = {
                        haptics?.tick()
                        selectedCategory = if (selectedCategory == stat.category) null else stat.category
                    },
                )
            }
        }
    }
}

@Composable
private fun ColorBreakdownSection(
    analytics: WardrobeAnalytics,
) {
    val colors = ClosetTheme.colors
    val haptics = LocalHapticsManager.current
    var selectedColour by remember { mutableStateOf<String?>(null) }

    val slices = remember(analytics.colours, colors.mutedForeground) {
        analytics.colours.map { stat ->
            val resolved = if (stat.isOtherBucket) colors.mutedForeground else swatchFor(stat.label)
            DonutSlice(
                key = stat.label,
                label = stat.label,
                value = stat.count,
                fraction = stat.fraction,
                color = resolved,
                needsOutline = resolved.luminance() > 0.72f,
            )
        }
    }

    val selectedSlice = slices.firstOrNull { it.key == selectedColour }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            InteractiveDonutChart(
                slices = slices,
                selectedKey = selectedColour,
                centerPrimary = selectedSlice?.value?.toString() ?: analytics.distinctColours.toString(),
                centerSecondary = selectedSlice?.let { "${it.label} · ${(it.fraction * 100f).toInt()}%" }
                    ?: if (analytics.distinctColours == 1) "color" else "colors",
                onSliceTap = { key ->
                    haptics?.tick()
                    selectedColour = if (selectedColour == key) null else key
                },
                contentDescription = "Wardrobe breakdown donut chart by color",
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            slices.forEach { slice ->
                AnalyticsLegendRow(
                    swatchColor = slice.color,
                    needsOutline = slice.needsOutline,
                    label = slice.label,
                    count = slice.value,
                    fraction = slice.fraction,
                    selected = selectedColour == slice.key,
                    enabled = true,
                    onClick = {
                        haptics?.tick()
                        selectedColour = if (selectedColour == slice.key) null else slice.key
                    },
                )
            }
        }
    }
}

@Composable
private fun InteractiveDonutChart(
    slices: List<DonutSlice>,
    selectedKey: String?,
    centerPrimary: String,
    centerSecondary: String,
    onSliceTap: (String) -> Unit,
    contentDescription: String,
) {
    val colors = ClosetTheme.colors
    var animateTrigger by remember { mutableStateOf(false) }
    LaunchedEffect(slices) { animateTrigger = true }
    val sweepProgress by animateFloatAsState(
        targetValue = if (animateTrigger) 1f else 0f,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "donutSweep",
    )

    val cardBg = colors.card
    val outlineColor = colors.border
    val emptyTrack = colors.muted

    Box(
        modifier = Modifier
            .size(196.dp)
            .semantics { this.contentDescription = contentDescription }
            .pointerInput(slices) {
                detectTapGestures { tap ->
                    if (slices.isEmpty()) return@detectTapGestures
                    val cx = size.width / 2f
                    val cy = size.height / 2f
                    val dx = tap.x - cx
                    val dy = tap.y - cy
                    val dist = hypot(dx, dy)
                    val outerRadius = min(size.width, size.height) / 2f
                    val innerRadius = outerRadius * 0.45f
                    if (dist < innerRadius || dist > outerRadius) return@detectTapGestures

                    var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat() + 90f
                    if (angle < 0f) angle += 360f
                    var cursor = 0f
                    for (slice in slices) {
                        val sweep = slice.fraction * 360f
                        if (angle >= cursor && angle < cursor + sweep) {
                            onSliceTap(slice.key)
                            break
                        }
                        cursor += sweep
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(196.dp)) {
            val baseStroke = 26.dp.toPx()
            val selectedExtra = 6.dp.toPx()
            val maxPad = (baseStroke + selectedExtra) / 2f + 2.dp.toPx()
            val diameter = min(size.width, size.height) - maxPad * 2f
            val topLeft = Offset((size.width - diameter) / 2f, (size.height - diameter) / 2f)
            val arcSize = Size(diameter, diameter)

            if (slices.isEmpty()) {
                drawArc(
                    color = emptyTrack,
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = baseStroke),
                )
                return@Canvas
            }

            val totalGapDeg = if (slices.size > 1) 2.5f else 0f
            var startAngle = -90f
            for (slice in slices) {
                val rawSweep = slice.fraction * 360f * sweepProgress
                val drawSweep = (rawSweep - totalGapDeg).coerceAtLeast(if (rawSweep > 0.5f) 0.5f else 0f)
                val isSelected = selectedKey == slice.key
                val isDimmed = selectedKey != null && !isSelected
                val strokeWidth = if (isSelected) baseStroke + selectedExtra else baseStroke
                val drawColor = if (isDimmed) slice.color.copy(alpha = 0.28f) else slice.color

                if (slice.needsOutline && !isDimmed) {
                    drawArc(
                        color = outlineColor,
                        startAngle = startAngle + totalGapDeg / 2f,
                        sweepAngle = drawSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth + 2.dp.toPx(), cap = StrokeCap.Butt),
                    )
                }

                drawArc(
                    color = drawColor,
                    startAngle = startAngle + totalGapDeg / 2f,
                    sweepAngle = drawSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Butt),
                )

                // Hairline separator on very light adjacent slices
                if (slices.size > 1) {
                    drawArc(
                        color = cardBg,
                        startAngle = startAngle,
                        sweepAngle = totalGapDeg * 0.4f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth + 4.dp.toPx(), cap = StrokeCap.Butt),
                    )
                }

                startAngle += rawSweep
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = centerPrimary,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
            Text(
                text = centerSecondary,
                style = MaterialTheme.typography.labelSmall,
                color = colors.mutedForeground,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun AnalyticsLegendRow(
    swatchColor: Color,
    needsOutline: Boolean,
    label: String,
    count: Int,
    fraction: Float,
    selected: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val colors = ClosetTheme.colors
    val animatedBar by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(500, easing = FastOutSlowInEasing),
        label = "legendBar_$label",
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.09f) else Color.Transparent,
        border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)) else null,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(swatchColor)
                        .then(
                            if (needsOutline) Modifier.border(1.dp, colors.border, CircleShape)
                            else Modifier,
                        ),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                    ),
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else colors.mutedForeground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = if (count > 0) "$count (${(fraction * 100f).toInt()}%)" else "0",
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = colors.mutedForeground,
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape)
                    .background(colors.muted),
            ) {
                if (animatedBar > 0f) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedBar.coerceIn(0.02f, 1f))
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .then(
                                if (needsOutline) Modifier.border(0.75.dp, colors.border, CircleShape)
                                else Modifier,
                            ),
                    )
                }
            }
        }
    }
}

@Composable
private fun MostWornSection(
    mostWorn: List<MostWornStat>,
    onItemClick: (String) -> Unit,
) {
    val colors = ClosetTheme.colors
    val haptics = LocalHapticsManager.current

    if (mostWorn.isEmpty()) {
        EmptyAnalyticsState(
            icon = Icons.Rounded.BarChart,
            title = "No wear history yet",
            body = "Log wears on your favorite items or save styled looks to see what you reach for most.",
        )
        return
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        mostWorn.forEachIndexed { index, stat ->
            val rawColor = if (stat.colour.isNotBlank()) swatchFor(stat.colour) else MaterialTheme.colorScheme.primary
            val barColor = if (rawColor.luminance() > 0.82f) MaterialTheme.colorScheme.primary else rawColor
            val barFraction by animateFloatAsState(
                targetValue = stat.fractionOfMax.coerceIn(0.06f, 1f),
                animationSpec = tween(550, easing = FastOutSlowInEasing),
                label = "mostWornBar_${stat.itemId}",
            )

            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .clickable(role = Role.Button) {
                        haptics?.tick()
                        onItemClick(stat.itemId)
                    }
                    .testTag("most_worn_row_${stat.itemId}"),
                shape = RoundedCornerShape(16.dp),
                color = colors.muted.copy(alpha = 0.45f),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(
                                    if (index == 0) MaterialTheme.colorScheme.primary else colors.card,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${index + 1}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = if (index == 0) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stat.name,
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = buildString {
                                    append(stat.category)
                                    if (stat.colour.isNotBlank()) append(" · ${stat.colour}")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.mutedForeground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = colors.card,
                        ) {
                            Text(
                                text = "${stat.wornCount}×",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.SemiBold,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Open ${stat.name}",
                            tint = colors.mutedForeground,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(colors.card),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(barFraction)
                                .height(8.dp)
                                .clip(CircleShape)
                                .background(barColor),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyAnalyticsState(
    icon: ImageVector,
    title: String,
    body: String,
) {
    val colors = ClosetTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .background(colors.muted.copy(alpha = 0.5f))
            .padding(horizontal = 20.dp, vertical = 22.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(28.dp),
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
        Text(
            text = body,
            style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
            color = colors.mutedForeground,
            textAlign = TextAlign.Center,
        )
    }
}
