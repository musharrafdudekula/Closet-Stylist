package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import android.text.format.DateFormat
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.example.data.GeneratedOutfit
import com.example.data.LOADING_MESSAGES
import com.example.data.MascotMood
import com.example.data.OCCASIONS
import com.example.data.SavedLook
import com.example.data.StylistMeta
import androidx.compose.ui.platform.LocalContext
import com.example.data.WorthAdding
import com.example.data.greetingForNow
import com.example.data.outfitKey
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.material.icons.rounded.OpenInNew
import com.example.data.NewBuySuggestion
import com.example.data.buildShoppingLinks
import com.example.data.ItemImage
import com.example.data.LocalImageCache
import com.example.ui.components.CollageSkeleton
import com.example.ui.components.FavoriteStarButton
import com.example.ui.components.MascotGlyph
import com.example.ui.components.MascotSays
import com.example.ui.components.NAV_CTA_BOTTOM_HIDDEN
import com.example.ui.components.NAV_CTA_BOTTOM_VISIBLE
import com.example.ui.components.ObserveNavBarScrollVisibility
import com.example.ui.components.OutfitBoard
import com.example.ui.components.SCREEN_BOTTOM_EXTRA_PADDING
import com.example.ui.components.ScreenScaffold
import com.example.ui.components.ShimmerBox
import com.example.ui.components.TalkToMomoPill
import com.example.ui.components.VoiceTranscribeIconButton
import com.example.ui.components.weatherIconVector
import com.example.ui.LocalHapticsManager
import com.example.ui.theme.ClosetTheme
import com.example.weather.WeatherUiState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.launch
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun TodayScreen(
    nickname: String,
    items: List<ClothingItem>,
    savedLooks: List<SavedLook>,
    itemsLoaded: Boolean,
    occasion: String,
    weather: String?,
    notes: String,
    requiredPieceId: String?,
    outfits: List<GeneratedOutfit>,
    worthAdding: WorthAdding?,
    meta: StylistMeta?,
    isLoading: Boolean,
    regeneratingIndex: Int?,
    savingOutfitKey: String?,
    boopLine: String?,
    scrollToResultsTick: Int,
    navBarVisible: Boolean = true,
    // QA-34: when offline, Style me is disabled with a clear label instead of doing nothing.
    isOnline: Boolean = true,
    anySheetOpen: Boolean = false,
    imageCache: LocalImageCache,
    loadImageDoc: suspend (String) -> ItemImage?,
    onNavBarVisibilityChange: (Boolean) -> Unit = {},
    onSelectOccasion: (String) -> Unit,
    weatherState: WeatherUiState = WeatherUiState(),
    onOpenWeatherSheet: () -> Unit = {},
    onRetryWeather: () -> Unit = {},
    onNotesChange: (String) -> Unit,
    onClearRequiredPiece: () -> Unit,
    onBoopMomo: () -> Unit,
    onGoToWardrobe: () -> Unit,
    onStyleMe: () -> Unit,
    onSaveToggle: (GeneratedOutfit) -> Unit,
    onFavoriteToggle: (GeneratedOutfit) -> Unit = {},
    onTryAnother: (Int) -> Unit,
    onOpenOutfit: (GeneratedOutfit, StylistMeta) -> Unit,
    onOpenFavoriteLook: (SavedLook) -> Unit = {},
    onSeeAllFavorites: () -> Unit = {},
    styleRemaining: Int = Int.MAX_VALUE,
    isExempt: Boolean = false,
    resetTimeLabel: String = "",
    sharedDailyLimitMessage: String? = null,
    onTalkToMomo: () -> Unit = {},
    onVoiceError: (String) -> Unit = {},
    includeNewBuys: Boolean = false,
    onToggleIncludeNewBuys: (Boolean) -> Unit = {},
    newBuys: List<NewBuySuggestion> = emptyList(),
    userCountryCode: String = "",
) {
    val colors = ClosetTheme.colors
    val haptics = LocalHapticsManager.current
    val scrollState = rememberScrollState()
    val scope = rememberCoroutineScope()
    var detailsExpanded by remember { mutableStateOf(notes.isNotBlank()) }
    var loadingLineIndex by remember { mutableIntStateOf(0) }

    val requiredItem = remember(items, requiredPieceId) {
        requiredPieceId?.let { id -> items.firstOrNull { it.id == id } }
    }

    LaunchedEffect(isLoading) {
        if (isLoading) {
            loadingLineIndex = 0
            while (true) {
                delay(1600L)
                loadingLineIndex = (loadingLineIndex + 1) % LOADING_MESSAGES.size
            }
        }
    }

    LaunchedEffect(scrollToResultsTick) {
        if (scrollToResultsTick > 0) {
            delay(120L)
            scrollState.animateScrollTo(scrollState.maxValue)
        }
    }

    val styleLimitReached = !isExempt && styleRemaining <= 0
    val wardrobeEmpty = itemsLoaded && items.isEmpty()
    val mood = when {
        isLoading -> MascotMood.THINKING
        styleLimitReached || sharedDailyLimitMessage != null -> MascotMood.SLEEPY
        outfits.isNotEmpty() -> MascotMood.HAPPY
        wardrobeEmpty -> MascotMood.SLEEPY
        else -> MascotMood.IDLE
    }

    val momoLine = when {
        sharedDailyLimitMessage != null -> sharedDailyLimitMessage
        styleLimitReached -> "That's all the styling for today. I'll be fresh again at $resetTimeLabel."
        boopLine != null -> boopLine
        isLoading -> LOADING_MESSAGES[loadingLineIndex]
        outfits.isNotEmpty() -> {
            val countWord = if (outfits.size == 1) "One look" else "${outfits.size} looks"
            val occ = (meta?.occasion ?: occasion).lowercase(Locale.US)
            "Ta-da! $countWord for $occ. Swipe through them."
        }
        wardrobeEmpty -> "Your closet is empty, so I've nothing to style yet. Add a few pieces?"
        requiredItem != null -> "Building everything around your ${requiredItem.name.lowercase(Locale.US)}."
        else -> {
            val shortCond = weatherState.shortConditionLabel
            val wPart = when {
                !shortCond.isNullOrBlank() && weatherState.selection.mode != com.example.weather.WeatherMode.MANUAL ->
                    ", looking ${shortCond.lowercase(Locale.US)} out"
                !weather.isNullOrBlank() && weather.length <= 28 ->
                    ", and ${weather.lowercase(Locale.US)} out"
                else -> ""
            }
            "$occasion it is$wPart. Tap Style me when you're ready."
        }
    }

    val savedKeys = remember(savedLooks) {
        savedLooks.map { outfitKey(it.itemIds) }.toSet()
    }
    val favoritedKeys = remember(savedLooks) {
        savedLooks.filter { it.favorite }.map { outfitKey(it.itemIds) }.toSet()
    }
    val favoriteLooks = remember(savedLooks) {
        savedLooks.filter { it.favorite }
            .sortedByDescending { it.favoritedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L }
    }
    val itemMap = remember(items) { items.associateBy { it.id } }

    ObserveNavBarScrollVisibility(
        scrollState = scrollState,
        sheetOpen = anySheetOpen,
        onVisibilityChange = onNavBarVisibilityChange,
    )

    val ctaBottomPadding by animateDpAsState(
        targetValue = if (navBarVisible) NAV_CTA_BOTTOM_VISIBLE else NAV_CTA_BOTTOM_HIDDEN,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "styleMeBottomPad",
    )

    Box(modifier = Modifier.fillMaxSize()) {
        ScreenScaffold(
            title = "Today",
            eyebrow = greetingForNow(nickname),
            scrollState = scrollState,
            bottomExtraPadding = SCREEN_BOTTOM_EXTRA_PADDING + 84.dp,
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(28.dp),
            ) {
                // 1. MascotSays
                MascotSays(
                    mood = mood,
                    line = momoLine,
                    onTap = onBoopMomo,
                    extraContent = {
                        Column(
                            modifier = Modifier.padding(top = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (wardrobeEmpty && boopLine == null && !isLoading && outfits.isEmpty()) {
                                Box(
                                    modifier = Modifier
                                        .offset(x = (-4).dp)
                                        .height(44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(onClick = onGoToWardrobe)
                                        .padding(horizontal = 4.dp),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    Text(
                                        text = "Go to wardrobe",
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                            TalkToMomoPill(onClick = onTalkToMomo)
                        }
                    },
                )

                // 2. Required piece banner
                if (requiredItem != null) {
                    Box(modifier = Modifier.padding(horizontal = 20.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(24.dp))
                                .background(colors.accent)
                                .padding(start = 16.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = "Styling around ${requiredItem.name}",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accentForeground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            IconButton(
                                onClick = onClearRequiredPiece,
                                modifier = Modifier.semantics { contentDescription = "Stop styling around this piece" },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = null,
                                    tint = colors.accentForeground,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }

                // 3. Occasion picker
                Column {
                    Text(
                        text = "What's the occasion?",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedForeground,
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )
                    Spacer(Modifier.height(10.dp))
                    val occListState = rememberLazyListState()
                    LaunchedEffect(occasion) {
                        val idx = OCCASIONS.indexOfFirst { it.label == occasion }
                        if (idx >= 0) occListState.animateScrollToItem((idx - 1).coerceAtLeast(0))
                    }
                    LazyRow(
                        state = occListState,
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        itemsIndexed(OCCASIONS) { _, opt ->
                            val selected = opt.label == occasion
                            val wiggle by animateFloatAsState(
                                targetValue = if (selected) 1f else 0f,
                                animationSpec = spring(stiffness = 420f, dampingRatio = 0.42f),
                                label = "occWiggle",
                            )
                            val cardBg = if (selected) MaterialTheme.colorScheme.primary else colors.card
                            val cardFg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                            val borderColor = if (selected) Color.Transparent else colors.border

                            Surface(
                                modifier = Modifier
                                    .width(104.dp)
                                    .height(96.dp)
                                    .then(
                                        if (selected) {
                                            Modifier.shadow(
                                                elevation = 12.dp,
                                                shape = RoundedCornerShape(22.dp),
                                                ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                                                spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                            )
                                        } else Modifier,
                                    )
                                    .clip(RoundedCornerShape(22.dp))
                                    .clickable(role = Role.Button, onClick = {
                                        haptics?.tick()
                                        onSelectOccasion(opt.label)
                                    })
                                    .testTag("occasion_${opt.label.lowercase(Locale.US).replace(" ", "_")}"),
                                shape = RoundedCornerShape(22.dp),
                                color = cardBg,
                                border = BorderStroke(1.dp, borderColor),
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.SpaceBetween,
                                    horizontalAlignment = Alignment.Start,
                                ) {
                                    Icon(
                                        imageVector = opt.icon,
                                        contentDescription = null,
                                        tint = cardFg,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .scale(0.95f + 0.14f * wiggle),
                                    )
                                    Text(
                                        text = opt.label,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            lineHeight = 17.5.sp,
                                        ),
                                        color = cardFg,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }

                // 3b. Wardrobe-only / Include new buys toggle
                WardrobeSourceToggle(
                    includeNewBuys = includeNewBuys,
                    onToggle = onToggleIncludeNewBuys,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )

                // 4. Live Weather card (optional, powered by Open-Meteo)
                val weatherContext = LocalContext.current
                val lastUpdatedLabel = remember(weatherState.forecast?.fetchedAtMs, weatherContext) {
                    val ts = weatherState.forecast?.fetchedAtMs ?: 0L
                    if (ts <= 0L) null else DateFormat.getTimeFormat(weatherContext).format(Date(ts))
                }
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    Text(
                        text = "Weather (optional)",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedForeground,
                    )
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = colors.card,
                        border = BorderStroke(1.dp, colors.border),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 56.dp)
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(role = Role.Button, onClick = onOpenWeatherSheet)
                            .testTag("today_weather_card"),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                if (weatherState.isLoading && weatherState.summaryText == null) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    val leadingIcon = if (
                                        weatherState.summaryText == null &&
                                        weatherState.selection.mode == com.example.weather.WeatherMode.AUTO
                                    ) {
                                        Icons.Rounded.LocationOn
                                    } else {
                                        weatherIconVector(weatherState.activeIcon)
                                    }
                                    Icon(
                                        imageVector = leadingIcon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    val summary = weatherState.summaryText
                                    Text(
                                        text = when {
                                            summary != null -> summary
                                            weatherState.isLoading -> "Checking live weather…"
                                            !weatherState.errorMessage.isNullOrBlank() -> weatherState.errorMessage
                                            else -> "Tap to add your city or weather"
                                        },
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = if (summary != null) MaterialTheme.colorScheme.onSurface else colors.mutedForeground,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (lastUpdatedLabel != null &&
                                        weatherState.selection.mode != com.example.weather.WeatherMode.MANUAL &&
                                        (weatherState.isOffline || weatherState.isFromCache)
                                    ) {
                                        val prefix = if (weatherState.isOffline) "Offline · last updated" else "Last updated"
                                        Text(
                                            text = "$prefix $lastUpdatedLabel",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.mutedForeground,
                                        )
                                    }
                                }
                                Surface(
                                    shape = CircleShape,
                                    color = if (weatherState.selection.isCustom) {
                                        colors.accent
                                    } else {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    },
                                ) {
                                    Text(
                                        text = weatherState.badgeLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = if (weatherState.selection.isCustom) {
                                            colors.accentForeground
                                        } else {
                                            MaterialTheme.colorScheme.primary
                                        },
                                        modifier = Modifier
                                            .padding(horizontal = 10.dp, vertical = 4.dp)
                                            .testTag("today_weather_badge"),
                                    )
                                }
                            }
                            if (!weatherState.errorMessage.isNullOrBlank() && weatherState.summaryText == null) {
                                TextButton(
                                    onClick = onRetryWeather,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .align(Alignment.End)
                                        .testTag("today_weather_retry_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Retry")
                                }
                            }
                        }
                    }
                }

                // 4b. Your favorites horizontal carousel (hidden when 0 favorites)
                // QA-29: don't insert this row while results are on screen; starring a look used
                // to push the whole page down under the user's finger.
                if (favoriteLooks.isNotEmpty() && outfits.isEmpty() && !isLoading) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Your favorites",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = MaterialTheme.colorScheme.onBackground,
                            )
                            Text(
                                text = "See all",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable(role = Role.Button, onClick = onSeeAllFavorites)
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                    .testTag("today_favorites_see_all"),
                            )
                        }
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            itemsIndexed(favoriteLooks, key = { _, l -> l.id }) { _, look ->
                                val resolved = remember(look.itemIds, itemMap) {
                                    look.itemIds.mapNotNull { itemMap[it] }
                                }
                                Column(
                                    modifier = Modifier
                                        .width(120.dp)
                                        // QA-27: small radius so the rounded corner no longer clips the title.
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable(role = Role.Button) { onOpenFavoriteLook(look) },
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    OutfitBoard(
                                        items = resolved,
                                        imageCache = imageCache,
                                        loadImageDoc = loadImageDoc,
                                        outerRadius = 20.dp,
                                        modifier = Modifier.size(120.dp),
                                    )
                                    Text(
                                        text = look.title,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onBackground,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(horizontal = 4.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. Collapsible Details input
                Column(modifier = Modifier.padding(horizontal = 20.dp)) {
                    if (!detailsExpanded) {
                        Row(
                            modifier = Modifier
                                .offset(x = (-4).dp)
                                .heightIn(min = 48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { detailsExpanded = true }
                                .padding(horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Add details",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    AnimatedVisibility(
                        visible = detailsExpanded,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically(),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Anything else I should know?",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedForeground,
                            )
                            OutlinedTextField(
                                value = notes,
                                onValueChange = onNotesChange,
                                placeholder = {
                                    Text(
                                        "Client lunch, lots of walking, no jeans…",
                                        color = colors.mutedForeground,
                                    )
                                },
                                singleLine = true,
                                shape = RoundedCornerShape(24.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = colors.card,
                                    unfocusedContainerColor = colors.card,
                                    focusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f) /* QA-10 */,
                                    unfocusedBorderColor = colors.inputBorder,
                                ),
                                textStyle = MaterialTheme.typography.bodyLarge,
                                trailingIcon = {
                                    VoiceTranscribeIconButton(
                                        onTranscribed = { spoken ->
                                            val updated = if (notes.isBlank()) spoken else "${notes.trimEnd()} $spoken"
                                            onNotesChange(updated)
                                        },
                                        onError = onVoiceError,
                                        testTag = "details_voice_button",
                                    )
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("details_input"),
                            )
                        }
                    }
                }

                // 6. Results section
                if (isLoading) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp)
                            .shadow(10.dp, RoundedCornerShape(28.dp)),
                        shape = RoundedCornerShape(28.dp),
                        color = colors.card,
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            CollageSkeleton()
                            ShimmerBox(
                                modifier = Modifier
                                    .padding(start = 4.dp, top = 16.dp)
                                    .fillMaxWidth(0.58f)
                                    .height(16.dp),
                                shape = CircleShape,
                            )
                            ShimmerBox(
                                modifier = Modifier
                                    .padding(start = 4.dp, top = 10.dp, bottom = 8.dp)
                                    .fillMaxWidth(0.83f)
                                    .height(16.dp),
                                shape = CircleShape,
                            )
                        }
                    }
                } else if (outfits.isNotEmpty()) {
                    val visibleWorthAdding = if (!includeNewBuys) worthAdding else null
                    val totalSlides = outfits.size + if (visibleWorthAdding != null) 1 else 0
                    val pagerState = rememberPagerState(pageCount = { totalSlides })

                    LaunchedEffect(outfits) {
                        if (pagerState.currentPage != 0) pagerState.scrollToPage(0)
                        if (outfits.isNotEmpty()) haptics?.click()
                    }

                    LaunchedEffect(pagerState) {
                        snapshotFlow { pagerState.settledPage }
                            .distinctUntilChanged()
                            .drop(1)
                            .collect { haptics?.tick() }
                    }

                    Column {
                        HorizontalPager(
                            state = pagerState,
                            contentPadding = PaddingValues(horizontal = 20.dp),
                            pageSpacing = 12.dp,
                            modifier = Modifier.fillMaxWidth(),
                        ) { page ->
                            if (page < outfits.size) {
                                val outfit = outfits[page]
                                val key = outfitKey(outfit.itemIds)
                                val outfitItems = outfit.itemIds.mapNotNull { itemMap[it] }
                                val isSaved = key in savedKeys
                                val isFavorited = key in favoritedKeys
                                val isSavingThis = savingOutfitKey == key
                                val isRegenThis = regeneratingIndex == page
                                val activeMeta = meta ?: StylistMeta(occasion, weather)

                                OutfitCarouselCard(
                                    outfit = outfit,
                                    index = page,
                                    total = outfits.size,
                                    items = outfitItems,
                                    imageCache = imageCache,
                                    loadImageDoc = loadImageDoc,
                                    isSaved = isSaved,
                                    isFavorited = isFavorited,
                                    isSaving = isSavingThis,
                                    isRegenerating = isRegenThis,
                                    disableRegen = regeneratingIndex != null || isLoading || styleLimitReached || sharedDailyLimitMessage != null,
                                    onOpenDetails = { onOpenOutfit(outfit, activeMeta) },
                                    onToggleSave = {
                                        if (!isSaved) haptics?.confirm()
                                        onSaveToggle(outfit)
                                    },
                                    onToggleFavorite = {
                                        if (!isFavorited) haptics?.confirm()
                                        onFavoriteToggle(outfit)
                                    },
                                    onTryAnother = {
                                        haptics?.tick()
                                        onTryAnother(page)
                                    },
                                )
                            } else if (visibleWorthAdding != null) {
                                WorthAddingCard(worthAdding = visibleWorthAdding)
                            }
                        }

                        if (totalSlides >= 2) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                repeat(totalSlides) { idx ->
                                    val active = pagerState.currentPage == idx
                                    val w by animateDpAsState(
                                        targetValue = if (active) 20.dp else 8.dp,
                                        animationSpec = tween(200),
                                        label = "dotWidth",
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                scope.launch { pagerState.animateScrollToPage(idx) }
                                            }
                                            .semantics { contentDescription = "Go to card ${idx + 1}" },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .width(w)
                                                .height(8.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    if (active) MaterialTheme.colorScheme.primary
                                                    else colors.mutedForeground.copy(alpha = 0.3f),
                                                ),
                                        )
                                    }
                                }
                            }
                        }

                        if (includeNewBuys && newBuys.isNotEmpty()) {
                            Spacer(Modifier.height(20.dp))
                            NewBuysSection(
                                newBuys = newBuys.take(3),
                                countryCode = userCountryCode,
                                modifier = Modifier.padding(horizontal = 20.dp),
                            )
                        }
                    }
                }
            }
        }

        // 7. Floating Style me CTA pinned above floating island nav bar (slides with bar)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                // QA-28: fade content out behind the floating button so text doesn't show
                // through above and below it.
                .background(
                    androidx.compose.ui.graphics.Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.35f to MaterialTheme.colorScheme.background.copy(alpha = 0.92f),
                        1f to MaterialTheme.colorScheme.background,
                    ),
                )
                .padding(top = 28.dp)
                .navigationBarsPadding()
                .padding(bottom = ctaBottomPadding, start = 20.dp, end = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (!isExempt && styleRemaining in 1..5 && sharedDailyLimitMessage == null) {
                Text(
                    text = if (styleRemaining == 1) "1 styling left today" else "$styleRemaining stylings left today",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 12.sp),
                    color = colors.mutedForeground,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(bottom = 6.dp),
                )
            }
            val buttonDisabled = isLoading || styleLimitReached || sharedDailyLimitMessage != null || !isOnline
            Button(
                onClick = {
                    haptics?.quickRise()
                    onStyleMe()
                },
                enabled = !buttonDisabled,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.coral,
                    contentColor = colors.coralForeground,
                    disabledContainerColor = if (styleLimitReached || sharedDailyLimitMessage != null) colors.muted else colors.coral.copy(alpha = 0.85f),
                    disabledContentColor = if (styleLimitReached || sharedDailyLimitMessage != null) colors.mutedForeground else colors.coralForeground,
                ),
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .then(
                        if (!styleLimitReached && sharedDailyLimitMessage == null) {
                            Modifier.shadow(
                                elevation = 16.dp,
                                shape = CircleShape,
                                ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                                spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                            )
                        } else Modifier,
                    )
                    .testTag("style_me_button"),
            ) {
                when {
                    isLoading -> {
                        Text(
                            text = "Styling",
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 17.sp),
                        )
                        Spacer(Modifier.width(8.dp))
                        BouncingDots(color = colors.coralForeground)
                    }
                    styleLimitReached || sharedDailyLimitMessage != null -> {
                        Text(
                            text = "Back at $resetTimeLabel",
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 17.sp),
                        )
                    }
                    else -> {
                        MascotGlyph(size = 22.dp, tint = colors.coralForeground)
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = when {
                    !isOnline -> "You're offline"
                    outfits.isNotEmpty() -> "Style me again"
                    else -> "Style me"
                },
                            style = MaterialTheme.typography.titleSmall.copy(fontSize = 17.sp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OutfitCarouselCard(
    outfit: GeneratedOutfit,
    index: Int,
    total: Int,
    items: List<ClothingItem>,
    imageCache: LocalImageCache,
    loadImageDoc: suspend (String) -> ItemImage?,
    isSaved: Boolean,
    isFavorited: Boolean,
    isSaving: Boolean,
    isRegenerating: Boolean,
    disableRegen: Boolean,
    onOpenDetails: () -> Unit,
    onToggleSave: () -> Unit,
    onToggleFavorite: () -> Unit,
    onTryAnother: () -> Unit,
) {
    val colors = ClosetTheme.colors
    val burstProgress = remember { Animatable(1f) }
    val heartScale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    val spinInfinite = rememberInfiniteTransition(label = "regenSpin")
    val spinAngle by spinInfinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(800, easing = LinearEasing), RepeatMode.Restart),
        label = "spin",
    )

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp)
            .shadow(
                elevation = 10.dp,
                shape = RoundedCornerShape(28.dp),
                ambientColor = Color.Black.copy(alpha = 0.06f),
                spotColor = Color.Black.copy(alpha = 0.12f),
            ),
        shape = RoundedCornerShape(28.dp),
        color = colors.card,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .clickable(onClick = onOpenDetails)
                    .semantics { contentDescription = "See details for ${outfit.title}" },
            ) {
                if (isRegenerating) {
                    CollageSkeleton()
                } else {
                    OutfitBoard(
                        items = items,
                        imageCache = imageCache,
                        loadImageDoc = loadImageDoc,
                        outerRadius = 28.dp,
                        animateDropIn = true,
                    )
                }
            }

            Column(modifier = Modifier.padding(start = 8.dp, end = 8.dp, top = 16.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    Text(
                        text = outfit.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = "${index + 1} of $total",
                        style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                        color = colors.mutedForeground,
                    )
                }

                if (outfit.why.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = outfit.why,
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 23.sp),
                        color = colors.mutedForeground,
                    )
                }

                if (outfit.tip.isNotBlank()) {
                    Spacer(Modifier.height(12.dp))
                    HorizontalDivider(thickness = 1.dp, color = colors.border)
                    Spacer(Modifier.height(12.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lightbulb,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(18.dp),
                        )
                        Text(
                            text = outfit.tip,
                            style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 23.sp),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Save button with 5-heart coral burst
                Box(
                    modifier = Modifier.weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Button(
                        onClick = {
                            if (!isSaved) {
                                scope.launch {
                                    burstProgress.snapTo(0f)
                                    burstProgress.animateTo(1f, tween(750))
                                }
                            }
                            scope.launch {
                                heartScale.snapTo(0.55f)
                                heartScale.animateTo(1f, spring(stiffness = 520f, dampingRatio = 0.35f))
                            }
                            onToggleSave()
                        },
                        enabled = !isSaving,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (isSaved) colors.coral else colors.muted,
                            contentColor = if (isSaved) colors.coralForeground else MaterialTheme.colorScheme.onSurface,
                        ),
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("save_outfit_button_$index"),
                    ) {
                        Icon(
                            imageVector = if (isSaved) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = null,
                            tint = if (isSaved) colors.coralForeground else colors.coral,
                            modifier = Modifier
                                .size(18.dp)
                                .scale(heartScale.value),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (isSaved) "Saved" else "Save",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }

                    // 5-heart burst overlay
                    if (burstProgress.value < 1f) {
                        val t = burstProgress.value
                        val alpha = (1f - t).coerceIn(0f, 1f)
                        val scale = 0.5f + 0.65f * t
                        for (n in -2..2) {
                            val xOff = (n * 20f * t).dp
                            val yOff = (-(38f + (abs(n) % 2) * 16f) * t).dp
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = colors.coral.copy(alpha = alpha),
                                modifier = Modifier
                                    .offset(x = xOff, y = yOff)
                                    .size(14.dp)
                                    .scale(scale),
                            )
                        }
                    }
                }

                // 48dp round Star button next to Save
                FavoriteStarButton(
                    isFavorite = isFavorited,
                    onClick = { if (!isSaving) onToggleFavorite() },
                    visualSize = 48.dp,
                    iconSize = 22.dp,
                    containerColor = colors.muted,
                    testTag = "favorite_outfit_button_$index",
                )

                // Try another button
                Button(
                    onClick = onTryAnother,
                    enabled = !disableRegen,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.muted,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                        disabledContainerColor = colors.muted.copy(alpha = 0.6f),
                        disabledContentColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                    ),
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("try_another_button_$index"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(if (isRegenerating) spinAngle else 0f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("Try another", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun WorthAddingCard(worthAdding: WorthAdding) {
    val colors = ClosetTheme.colors
    val primary = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 288.dp)
            .clip(RoundedCornerShape(28.dp))
            .background(colors.accent.copy(alpha = 0.5f))
            .drawBehind {
                drawRoundRect(
                    color = primary.copy(alpha = 0.5f),
                    cornerRadius = CornerRadius(28.dp.toPx(), 28.dp.toPx()),
                    style = Stroke(
                        width = 1.5.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f), 0f),
                    ),
                )
            }
            .padding(24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .shadow(6.dp, CircleShape)
                    .clip(CircleShape)
                    .background(colors.card),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.ShoppingBag,
                    contentDescription = null,
                    tint = primary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.height(20.dp))
            Text(
                text = "One piece worth adding",
                style = MaterialTheme.typography.bodySmall,
                color = colors.mutedForeground,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = worthAdding.name,
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = worthAdding.reason,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 23.sp),
                color = colors.mutedForeground,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun WardrobeSourceToggle(
    includeNewBuys: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ClosetTheme.colors
    val haptics = LocalHapticsManager.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = colors.muted,
        border = BorderStroke(1.dp, colors.border),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf(
                false to "My wardrobe only",
                true to "Include new buys",
            ).forEach { (value, label) ->
                val selected = includeNewBuys == value
                val testTag = if (value) "toggle_include_new_buys" else "toggle_wardrobe_only"
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(role = Role.RadioButton) {
                            haptics?.tick()
                            onToggle(value)
                        }
                        .testTag(testTag),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontSize = 13.sp,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NewBuysSection(
    newBuys: List<NewBuySuggestion>,
    countryCode: String,
    modifier: Modifier = Modifier,
) {
    val colors = ClosetTheme.colors
    val context = LocalContext.current
    val resolvedCountry = remember(countryCode) {
        countryCode.ifBlank { Locale.getDefault().country }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ShoppingBag,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "New buys to consider",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        newBuys.forEachIndexed { idx, item ->
            val links = remember(item.searchPhrase, resolvedCountry) {
                buildShoppingLinks(item.searchPhrase, resolvedCountry)
            }
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("new_buy_card_$idx"),
                shape = RoundedCornerShape(22.dp),
                color = colors.card,
                border = BorderStroke(1.dp, colors.border),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = colors.accent,
                        ) {
                            Text(
                                text = "New buy",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = colors.accentForeground,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            )
                        }
                        if (item.priceRange.isNotBlank()) {
                            Text(
                                text = item.priceRange,
                                style = MaterialTheme.typography.labelMedium.copy(fontFeatureSettings = "tnum"),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                    Text(
                        text = item.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = item.why,
                        style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                        color = colors.mutedForeground,
                    )
                    if (links.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            links.forEach { link ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = colors.muted,
                                    border = BorderStroke(1.dp, colors.border),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable(role = Role.Button) {
                                            runCatching {
                                                val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link.url))
                                                context.startActivity(intent)
                                            }
                                        }
                                        .testTag("new_buy_link_${idx}_${link.label.lowercase(Locale.US).replace(".", "_").replace(" ", "_")}"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = link.label,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                        )
                                        Icon(
                                            imageVector = Icons.Rounded.OpenInNew,
                                            contentDescription = "Open ${link.label}",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(14.dp),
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
private fun BouncingDots(color: Color) {
    val infinite = rememberInfiniteTransition(label = "dots")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(700, easing = LinearEasing), RepeatMode.Restart),
        label = "dotsPhase",
    )
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(3) { i ->
            val p = (phase + i * 0.17f) % 1f
            val dy = (-5f * sin(p * PI).toFloat().coerceAtLeast(0f)).dp
            Box(
                modifier = Modifier
                    .offset(y = dy)
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(color),
            )
        }
    }
}
