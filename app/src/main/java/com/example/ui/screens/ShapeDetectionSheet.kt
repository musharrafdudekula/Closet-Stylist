package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.StyleProfileOptions
import com.example.detection.DetectionConfidence
import com.example.detection.DetectionMode
import com.example.detection.DetectionOutcome
import com.example.detection.ShapeClassifier
import com.example.detection.ShapeDetectionResult
import com.example.detection.ShapeDetector
import com.example.ui.components.BodyTypeIllustration
import com.example.ui.components.FaceShapeIllustration
import com.example.ui.theme.ClosetTheme
import kotlinx.coroutines.launch

private sealed interface DetectionScreenState {
    data object Guide : DetectionScreenState
    data object Camera : DetectionScreenState
    data object Analyzing : DetectionScreenState
    data class Result(val result: ShapeDetectionResult) : DetectionScreenState
    data class NeedsRetry(val message: String) : DetectionScreenState
    data object ManualPick : DetectionScreenState
}

/**
 * Full-screen private on-device body type or face shape detection flow.
 *
 * Photos are processed entirely in memory on the device and discarded immediately.
 * Nothing is ever uploaded or saved. Body type pictures always use [BodyTypeIllustration].
 */
@Composable
fun ShapeDetectionSheet(
    mode: DetectionMode,
    gender: String,
    currentValue: String,
    onConfirm: (shape: String, source: String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val colors = ClosetTheme.colors

    var screenState by remember { mutableStateOf<DetectionScreenState>(DetectionScreenState.Guide) }
    var cameraDeniedNotice by remember { mutableStateOf(false) }

    fun analyzePhoto(uri: Uri) {
        screenState = DetectionScreenState.Analyzing
        scope.launch {
            val outcome = ShapeDetector.detectFromUri(
                context = context,
                uri = uri,
                mode = mode,
                gender = gender,
            )
            screenState = when (outcome) {
                is DetectionOutcome.Success -> DetectionScreenState.Result(outcome.result)
                is DetectionOutcome.NeedsBetterPhoto -> DetectionScreenState.NeedsRetry(outcome.message)
            }
        }
    }

    fun analyzeBitmap(bitmap: Bitmap) {
        screenState = DetectionScreenState.Analyzing
        scope.launch {
            val outcome = ShapeDetector.detectFromBitmap(
                bitmap = bitmap,
                mode = mode,
                gender = gender,
            )
            screenState = when (outcome) {
                is DetectionOutcome.Success -> DetectionScreenState.Result(outcome.result)
                is DetectionOutcome.NeedsBetterPhoto -> DetectionScreenState.NeedsRetry(outcome.message)
            }
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            cameraDeniedNotice = false
            screenState = DetectionScreenState.Camera
        } else {
            cameraDeniedNotice = true
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        if (uri != null) {
            analyzePhoto(uri)
        }
    }

    fun requestCameraAndCapture() {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.CAMERA,
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPermission) {
            cameraDeniedNotice = false
            screenState = DetectionScreenState.Camera
        } else {
            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    if (screenState is DetectionScreenState.Camera) {
        InAppCameraCaptureScreen(
            mode = mode,
            onBitmapCaptured = ::analyzeBitmap,
            onPickGallery = {
                screenState = DetectionScreenState.Guide
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                )
            },
            onError = { msg ->
                screenState = DetectionScreenState.NeedsRetry(msg)
            },
            onClose = {
                screenState = DetectionScreenState.Guide
            },
        )
        return
    }

    val handleBack = {
        when (screenState) {
            is DetectionScreenState.Camera -> screenState = DetectionScreenState.Guide
            is DetectionScreenState.ManualPick -> screenState = DetectionScreenState.Guide
            is DetectionScreenState.Result -> screenState = DetectionScreenState.Guide
            is DetectionScreenState.NeedsRetry -> screenState = DetectionScreenState.Guide
            is DetectionScreenState.Analyzing -> { /* Wait for in-memory inference to clean up */ }
            is DetectionScreenState.Guide -> onDismiss()
        }
    }

    BackHandler(onBack = handleBack)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = handleBack,
                    enabled = screenState !is DetectionScreenState.Analyzing,
                    modifier = Modifier.testTag("shape_detect_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }
                Text(
                    text = mode.title,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f),
                )
            }

            // Content
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                when (val state = screenState) {
                    DetectionScreenState.Guide -> GuideContent(
                        mode = mode,
                        cameraDeniedNotice = cameraDeniedNotice,
                        onTakePhoto = ::requestCameraAndCapture,
                        onChooseGallery = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                            )
                        },
                        onChooseManually = { screenState = DetectionScreenState.ManualPick },
                    )

                    DetectionScreenState.Camera -> Unit

                    DetectionScreenState.Analyzing -> AnalyzingContent(mode = mode)

                    is DetectionScreenState.Result -> ResultContent(
                        result = state.result,
                        gender = gender,
                        onLooksRight = {
                            onConfirm(state.result.label, StyleProfileOptions.SOURCE_DETECTED)
                        },
                        onChangeIt = {
                            screenState = DetectionScreenState.ManualPick
                        },
                        onTryAnother = {
                            screenState = DetectionScreenState.Guide
                        },
                    )

                    is DetectionScreenState.NeedsRetry -> RetryContent(
                        message = state.message,
                        onTryAgain = { screenState = DetectionScreenState.Guide },
                        onChooseManually = { screenState = DetectionScreenState.ManualPick },
                    )

                    DetectionScreenState.ManualPick -> ManualPickContent(
                        mode = mode,
                        gender = gender,
                        currentValue = currentValue,
                        onPick = { picked ->
                            onConfirm(picked, StyleProfileOptions.SOURCE_CHOSEN)
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun GuideContent(
    mode: DetectionMode,
    cameraDeniedNotice: Boolean,
    onTakePhoto: () -> Unit,
    onChooseGallery: () -> Unit,
    onChooseManually: () -> Unit,
) {
    val colors = ClosetTheme.colors
    val tips = if (mode == DetectionMode.BODY_TYPE) {
        listOf(
            "Stand straight facing the camera with your arms relaxed at your sides.",
            "Keep your shoulders, waist, and hips in frame in soft, even lighting.",
            "Fitted or simple everyday clothes help Momo read your natural proportions.",
        )
    } else {
        listOf(
            "Look straight into the camera with a calm, neutral expression.",
            "Brush hair gently back from your forehead, cheeks, and jawline.",
            "Use even front lighting so your natural contours show clearly.",
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.12f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = if (mode == DetectionMode.BODY_TYPE) {
                    Icons.Rounded.AccessibilityNew
                } else {
                    Icons.Rounded.Face
                },
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(34.dp),
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = if (mode == DetectionMode.BODY_TYPE) {
                    "Find styles that suit you"
                } else {
                    "Spot necklines & frames that suit you"
                },
                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = TextAlign.Center,
            )
            Text(
                text = "A quick, private check helps Momo suggest cuts and proportions you'll love. You always have the final say.",
                style = MaterialTheme.typography.bodyMedium,
                color = colors.mutedForeground,
                textAlign = TextAlign.Center,
            )
        }

        // Prominent privacy guarantee card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f), RoundedCornerShape(22.dp))
                .testTag("shape_detect_privacy_card"),
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Lock,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "Private & on your phone only",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Detection runs right on your phone. Your photo is processed in memory and discarded immediately — it is never uploaded or saved anywhere.",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.mutedForeground,
                    )
                }
            }
        }

        // Quick framing tips
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            color = colors.card,
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "For the clearest result",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                tips.forEachIndexed { idx, tip ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Box(
                            modifier = Modifier
                                .padding(top = 2.dp)
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(colors.muted),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = "${idx + 1}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Text(
                            text = tip,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedForeground,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }

        if (cameraDeniedNotice) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = colors.muted,
            ) {
                Text(
                    text = "Camera permission is off — no problem. You can choose a photo from your gallery or pick your shape manually below.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(14.dp),
                )
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = onTakePhoto,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("shape_detect_take_photo"),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Icon(Icons.Rounded.CameraAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(
                    text = "Take a photo",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                )
            }

            OutlinedButton(
                onClick = onChooseGallery,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("shape_detect_pick_gallery"),
                shape = RoundedCornerShape(18.dp),
            ) {
                Icon(Icons.Rounded.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(
                    text = "Choose from gallery",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                )
            }

            TextButton(
                onClick = onChooseManually,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .minimumInteractiveComponentSize()
                    .testTag("shape_detect_pick_manual"),
            ) {
                Text(
                    text = "Prefer to choose manually?",
                    color = colors.mutedForeground,
                )
            }
        }
    }
}

