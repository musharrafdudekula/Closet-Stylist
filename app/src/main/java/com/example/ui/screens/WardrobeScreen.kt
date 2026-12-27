package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.example.ui.LocalHapticsManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ClothingItem
import com.example.data.FavoriteSort
import com.example.data.ItemImage
import com.example.data.LocalImageCache
import com.example.data.MascotMood
import com.example.data.OutfitSort
import com.example.data.SavedLook
import com.example.data.UiState
import com.example.data.WardrobeAccessorySubFilter
import com.example.data.WardrobeCategoryTab
import com.example.data.WardrobeSection
import com.example.data.WardrobeSort
import com.example.data.WardrobeWearFilter
import com.example.data.itemMatchesAccessorySubFilter
import com.example.data.itemMatchesCategoryTab
import com.example.data.itemMatchesWearFilter
import com.example.ui.components.ClosetChip
import com.example.ui.components.FavoriteStarButton
import com.example.ui.components.FavoriteStarGold
import com.example.ui.components.GLASS_TOP_BAR_CORNER_RADIUS
import com.example.ui.components.GLASS_TOP_BAR_CONTENT_TOP_PADDING
import com.example.ui.components.GLASS_TOP_BAR_HEIGHT
import com.example.ui.components.GLASS_TOP_BAR_TOP_GAP
import com.example.ui.components.GlassPillBackdrop
import com.example.ui.components.GlassTopBar
import com.example.ui.components.GlassTopScrim
import com.example.ui.components.MomoMascot
import com.example.ui.components.NAV_CTA_BOTTOM_HIDDEN
import com.example.ui.components.NAV_CTA_BOTTOM_VISIBLE
import com.example.ui.components.ObserveNavBarScrollVisibility
import com.example.ui.components.OutfitBoard
import com.example.ui.components.ProductTile
import com.example.ui.components.SCREEN_BOTTOM_EXTRA_PADDING
import com.example.ui.components.SelectionCheckboxOverlay
import com.example.ui.components.ShimmerBox
import com.example.ui.components.WardrobeFilterSheet
import com.example.ui.components.isReducedMotionEnabled
import com.example.ui.components.rememberHeaderScrollState
import com.example.ui.theme.ClosetTheme
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun WardrobeScreen(
    itemsState: UiState<List<ClothingItem>>,
    looksState: UiState<List<SavedLook>>,
    section: WardrobeSection,
    sortOrder: WardrobeSort,
    outfitSort: OutfitSort,
    favoriteSort: FavoriteSort = FavoriteSort.RECENTLY_FAVORITED,
    itemsListView: Boolean,
    selectedCategoryTab: WardrobeCategoryTab,
    selectedAccessorySubFilter: WardrobeAccessorySubFilter,
    selectedColourFilter: String?,
    selectedPatternFilter: String?,
    selectedWearFilter: WardrobeWearFilter,
    selectedOutfitOccasion: String?,
    searchQuery: String,
    addingSample: Boolean,
    navBarVisible: Boolean = true,
    anySheetOpen: Boolean = false,
    isSelecting: Boolean = false,
    selectedItemIds: Set<String> = emptySet(),
    selectedLookIds: Set<String> = emptySet(),
    pendingDeleteItemIds: Set<String> = emptySet(),
    pendingDeleteLookIds: Set<String> = emptySet(),
    imageCache: LocalImageCache,
    loadImageDoc: suspend (String) -> ItemImage?,
    onNavBarVisibilityChange: (Boolean) -> Unit = {},
    onSectionSelect: (WardrobeSection) -> Unit,
    onCycleSort: () -> Unit,
    onSortSelect: (WardrobeSort) -> Unit,
    onCycleOutfitSort: () -> Unit,
    onCycleFavoriteSort: () -> Unit = {},
    onToggleItemsView: () -> Unit,
    onCategoryTabSelect: (WardrobeCategoryTab) -> Unit,
    onAccessorySubFilterSelect: (WardrobeAccessorySubFilter) -> Unit,
    onColourFilterSelect: (String?) -> Unit,
    onPatternFilterSelect: (String?) -> Unit,
    onWearFilterSelect: (WardrobeWearFilter) -> Unit,
    onOutfitOccasionSelect: (String?) -> Unit,
    onClearFilters: () -> Unit,
    onSearchChange: (String) -> Unit,
    onAddPiece: () -> Unit,
    onAddSampleWardrobe: () -> Unit,
    onRemoveSampleItems: () -> Unit,
    onItemClick: (ClothingItem) -> Unit,
    onLookClick: (SavedLook) -> Unit,
    onRemixLook: (SavedLook) -> Unit,
    onToggleFavoriteLook: (SavedLook) -> Unit = {},
    onEnterSelectionMode: () -> Unit = {},
    onExitSelectionMode: () -> Unit = {},
    onToggleItemSelected: (String) -> Unit = {},
    onSelectItemId: (String) -> Unit = {},
    onSetItemsSelectedBatch: (visibleIds: List<String>, selectAll: Boolean) -> Unit = { _, _ -> },
    onToggleLookSelected: (String) -> Unit = {},
    onSetLooksSelectedBatch: (visibleIds: List<String>, selectAll: Boolean) -> Unit = { _, _ -> },
    onRequestBulkDeleteItems: () -> Unit = {},
    onRequestBulkDeleteLooks: () -> Unit = {},
    onBulkSetFavorites: (ids: Set<String>, favorite: Boolean) -> Unit = { _, _ -> },
    onCreateOutfit: () -> Unit,
    onGoToStylist: () -> Unit,
    onBack: () -> Unit = {},
) {
    val colors = ClosetTheme.colors
    val context = LocalContext.current
    val reducedMotion = remember(context) { isReducedMotionEnabled(context) }
    var showSearchBar by remember { mutableStateOf(searchQuery.isNotEmpty()) }
    var showFilterSheet by rememberSaveable { mutableStateOf(false) }
    val scrollState = rememberScrollState()
    val wardrobeHazeState = rememberHazeState()
    val headerScroll = rememberHeaderScrollState(
        scrollState = scrollState,
        sheetOpen = anySheetOpen || showFilterSheet || isSelecting || showSearchBar,
        hideOnFastScroll = true,
    )

    BackHandler(enabled = isSelecting) {
        onExitSelectionMode()
    }

    val rawItemsList = (itemsState as? UiState.Success)?.data.orEmpty()
    val rawLooksList = (looksState as? UiState.Success)?.data.orEmpty()
    val itemsList = remember(rawItemsList, pendingDeleteItemIds) {
        if (pendingDeleteItemIds.isEmpty()) rawItemsList
        else rawItemsList.filterNot { it.id in pendingDeleteItemIds }
    }
    val looksList = remember(rawLooksList, pendingDeleteLookIds) {
        if (pendingDeleteLookIds.isEmpty()) rawLooksList
        else rawLooksList.filterNot { it.id in pendingDeleteLookIds }
    }
    val favoritesList = remember(looksList) {
        looksList.filter { it.favorite }
    }

    val filteredItems = remember(
        itemsList,
        selectedCategoryTab,
        selectedAccessorySubFilter,
        selectedColourFilter,
        selectedPatternFilter,
        selectedWearFilter,
        searchQuery,
    ) {
        val q = searchQuery.trim().lowercase(Locale.US)
        itemsList.filter { item ->
            val matchesCat = itemMatchesCategoryTab(item, selectedCategoryTab)
            val matchesSub = selectedCategoryTab != WardrobeCategoryTab.ACCESSORIES ||
                itemMatchesAccessorySubFilter(item, selectedAccessorySubFilter)
            val matchesColour = selectedColourFilter.isNullOrBlank() ||
                item.colour.equals(selectedColourFilter, ignoreCase = true)
            val matchesPattern = selectedPatternFilter.isNullOrBlank() ||
                item.pattern.equals(selectedPatternFilter, ignoreCase = true)
            val matchesWear = itemMatchesWearFilter(item, selectedWearFilter)
            val matchesQuery = q.isEmpty() ||
                item.name.lowercase(Locale.US).contains(q) ||
                item.colour.lowercase(Locale.US).contains(q) ||
                item.category.lowercase(Locale.US).contains(q) ||
                item.subtype.lowercase(Locale.US).contains(q) ||
                item.pattern.lowercase(Locale.US).contains(q) ||
                item.tags.any { it.lowercase(Locale.US).contains(q) }
            matchesCat && matchesSub && matchesColour && matchesPattern && matchesWear && matchesQuery
        }
    }

    val filteredLooks = remember(looksList, selectedOutfitOccasion, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.US)
        looksList.filter { look ->
            val matchesOcc = selectedOutfitOccasion.isNullOrBlank() ||
                look.occasion.equals(selectedOutfitOccasion, ignoreCase = true)
            val matchesQuery = q.isEmpty() ||
                look.title.lowercase(Locale.US).contains(q) ||
                look.occasion.lowercase(Locale.US).contains(q)
            matchesOcc && matchesQuery
        }
    }

    val filteredFavorites = remember(favoritesList, selectedOutfitOccasion, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.US)
        favoritesList.filter { look ->
            val matchesOcc = selectedOutfitOccasion.isNullOrBlank() ||
                look.occasion.equals(selectedOutfitOccasion, ignoreCase = true)
            val matchesQuery = q.isEmpty() ||
                look.title.lowercase(Locale.US).contains(q) ||
                look.occasion.lowercase(Locale.US).contains(q)
            matchesOcc && matchesQuery
        }
    }

    val hasActiveItemFilter = selectedCategoryTab != WardrobeCategoryTab.ALL ||
        selectedAccessorySubFilter != WardrobeAccessorySubFilter.ALL ||
        !selectedColourFilter.isNullOrBlank() ||
        !selectedPatternFilter.isNullOrBlank() ||
        selectedWearFilter != WardrobeWearFilter.ALL ||
        searchQuery.isNotBlank()

    val hasActiveOutfitFilter = !selectedOutfitOccasion.isNullOrBlank() || searchQuery.isNotBlank()

    val secondaryFilterCount = remember(
        selectedColourFilter,
        selectedPatternFilter,
        selectedWearFilter,
    ) {
        listOfNotNull(
            selectedColourFilter?.takeIf { it.isNotBlank() },
            selectedPatternFilter?.takeIf { it.isNotBlank() },
            selectedWearFilter.takeIf { it != WardrobeWearFilter.ALL },
        ).size
    }

    val countText = when (section) {
        WardrobeSection.ITEMS -> if (hasActiveItemFilter && itemsList.isNotEmpty()) {
            "${filteredItems.size} of ${itemsList.size} pieces"
        } else if (itemsList.size == 1) {
            "1 piece"
        } else {
            "${itemsList.size} pieces"
        }
        WardrobeSection.OUTFITS -> if (hasActiveOutfitFilter && looksList.isNotEmpty()) {
            "${filteredLooks.size} of ${looksList.size} outfits"
        } else if (looksList.size == 1) {
            "1 outfit"
        } else {
            "${looksList.size} outfits"
        }
        WardrobeSection.FAVORITES -> if (hasActiveOutfitFilter && favoritesList.isNotEmpty()) {
            "${filteredFavorites.size} of ${favoritesList.size} favorites"
        } else if (favoritesList.size == 1) {
            "1 favorite"
        } else {
            "${favoritesList.size} favorites"
        }
    }

    val visibleSelectionIds = remember(section, filteredItems, filteredLooks, filteredFavorites) {
        when (section) {
            WardrobeSection.ITEMS -> filteredItems.map { it.id }
            WardrobeSection.OUTFITS -> filteredLooks.map { it.id }
            WardrobeSection.FAVORITES -> filteredFavorites.map { it.id }
        }
    }
    val currentSelectedIds = if (section == WardrobeSection.ITEMS) selectedItemIds else selectedLookIds
    val selectedVisibleCount = remember(currentSelectedIds, visibleSelectionIds) {
        visibleSelectionIds.count { it in currentSelectedIds }
    }
    val allVisibleSelected = visibleSelectionIds.isNotEmpty() && selectedVisibleCount == visibleSelectionIds.size
    val selectedLooksResolved = remember(selectedLookIds, looksList) {
        looksList.filter { it.id in selectedLookIds }
    }
    val allSelectedAreFavorites = selectedLooksResolved.isNotEmpty() && selectedLooksResolved.all { it.favorite }

    val availableColours = remember(itemsList) {
        itemsList.map { it.colour.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase(Locale.US) }
            .sortedBy { it.lowercase(Locale.US) }
    }

    val availablePatterns = remember(itemsList) {
        itemsList.map { it.pattern.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase(Locale.US) }
            .sortedBy { it.lowercase(Locale.US) }
    }

    ObserveNavBarScrollVisibility(
        scrollState = scrollState,
        sheetOpen = anySheetOpen || showFilterSheet || isSelecting,
        onVisibilityChange = onNavBarVisibilityChange,
    )

    val createCtaBottomPadding by animateDpAsState(
        targetValue = if (navBarVisible) NAV_CTA_BOTTOM_VISIBLE else NAV_CTA_BOTTOM_HIDDEN,
        animationSpec = tween(if (reducedMotion) 0 else 220, easing = FastOutSlowInEasing),
        label = "wardrobeCreateBottomPad",
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .onPreviewKeyEvent { event ->
                if (isSelecting && event.type == KeyEventType.KeyDown && event.key == Key.Escape) {
                    onExitSelectionMode()
                    true
                } else {
                    false
                }
            },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(wardrobeHazeState)
                .verticalScroll(scrollState)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(
                    top = GLASS_TOP_BAR_CONTENT_TOP_PADDING,
                    bottom = com.example.ui.components.navIslandBottomPadding(extra = 72.dp),
                ),
        ) {
            // Centered Items · Outfits · Favorites switch (22sp semibold / medium muted 60%)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (isSelecting) 0f else 1f)
                    .padding(horizontal = 16.dp, vertical = 2.dp),
            ) {
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    WardrobeSection.entries.forEach { tab ->
                        val active = section == tab
                        val textColor by animateColorAsState(
                            targetValue = if (active) {
                                MaterialTheme.colorScheme.onBackground
                            } else {
                                colors.mutedForeground.copy(alpha = 0.60f)
                            },
                            animationSpec = tween(if (reducedMotion) 0 else 200),
                            label = "sectionText",
                        )
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clip(CircleShape)
                                .clickable(enabled = !isSelecting, role = Role.Tab) { onSectionSelect(tab) }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("wardrobe_tab_${tab.name.lowercase(Locale.US)}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = tab.label,
                                fontSize = 22.sp,
                                lineHeight = 28.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                letterSpacing = (-0.4).sp,
                                color = textColor,
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                    }
                }
            }

            // Collapsible search field
            AnimatedVisibility(visible = showSearchBar && !isSelecting) {
                // QA-33: focus the field (and open the keyboard) as soon as search opens.
                val searchFocus = remember { androidx.compose.ui.focus.FocusRequester() }
                androidx.compose.runtime.LaunchedEffect(Unit) {
                    kotlinx.coroutines.delay(150)
                    runCatching { searchFocus.requestFocus() }
                }
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchChange,
                    placeholder = {
                        Text(
                            text = when (section) {
                                WardrobeSection.ITEMS -> "Search your pieces"
                                WardrobeSection.OUTFITS -> "Search outfits"
                                WardrobeSection.FAVORITES -> "Search favorites"
                            },
                            color = colors.mutedForeground,
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = colors.mutedForeground,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    trailingIcon = if (searchQuery.isNotEmpty()) {
                        {
                            IconButton(
                                onClick = { onSearchChange("") },
                                modifier = Modifier.semantics { contentDescription = "Clear search" },
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = null,
                                    tint = colors.mutedForeground,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = colors.muted,
                        unfocusedContainerColor = colors.muted,
                        focusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        unfocusedBorderColor = Color.Transparent,
                    ),
                    textStyle = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 10.dp)
                        .focusRequester(searchFocus)
                        .testTag("wardrobe_search_input"),
                )
            }

            // 200ms crossfade + 0.96 -> 1 scale switch
            AnimatedContent(
                targetState = section,
                transitionSpec = {
                    if (reducedMotion) {
                        fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                    } else {
                        (fadeIn(tween(200)) + scaleIn(initialScale = 0.96f, animationSpec = tween(200))) togetherWith
                            fadeOut(tween(150))
                    }
                },
                label = "wardrobeSectionBody",
            ) { currentSection ->
                when (currentSection) {
                    WardrobeSection.ITEMS -> WardrobeItemsContent(
                        itemsState = itemsState,
                        visibleItems = itemsList,
                        filteredItems = filteredItems,
                        sortOrder = sortOrder,
                        isListView = itemsListView,
                        selectedCategoryTab = selectedCategoryTab,
                        selectedAccessorySubFilter = selectedAccessorySubFilter,
                        selectedColourFilter = selectedColourFilter,
                        selectedPatternFilter = selectedPatternFilter,
                        selectedWearFilter = selectedWearFilter,
                        secondaryFilterCount = secondaryFilterCount,
                        hasActiveItemFilter = hasActiveItemFilter,
                        searchQuery = searchQuery,
                        addingSample = addingSample,
                        isSelecting = isSelecting,
                        selectedItemIds = selectedItemIds,
                        reducedMotion = reducedMotion,
                        imageCache = imageCache,
                        loadImageDoc = loadImageDoc,
                        onCycleSort = onCycleSort,
                        onOpenFilterSheet = { showFilterSheet = true },
                        onToggleView = onToggleItemsView,
                        onEnterSelectionMode = onEnterSelectionMode,
                        onToggleItemSelected = onToggleItemSelected,
                        onSelectItemId = onSelectItemId,
                        onCategoryTabSelect = onCategoryTabSelect,
                        onAccessorySubFilterSelect = onAccessorySubFilterSelect,
                        onClearColour = { onColourFilterSelect(null) },
                        onClearPattern = { onPatternFilterSelect(null) },
                        onClearWear = { onWearFilterSelect(WardrobeWearFilter.ALL) },
                        onClearAllFilters = onClearFilters,
                        onAddPiece = onAddPiece,
                        onAddSampleWardrobe = onAddSampleWardrobe,
                        onRemoveSampleItems = onRemoveSampleItems,
                        onItemClick = onItemClick,
                    )

                    WardrobeSection.OUTFITS -> WardrobeOutfitsContent(
                        looksState = looksState,
                        allLooks = looksList,
                        filteredLooks = filteredLooks,
                        items = itemsList,
                        outfitSort = outfitSort,
                        selectedOccasion = selectedOutfitOccasion,
                        isSelecting = isSelecting,
                        selectedLookIds = selectedLookIds,
                        reducedMotion = reducedMotion,
                        imageCache = imageCache,
                        loadImageDoc = loadImageDoc,
                        onCycleSort = onCycleOutfitSort,
                        onOccasionSelect = onOutfitOccasionSelect,
                        onEnterSelectionMode = onEnterSelectionMode,
                        onToggleLookSelected = onToggleLookSelected,
                        onLookClick = onLookClick,
                        onRemixLook = onRemixLook,
                        onToggleFavoriteLook = onToggleFavoriteLook,
                        onGoToStylist = onGoToStylist,
                        onUploadPhoto = onAddPiece,
                    )

                    WardrobeSection.FAVORITES -> WardrobeFavoritesContent(
                        looksState = looksState,
                        allFavorites = favoritesList,
                        filteredFavorites = filteredFavorites,
                        items = itemsList,
                        favoriteSort = favoriteSort,
                        selectedOccasion = selectedOutfitOccasion,
                        isSelecting = isSelecting,
                        selectedLookIds = selectedLookIds,
                        reducedMotion = reducedMotion,
                        imageCache = imageCache,
                        loadImageDoc = loadImageDoc,
                        onCycleSort = onCycleFavoriteSort,
                        onOccasionSelect = onOutfitOccasionSelect,
                        onEnterSelectionMode = onEnterSelectionMode,
                        onToggleLookSelected = onToggleLookSelected,
                        onLookClick = onLookClick,
                        onRemixLook = onRemixLook,
                        onToggleFavoriteLook = onToggleFavoriteLook,
                        onGoToStylist = onGoToStylist,
                    )
                }
            }
        }

        // Shared floating frosted-glass top header (normal mode)
        if (!isSelecting) {
            GlassTopBar(
                title = section.label,
                subtitle = countText,
                onBack = onBack,
                scrollProgress = headerScroll.scrollProgress,
                isVisible = headerScroll.isVisible,
                hazeState = wardrobeHazeState,
                backTestTag = "wardrobe_back_button",
                actions = {
                    IconButton(
                        onClick = {
                            showSearchBar = !showSearchBar
                            if (!showSearchBar && searchQuery.isNotEmpty()) {
                                onSearchChange("")
                            }
                        },
                        enabled = headerScroll.isVisible || reducedMotion,
                        modifier = Modifier
                            .semantics { contentDescription = if (showSearchBar) "Close search" else "Search wardrobe" }
                            .testTag("wardrobe_search_toggle"),
                    ) {
                        Icon(
                            imageVector = if (showSearchBar) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
                modifier = Modifier.align(Alignment.TopCenter),
            )
        }

        // Matching floating frosted-glass Selection Mode header pill
        AnimatedVisibility(
            visible = isSelecting,
            enter = fadeIn(tween(if (reducedMotion) 0 else 140)),
            exit = fadeOut(tween(if (reducedMotion) 0 else 100)),
            modifier = Modifier.align(Alignment.TopCenter),
        ) {
            val selectedCount = currentSelectedIds.size
            val centerLabel = when {
                selectedCount > 0 -> "$selectedCount selected"
                section == WardrobeSection.ITEMS -> "Select items"
                else -> "Select outfits"
            }
            val pillShape = RoundedCornerShape(GLASS_TOP_BAR_CORNER_RADIUS)
            val borderColor = if (colors.isDark) Color(0x0FFFFFFF) else colors.border
            val shadowAlpha = if (colors.isDark) 0.45f else 0.18f
            Box(modifier = Modifier.fillMaxWidth()) {
                GlassTopScrim(modifier = Modifier.align(Alignment.TopCenter))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 16.dp, end = 16.dp, top = GLASS_TOP_BAR_TOP_GAP),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 448.dp)
                            .height(GLASS_TOP_BAR_HEIGHT)
                            .shadow(
                                elevation = if (colors.isDark) 20.dp else 18.dp,
                                shape = pillShape,
                                ambientColor = Color.Black.copy(alpha = shadowAlpha),
                                spotColor = Color.Black.copy(alpha = shadowAlpha),
                            )
                            .clip(pillShape)
                            .border(1.dp, borderColor, pillShape),
                    ) {
                        GlassPillBackdrop(
                            shape = pillShape,
                            progress = 1f,
                            hazeState = wardrobeHazeState,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 6.dp),
                        ) {
                            TextButton(
                                onClick = onExitSelectionMode,
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .heightIn(min = 48.dp)
                                    .testTag("selection_cancel_button"),
                            ) {
                                Text(
                                    text = "Cancel",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onBackground,
                                )
                            }

                            Text(
                                text = centerLabel,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .align(Alignment.Center)
                                    .testTag("selection_count_label"),
                            )

                            TextButton(
                                onClick = {
                                    if (section == WardrobeSection.ITEMS) {
                                        onSetItemsSelectedBatch(visibleSelectionIds, !allVisibleSelected)
                                    } else {
                                        onSetLooksSelectedBatch(visibleSelectionIds, !allVisibleSelected)
                                    }
                                },
                                enabled = visibleSelectionIds.isNotEmpty(),
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .heightIn(min = 48.dp)
                                    .testTag("selection_select_all_button"),
                            ) {
                                Text(
                                    text = if (allVisibleSelected) "Deselect all" else "Select all",
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = if (visibleSelectionIds.isNotEmpty()) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        colors.mutedForeground.copy(alpha = 0.4f)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }

        // Floating pill CTA ("Create" on Outfits, "Style" on Items) — hidden in selection mode
        if (!isSelecting && section != WardrobeSection.FAVORITES && (itemsList.isNotEmpty() || section == WardrobeSection.OUTFITS)) {
            Button(
                onClick = {
                    if (section == WardrobeSection.OUTFITS && itemsList.size >= 2) {
                        onCreateOutfit()
                    } else {
                        onGoToStylist()
                    }
                },
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.accent,
                    contentColor = colors.accentForeground,
                ),
                shape = RoundedCornerShape(20.dp),
                contentPadding = PaddingValues(horizontal = 18.dp, vertical = 0.dp),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(end = 20.dp, bottom = createCtaBottomPadding)
                    .height(50.dp)
                    .shadow(
                        elevation = 10.dp,
                        shape = RoundedCornerShape(20.dp),
                        ambientColor = Color.Black.copy(alpha = 0.22f),
                        spotColor = Color.Black.copy(alpha = 0.30f),
                    )
                    .testTag("wardrobe_create_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Checkroom,
                    contentDescription = null,
                    modifier = Modifier.size(19.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (section == WardrobeSection.OUTFITS) "Create" else "Style",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                )
            }
        }

        // Floating selection action bar (same pill geometry as ClosetFloatingNavBar)
        SelectionFloatingActionBar(
            visible = isSelecting,
            isItemsSection = section == WardrobeSection.ITEMS,
            selectedCount = currentSelectedIds.size,
            allSelectedAreFavorites = allSelectedAreFavorites,
            reducedMotion = reducedMotion,
            onToggleFavoriteBatch = {
                onBulkSetFavorites(selectedLookIds, !allSelectedAreFavorites)
            },
            onDeleteClick = {
                if (section == WardrobeSection.ITEMS) onRequestBulkDeleteItems()
                else onRequestBulkDeleteLooks()
            },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
        )
    }
    if (showFilterSheet) {
        WardrobeFilterSheet(
            selectedCategory = selectedCategoryTab,
            selectedColour = selectedColourFilter,
            selectedPattern = selectedPatternFilter,
            selectedWearFilter = selectedWearFilter,
            selectedSort = sortOrder,
            availableColours = availableColours,
            availablePatterns = availablePatterns,
            matchingCount = filteredItems.size,
            onCategorySelect = onCategoryTabSelect,
            onColourSelect = onColourFilterSelect,
            onPatternSelect = onPatternFilterSelect,
            onWearFilterSelect = onWearFilterSelect,
            onSortSelect = onSortSelect,
            onReset = onClearFilters,
            onDismiss = { showFilterSheet = false },
        )
    }
}

@Composable
private fun WardrobeCategoryTabsBar(
    items: List<ClothingItem>,
    selectedTab: WardrobeCategoryTab,
    onTabSelect: (WardrobeCategoryTab) -> Unit,
) {
    val colors = ClosetTheme.colors
    val counts = remember(items) {
        WardrobeCategoryTab.entries.associateWith { tab ->
            if (tab == WardrobeCategoryTab.ALL) items.size
            else items.count { itemMatchesCategoryTab(it, tab) }
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WardrobeCategoryTab.entries.forEach { tab ->
                val isSelected = selectedTab == tab
                val count = counts[tab] ?: 0
                val textColor by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.onBackground else colors.mutedForeground,
                    animationSpec = tween(180),
                    label = "catTabText",
                )
                val indicatorColor by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    animationSpec = tween(180),
                    label = "catTabIndicator",
                )
                Column(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(role = Role.Tab) { onTabSelect(tab) }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                        .testTag("wardrobe_category_tab_${tab.name.lowercase(Locale.US)}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                    ) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.titleSmall.copy(
                                fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = textColor,
                            maxLines = 1,
                        )
                        Text(
                            text = count.toString(),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else colors.mutedForeground.copy(alpha = 0.7f),
                            maxLines = 1,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .width(if (isSelected) 28.dp else 18.dp)
                            .height(2.5.dp)
                            .clip(CircleShape)
                            .background(indicatorColor),
                    )
                }
            }
        }
        HorizontalDivider(color = colors.border.copy(alpha = 0.65f))
    }
}

@Composable
private fun ItemsSortAndViewBar(
    sortLabel: String,
    activeFilterCount: Int,
    isListView: Boolean,
    showSelectButton: Boolean,
    onCycleSort: () -> Unit,
    onOpenFilterSheet: () -> Unit,
    onToggleView: () -> Unit,
    onEnterSelectionMode: () -> Unit,
) {
    val colors = ClosetTheme.colors
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onCycleSort)
                    .padding(horizontal = 8.dp, vertical = 10.dp)
                    .testTag("wardrobe_sort_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SwapVert,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = sortLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                )
            }

            Row(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .background(if (activeFilterCount > 0) colors.accent else Color.Transparent)
                    .clickable(role = Role.Button, onClick = onOpenFilterSheet)
                    .padding(horizontal = 8.dp, vertical = 8.dp)
                    .testTag("wardrobe_filter_button"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.FilterList,
                    contentDescription = null,
                    tint = if (activeFilterCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = if (activeFilterCount > 0) "Filter ($activeFilterCount)" else "Filter",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (activeFilterCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                )
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(
                onClick = onToggleView,
                modifier = Modifier
                    .semantics {
                        contentDescription = if (isListView) "Switch to grid view" else "Switch to list view"
                    }
                    .testTag("wardrobe_layout_toggle"),
            ) {
                Icon(
                    imageVector = if (isListView) Icons.Rounded.GridView else Icons.AutoMirrored.Rounded.FormatListBulleted,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.size(21.dp),
                )
            }
            if (showSelectButton) {
                TextButton(
                    onClick = onEnterSelectionMode,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("wardrobe_select_button"),
                ) {
                    Text(
                        text = "Select",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveFilterPill(
    label: String,
    onRemove: () -> Unit,
) {
    val colors = ClosetTheme.colors
    Row(
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .height(36.dp)
            .clip(CircleShape)
            .background(colors.accent)
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f), CircleShape)
            .clickable(role = Role.Button, onClick = onRemove)
            .padding(start = 12.dp, end = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.accentForeground,
            maxLines = 1,
        )
        Icon(
            imageVector = Icons.Rounded.Close,
            contentDescription = "Remove $label filter",
            tint = colors.accentForeground.copy(alpha = 0.8f),
            modifier = Modifier.size(14.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WardrobeItemsContent(
    itemsState: UiState<List<ClothingItem>>,
    visibleItems: List<ClothingItem>,
    filteredItems: List<ClothingItem>,
    sortOrder: WardrobeSort,
    isListView: Boolean,
    selectedCategoryTab: WardrobeCategoryTab,
    selectedAccessorySubFilter: WardrobeAccessorySubFilter,
    selectedColourFilter: String?,
    selectedPatternFilter: String?,
    selectedWearFilter: WardrobeWearFilter,
    secondaryFilterCount: Int,
    hasActiveItemFilter: Boolean,
    searchQuery: String,
    addingSample: Boolean,
    isSelecting: Boolean,
    selectedItemIds: Set<String>,
    reducedMotion: Boolean,
    imageCache: LocalImageCache,
    loadImageDoc: suspend (String) -> ItemImage?,
    onCycleSort: () -> Unit,
    onOpenFilterSheet: () -> Unit,
    onToggleView: () -> Unit,
    onEnterSelectionMode: () -> Unit,
    onToggleItemSelected: (String) -> Unit,
    onSelectItemId: (String) -> Unit,
    onCategoryTabSelect: (WardrobeCategoryTab) -> Unit,
    onAccessorySubFilterSelect: (WardrobeAccessorySubFilter) -> Unit,
    onClearColour: () -> Unit,
    onClearPattern: () -> Unit,
    onClearWear: () -> Unit,
    onClearAllFilters: () -> Unit,
    onAddPiece: () -> Unit,
    onAddSampleWardrobe: () -> Unit,
    onRemoveSampleItems: () -> Unit,
    onItemClick: (ClothingItem) -> Unit,
) {
    val colors = ClosetTheme.colors
    val haptics = LocalHapticsManager.current
    when (itemsState) {
        is UiState.Loading -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                repeat(4) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        repeat(3) {
                            ShimmerBox(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f),
                                shape = RoundedCornerShape(24.dp),
                            )
                        }
                    }
                }
            }
        }

        is UiState.Error -> {
            Text(
                text = "Your wardrobe couldn't be loaded. Pull down to refresh or try again shortly.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedForeground,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
            )
        }

        is UiState.Success -> {
            val items = visibleItems
            if (items.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 32.dp, end = 32.dp, top = 40.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    MomoMascot(mood = MascotMood.SLEEPY, size = 128.dp)
                    Spacer(Modifier.height(22.dp))
                    Text(
                        text = "Add photos of you",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = "Pick photos from your gallery and Momo separates every piece into clean cutouts on your phone.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedForeground,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(24.dp))
                    Button(
                        onClick = onAddPiece,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.coral,
                            contentColor = colors.coralForeground,
                        ),
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .shadow(8.dp, CircleShape)
                            .testTag("add_first_piece_button"),
                    ) {
                        Text("Choose from gallery", style = MaterialTheme.typography.titleSmall)
                    }
                    Spacer(Modifier.height(10.dp))
                    Button(
                        onClick = onAddSampleWardrobe,
                        enabled = !addingSample,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.card,
                            contentColor = MaterialTheme.colorScheme.primary,
                        ),
                        shape = CircleShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .shadow(6.dp, CircleShape)
                            .alpha(if (addingSample) 0.6f else 1f)
                            .testTag("try_sample_wardrobe_button"),
                    ) {
                        Text(
                            text = if (addingSample) "Adding…" else "Try a sample wardrobe",
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                }
            } else {
                val sampleCount = remember(items) { items.count { it.sampleItem } }
                val filteredAndSorted = remember(filteredItems, sortOrder) {
                    when (sortOrder) {
                        WardrobeSort.MOST_RECENT -> filteredItems.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                        WardrobeSort.OLDEST -> filteredItems.sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                        WardrobeSort.MOST_WORN -> filteredItems.sortedByDescending { maxOf(it.wornCount, it.allPhotoIds.size) }
                        WardrobeSort.COLOUR -> filteredItems.sortedBy { it.colour.lowercase(Locale.US) }
                    }
                }
                val accessorySubFilters = remember(items) {
                    WardrobeAccessorySubFilter.entries.filter { sub ->
                        sub == WardrobeAccessorySubFilter.ALL || items.any { itemMatchesAccessorySubFilter(it, sub) }
                    }
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    // Always-visible category tabs with item counts
                    WardrobeCategoryTabsBar(
                        items = items,
                        selectedTab = selectedCategoryTab,
                        onTabSelect = onCategoryTabSelect,
                    )

                    // Optional accessory sub-type chips when Accessories tab is selected
                    AnimatedVisibility(
                        visible = selectedCategoryTab == WardrobeCategoryTab.ACCESSORIES && accessorySubFilters.size > 2,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 2.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            accessorySubFilters.forEach { sub ->
                                ClosetChip(
                                    label = sub.label,
                                    selected = selectedAccessorySubFilter == sub,
                                    onClick = { onAccessorySubFilterSelect(sub) },
                                )
                            }
                        }
                    }

                    ItemsSortAndViewBar(
                        sortLabel = sortOrder.label,
                        activeFilterCount = secondaryFilterCount,
                        isListView = isListView,
                        showSelectButton = !isSelecting && filteredAndSorted.isNotEmpty(),
                        onCycleSort = onCycleSort,
                        onOpenFilterSheet = onOpenFilterSheet,
                        onToggleView = onToggleView,
                        onEnterSelectionMode = onEnterSelectionMode,
                    )

                    // Active secondary filter pills
                    AnimatedVisibility(visible = secondaryFilterCount > 0) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(start = 16.dp, end = 16.dp, bottom = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            selectedColourFilter?.takeIf { it.isNotBlank() }?.let { col ->
                                ActiveFilterPill(
                                    label = col.replaceFirstChar {
                                        if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString()
                                    },
                                    onRemove = onClearColour,
                                )
                            }
                            selectedPatternFilter?.takeIf { it.isNotBlank() }?.let { pat ->
                                ActiveFilterPill(
                                    label = pat.replaceFirstChar {
                                        if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString()
                                    },
                                    onRemove = onClearPattern,
                                )
                            }
                            if (selectedWearFilter != WardrobeWearFilter.ALL) {
                                ActiveFilterPill(
                                    label = selectedWearFilter.label,
                                    onRemove = onClearWear,
                                )
                            }
                            TextButton(
                                onClick = onClearAllFilters,
                                modifier = Modifier.height(48.dp),
                            ) {
                                Text(
                                    text = "Clear all",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    }

                    if (sampleCount > 0) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                                .clip(RoundedCornerShape(22.dp))
                                .background(colors.accent)
                                .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = if (sampleCount == 1) "1 sample piece" else "$sampleCount sample pieces",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.accentForeground,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = onRemoveSampleItems,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.card,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 14.dp),
                                modifier = Modifier.height(40.dp),
                            ) {
                                Text("Remove", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }

                    if (filteredAndSorted.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 48.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = if (selectedCategoryTab != WardrobeCategoryTab.ALL && secondaryFilterCount == 0 && searchQuery.isBlank()) {
                                    "No ${selectedCategoryTab.label} yet"
                                } else {
                                    "Nothing matches those filters"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground,
                                textAlign = TextAlign.Center,
                            )
                            Text(
                                text = if (selectedCategoryTab != WardrobeCategoryTab.ALL && secondaryFilterCount == 0 && searchQuery.isBlank()) {
                                    "Add a photo to fill up this category."
                                } else {
                                    "Try clearing a filter or searching for something else."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = colors.mutedForeground,
                                textAlign = TextAlign.Center,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                if (hasActiveItemFilter) {
                                    Button(
                                        onClick = onClearAllFilters,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = colors.card,
                                            contentColor = MaterialTheme.colorScheme.onSurface,
                                        ),
                                        shape = CircleShape,
                                        modifier = Modifier.height(48.dp),
                                    ) {
                                        Text("Show all", style = MaterialTheme.typography.labelLarge)
                                    }
                                }
                                Button(
                                    onClick = onAddPiece,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = colors.coral,
                                        contentColor = colors.coralForeground,
                                    ),
                                    shape = CircleShape,
                                    modifier = Modifier.height(48.dp),
                                ) {
                                    Text("Add piece", style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    } else if (!isListView) {
                        val showPlusTile = !hasActiveItemFilter && !isSelecting
                        val slots: List<ClothingItem?> = buildList {
                            if (showPlusTile) add(null)
                            addAll(filteredAndSorted)
                        }
                        val tileBounds = remember { mutableStateMapOf<String, Rect>() }
                        var gridOriginInRoot by remember { mutableStateOf(Offset.Zero) }
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .onGloballyPositioned { coords ->
                                    gridOriginInRoot = coords.boundsInRoot().topLeft
                                }
                                .then(
                                    if (isSelecting) {
                                        Modifier.pointerInput(filteredAndSorted) {
                                            var lastDragHitId: String? = null
                                            detectDragGesturesAfterLongPress(
                                                onDragStart = { startOffset ->
                                                    val rootPos = gridOriginInRoot + startOffset
                                                    tileBounds.entries.firstOrNull { it.value.contains(rootPos) }?.key?.let { hitId ->
                                                        lastDragHitId = hitId
                                                        haptics?.contextClick()
                                                        onSelectItemId(hitId)
                                                    }
                                                },
                                                onDrag = { change, _ ->
                                                    change.consume()
                                                    val rootPos = gridOriginInRoot + change.position
                                                    tileBounds.entries.firstOrNull { it.value.contains(rootPos) }?.key?.let { hitId ->
                                                        if (hitId != lastDragHitId) {
                                                            lastDragHitId = hitId
                                                            haptics?.tick()
                                                            onSelectItemId(hitId)
                                                        }
                                                    }
                                                },
                                            )
                                        }
                                    } else {
                                        Modifier
                                    },
                                ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            slots.chunked(3).forEachIndexed { rowIdx, rowSlots ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    rowSlots.forEachIndexed { colIdx, item ->
                                        val globalIdx = rowIdx * 3 + colIdx
                                        if (item == null) {
                                            AddPieceGridTile(
                                                onClick = onAddPiece,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(1f),
                                            )
                                        } else {
                                            val isItemSelected = item.id in selectedItemIds
                                            WardrobeProductGridCell(
                                                item = item,
                                                staggerIndex = globalIdx.coerceAtMost(12),
                                                isSelecting = isSelecting,
                                                isSelected = isItemSelected,
                                                reducedMotion = reducedMotion,
                                                imageCache = imageCache,
                                                loadImageDoc = loadImageDoc,
                                                onClick = {
                                                    if (isSelecting) {
                                                        onToggleItemSelected(item.id)
                                                    } else {
                                                        onItemClick(item)
                                                    }
                                                },
                                                onLongClick = {
                                                    haptics?.contextClick()
                                                    if (!isSelecting) {
                                                        onEnterSelectionMode()
                                                    }
                                                    onSelectItemId(item.id)
                                                },
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .aspectRatio(1f)
                                                    .onGloballyPositioned { coords ->
                                                        tileBounds[item.id] = coords.boundsInRoot()
                                                    },
                                            )
                                        }
                                    }
                                    repeat(3 - rowSlots.size) { Spacer(Modifier.weight(1f)) }
                                }
                            }
                        }
                    } else {
                        // 72dp List rows with 56dp ProductTile + "Worn {n}×"
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            filteredAndSorted.forEach { item ->
                                val wornCount = maxOf(item.wornCount, item.allPhotoIds.size)
                                val isItemSelected = item.id in selectedItemIds
                                val rowScale by animateFloatAsState(
                                    targetValue = if (isSelecting && isItemSelected) 0.96f else 1f,
                                    animationSpec = if (reducedMotion) tween(0) else spring(stiffness = 500f, dampingRatio = 0.67f),
                                    label = "listRowScale",
                                )
                                Surface(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(72.dp)
                                        .graphicsLayer {
                                            scaleX = rowScale
                                            scaleY = rowScale
                                        }
                                        .clip(RoundedCornerShape(22.dp))
                                        .then(
                                            if (isSelecting && isItemSelected) {
                                                Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(22.dp))
                                            } else {
                                                Modifier
                                            },
                                        )
                                        .combinedClickable(
                                            role = Role.Button,
                                            onClick = {
                                                if (isSelecting) onToggleItemSelected(item.id)
                                                else onItemClick(item)
                                            },
                                            onLongClick = {
                                                haptics?.contextClick()
                                                if (!isSelecting) onEnterSelectionMode()
                                                onSelectItemId(item.id)
                                            },
                                        ),
                                    shape = RoundedCornerShape(22.dp),
                                    color = colors.card,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(horizontal = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        ProductTile(
                                            item = item,
                                            imageCache = imageCache,
                                            loadImageDoc = loadImageDoc,
                                            cornerRadius = 16.dp,
                                            modifier = Modifier.size(56.dp),
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = item.name,
                                                style = MaterialTheme.typography.titleSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            val sub = buildList {
                                                if (item.category.isNotBlank()) add(item.category)
                                                if (item.colour.isNotBlank()) add(item.colour)
                                            }.joinToString(" · ")
                                            Text(
                                                text = sub,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.mutedForeground,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                        if (isSelecting) {
                                            SelectionCheckboxOverlay(
                                                selected = isItemSelected,
                                                modifier = Modifier.padding(end = 6.dp),
                                            )
                                        } else if (wornCount > 0) {
                                            Text(
                                                text = "Worn ${wornCount}×",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = colors.mutedForeground,
                                                modifier = Modifier.padding(end = 6.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(22.dp))
                    Text(
                        text = "Wardrobe items are made with AI, which can make mistakes.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mutedForeground.copy(alpha = 0.72f),
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AddPieceGridTile(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ClosetTheme.colors
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(24.dp))
            .background(colors.card)
            .border(1.dp, colors.border, RoundedCornerShape(24.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = "Add clothing photo" }
            .testTag("wardrobe_grid_add_tile"),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.size(30.dp),
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WardrobeProductGridCell(
    item: ClothingItem,
    staggerIndex: Int,
    isSelecting: Boolean,
    isSelected: Boolean,
    reducedMotion: Boolean,
    imageCache: LocalImageCache,
    loadImageDoc: suspend (String) -> ItemImage?,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val entrance = remember(item.id) { Animatable(if (reducedMotion) 1f else 0f) }
    LaunchedEffect(item.id) {
        if (!reducedMotion) {
            delay(staggerIndex * 28L)
            entrance.animateTo(1f, tween(220))
        }
    }
    val selectScale by animateFloatAsState(
        targetValue = if (isSelecting && isSelected) 0.92f else 1f,
        animationSpec = if (reducedMotion) tween(0) else spring(stiffness = 500f, dampingRatio = 0.67f),
        label = "gridSelectScale",
    )

    Box(
        modifier = modifier
            .graphicsLayer {
                alpha = entrance.value
                val s = (0.94f + 0.06f * entrance.value) * selectScale
                scaleX = s
                scaleY = s
            },
    ) {
        ProductTile(
            item = item,
            imageCache = imageCache,
            loadImageDoc = loadImageDoc,
            cornerRadius = 24.dp,
            modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(24.dp))
                .then(
                    if (isSelecting && isSelected) {
                        Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(24.dp))
                    } else {
                        Modifier
                    },
                )
                .combinedClickable(
                    role = Role.Button,
                    onClick = onClick,
                    onLongClick = onLongClick,
                )
                .semantics { contentDescription = item.name }
                .testTag("wardrobe_item_tile_${item.id}"),
        )

        if (isSelecting) {
            SelectionCheckboxOverlay(
                selected = isSelected,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
            )
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WardrobeOutfitsContent(
    looksState: UiState<List<SavedLook>>,
    allLooks: List<SavedLook>,
    filteredLooks: List<SavedLook>,
    items: List<ClothingItem>,
    outfitSort: OutfitSort,
    selectedOccasion: String?,
    isSelecting: Boolean,
    selectedLookIds: Set<String>,
    reducedMotion: Boolean,
    imageCache: LocalImageCache,
    loadImageDoc: suspend (String) -> ItemImage?,
    onCycleSort: () -> Unit,
    onOccasionSelect: (String?) -> Unit,
    onEnterSelectionMode: () -> Unit,
    onToggleLookSelected: (String) -> Unit,
    onLookClick: (SavedLook) -> Unit,
    onRemixLook: (SavedLook) -> Unit,
    onToggleFavoriteLook: (SavedLook) -> Unit,
    onGoToStylist: () -> Unit,
    onUploadPhoto: () -> Unit,
) {
    val colors = ClosetTheme.colors
    val itemMap = remember(items) { items.associateBy { it.id } }

    when (looksState) {
        is UiState.Loading -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                repeat(2) {
                    ShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f),
                        shape = RoundedCornerShape(32.dp),
                    )
                }
            }
        }

        is UiState.Error -> {
            Text(
                text = "Your outfits couldn't be loaded. Try again shortly.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedForeground,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
            )
        }

        is UiState.Success -> {
            val availableOccasions = remember(allLooks) {
                allLooks.map { it.occasion.trim() }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .sorted()
            }
            val filteredAndSorted = remember(filteredLooks, outfitSort) {
                when (outfitSort) {
                    OutfitSort.MOST_RECENT -> filteredLooks.sortedByDescending { it.createdAt?.toDate()?.time ?: 0L }
                    OutfitSort.OCCASION -> filteredLooks.sortedBy { it.occasion.lowercase(Locale.US) }
                }
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                if (availableOccasions.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ClosetChip(
                            label = "All",
                            selected = selectedOccasion.isNullOrBlank(),
                            onClick = { onOccasionSelect(null) },
                            count = allLooks.size,
                        )
                        availableOccasions.forEach { occ ->
                            ClosetChip(
                                label = occ,
                                selected = selectedOccasion.equals(occ, ignoreCase = true),
                                onClick = { onOccasionSelect(occ) },
                                count = allLooks.count { it.occasion.equals(occ, ignoreCase = true) },
                            )
                        }
                    }
                }

                LookToolbarRow(
                    sortLabel = outfitSort.label,
                    sortTestTag = "outfit_sort_button",
                    showSelectButton = !isSelecting && filteredAndSorted.isNotEmpty(),
                    onCycleSort = onCycleSort,
                    onEnterSelectionMode = onEnterSelectionMode,
                )

                if (filteredAndSorted.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 32.dp, end = 32.dp, top = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        MomoMascot(mood = MascotMood.IDLE, size = 120.dp)
                        Spacer(Modifier.height(20.dp))
                        Text(
                            text = "No outfit boards yet",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Upload photos of your outfits and Momo builds flat-lay boards automatically, or tap Create to assemble one.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.mutedForeground,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(22.dp))
                        Button(
                            onClick = onUploadPhoto,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.coral,
                                contentColor = colors.coralForeground,
                            ),
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                        ) {
                            Text("Choose from gallery", style = MaterialTheme.typography.titleSmall)
                        }
                        Spacer(Modifier.height(10.dp))
                        Button(
                            onClick = onGoToStylist,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.card,
                                contentColor = MaterialTheme.colorScheme.primary,
                            ),
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp),
                        ) {
                            Text("Ask Momo to style", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                } else {
                    OutfitBoardList(
                        looks = filteredAndSorted,
                        itemMap = itemMap,
                        isSelecting = isSelecting,
                        selectedLookIds = selectedLookIds,
                        reducedMotion = reducedMotion,
                        imageCache = imageCache,
                        loadImageDoc = loadImageDoc,
                        onEnterSelectionMode = onEnterSelectionMode,
                        onToggleLookSelected = onToggleLookSelected,
                        onLookClick = onLookClick,
                        onRemixLook = onRemixLook,
                        onToggleFavoriteLook = onToggleFavoriteLook,
                    )
                }
            }
        }
    }
}

@Composable
private fun WardrobeFavoritesContent(
    looksState: UiState<List<SavedLook>>,
    allFavorites: List<SavedLook>,
    filteredFavorites: List<SavedLook>,
    items: List<ClothingItem>,
    favoriteSort: FavoriteSort,
    selectedOccasion: String?,
    isSelecting: Boolean,
    selectedLookIds: Set<String>,
    reducedMotion: Boolean,
    imageCache: LocalImageCache,
    loadImageDoc: suspend (String) -> ItemImage?,
    onCycleSort: () -> Unit,
    onOccasionSelect: (String?) -> Unit,
    onEnterSelectionMode: () -> Unit,
    onToggleLookSelected: (String) -> Unit,
    onLookClick: (SavedLook) -> Unit,
    onRemixLook: (SavedLook) -> Unit,
    onToggleFavoriteLook: (SavedLook) -> Unit,
    onGoToStylist: () -> Unit,
) {
    val colors = ClosetTheme.colors
    val itemMap = remember(items) { items.associateBy { it.id } }

    when (looksState) {
        is UiState.Loading -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                repeat(2) {
                    ShimmerBox(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f),
                        shape = RoundedCornerShape(32.dp),
                    )
                }
            }
        }

        is UiState.Error -> {
            Text(
                text = "Your favorites couldn't be loaded. Try again shortly.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedForeground,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 24.dp),
            )
        }

        is UiState.Success -> {
            val availableOccasions = remember(allFavorites) {
                allFavorites.map { it.occasion.trim() }
                    .filter { it.isNotBlank() }
                    .distinct()
                    .sorted()
            }
            val filteredAndSorted = remember(filteredFavorites, favoriteSort) {
                when (favoriteSort) {
                    FavoriteSort.RECENTLY_FAVORITED -> filteredFavorites.sortedByDescending {
                        it.favoritedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L
                    }
                    FavoriteSort.OCCASION -> filteredFavorites.sortedBy { it.occasion.lowercase(Locale.US) }
                }
            }

            Column(modifier = Modifier.fillMaxWidth()) {
                if (availableOccasions.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        ClosetChip(
                            label = "All",
                            selected = selectedOccasion.isNullOrBlank(),
                            onClick = { onOccasionSelect(null) },
                            count = allFavorites.size,
                        )
                        availableOccasions.forEach { occ ->
                            ClosetChip(
                                label = occ,
                                selected = selectedOccasion.equals(occ, ignoreCase = true),
                                onClick = { onOccasionSelect(occ) },
                                count = allFavorites.count { it.occasion.equals(occ, ignoreCase = true) },
                            )
                        }
                    }
                }

                if (allFavorites.isNotEmpty()) {
                    LookToolbarRow(
                        sortLabel = favoriteSort.label,
                        sortTestTag = "favorite_sort_button",
                        showSelectButton = !isSelecting && filteredAndSorted.isNotEmpty(),
                        onCycleSort = onCycleSort,
                        onEnterSelectionMode = onEnterSelectionMode,
                    )
                }

                if (allFavorites.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 32.dp, end = 32.dp, top = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        MomoMascot(mood = MascotMood.HAPPY, size = 120.dp)
                        Spacer(Modifier.height(20.dp))
                        Text(
                            text = "No favorites yet",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Tap the star on any outfit to keep it here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.mutedForeground,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(24.dp))
                        Button(
                            onClick = onGoToStylist,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.coral,
                                contentColor = colors.coralForeground,
                            ),
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .shadow(8.dp, CircleShape)
                                .testTag("favorites_style_me_button"),
                        ) {
                            Text("Style me", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                } else if (filteredAndSorted.isEmpty()) {
                    Text(
                        text = "No favorites match that filter.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedForeground,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 48.dp),
                    )
                } else {
                    OutfitBoardList(
                        looks = filteredAndSorted,
                        itemMap = itemMap,
                        isSelecting = isSelecting,
                        selectedLookIds = selectedLookIds,
                        reducedMotion = reducedMotion,
                        imageCache = imageCache,
                        loadImageDoc = loadImageDoc,
                        onEnterSelectionMode = onEnterSelectionMode,
                        onToggleLookSelected = onToggleLookSelected,
                        onLookClick = onLookClick,
                        onRemixLook = onRemixLook,
                        onToggleFavoriteLook = onToggleFavoriteLook,
                    )
                }
            }
        }
    }
}

@Composable
private fun LookToolbarRow(
    sortLabel: String,
    sortTestTag: String,
    showSelectButton: Boolean,
    onCycleSort: () -> Unit,
    onEnterSelectionMode: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .clip(CircleShape)
                .clickable(role = Role.Button, onClick = onCycleSort)
                .padding(horizontal = 10.dp, vertical = 10.dp)
                .testTag(sortTestTag),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.SwapVert,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = sortLabel,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        if (showSelectButton) {
            TextButton(
                onClick = onEnterSelectionMode,
                contentPadding = PaddingValues(horizontal = 12.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("wardrobe_select_button"),
            ) {
                Text(
                    text = "Select",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun OutfitBoardList(
    looks: List<SavedLook>,
    itemMap: Map<String, ClothingItem>,
    isSelecting: Boolean,
    selectedLookIds: Set<String>,
    reducedMotion: Boolean,
    imageCache: LocalImageCache,
    loadImageDoc: suspend (String) -> ItemImage?,
    onEnterSelectionMode: () -> Unit,
    onToggleLookSelected: (String) -> Unit,
    onLookClick: (SavedLook) -> Unit,
    onRemixLook: (SavedLook) -> Unit,
    onToggleFavoriteLook: (SavedLook) -> Unit,
) {
    val colors = ClosetTheme.colors
    val haptics = LocalHapticsManager.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        looks.forEach { look ->
            val resolved = remember(look.itemIds, itemMap) {
                look.itemIds.mapNotNull { itemMap[it] }
            }
            val isSelected = look.id in selectedLookIds
            val boardScale by animateFloatAsState(
                targetValue = if (isSelecting && isSelected) 0.92f else 1f,
                animationSpec = if (reducedMotion) tween(0) else spring(stiffness = 500f, dampingRatio = 0.67f),
                label = "boardSelectScale",
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = boardScale
                            scaleY = boardScale
                        }
                        .clip(RoundedCornerShape(32.dp))
                        .then(
                            if (isSelecting && isSelected) {
                                Modifier.border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(32.dp))
                            } else {
                                Modifier
                            },
                        )
                        .combinedClickable(
                            role = Role.Button,
                            onClick = {
                                if (isSelecting) onToggleLookSelected(look.id)
                                else onLookClick(look)
                            },
                            onLongClick = {
                                haptics?.contextClick()
                                if (!isSelecting) onEnterSelectionMode()
                                onToggleLookSelected(look.id)
                            },
                        )
                        .semantics { contentDescription = look.title }
                        .testTag("outfit_board_card_${look.id}"),
                ) {
                    OutfitBoard(
                        items = resolved,
                        imageCache = imageCache,
                        loadImageDoc = loadImageDoc,
                        outerRadius = 32.dp,
                    )

                    if (isSelecting) {
                        SelectionCheckboxOverlay(
                            selected = isSelected,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(12.dp),
                        )
                    } else {
                        FavoriteStarButton(
                            isFavorite = look.favorite,
                            onClick = { onToggleFavoriteLook(look) },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(6.dp),
                            testTag = "favorite_look_${look.id}",
                        )

                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(14.dp)
                                .size(52.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(colors.muted.copy(alpha = 0.92f))
                                .clickable(role = Role.Button) { onRemixLook(look) }
                                .semantics { contentDescription = "Remix this" }
                                .testTag("remix_look_${look.id}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(22.dp),
                            )
                        }
                    }
                }

                Spacer(Modifier.height(10.dp))
                Text(
                    text = look.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
            }
        }
    }
}

@Composable
private fun SelectionFloatingActionBar(
    visible: Boolean,
    isItemsSection: Boolean,
    selectedCount: Int,
    allSelectedAreFavorites: Boolean,
    reducedMotion: Boolean,
    onToggleFavoriteBatch: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ClosetTheme.colors
    val isDark = colors.isDark
    val pillBg = if (isDark) Color(0xEB1C1C1F) else Color(0xEBFFFFFF)
    val pillBorder = if (isDark) Color.White.copy(alpha = 0.06f) else colors.border
    val pillShadowColor = if (isDark) Color.Black.copy(alpha = 0.45f) else Color.Black.copy(alpha = 0.18f)
    val actionsEnabled = selectedCount > 0

    AnimatedVisibility(
        visible = visible,
        enter = if (reducedMotion) {
            fadeIn(tween(0))
        } else {
            slideInVertically(tween(220, easing = FastOutSlowInEasing)) { it } + fadeIn(tween(160))
        },
        exit = if (reducedMotion) {
            fadeOut(tween(0))
        } else {
            slideOutVertically(tween(180, easing = FastOutSlowInEasing)) { it } + fadeOut(tween(140))
        },
        modifier = modifier,
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 448.dp)
                    .height(60.dp)
                    .shadow(
                        elevation = 16.dp,
                        shape = RoundedCornerShape(30.dp),
                        ambientColor = pillShadowColor,
                        spotColor = pillShadowColor,
                    )
                    .clip(RoundedCornerShape(30.dp))
                    .background(pillBg)
                    .border(1.dp, pillBorder, RoundedCornerShape(30.dp))
                    .padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!isItemsSection) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .padding(vertical = 6.dp)
                            .clip(RoundedCornerShape(24.dp))
                            .alpha(if (actionsEnabled) 1f else 0.4f)
                            .clickable(enabled = actionsEnabled, role = Role.Button, onClick = onToggleFavoriteBatch)
                            .testTag("selection_favorite_button"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            imageVector = if (allSelectedAreFavorites) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                            contentDescription = null,
                            tint = if (allSelectedAreFavorites) FavoriteStarGold else MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (allSelectedAreFavorites) "Unfavorite" else "Favorite",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(vertical = 6.dp)
                        .clip(RoundedCornerShape(24.dp))
                        .alpha(if (actionsEnabled) 1f else 0.4f)
                        .clickable(enabled = actionsEnabled, role = Role.Button, onClick = onDeleteClick)
                        .testTag("selection_delete_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = colors.destructive,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (selectedCount > 0) "Delete $selectedCount" else "Delete",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = colors.destructive,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
