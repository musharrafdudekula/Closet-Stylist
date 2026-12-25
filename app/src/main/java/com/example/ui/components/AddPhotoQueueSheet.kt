package com.example.ui.components

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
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
import androidx.core.content.ContextCompat
import com.example.data.CATEGORIES
import com.example.data.CutoutStatus
import com.example.data.ImageUtils
import com.example.data.MascotMood
import com.example.data.PhotoQueueItem
import com.example.data.PhotoQueueStage
import com.example.data.ReviewPieceCard
import com.example.ui.theme.ClosetTheme

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AddPhotoQueueSheet(
    queue: List<PhotoQueueItem>,
    showBlankForm: Boolean,
    onDismissRequest: () -> Unit,
    onEnqueuePhotos: (List<Uri>) -> Unit,
    onOpenBlankForm: () -> Unit,
    onCloseBlankForm: () -> Unit,
    onSaveManualItem: (name: String, category: String, colour: String, tagsCsv: String) -> Unit,
    onSelectPerson: (Int) -> Unit,
    onUpdateReviewCard: (cardId: String, name: String?, category: String?, colour: String?) -> Unit,
    onDismissCardMatch: (String) -> Unit,
    onRemoveReviewCard: (String) -> Unit,
    onRetryCutout: (photoQueueId: String, cardId: String) -> Unit,
    onRetryActivePhoto: () -> Unit,
    onSaveActiveReview: () -> Unit,
    onSkipActivePhoto: () -> Unit,
    onShowError: (String) -> Unit,
    tagRemaining: Int = Int.MAX_VALUE,
    isExempt: Boolean = false,
    resetTimeLabel: String = "",
    onKeepForLater: () -> Unit = {},
    onAddWithoutAi: () -> Unit = {},
) {
    val colors = ClosetTheme.colors
    val context = LocalContext.current
    val active = queue.firstOrNull()
    val isBusyOrReviewing = active != null

    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { target ->
            !(isBusyOrReviewing && target == SheetValue.Hidden)
        },
    )

    var pendingCameraUri by remember { mutableStateOf<Uri?>(null) }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
    ) { success ->
        val uri = pendingCameraUri
        pendingCameraUri = null
        if (success && uri != null) {
            onEnqueuePhotos(listOf(uri))
        }
    }

    var cameraBlocked by rememberSaveable { mutableStateOf(false) }
    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            val uri = ImageUtils.createCameraCaptureUri(context)
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        } else {
            // QA-23: once Android stops asking, send the user to Settings on the next tap.
            cameraBlocked = isPermissionPermanentlyDenied(context, Manifest.permission.CAMERA)
            onShowError(
                if (cameraBlocked) "Camera access is off. Tap Take photo again to open Settings."
                else "Camera permission is needed to take photos.",
            )
        }
    }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 12),
    ) { uris ->
        if (uris.isNotEmpty()) {
            onEnqueuePhotos(uris)
        }
    }

    val launchCamera = {
        val granted = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            val uri = ImageUtils.createCameraCaptureUri(context)
            pendingCameraUri = uri
            cameraLauncher.launch(uri)
        } else if (cameraBlocked) {
            openAppPermissionSettings(context)
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    val launchGallery = {
        galleryLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
        )
    }

    ModalBottomSheet(
        onDismissRequest = { if (!isBusyOrReviewing) onDismissRequest() },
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            when {
                active != null -> {
                    QueueHeaderChip(
                        index = active.index,
                        total = active.total,
                        tagRemaining = tagRemaining,
                        isExempt = isExempt,
                    )
                    ActiveQueueBody(
                        item = active,
                        onSelectPerson = onSelectPerson,
                        onUpdateReviewCard = onUpdateReviewCard,
                        onDismissCardMatch = onDismissCardMatch,
                        onRemoveReviewCard = onRemoveReviewCard,
                        onRetryCutout = { cardId -> onRetryCutout(active.id, cardId) },
                        onRetryActivePhoto = onRetryActivePhoto,
                        onSaveActiveReview = onSaveActiveReview,
                        onSkipActivePhoto = onSkipActivePhoto,
                        onKeepForLater = onKeepForLater,
                        onAddWithoutAi = onAddWithoutAi,
                        resetTimeLabel = resetTimeLabel,
                    )
                }

                showBlankForm -> {
                    BlankManualItemForm(
                        onBack = onCloseBlankForm,
                        onSave = onSaveManualItem,
                    )
                }

                else -> {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Add to wardrobe",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Pick photos from your gallery — Momo detects every piece and cuts them out on your phone.",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.mutedForeground,
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        QueueSourceActionRow(
                            icon = Icons.Rounded.CameraAlt,
                            title = "Take photo",
                            subtitle = "Use your camera",
                            primaryBox = true,
                            onClick = launchCamera,
                            testTag = "add_take_photo",
                        )
                        QueueSourceActionRow(
                            icon = Icons.Rounded.Collections,
                            title = "Choose from gallery",
                            subtitle = "Pick one or many photos",
                            primaryBox = false,
                            onClick = launchGallery,
                            testTag = "add_choose_gallery",
                        )
                        QueueSourceActionRow(
                            icon = Icons.Rounded.Edit,
                            title = "Add without photo",
                            subtitle = "Type the details manually",
                            primaryBox = false,
                            onClick = onOpenBlankForm,
                            testTag = "add_without_photo",
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QueueHeaderChip(
    index: Int,
    total: Int,
    tagRemaining: Int,
    isExempt: Boolean,
) {
    val colors = ClosetTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = CircleShape,
            color = colors.accent,
        ) {
            Text(
                text = "Reading photo $index of $total…",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = colors.accentForeground,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
        if (!isExempt && tagRemaining != Int.MAX_VALUE) {
            Text(
                text = "$tagRemaining photo reads left today",
                style = MaterialTheme.typography.labelSmall,
                color = colors.mutedForeground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ActiveQueueBody(
    item: PhotoQueueItem,
    onSelectPerson: (Int) -> Unit,
    onUpdateReviewCard: (cardId: String, name: String?, category: String?, colour: String?) -> Unit,
    onDismissCardMatch: (String) -> Unit,
    onRemoveReviewCard: (String) -> Unit,
    onRetryCutout: (String) -> Unit,
    onRetryActivePhoto: () -> Unit,
    onSaveActiveReview: () -> Unit,
    onSkipActivePhoto: () -> Unit,
    onKeepForLater: () -> Unit,
    onAddWithoutAi: () -> Unit,
    resetTimeLabel: String,
) {
    val colors = ClosetTheme.colors

    when (item.stage) {
        PhotoQueueStage.QUEUED,
        PhotoQueueStage.PREPARING,
        PhotoQueueStage.DETECTING,
        PhotoQueueStage.RATE_LIMITED,
        PhotoQueueStage.SAVING -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                MomoMascot(mood = MascotMood.THINKING, size = 104.dp)
                val statusText = when (item.stage) {
                    PhotoQueueStage.RATE_LIMITED ->
                        item.statusMessage ?: "Taking a short break to stay within free limits…"
                    PhotoQueueStage.SAVING -> "Saving to your wardrobe…"
                    PhotoQueueStage.PREPARING -> "Preparing your photo…"
                    else -> item.statusMessage ?: "Spotting what you're wearing…"
                }
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                if (item.cutoutModelProgress != null) {
                    LinearProgressIndicator(
                        progress = { item.cutoutModelProgress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth(0.75f)
                            .height(6.dp)
                            .clip(CircleShape),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = colors.muted,
                    )
                } else {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary,
                        strokeWidth = 3.dp,
                        modifier = Modifier.size(28.dp),
                    )
                }
                if (item.stage != PhotoQueueStage.SAVING) {
                    TextButton(
                        onClick = onSkipActivePhoto,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Text("Skip this photo", color = colors.mutedForeground)
                    }
                }
            }
        }

        PhotoQueueStage.CHOOSE_PERSON -> {
            ChoosePersonView(
                item = item,
                onSelectPerson = onSelectPerson,
                onSkip = onSkipActivePhoto,
            )
        }

        PhotoQueueStage.NO_CLOTHES_FOUND -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                MomoMascot(mood = MascotMood.SLEEPY, size = 104.dp)
                Text(
                    text = "I couldn't spot any clothes in this photo.",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                Button(
                    onClick = onSkipActivePhoto,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.muted,
                        contentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("queue_skip_photo_button"),
                ) {
                    Text("Skip", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        PhotoQueueStage.FAILED,
        PhotoQueueStage.RATE_LIMIT_EXHAUSTED -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                MomoMascot(mood = MascotMood.SHY, size = 96.dp)
                Text(
                    text = if (item.stage == PhotoQueueStage.RATE_LIMIT_EXHAUSTED) {
                        "Try again later"
                    } else {
                        item.errorMessage ?: "Couldn't read this photo."
                    },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                if (item.stage == PhotoQueueStage.RATE_LIMIT_EXHAUSTED) {
                    Text(
                        text = "Free API limits were reached after retrying. Wait a minute and try again.",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.mutedForeground,
                        textAlign = TextAlign.Center,
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onSkipActivePhoto,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.muted,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                    ) {
                        Text("Skip", style = MaterialTheme.typography.labelLarge)
                    }
                    Button(
                        onClick = onRetryActivePhoto,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.coral,
                            contentColor = colors.coralForeground,
                        ),
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                    ) {
                        Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Retry", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        PhotoQueueStage.TAG_LIMIT_REACHED -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                MomoMascot(mood = MascotMood.SLEEPY, size = 104.dp)
                Text(
                    text = item.statusMessage
                        ?: "You've used today's photo reads. The rest will continue after $resetTimeLabel.",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onKeepForLater,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.muted,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("queue_keep_for_later_button"),
                    ) {
                        Text(
                            text = "Keep for later",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Button(
                        onClick = onAddWithoutAi,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .testTag("queue_add_without_ai_button"),
                    ) {
                        Text(
                            text = "Add without AI",
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }

        PhotoQueueStage.SHARED_DAILY_LIMIT -> {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 20.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                MomoMascot(mood = MascotMood.SLEEPY, size = 104.dp)
                Text(
                    text = item.statusMessage
                        ?: "Today's free AI limit is used up for everyone. It resets at $resetTimeLabel.",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    textAlign = TextAlign.Center,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Button(
                        onClick = onKeepForLater,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = colors.muted,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                    ) {
                        Text("Keep for later", style = MaterialTheme.typography.labelLarge)
                    }
                    Button(
                        onClick = onAddWithoutAi,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        shape = CircleShape,
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                    ) {
                        Text("Add without AI", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        PhotoQueueStage.REVIEW -> {
            ReviewDetectedItemsView(
                item = item,
                onUpdateReviewCard = onUpdateReviewCard,
                onDismissCardMatch = onDismissCardMatch,
                onRemoveReviewCard = onRemoveReviewCard,
                onRetryCutout = onRetryCutout,
                onSaveAll = onSaveActiveReview,
                onSkip = onSkipActivePhoto,
            )
        }
    }
}

@Composable
private fun ChoosePersonView(
    item: PhotoQueueItem,
    onSelectPerson: (Int) -> Unit,
    onSkip: () -> Unit,
) {
    val colors = ClosetTheme.colors
    val primaryColor = MaterialTheme.colorScheme.primary
    val bmp = item.analysisBitmap

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text(
            text = "Which one is you?",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
        )
        if (bmp != null) {
            val aspect = (bmp.width.toFloat() / bmp.height.toFloat().coerceAtLeast(1f)).coerceIn(0.6f, 1.6f)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(aspect)
                    .clip(RoundedCornerShape(24.dp))
                    .background(colors.muted),
            ) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Detected people in photo",
                    contentScale = ContentScale.FillBounds,
                    modifier = Modifier.fillMaxSize(),
                )
                Canvas(modifier = Modifier.fillMaxSize()) {
                    item.people.forEachIndexed { idx, person ->
                        val b = person.box2d
                        if (b.size == 4) {
                            val top = (b[0] / 1000f) * size.height
                            val left = (b[1] / 1000f) * size.width
                            val bottom = (b[2] / 1000f) * size.height
                            val right = (b[3] / 1000f) * size.width
                            drawRoundRect(
                                color = primaryColor,
                                topLeft = Offset(left, top),
                                size = Size((right - left).coerceAtLeast(4f), (bottom - top).coerceAtLeast(4f)),
                                cornerRadius = CornerRadius(14.dp.toPx(), 14.dp.toPx()),
                                style = Stroke(width = 3.dp.toPx()),
                            )
                        }
                    }
                }
                item.people.forEachIndexed { idx, person ->
                    val b = person.box2d
                    if (b.size == 4) {
                        val xDp = maxWidth * (b[1] / 1000f)
                        val yDp = maxHeight * (b[0] / 1000f)
                        Box(
                            modifier = Modifier
                                .padding(start = (xDp + 6.dp).coerceAtLeast(0.dp), top = (yDp + 6.dp).coerceAtLeast(0.dp))
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(primaryColor)
                                .clickable { onSelectPerson(idx) },
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item.people.forEachIndexed { idx, _ ->
                Button(
                    onClick = { onSelectPerson(idx) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    shape = CircleShape,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("choose_person_${idx + 1}"),
                ) {
                    Text("Person ${idx + 1}", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        TextButton(
            onClick = onSkip,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .heightIn(min = 48.dp),
        ) {
            Text("Skip photo", color = colors.mutedForeground)
        }
    }
}

@Composable
private fun ReviewDetectedItemsView(
    item: PhotoQueueItem,
    onUpdateReviewCard: (cardId: String, name: String?, category: String?, colour: String?) -> Unit,
    onDismissCardMatch: (String) -> Unit,
    onRemoveReviewCard: (String) -> Unit,
    onRetryCutout: (String) -> Unit,
    onSaveAll: () -> Unit,
    onSkip: () -> Unit,
) {
    val colors = ClosetTheme.colors
    val generatingCount = item.reviewCards.count { it.cutoutStatus == CutoutStatus.GENERATING }
    val allCutoutsDone = generatingCount == 0

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = if (item.reviewCards.size == 1) "1 piece spotted" else "${item.reviewCards.size} pieces spotted",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            if (!item.statusMessage.isNullOrBlank() && item.cutoutModelProgress != null) {
                Text(
                    text = item.statusMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedForeground,
                )
                LinearProgressIndicator(
                    progress = { item.cutoutModelProgress.coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .clip(CircleShape),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = colors.muted,
                )
            }
        }

        if (item.reviewCards.isEmpty()) {
            Text(
                text = "All detected pieces were removed. Skip this photo or save nothing.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedForeground,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
            )
        } else {
            item.reviewCards.forEach { card ->
                ReviewPieceItemCard(
                    card = card,
                    onUpdateName = { onUpdateReviewCard(card.id, it, null, null) },
                    onUpdateCategory = { onUpdateReviewCard(card.id, null, it, null) },
                    onUpdateColour = { onUpdateReviewCard(card.id, null, null, it) },
                    onDismissMatch = { onDismissCardMatch(card.id) },
                    onRemove = { onRemoveReviewCard(card.id) },
                    onRetryCutout = { onRetryCutout(card.id) },
                )
            }
        }

        Button(
            onClick = onSaveAll,
            enabled = allCutoutsDone,
            colors = ButtonDefaults.buttonColors(
                containerColor = colors.coral,
                contentColor = colors.coralForeground,
                disabledContainerColor = colors.coral.copy(alpha = 0.65f),
                disabledContentColor = colors.coralForeground,
            ),
            shape = CircleShape,
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("queue_add_all_button"),
        ) {
            if (!allCutoutsDone) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = colors.coralForeground,
                    strokeWidth = 2.dp,
                )
                Spacer(Modifier.width(8.dp))
                val cutting = item.reviewCards.firstOrNull { it.cutoutStatus == CutoutStatus.GENERATING }
                Text(
                    text = if (cutting != null) "Cutting out ${cutting.name}…" else "Cutting out…",
                    style = MaterialTheme.typography.labelLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            } else {
                Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(
                    text = if (item.reviewCards.isEmpty()) "Done" else "Add all",
                    style = MaterialTheme.typography.titleSmall,
                )
            }
        }

        TextButton(
            onClick = onSkip,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .heightIn(min = 48.dp)
                .testTag("queue_skip_photo_button"),
        ) {
            Text("Skip this photo", color = colors.mutedForeground)
        }
    }
}

@Composable
private fun ReviewPieceItemCard(
    card: ReviewPieceCard,
    onUpdateName: (String) -> Unit,
    onUpdateCategory: (String) -> Unit,
    onUpdateColour: (String) -> Unit,
    onDismissMatch: () -> Unit,
    onRemove: () -> Unit,
    onRetryCutout: () -> Unit,
) {
    val colors = ClosetTheme.colors
    val isGenerating = card.cutoutStatus == CutoutStatus.GENERATING
    val isFallback = card.cutoutStatus == CutoutStatus.FALLBACK

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(4.dp, RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        color = colors.card,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                Box(modifier = Modifier.size(96.dp)) {
                    LocalCutoutPreviewTile(
                        bitmap = if (isFallback) card.cropBitmap else card.cutoutBitmap,
                        lightness = card.lightness,
                        isLoading = isGenerating,
                        cornerRadius = 20.dp,
                        isRoundedCropFallback = isFallback,
                        modifier = Modifier.fillMaxSize(),
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (card.isMatched) {
                            Surface(
                                shape = CircleShape,
                                color = colors.muted,
                                modifier = Modifier.weight(1f, fill = false),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Link,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = "Already in your wardrobe: ${card.matchItemName.orEmpty()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        } else {
                            Surface(
                                shape = CircleShape,
                                color = colors.accent,
                            ) {
                                Text(
                                    text = "New",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = colors.accentForeground,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }

                        IconButton(
                            onClick = onRemove,
                            modifier = Modifier.semantics { contentDescription = "Remove ${card.name}" },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = null,
                                tint = colors.mutedForeground,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    if (card.isMatched) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(role = Role.Button, onClick = onDismissMatch)
                                .padding(vertical = 2.dp),
                        ) {
                            Text(
                                text = "Not the same",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    } else if (isGenerating) {
                        Text(
                            text = if (com.example.data.RenderClient.isConfigured) {
                                "Making the mannequin view…"
                            } else {
                                "Cutting out ${card.name}…"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.mutedForeground,
                        )
                    } else if (isFallback) {
                        Text(
                            text = card.cutoutError ?: "Couldn't make the mannequin view",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedForeground,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(role = Role.Button, onClick = onRetryCutout)
                                .padding(vertical = 2.dp),
                        ) {
                            Text(
                                text = "Retry",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            if (!card.isMatched) {
                OutlinedTextField(
                    value = card.name,
                    onValueChange = { if (it.length <= 60) onUpdateName(it) },
                    label = { Text("Name") },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.background,
                        unfocusedContainerColor = MaterialTheme.colorScheme.background,
                        focusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f) /* QA-10 */,
                        unfocusedBorderColor = colors.inputBorder,
                    ),
                    textStyle = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.fillMaxWidth(),
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(
                        value = card.colour,
                        onValueChange = { if (it.length <= 30) onUpdateColour(it) },
                        label = { Text("Colour") },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.background,
                            unfocusedContainerColor = MaterialTheme.colorScheme.background,
                            focusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f) /* QA-10 */,
                            unfocusedBorderColor = colors.inputBorder,
                        ),
                        textStyle = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f),
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CATEGORIES.forEach { cat ->
                        ClosetChip(
                            label = cat,
                            selected = card.category == cat,
                            onClick = { onUpdateCategory(cat) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BlankManualItemForm(
    onBack: () -> Unit,
    onSave: (name: String, category: String, colour: String, tagsCsv: String) -> Unit,
) {
    val colors = ClosetTheme.colors
    var name by rememberSaveable { mutableStateOf("") }
    // QA-35: no pre-selected category, so quick manual entries aren't filed as Tops by mistake.
    var category by rememberSaveable { mutableStateOf("") }
    var colour by rememberSaveable { mutableStateOf("") }
    var tagsText by rememberSaveable { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Text(
            text = "Add a piece",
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
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = onBack,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.muted,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
                shape = CircleShape,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
            ) {
                Text("Back", style = MaterialTheme.typography.labelLarge)
            }
            Button(
                onClick = { onSave(name, category, colour, tagsText) },
                enabled = name.trim().isNotEmpty() && category.isNotEmpty(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.coral,
                    contentColor = colors.coralForeground,
                ),
                shape = CircleShape,
                modifier = Modifier
                    .weight(1f)
                    .height(52.dp),
            ) {
                Text("Add piece", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun QueueSourceActionRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    primaryBox: Boolean,
    onClick: () -> Unit,
    testTag: String,
) {
    val colors = ClosetTheme.colors
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(
                elevation = 8.dp,
                shape = RoundedCornerShape(28.dp),
                ambientColor = Color.Black.copy(alpha = 0.06f),
                spotColor = Color.Black.copy(alpha = 0.10f),
            )
            .clip(RoundedCornerShape(28.dp))
            .clickable(role = Role.Button, onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(28.dp),
        color = colors.card,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(24.dp))
                    .background(if (primaryBox) MaterialTheme.colorScheme.primary else colors.accent),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = if (primaryBox) MaterialTheme.colorScheme.onPrimary else colors.accentForeground,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.mutedForeground,
                )
            }
        }
    }
}