@Composable
private fun AnalyzingContent(mode: DetectionMode) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        CircularProgressIndicator(
            modifier = Modifier.size(44.dp),
            color = MaterialTheme.colorScheme.primary,
            strokeWidth = 3.5.dp,
        )
        Text(
            text = if (mode == DetectionMode.BODY_TYPE) {
                "Reading proportions on your phone…"
            } else {
                "Reading contours on your phone…"
            },
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "Your photo stays in memory only and will be cleared the instant we finish.",
            style = MaterialTheme.typography.bodySmall,
            color = ClosetTheme.colors.mutedForeground,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun ResultContent(
    result: ShapeDetectionResult,
    gender: String,
    onLooksRight: () -> Unit,
    onChangeIt: () -> Unit,
    onTryAnother: () -> Unit,
) {
    val colors = ClosetTheme.colors
    val confidenceBg = when (result.confidence) {
        DetectionConfidence.HIGH -> MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
        DetectionConfidence.MEDIUM -> colors.muted
        DetectionConfidence.LOW -> colors.muted
    }
    val confidenceTint = when (result.confidence) {
        DetectionConfidence.HIGH -> MaterialTheme.colorScheme.primary
        DetectionConfidence.MEDIUM -> MaterialTheme.colorScheme.onSurface
        DetectionConfidence.LOW -> colors.mutedForeground
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Confidence label pill
        Surface(
            shape = CircleShape,
            color = confidenceBg,
            modifier = Modifier.testTag("shape_detect_confidence_badge"),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = confidenceTint,
                    modifier = Modifier.size(16.dp),
                )
                Text(
                    text = "${result.confidence.label} confidence",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = confidenceTint,
                )
            }
        }

        // Illustration hero card
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, colors.border, RoundedCornerShape(28.dp)),
            shape = RoundedCornerShape(28.dp),
            color = colors.card,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (result.mode == DetectionMode.BODY_TYPE) {
                    // Always reuse existing BodyTypeIllustration (backed by BodyTypeArt.kt)
                    BodyTypeIllustration(
                        bodyType = result.label,
                        gender = gender,
                        strokeColor = MaterialTheme.colorScheme.primary,
                        fillColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        size = 112.dp,
                    )
                } else {
                    FaceShapeIllustration(
                        faceShape = result.label,
                        strokeColor = MaterialTheme.colorScheme.primary,
                        fillColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        size = 116.dp,
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text(
                        text = "Closest match",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.mutedForeground,
                    )
                    Text(
                        text = result.label,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("shape_detect_result_label"),
                    )
                    Text(
                        text = result.summary,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.mutedForeground,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }

        // Positive styling guidance card
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
        ) {
            Text(
                text = result.stylingTips,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(16.dp),
                textAlign = TextAlign.Center,
            )
        }

        Text(
            text = "Your photo has already been discarded. You always have the final say.",
            style = MaterialTheme.typography.labelMedium,
            color = colors.mutedForeground,
            textAlign = TextAlign.Center,
        )

        // Primary decision buttons: "Looks right" and "Change it"
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Button(
                onClick = onLooksRight,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("shape_detect_looks_right"),
                shape = RoundedCornerShape(18.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
            ) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.size(8.dp))
                Text(
                    text = "Looks right",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                )
            }

            OutlinedButton(
                onClick = onChangeIt,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 54.dp)
                    .testTag("shape_detect_change_it"),
                shape = RoundedCornerShape(18.dp),
            ) {
                Text(
                    text = "Change it",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                )
            }

            TextButton(
                onClick = onTryAnother,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .minimumInteractiveComponentSize()
                    .testTag("shape_detect_try_another"),
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.size(6.dp))
                Text("Try another photo", color = colors.mutedForeground)
            }
        }
    }
}

