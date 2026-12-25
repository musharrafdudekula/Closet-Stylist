package com.example.ui.components

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AVATAR_PRESETS
import com.example.data.CATEGORIES
import com.example.data.ClothingItem
import com.example.data.ItemImage
import com.example.data.LocalImageCache
import com.example.data.UserProfile
import com.example.ui.theme.ClosetTheme
import kotlinx.coroutines.launch
import kotlin.random.Random

@Composable
internal fun SheetHandle() {
    val colors = ClosetTheme.colors
    Box(
        modifier = Modifier
            .padding(top = 12.dp, bottom = 4.dp)
            .width(40.dp)
            .height(6.dp)
            .clip(CircleShape)
            .background(colors.mutedForeground.copy(alpha = 0.30f)),
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ItemForm(
    name: String,
    category: String,
    colour: String,
    tagsText: String,
    onNameChange: (String) -> Unit,
    onCategoryChange: (String) -> Unit,
    onColourChange: (String) -> Unit,
    onTagsChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ClosetTheme.colors
    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = colors.card,
        unfocusedContainerColor = colors.card,
        focusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f) /* QA-10 */,
        unfocusedBorderColor = colors.inputBorder,
        cursorColor = MaterialTheme.colorScheme.primary,
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Name",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            OutlinedTextField(
                value = name,
                onValueChange = { if (it.length <= 60) onNameChange(it) },
                placeholder = { Text("Navy slim-fit chinos", color = colors.mutedForeground) },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors = fieldColors,
                textStyle = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("item_name_input"),
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Category",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CATEGORIES.forEach { cat ->
                    ClosetChip(
                        label = cat,
                        selected = cat == category,
                        onClick = { onCategoryChange(cat) },
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(
                modifier = Modifier.weight(2f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Colour",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                OutlinedTextField(
                    value = colour,
                    onValueChange = { if (it.length <= 30) onColourChange(it) },
                    placeholder = { Text("Navy", color = colors.mutedForeground) },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = fieldColors,
                    textStyle = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Column(
                modifier = Modifier.weight(3f),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Text(
                    text = "Tags",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                OutlinedTextField(
                    value = tagsText,
                    onValueChange = { if (it.length <= 120) onTagsChange(it) },
                    placeholder = { Text("smart casual, cotton", color = colors.mutedForeground) },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = fieldColors,
                    textStyle = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OutfitSheet(
    title: String,
    occasion: String,
    weather: String?,
    why: String,
    tip: String,
    items: List<ClothingItem>,
    missingCount: Int,
    imageCache: LocalImageCache,
    loadImageDoc: suspend (String) -> ItemImage?,
    onDismiss: () -> Unit,
    onOpenItem: ((ClothingItem) -> Unit)? = null,
    onDeleteLook: (() -> Unit)? = null,
    isFavorite: Boolean? = null,
    onToggleFavorite: (() -> Unit)? = null,
) {
    val colors = ClosetTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val subtitle = if (!weather.isNullOrBlank()) "$occasion · $weather" else occasion

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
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
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.mutedForeground,
                )
            }

            Box(modifier = Modifier.fillMaxWidth()) {
                OutfitBoard(
                    items = items,
                    imageCache = imageCache,
                    loadImageDoc = loadImageDoc,
                    outerRadius = 28.dp,
                )
                if (isFavorite != null && onToggleFavorite != null) {
                    FavoriteStarButton(
                        isFavorite = isFavorite,
                        onClick = onToggleFavorite,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp),
                        testTag = "outfit_sheet_favorite_button",
                    )
                }
            }

            if (why.isNotBlank()) {
                Text(
                    text = why,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 24.sp),
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }

            if (tip.isNotBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    color = colors.accent,
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lightbulb,
                            contentDescription = null,
                            tint = colors.accentForeground,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = tip,
                            style = MaterialTheme.typography.labelMedium.copy(lineHeight = 21.sp),
                            color = colors.accentForeground,
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Pieces",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.mutedForeground,
                )
                items.forEach { piece ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .shadow(6.dp, RoundedCornerShape(24.dp))
                            .clip(RoundedCornerShape(24.dp))
                            .then(
                                if (onOpenItem != null) Modifier.clickable { onOpenItem(piece) }
                                else Modifier,
                            ),
                        shape = RoundedCornerShape(24.dp),
                        color = colors.card,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            ProductTile(
                                item = piece,
                                imageCache = imageCache,
                                loadImageDoc = loadImageDoc,
                                cornerRadius = 18.dp,
                                modifier = Modifier.size(56.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = piece.name,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                val sub = if (piece.colour.isNotBlank()) {
                                    "${piece.category} · ${piece.colour}"
                                } else {
                                    piece.category
                                }
                                Text(
                                    text = sub,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.mutedForeground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
                if (missingCount > 0) {
                    val msg = if (missingCount == 1) {
                        "1 piece is no longer in your wardrobe."
                    } else {
                        "$missingCount pieces are no longer in your wardrobe."
                    }
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.mutedForeground,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }

            if (onDeleteLook != null) {
                Button(
                    onClick = onDeleteLook,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        contentColor = colors.destructive,
                    ),
                    elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                ) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Delete outfit", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeleteLookSheet(
    title: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit,
) {
    val colors = ClosetTheme.colors
    ModalBottomSheet(
        onDismissRequest = { if (!isBusy) onDismiss() },
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.background,
        scrimColor = colors.scrim,
        dragHandle = { SheetHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = "Delete this outfit?",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "\"$title\" will be removed from your saved outfits.",
                style = MaterialTheme.typography.labelMedium,
                color = colors.mutedForeground,
            )
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onDismiss,
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.muted,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                ) {
                    Text("Keep it", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = onConfirmDelete,
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.destructive,
                        contentColor = colors.destructiveForeground,
                    ),
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .alpha(if (isBusy) 0.6f else 1f),
                ) {
                    Text("Delete", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfirmBulkDeleteSheet(
    count: Int,
    isItems: Boolean,
    affectedOutfitsCount: Int = 0,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit,
) {
    val colors = ClosetTheme.colors
    val title = if (isItems) {
        if (count == 1) "Delete 1 piece?" else "Delete $count pieces?"
    } else {
        if (count == 1) "Delete 1 outfit?" else "Delete $count outfits?"
    }
    val body = buildString {
        append("This can't be undone.")
        if (isItems && affectedOutfitsCount > 0) {
            append(" ")
            append(
                if (affectedOutfitsCount == 1) {
                    "1 saved outfit uses some of these pieces. It'll stay, with those pieces missing."
                } else {
                    "$affectedOutfitsCount saved outfits use some of these pieces. They'll stay, with those pieces missing."
                },
            )
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.background,
        scrimColor = colors.scrim,
        dragHandle = { SheetHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = body,
                style = MaterialTheme.typography.labelMedium.copy(lineHeight = 20.sp),
                color = colors.mutedForeground,
            )
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.muted,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("bulk_delete_cancel_button"),
                ) {
                    Text("Cancel", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = onConfirmDelete,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.destructive,
                        contentColor = colors.destructiveForeground,
                    ),
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("bulk_delete_confirm_button"),
                ) {
                    Text("Delete", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ConfirmUnsaveFavoriteSheet(
    title: String,
    onDismiss: () -> Unit,
    onConfirmRemove: () -> Unit,
) {
    val colors = ClosetTheme.colors
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.background,
        scrimColor = colors.scrim,
        dragHandle = { SheetHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = "Remove from Favorites and Looks?",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "\"$title\" is in your Favorites. Removing it will remove it from both Favorites and Looks.",
                style = MaterialTheme.typography.labelMedium.copy(lineHeight = 20.sp),
                color = colors.mutedForeground,
            )
            Spacer(Modifier.height(20.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.muted,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                ) {
                    Text("Keep", style = MaterialTheme.typography.labelLarge)
                }
                Button(
                    onClick = onConfirmRemove,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.destructive,
                        contentColor = colors.destructiveForeground,
                    ),
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                ) {
                    Text("Remove", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EditProfileSheet(
    profile: UserProfile,
    onDismiss: () -> Unit,
    onCompressAvatar: suspend (Uri) -> Result<String>,
    onSave: (nickname: String, avatarStyle: Int, avatarBase64: String?) -> Unit,
    onShowError: (String) -> Unit,
) {
    val colors = ClosetTheme.colors
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var nickname by remember(profile.userId) { mutableStateOf(profile.nickname) }
    var avatarStyle by remember(profile.userId) { mutableIntStateOf(profile.avatarStyle) }
    var avatarBase64 by remember(profile.userId) { mutableStateOf(profile.avatarBase64) }
    var isSaving by remember { mutableStateOf(false) }

    val avatarPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                onCompressAvatar(uri)
                    .onSuccess { encoded -> avatarBase64 = encoded }
                    .onFailure { onShowError("Couldn't upload your photo. Please try again.") }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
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
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            Text(
                text = "Edit profile",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                ClosetAvatar(
                    styleIndex = avatarStyle,
                    avatarBase64 = avatarBase64,
                    size = 96.dp,
                    modifier = Modifier.shadow(10.dp, CircleShape),
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = {
                        val next = (AVATAR_PRESETS.indices.filter { it != avatarStyle }).random(Random)
                        avatarStyle = next
                        avatarBase64 = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.accent,
                        contentColor = colors.accentForeground,
                    ),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    modifier = Modifier.height(44.dp),
                ) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Suggest another", style = MaterialTheme.typography.labelMedium)
                }
                Button(
                    onClick = {
                        avatarPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.muted,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    modifier = Modifier.height(44.dp),
                ) {
                    Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Use a photo", style = MaterialTheme.typography.labelMedium)
                }
                if (!avatarBase64.isNullOrBlank()) {
                    Button(
                        onClick = { avatarBase64 = null },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.muted,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        modifier = Modifier.height(44.dp),
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Remove photo", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Pick an avatar",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                AVATAR_PRESETS.chunked(6).forEach { rowPresets ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        rowPresets.forEach { preset ->
                            val selected = avatarBase64.isNullOrBlank() && avatarStyle == preset.index
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .aspectRatio(1f)
                                    .border(
                                        width = 2.dp,
                                        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
                                        shape = CircleShape,
                                    )
                                    .padding(2.dp)
                                    .clickable {
                                        avatarStyle = preset.index
                                        avatarBase64 = null
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                ClosetAvatar(
                                    styleIndex = preset.index,
                                    size = 44.dp,
                                    modifier = Modifier.fillMaxSize(),
                                )
                                if (selected) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.BottomEnd)
                                            .offset(x = 2.dp, y = 2.dp)
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Selected",
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(12.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Nickname",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                OutlinedTextField(
                    value = nickname,
                    onValueChange = { if (it.length <= 30) nickname = it },
                    placeholder = { Text("What should we call you?", color = colors.mutedForeground) },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.background,
                        unfocusedContainerColor = MaterialTheme.colorScheme.background,
                        focusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f) /* QA-10 */,
                        unfocusedBorderColor = colors.inputBorder,
                    ),
                    textStyle = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "The app and your stylist will call you this.",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.mutedForeground,
                )
            }

            Button(
                onClick = {
                    isSaving = true
                    onSave(nickname, avatarStyle, avatarBase64)
                },
                enabled = !isSaving,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .alpha(if (isSaving) 0.5f else 1f),
            ) {
                Text(
                    text = if (isSaving) "Saving…" else "Save profile",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeleteAccountSheet(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onConfirmDelete: () -> Unit,
) {
    val colors = ClosetTheme.colors
    var confirmText by rememberSaveable { mutableStateOf("") }
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { target -> !(isBusy && target == SheetValue.Hidden) },
    )

    ModalBottomSheet(
        onDismissRequest = { if (!isBusy) onDismiss() },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.background,
        scrimColor = colors.scrim,
        dragHandle = { SheetHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = "Delete account",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "This permanently removes your wardrobe, photos, saved outfits and profile. It can't be undone.",
                style = MaterialTheme.typography.labelMedium,
                color = colors.mutedForeground,
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Type DELETE to confirm",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                OutlinedTextField(
                    value = confirmText,
                    onValueChange = { confirmText = it },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.background,
                        unfocusedContainerColor = MaterialTheme.colorScheme.background,
                        focusedBorderColor = colors.destructive,
                        unfocusedBorderColor = colors.inputBorder,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = onDismiss,
                    enabled = !isBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.muted,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                ) {
                    Text("Keep account", style = MaterialTheme.typography.labelLarge)
                }
                val canDelete = confirmText == "DELETE" && !isBusy
                Button(
                    onClick = onConfirmDelete,
                    enabled = canDelete,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.destructive,
                        contentColor = colors.destructiveForeground,
                        disabledContainerColor = colors.destructive.copy(alpha = 0.4f),
                        disabledContentColor = colors.destructiveForeground.copy(alpha = 0.8f),
                    ),
                    shape = CircleShape,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp),
                ) {
                    Text(
                        text = if (isBusy) "Deleting…" else "Delete forever",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangeEmailSheet(
    currentEmail: String,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit,
) {
    val colors = ClosetTheme.colors
    var newEmail by rememberSaveable { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = { if (!isBusy) onDismiss() },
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
                text = "Change email",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = "You sign in with $currentEmail. We'll send a confirmation link to the new address.",
                style = MaterialTheme.typography.labelMedium,
                color = colors.mutedForeground,
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "New email",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                OutlinedTextField(
                    value = newEmail,
                    onValueChange = { newEmail = it },
                    placeholder = { Text("you@example.com", color = colors.mutedForeground) },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.background,
                        unfocusedContainerColor = MaterialTheme.colorScheme.background,
                        focusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f) /* QA-10 */,
                        unfocusedBorderColor = colors.inputBorder,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            val canSubmit = newEmail.trim().contains("@") && !isBusy
            Button(
                onClick = { onSubmit(newEmail.trim()) },
                enabled = canSubmit,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                    disabledContentColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                ),
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text(
                    text = if (isBusy) "Sending…" else "Send confirmation link",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChangePasswordSheet(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (currentPassword: String, newPassword: String) -> Unit,
) {
    val colors = ClosetTheme.colors
    var currentPassword by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var showCurrent by rememberSaveable { mutableStateOf(false) }
    var showNew by rememberSaveable { mutableStateOf(false) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = MaterialTheme.colorScheme.background,
        unfocusedContainerColor = MaterialTheme.colorScheme.background,
        focusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f) /* QA-10 */,
        unfocusedBorderColor = colors.inputBorder,
    )

    ModalBottomSheet(
        onDismissRequest = { if (!isBusy) onDismiss() },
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
                text = "Change password",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Current password",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                OutlinedTextField(
                    value = currentPassword,
                    onValueChange = { currentPassword = it },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    visualTransformation = if (showCurrent) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(
                            onClick = { showCurrent = !showCurrent },
                            modifier = Modifier.semantics {
                                contentDescription = if (showCurrent) "Hide password" else "Show password"
                            },
                        ) {
                            Icon(
                                imageVector = if (showCurrent) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null,
                                tint = colors.mutedForeground,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    },
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "New password",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                OutlinedTextField(
                    value = newPassword,
                    onValueChange = { newPassword = it },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    visualTransformation = if (showNew) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    trailingIcon = {
                        IconButton(
                            onClick = { showNew = !showNew },
                            modifier = Modifier.semantics {
                                contentDescription = if (showNew) "Hide password" else "Show password"
                            },
                        ) {
                            Icon(
                                imageVector = if (showNew) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = null,
                                tint = colors.mutedForeground,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    },
                    colors = fieldColors,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "At least 6 characters.",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.mutedForeground,
                )
            }
            val canSubmit = currentPassword.isNotEmpty() && newPassword.length >= 6 && !isBusy
            Button(
                onClick = { onSubmit(currentPassword, newPassword) },
                enabled = canSubmit,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                    disabledContentColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                ),
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
            ) {
                Text(
                    text = if (isBusy) "Saving…" else "Change password",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}
