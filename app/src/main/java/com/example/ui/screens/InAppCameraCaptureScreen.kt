package com.example.ui.screens

import android.graphics.Bitmap
import android.graphics.Matrix
import androidx.activity.compose.BackHandler
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.detection.DetectionMode
import kotlin.math.max

/**
 * In-app CameraX capture screen with live silhouette/oval framing guide.
 * - [DetectionMode.BODY_TYPE]: rear camera default + dashed full-body outline guide.
 * - [DetectionMode.FACE_SHAPE]: front camera default + oval face guide.
 * Captures strictly in memory via [ImageCapture.OnImageCapturedCallback] with zero disk writes.
 */
@Composable
fun InAppCameraCaptureScreen(
    mode: DetectionMode,
    onBitmapCaptured: (Bitmap) -> Unit,
    onPickGallery: () -> Unit,
    onError: (String) -> Unit,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val mainExecutor = remember(context) { ContextCompat.getMainExecutor(context) }

    var useFrontCamera by remember(mode) {
        mutableStateOf(mode == DetectionMode.FACE_SHAPE)
    }
    var isCapturing by remember { mutableStateOf(false) }
    var cameraError by remember { mutableStateOf<String?>(null) }

    val previewView = remember(context) {
        PreviewView(context).apply {
            scaleType = PreviewView.ScaleType.FILL_CENTER
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
        }
    }
    val imageCapture = remember {
        ImageCapture.Builder()
            .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
            .build()
    }

    BackHandler(enabled = !isCapturing, onBack = onClose)

    DisposableEffect(lifecycleOwner, useFrontCamera) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        var activeProvider: ProcessCameraProvider? = null
        val listener = Runnable {
            runCatching {
                val provider = providerFuture.get()
                activeProvider = provider
                val preview = Preview.Builder().build().also {
                    it.surfaceProvider = previewView.surfaceProvider
                }
                val selector = if (useFrontCamera) {
                    CameraSelector.DEFAULT_FRONT_CAMERA
                } else {
                    CameraSelector.DEFAULT_BACK_CAMERA
                }
                provider.unbindAll()
                provider.bindToLifecycle(lifecycleOwner, selector, preview, imageCapture)
                cameraError = null
            }.onFailure {
                cameraError = "Couldn't open the camera. You can choose a photo from your gallery instead."
            }
        }
        providerFuture.addListener(listener, mainExecutor)

        onDispose {
            runCatching { activeProvider?.unbindAll() }
        }
    }

    fun captureInMemory() {
        if (isCapturing || cameraError != null) return
        isCapturing = true
        imageCapture.takePicture(
            mainExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    val bitmap = try {
                        imageProxyToOrientedBitmap(image, mirrorHorizontal = useFrontCamera)
                    } finally {
                        image.close()
                    }
                    isCapturing = false
                    if (bitmap != null) {
                        onBitmapCaptured(bitmap)
                    } else {
                        onError("Couldn't read that photo. Please try again.")
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    isCapturing = false
                    onError("Couldn't capture the photo. Please try again or pick from gallery.")
                }
            },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
    ) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize(),
        )

        // Framing guide overlay
        if (mode == DetectionMode.BODY_TYPE) {
            BodyOutlineGuideOverlay(modifier = Modifier.fillMaxSize())
        } else {
            FaceOvalGuideOverlay(modifier = Modifier.fillMaxSize())
        }

        // Top controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(Color.Black.copy(alpha = 0.35f))
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(
                    onClick = onClose,
                    enabled = !isCapturing,
                    modifier = Modifier.testTag("camera_guide_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Close camera",
                        tint = Color.White,
                    )
                }
                Text(
                    text = if (mode == DetectionMode.BODY_TYPE) "Body photo guide" else "Face photo guide",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = { useFrontCamera = !useFrontCamera },
                    enabled = !isCapturing,
                    modifier = Modifier.testTag("camera_guide_flip_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Cameraswitch,
                        contentDescription = "Switch camera",
                        tint = Color.White,
                    )
                }
            }

            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.55f),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = Color.White.copy(alpha = 0.9f),
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = "Processed in memory only · never saved",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.92f),
                    )
                }
            }
        }

        // Camera unavailable fallback notice
        cameraError?.let { msg ->
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.Black.copy(alpha = 0.78f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
            ) {
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(18.dp),
                )
            }
        }

        // Bottom hint & shutter bar
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .background(Color.Black.copy(alpha = 0.45f))
                .navigationBarsPadding()
                .padding(horizontal = 24.dp, vertical = 18.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = if (mode == DetectionMode.BODY_TYPE) {
                    "Stand straight facing the camera with your whole body inside the outline."
                } else {
                    "Center your face inside the oval and look straight ahead."
                },
                style = MaterialTheme.typography.bodySmall,
                color = Color.White.copy(alpha = 0.92f),
                textAlign = TextAlign.Center,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceEvenly,
            ) {
                IconButton(
                    onClick = onPickGallery,
                    enabled = !isCapturing,
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .testTag("camera_guide_gallery_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PhotoLibrary,
                        contentDescription = "Choose from gallery",
                        tint = Color.White,
                    )
                }

                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .border(4.dp, Color.White, CircleShape)
                        .padding(6.dp)
                        .clip(CircleShape)
                        .background(if (isCapturing || cameraError != null) Color.White.copy(alpha = 0.5f) else Color.White)
                        .clickable(
                            enabled = !isCapturing && cameraError == null,
                            role = Role.Button,
                            onClick = ::captureInMemory,
                        )
                        .semantics { contentDescription = "Take photo" }
                        .testTag("camera_guide_shutter_button"),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isCapturing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            color = Color.Black,
                            strokeWidth = 3.dp,
                        )
                    }
                }

                Spacer(modifier = Modifier.size(52.dp))
            }
        }
    }
}

