package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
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
import com.example.data.ImageUtils
import com.example.data.ItemImage
import com.example.data.LocalImageCache
import com.example.data.SavedLook
import com.example.data.WardrobePhoto
import com.example.ui.ClosetViewModel
import com.example.ui.components.FavoriteStarButton
import com.example.ui.components.GLASS_TOP_BAR_CONTENT_TOP_PADDING
import com.example.ui.components.GlassTopBar
import com.example.ui.components.ItemForm
import com.example.ui.components.MascotGlyph
import com.example.ui.components.OutfitBoard
import com.example.ui.components.PhotoPreviewWithBoxesDialog
import com.example.ui.components.ProductTile
import com.example.ui.components.SheetHandle
import com.example.ui.components.isReducedMotionEnabled
import com.example.ui.components.rememberHeaderScrollState
import com.example.ui.theme.ClosetTheme
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun ItemDetailScreen(
    item: ClothingItem,
    allItems: List<ClothingItem>,
    allPhotos: List<WardrobePhoto>,
    allLooks: List<SavedLook>,
    imageCache: LocalImageCache,
    loadImageDoc: suspend (String) -> ItemImage?,
    isProcessing: Boolean,
    studioRendersEnabled: Boolean,
    canUndoStudioRender: Boolean,
    onBack: () -> Unit,
    onStyleIt: () -> Unit,
    onUpdateItem: (name: String, category: String, colour: String, tagsCsv: String, onDone: () -> Unit) -> Unit,
    onDeleteItem: () -> Unit,
    onReplaceImageUri: (Uri) -> Unit,
    onRecutFromPhoto: (WardrobePhoto) -> Unit,
    onMakeStudioRender: () -> Unit,
    onUndoStudioRender: () -> Unit,
    onOpenLook: (SavedLook) -> Unit,
    onToggleFavoriteLook: (SavedLook) -> Unit = {},
    onShareUnavailable: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val colors = ClosetTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val itemMap = remember(allItems) { allItems.associateBy { it.id } }

    var menuExpanded by remember { mutableStateOf(false) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    var showEditSheet by rememberSaveable { mutableStateOf(false) }
    var showAllPhotosSheet by rememberSaveable { mutableStateOf(false) }
    var showRecutPicker by rememberSaveable { mutableStateOf(false) }
    var previewPhoto by remember { mutableStateOf<WardrobePhoto?>(null) }
    val scrollState = rememberScrollState()
    val itemHazeState = rememberHazeState()
    val headerScroll = rememberHeaderScrollState(
        scrollState = scrollState,
        sheetOpen = menuExpanded || showEditSheet || showAllPhotosSheet || showRecutPicker || previewPhoto != null,
        hideOnFastScroll = true,
    )

    val linkedPhotos = remember(item.allPhotoIds, allPhotos) {
        val ids = item.allPhotoIds.toSet()
        allPhotos.filter { it.id in ids }
    }
    val looksContainingItem = remember(item.id, allLooks) {
        allLooks.filter { item.id in it.itemIds }
    }

    val replaceImagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) onReplaceImageUri(uri)
    }

    val detailChips = remember(item.category, item.colour, item.pattern, item.tags) {
        buildList {
            if (item.category.isNotBlank()) add(item.category)
            if (item.colour.isNotBlank()) add(item.colour)
            if (item.pattern.isNotBlank()) add(item.pattern)
            addAll(item.tags.filter { it.isNotBlank() })
        }
            // QA-36: sentence-case every chip so "Layer" and "solid" don't sit side by side.
            .map { chip -> chip.trim().replaceFirstChar { c -> c.uppercase() } }
            .distinctBy { it.lowercase() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(itemHazeState)
                .verticalScroll(scrollState)
                .windowInsetsPadding(WindowInsets.statusBars)
                .navigationBarsPadding()
                .padding(
                    top = GLASS_TOP_BAR_CONTENT_TOP_PADDING,
                    start = 20.dp,
                    end = 20.dp,
                    bottom = 36.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (confirmDelete) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = colors.destructive.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, colors.destructive.copy(alpha = 0.30f)),
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = "Delete \"${item.name}\" from your wardrobe?",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = { confirmDelete = false },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.card,
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                            ) {
                                Text("Keep it", style = MaterialTheme.typography.labelMedium)
                            }
                            Button(
                                onClick = onDeleteItem,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = colors.destructive,
                                    contentColor = colors.destructiveForeground,
                                ),
                                shape = CircleShape,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("confirm_delete_item_button"),
                            ) {
                                Text("Delete", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // Hero square r32 tile with full cutout
            Box(modifier = Modifier.fillMaxWidth()) {
                ProductTile(
                    item = item,
                    imageCache = imageCache,
                    loadImageDoc = loadImageDoc,
                    cornerRadius = 32.dp,
                    innerPaddingFraction = 0.12f,
                    preferFullCutout = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                if (isProcessing) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .clip(RoundedCornerShape(32.dp))
                            .background(colors.scrim.copy(alpha = 0.55f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Text(
                                text = "Updating image…",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }
            }

            // Centered 26sp name
            Text(
                text = item.name,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = 26.sp,
                    lineHeight = 32.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp),
            )

            // Wrapping 30dp detail chips
            if (detailChips.isNotEmpty()) {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    detailChips.forEach { label ->
                        Surface(
                            shape = CircleShape,
                            color = colors.muted,
                            modifier = Modifier.height(30.dp),
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp),
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            // 2-column 52dp pill actions: Share | Style it
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Button(
                    onClick = {
                        scope.launch {
                            val bmp = if (item.hasImage) {
                                imageCache.getOrDecodeCutout(item.id, item.imageVersion) {
                                    loadImageDoc(item.id)?.cutout
                                }
                            } else {
                                ImageUtils.getCachedBitmap(item.id, item.photoBase64)
                            }
                            if (bmp != null) {
                                ImageUtils.shareCutoutPng(context, item.name, bmp)
                            } else {
                                onShareUnavailable()
                            }
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.muted,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("item_share_button"),
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Share", style = MaterialTheme.typography.labelLarge)
                }

                Button(
                    onClick = onStyleIt,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.accentForeground,
                    ),
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("item_style_it_button"),
                ) {
                    MascotGlyph(size = 20.dp, tint = colors.accentForeground)
                    Spacer(Modifier.width(8.dp))
                    Text("Style it", style = MaterialTheme.typography.labelLarge)
                }
            }

            // "Worn in" 3-column photo strip (r20 outer corners)
            if (linkedPhotos.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Worn in",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        if (linkedPhotos.size > 3) {
                            TextButton(
                                onClick = { showAllPhotosSheet = true },
                                modifier = Modifier.height(48.dp),
                            ) {
                                Text("View more", color = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }

                    val previewSlice = linkedPhotos.take(3)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        previewSlice.forEachIndexed { idx, photo ->
                            val shape = when {
                                previewSlice.size == 1 -> RoundedCornerShape(20.dp)
                                idx == 0 -> RoundedCornerShape(topStart = 20.dp, bottomStart = 20.dp, topEnd = 8.dp, bottomEnd = 8.dp)
                                idx == previewSlice.lastIndex -> RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp, topEnd = 20.dp, bottomEnd = 20.dp)
                                else -> RoundedCornerShape(8.dp)
                            }
                            WornPhotoThumb(
                                photo = photo,
                                imageCache = imageCache,
                                shape = shape,
                                onClick = { previewPhoto = photo },
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(0.85f),
                            )
                        }
                        repeat((3 - previewSlice.size).coerceAtLeast(0)) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            // "In your looks" horizontal row of 140dp OutfitBoards
            if (looksContainingItem.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "In your looks",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        looksContainingItem.forEach { look ->
                            val resolved = remember(look.itemIds, itemMap) {
                                look.itemIds.mapNotNull { itemMap[it] }
                            }
                            Column(
                                modifier = Modifier
                                    .width(140.dp)
                                    .clip(RoundedCornerShape(22.dp))
                                    .clickable(role = Role.Button) { onOpenLook(look) },
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Box(modifier = Modifier.size(140.dp)) {
                                    OutfitBoard(
                                        items = resolved,
                                        imageCache = imageCache,
                                        loadImageDoc = loadImageDoc,
                                        outerRadius = 22.dp,
                                        modifier = Modifier.fillMaxSize(),
                                    )
                                    FavoriteStarButton(
                                        isFavorite = look.favorite,
                                        onClick = { onToggleFavoriteLook(look) },
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(4.dp),
                                        testTag = "item_look_favorite_${look.id}",
                                    )
                                }
                                Text(
                                    text = look.title,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onBackground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        val reducedMotion = remember(context) { isReducedMotionEnabled(context) }
        val actionEnabled = headerScroll.isVisible || reducedMotion

        GlassTopBar(
            title = item.name,
            onBack = onBack,
            scrollProgress = headerScroll.scrollProgress,
            isVisible = headerScroll.isVisible,
            hazeState = itemHazeState,
            backTestTag = "item_detail_back_button",
            titleEndReserve = 96.dp,
            modifier = Modifier.align(Alignment.TopCenter),
            actions = {
                IconButton(
                    onClick = { confirmDelete = !confirmDelete },
                    enabled = actionEnabled,
                    modifier = Modifier
                        .semantics { contentDescription = "Delete piece" }
                        .testTag("item_detail_delete_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        tint = if (confirmDelete) colors.destructive else MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.size(20.dp),
                    )
                }

                Box {
                    IconButton(
                        onClick = { menuExpanded = true },
                        enabled = actionEnabled,
                        modifier = Modifier
                            .semantics { contentDescription = "More options" }
                            .testTag("item_detail_more_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    DropdownMenu(
                        expanded = menuExpanded,
                        onDismissRequest = { menuExpanded = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text("Edit details") },
                            leadingIcon = { Icon(Icons.Rounded.Edit, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                showEditSheet = true
                            },
                        )
                        DropdownMenuItem(
                            text = { Text("Replace image") },
                            leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                replaceImagePicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                                )
                            },
                        )
                        if (linkedPhotos.isNotEmpty()) {
                            DropdownMenuItem(
                                text = { Text("Re-cut from a photo") },
                                leadingIcon = { Icon(Icons.Rounded.ContentCut, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    showRecutPicker = true
                                },
                            )
                        }
                        // QA-26: only offer re-rendering when the render Worker is set up.
                        if (studioRendersEnabled && com.example.data.RenderClient.isConfigured) {
                            DropdownMenuItem(
                                text = { Text("Re-render mannequin view") },
                                leadingIcon = { Icon(Icons.Rounded.AutoAwesome, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onMakeStudioRender()
                                },
                            )
                        }
                        if (canUndoStudioRender) {
                            DropdownMenuItem(
                                text = { Text("Undo re-render") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onUndoStudioRender()
                                },
                            )
                        }
                    }
                }
            },
        )
    }

    if (showEditSheet) {
        EditItemDetailsSheet(
            item = item,
            onDismiss = { showEditSheet = false },
            onSave = { n, c, col, tags ->
                onUpdateItem(n, c, col, tags) { showEditSheet = false }
            },
        )
    }

    if (showAllPhotosSheet) {
        ModalBottomSheet(
            onDismissRequest = { showAllPhotosSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = MaterialTheme.colorScheme.background,
            scrimColor = colors.scrim,
            dragHandle = { SheetHandle() },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Worn in ${linkedPhotos.size} photos",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                linkedPhotos.chunked(3).forEach { rowPhotos ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowPhotos.forEach { photo ->
                            WornPhotoThumb(
                                photo = photo,
                                imageCache = imageCache,
                                shape = RoundedCornerShape(16.dp),
                                onClick = {
                                    showAllPhotosSheet = false
                                    previewPhoto = photo
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(0.85f),
                            )
                        }
                        repeat(3 - rowPhotos.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }

    if (showRecutPicker) {
        ModalBottomSheet(
            onDismissRequest = { showRecutPicker = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = MaterialTheme.colorScheme.background,
            scrimColor = colors.scrim,
            dragHandle = { SheetHandle() },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "Choose a photo to re-cut",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                linkedPhotos.chunked(3).forEach { rowPhotos ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowPhotos.forEach { photo ->
                            WornPhotoThumb(
                                photo = photo,
                                imageCache = imageCache,
                                shape = RoundedCornerShape(16.dp),
                                onClick = {
                                    showRecutPicker = false
                                    onRecutFromPhoto(photo)
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(0.85f),
                            )
                        }
                        repeat(3 - rowPhotos.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }

    previewPhoto?.let { photo ->
        val boxes = remember(photo.boxesJson) { ClosetViewModel.parseBoxesJson(photo.boxesJson) }
        PhotoPreviewWithBoxesDialog(
            photo = photo,
            boxes = boxes,
            imageCache = imageCache,
            onDismiss = { previewPhoto = null },
        )
    }
}

@Composable
private fun WornPhotoThumb(
    photo: WardrobePhoto,
    imageCache: LocalImageCache,
    shape: RoundedCornerShape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ClosetTheme.colors
    val bmp by produceState(
        initialValue = imageCache.getMemoryPhoto(photo.id),
        key1 = photo.id,
        key2 = photo.thumb,
    ) {
        value = imageCache.getOrDecodePhoto(photo.id, photo.thumb)
    }
    Box(
        modifier = modifier
            .clip(shape)
            .background(colors.muted)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = photo.label.ifBlank { "Worn photo" } },
    ) {
        if (bmp != null) {
            Image(
                bitmap = bmp!!.asImageBitmap(),
                contentDescription = photo.label.ifBlank { "Worn photo" },
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditItemDetailsSheet(
    item: ClothingItem,
    onDismiss: () -> Unit,
    onSave: (name: String, category: String, colour: String, tagsCsv: String) -> Unit,
) {
    val colors = ClosetTheme.colors
    var name by remember(item.id) { mutableStateOf(item.name) }
    var category by remember(item.id) { mutableStateOf(item.category) }
    var colour by remember(item.id) { mutableStateOf(item.colour) }
    var tagsText by remember(item.id) { mutableStateOf(item.tags.joinToString(", ")) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.background,
        scrimColor = colors.scrim,
        dragHandle = { SheetHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Edit details",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            ItemForm(
                name = name,
                category = category,
                colour = colour,
                tagsText = tagsText,
                onNameChange = { name = it },
                onCategoryChange = { category = it },
                onColourChange = { colour = it },
                onTagsChange = { tagsText = it },
            )
            Button(
                onClick = { onSave(name, category, colour, tagsText) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text("Save changes", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
