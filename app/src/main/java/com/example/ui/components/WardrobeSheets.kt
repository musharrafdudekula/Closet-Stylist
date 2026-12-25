package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ClothingItem
import com.example.data.DetectedBoxOverlay
import com.example.data.ItemImage
import com.example.data.LocalImageCache
import com.example.data.OCCASIONS
import com.example.data.WardrobePhoto
import com.example.ui.theme.ClosetTheme

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreateOutfitSheet(
    items: List<ClothingItem>,
    imageCache: LocalImageCache,
    loadImageDoc: suspend (String) -> ItemImage?,
    onDismiss: () -> Unit,
    onSaveOutfit: (title: String, occasion: String, itemIds: List<String>) -> Unit,
) {
    val colors = ClosetTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by rememberSaveable { mutableStateOf("") }
    var occasion by rememberSaveable { mutableStateOf("Casual day out") }
    val selectedIds = remember { mutableStateListOf<String>() }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.background,
        scrimColor = colors.scrim,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // QA-24: only the form and piece grid scroll; the Save button stays pinned below them.
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
            Text(
                text = "Create outfit",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )

            // Live flat-lay preview board
            val previewItems = remember(items, selectedIds.toList()) {
                val map = items.associateBy { it.id }
                selectedIds.mapNotNull { map[it] }
            }
            if (previewItems.isNotEmpty()) {
                OutfitBoard(
                    items = previewItems,
                    imageCache = imageCache,
                    loadImageDoc = loadImageDoc,
                    outerRadius = 28.dp,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            OutlinedTextField(
                value = title,
                onValueChange = { if (it.length <= 100) title = it },
                placeholder = { Text("Outfit name (e.g. White Shirt & Jeans)", color = colors.mutedForeground) },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = colors.card,
                    unfocusedContainerColor = colors.card,
                    focusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f) /* QA-10 */,
                    unfocusedBorderColor = colors.inputBorder,
                ),
                textStyle = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_outfit_title_input"),
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Occasion",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.mutedForeground,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OCCASIONS.forEach { opt ->
                        ClosetChip(
                            label = opt.label,
                            selected = occasion == opt.label,
                            onClick = { occasion = opt.label },
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Select pieces (${selectedIds.size} of up to 12)",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.mutedForeground,
                )
                items.chunked(3).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowItems.forEach { item ->
                            val selected = item.id in selectedIds
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(20.dp))
                                    .border(
                                        width = if (selected) 2.dp else 0.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        shape = RoundedCornerShape(20.dp),
                                    )
                                    .clickable(role = Role.Checkbox) {
                                        if (selected) selectedIds.remove(item.id)
                                        else if (selectedIds.size < 12) selectedIds.add(item.id)
                                    }
                                    .semantics { contentDescription = item.name },
                            ) {
                                ProductTile(
                                    item = item,
                                    imageCache = imageCache,
                                    loadImageDoc = loadImageDoc,
                                    cornerRadius = 20.dp,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .padding(6.dp)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }
                        }
                        repeat(3 - rowItems.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            }

            val autoTitle = remember(title, selectedIds.toList(), items) {
                title.trim().ifBlank {
                    selectedIds.mapNotNull { id -> items.firstOrNull { it.id == id } }.take(2).joinToString(" and ") { it.name }
                .let { s -> if (s.length <= 80) s else s.take(79).substringBeforeLast(' ').trimEnd() + "…" } // QA-12
                }
            }
            val canSave = selectedIds.size >= 2
            Button(
                onClick = { onSaveOutfit(autoTitle, occasion, selectedIds.toList()) },
                enabled = canSave,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.coral,
                    contentColor = colors.coralForeground,
                    disabledContainerColor = colors.muted,
                    disabledContentColor = colors.mutedForeground,
                ),
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("save_custom_outfit_button"),
            ) {
                Icon(Icons.Rounded.Checkroom, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (canSave) "Save outfit (${selectedIds.size})" else "Pick at least 2 pieces",
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun PhotoPreviewWithBoxesDialog(
    photo: WardrobePhoto,
    boxes: List<DetectedBoxOverlay>,
    imageCache: LocalImageCache?,
    onDismiss: () -> Unit,
) {
    val bmp by produceState(
        initialValue = imageCache?.getMemoryPhoto(photo.id),
        key1 = photo.id,
        key2 = photo.thumb,
    ) {
        value = if (imageCache != null) {
            imageCache.getOrDecodePhoto(photo.id, photo.thumb)
        } else {
            null
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.94f))
                .clickable(onClick = onDismiss),
            contentAlignment = Alignment.Center,
        ) {
            val loaded = bmp
            if (loaded != null) {
                val aspect = (loaded.width.toFloat() / loaded.height.toFloat().coerceAtLeast(1f))
                    .coerceIn(0.45f, 2.2f)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                        .aspectRatio(aspect),
                ) {
                    Image(
                        bitmap = loaded.asImageBitmap(),
                        contentDescription = photo.label.ifBlank { "Gallery photo" },
                        contentScale = ContentScale.FillBounds,
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(RoundedCornerShape(16.dp)),
                    )
                    if (boxes.isNotEmpty()) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            boxes.forEach { overlay ->
                                val b = overlay.box2d
                                if (b.size == 4) {
                                    val top = (b[0] / 1000f) * size.height
                                    val left = (b[1] / 1000f) * size.width
                                    val bottom = (b[2] / 1000f) * size.height
                                    val right = (b[3] / 1000f) * size.width
                                    drawRoundRect(
                                        color = Color.White.copy(alpha = 0.45f),
                                        topLeft = Offset(left, top),
                                        size = Size((right - left).coerceAtLeast(4f), (bottom - top).coerceAtLeast(4f)),
                                        cornerRadius = CornerRadius(12.dp.toPx(), 12.dp.toPx()),
                                        style = Stroke(width = 1.5.dp.toPx()),
                                    )
                                }
                            }
                        }
                    }
                }
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(16.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.16f))
                    .semantics { contentDescription = "Close photo preview" },
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = Color.White,
                )
            }
        }
    }
}