@Composable
private fun BodyOutlineGuideOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val dash = PathEffect.dashPathEffect(floatArrayOf(22f, 16f), 0f)
        val stroke = Stroke(width = 4.dp.toPx(), pathEffect = dash)
        val guideColor = Color.White.copy(alpha = 0.88f)

        val cx = w / 2f
        val topY = h * 0.19f
        val bottomY = h * 0.77f
        val bodyH = bottomY - topY

        val headRadius = bodyH * 0.082f
        val headCenterY = topY + headRadius

        val neckY = headCenterY + headRadius * 1.15f
        val shoulderY = topY + bodyH * 0.21f
        val chestY = topY + bodyH * 0.34f
        val waistY = topY + bodyH * 0.44f
        val hipY = topY + bodyH * 0.56f
        val kneeY = topY + bodyH * 0.78f
        val ankleY = bottomY

        val halfShoulder = (w * 0.21f).coerceAtMost(bodyH * 0.20f)
        val halfArmOuter = halfShoulder * 1.28f
        val halfWaist = halfShoulder * 0.68f
        val halfHip = halfShoulder * 0.88f
        val halfLegGap = halfShoulder * 0.12f
        val halfAnkle = halfShoulder * 0.20f

        // Subtle frame dimmer outside the guide box
        val frameW = halfArmOuter * 2.3f
        val frameH = bodyH * 1.08f
        drawRoundRect(
            color = Color.Black.copy(alpha = 0.22f),
            topLeft = Offset(cx - frameW / 2f, topY - bodyH * 0.04f),
            size = Size(frameW, frameH),
            cornerRadius = CornerRadius(32.dp.toPx(), 32.dp.toPx()),
        )

        // Head outline
        drawCircle(
            color = guideColor,
            radius = headRadius,
            center = Offset(cx, headCenterY),
            style = stroke,
        )

        // Dashed full-body silhouette outline
        val bodyPath = Path().apply {
            moveTo(cx - headRadius * 0.45f, neckY)
            quadraticTo(cx - halfShoulder * 0.7f, shoulderY * 0.96f, cx - halfShoulder, shoulderY)
            lineTo(cx - halfArmOuter, hipY * 0.94f)
            lineTo(cx - halfShoulder * 0.98f, hipY * 0.97f)
            lineTo(cx - halfShoulder * 0.76f, chestY)
            quadraticTo(cx - halfWaist, waistY, cx - halfHip, hipY)
            lineTo(cx - halfHip * 0.72f, kneeY)
            lineTo(cx - halfLegGap - halfAnkle * 2f, ankleY)
            lineTo(cx - halfLegGap, ankleY)
            lineTo(cx - halfLegGap, hipY * 1.04f)
            lineTo(cx + halfLegGap, hipY * 1.04f)
            lineTo(cx + halfLegGap, ankleY)
            lineTo(cx + halfLegGap + halfAnkle * 2f, ankleY)
            lineTo(cx + halfHip * 0.72f, kneeY)
            lineTo(cx + halfHip, hipY)
            quadraticTo(cx + halfWaist, waistY, cx + halfShoulder * 0.76f, chestY)
            lineTo(cx + halfShoulder * 0.98f, hipY * 0.97f)
            lineTo(cx + halfArmOuter, hipY * 0.94f)
            lineTo(cx + halfShoulder, shoulderY)
            quadraticTo(cx + halfShoulder * 0.7f, shoulderY * 0.96f, cx + headRadius * 0.45f, neckY)
        }
        drawPath(path = bodyPath, color = guideColor, style = stroke)
    }
}

@Composable
private fun FaceOvalGuideOverlay(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val ovalW = (w * 0.64f).coerceAtMost(h * 0.36f)
        val ovalH = ovalW * 1.32f
        val left = (w - ovalW) / 2f
        val top = h * 0.46f - ovalH / 2f

        // Soft cutout dim outside the face oval
        drawRect(color = Color.Black.copy(alpha = 0.38f))
        drawOval(
            color = Color.Transparent,
            topLeft = Offset(left, top),
            size = Size(ovalW, ovalH),
            blendMode = BlendMode.Clear,
        )

        val dash = PathEffect.dashPathEffect(floatArrayOf(20f, 14f), 0f)
        drawOval(
            color = Color.White.copy(alpha = 0.92f),
            topLeft = Offset(left, top),
            size = Size(ovalW, ovalH),
            style = Stroke(width = 3.5.dp.toPx(), pathEffect = dash),
        )
    }
}

private fun imageProxyToOrientedBitmap(image: ImageProxy, mirrorHorizontal: Boolean): Bitmap? {
    val raw = runCatching { image.toBitmap() }.getOrNull() ?: return null
    val matrix = Matrix()
    val rotation = image.imageInfo.rotationDegrees.toFloat()
    if (rotation != 0f) {
        matrix.postRotate(rotation)
    }
    if (mirrorHorizontal) {
        matrix.postScale(-1f, 1f)
    }
    val rotatedMax = if (rotation == 90f || rotation == 270f) {
        max(raw.height, raw.width).toFloat()
    } else {
        max(raw.width, raw.height).toFloat()
    }
    if (rotatedMax > 1024f) {
        val s = 1024f / rotatedMax
        matrix.postScale(s, s)
    }
    if (matrix.isIdentity) return raw
    val transformed = Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true)
    if (transformed !== raw) {
        raw.recycle()
    }
    return transformed
}