@Composable
private fun RetryContent(
    message: String,
    onTryAgain: () -> Unit,
    onChooseManually: () -> Unit,
) {
    val colors = ClosetTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text(
            text = "Let's try one more angle",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center,
        )
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = colors.mutedForeground,
            textAlign = TextAlign.Center,
        )
        Text(
            text = "Your previous photo was already discarded from memory.",
            style = MaterialTheme.typography.labelSmall,
            color = colors.mutedForeground,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = onTryAgain,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .testTag("shape_detect_retry"),
            shape = RoundedCornerShape(18.dp),
        ) {
            Text("Try another photo")
        }
        OutlinedButton(
            onClick = onChooseManually,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 54.dp)
                .testTag("shape_detect_retry_manual"),
            shape = RoundedCornerShape(18.dp),
        ) {
            Text("Choose manually")
        }
    }
}

@Composable
private fun ManualPickContent(
    mode: DetectionMode,
    gender: String,
    currentValue: String,
    onPick: (String) -> Unit,
) {
    val colors = ClosetTheme.colors
    val options = if (mode == DetectionMode.BODY_TYPE) {
        StyleProfileOptions.bodyTypesForGender(gender)
    } else {
        StyleProfileOptions.FACE_SHAPES
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Text(
            text = if (mode == DetectionMode.BODY_TYPE) {
                "Pick the silhouette that feels most like you"
            } else {
                "Pick the face shape that feels closest to you"
            },
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = "You always have the final say — Momo will use your choice to suggest styles that suit you.",
            style = MaterialTheme.typography.bodyMedium,
            color = colors.mutedForeground,
        )

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            options.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    rowItems.forEach { shape ->
                        val active = currentValue == shape
                        val borderColor = if (active) MaterialTheme.colorScheme.primary else colors.border
                        val tipCopy = if (mode == DetectionMode.BODY_TYPE) {
                            ShapeClassifier.bodyShapeCopy(shape).summary
                        } else {
                            ShapeClassifier.faceShapeCopy(shape).summary
                        }
                        Surface(
                            onClick = { onPick(shape) },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 148.dp)
                                .border(if (active) 2.dp else 1.dp, borderColor, RoundedCornerShape(22.dp))
                                .testTag("shape_manual_${shape.lowercase().replace(' ', '_')}"),
                            shape = RoundedCornerShape(22.dp),
                            color = if (active) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f) else colors.card,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                if (mode == DetectionMode.BODY_TYPE) {
                                    // Always reuse existing BodyTypeIllustration (backed by BodyTypeArt.kt)
                                    BodyTypeIllustration(
                                        bodyType = shape,
                                        gender = gender,
                                        strokeColor = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        fillColor = if (active) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                        } else {
                                            colors.muted
                                        },
                                        size = 64.dp,
                                    )
                                } else {
                                    FaceShapeIllustration(
                                        faceShape = shape,
                                        strokeColor = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                        fillColor = if (active) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                        } else {
                                            colors.muted
                                        },
                                        size = 64.dp,
                                    )
                                }
                                Text(
                                    text = shape,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                )
                                Text(
                                    text = tipCopy,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.mutedForeground,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                    if (rowItems.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
