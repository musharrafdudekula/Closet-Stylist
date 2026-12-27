package com.example.ui.components

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CallEnd
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.AudioTranscriber
import com.example.data.ClothingItem
import com.example.data.MascotMood
import com.example.data.VoiceNoteRecorder
import com.example.data.friendlyAiError
import com.example.ui.LocalHapticsManager
import com.example.ui.theme.ClosetTheme
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.AudioTranscriptionConfig
import com.google.firebase.ai.type.LiveSession
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.liveAudioConversationConfig
import com.google.firebase.ai.type.liveGenerationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val LIVE_MODEL_NAME = "gemini-4-live"
private const val LIVE_TAG = "MomoVoiceSheet"

/**
 * Compact mic button for trailingIcon of any notes/style text field.
 * Records short speech and transcribes it via Firebase AI Logic (`gemini-3.5-flash-lite`).
 */
@Composable
fun VoiceTranscribeIconButton(
    onTranscribed: (String) -> Unit,
    onError: (String) -> Unit,
    modifier: Modifier = Modifier,
    testTag: String = "voice_transcribe_button",
) {
    val context = LocalContext.current
    val colors = ClosetTheme.colors
    val scope = rememberCoroutineScope()
    val recorder = remember(context) { VoiceNoteRecorder(context) }
    var isRecording by remember { mutableStateOf(false) }
    var isTranscribing by remember { mutableStateOf(false) }
    var micBlocked by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(recorder) {
        onDispose { recorder.stopAndDiscard() }
    }

    val startRecording = {
        recorder.start()
            .onSuccess { isRecording = true }
            .onFailure { onError(it.message ?: "Couldn't access the microphone.") }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            micBlocked = false
            startRecording()
        } else {
            micBlocked = isPermissionPermanentlyDenied(context, Manifest.permission.RECORD_AUDIO)
            onError(
                if (micBlocked) "Microphone access is off. Tap the mic again to open Settings."
                else "Allow microphone access to dictate notes.",
            )
        }
    }

    val pulseTransition = rememberInfiniteTransition(label = "micPulse")
    val pulse by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.16f,
        animationSpec = infiniteRepeatable(
            animation = tween(650, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "micPulseScale",
    )

    IconButton(
        onClick = {
            when {
                isTranscribing -> Unit
                isRecording -> {
                    isRecording = false
                    val audioRes = recorder.stopAndReadBytes()
                    val bytes = audioRes.getOrNull()
                    if (bytes == null) {
                        onError(audioRes.exceptionOrNull()?.message ?: "Couldn't read audio.")
                        return@IconButton
                    }
                    isTranscribing = true
                    scope.launch {
                        AudioTranscriber.transcribeMp4(bytes)
                            .onSuccess { text ->
                                if (text.isNotBlank()) {
                                    onTranscribed(text)
                                } else {
                                    onError("Didn't catch any speech. Try again.")
                                }
                            }
                            .onFailure { err ->
                                onError(err.message ?: "Couldn't transcribe that recording.")
                            }
                        isTranscribing = false
                    }
                }
                else -> {
                    val granted = ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO,
                    ) == PackageManager.PERMISSION_GRANTED
                    if (granted) {
                        startRecording()
                    } else if (micBlocked) {
                        openAppPermissionSettings(context)
                    } else {
                        permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                    }
                }
            }
        },
        modifier = modifier
            .semantics {
                contentDescription = when {
                    isTranscribing -> "Transcribing audio"
                    isRecording -> "Stop recording and transcribe"
                    else -> "Dictate with voice"
                }
            }
            .testTag(testTag),
    ) {
        when {
            isTranscribing -> CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
                color = MaterialTheme.colorScheme.primary,
            )
            isRecording -> Box(
                modifier = Modifier
                    .scale(pulse)
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(colors.coral.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Stop,
                    contentDescription = null,
                    tint = colors.coral,
                    modifier = Modifier.size(18.dp),
                )
            }
            else -> Icon(
                imageVector = Icons.Rounded.Mic,
                contentDescription = null,
                tint = colors.mutedForeground,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}

private enum class LiveVoicePhase {
    IDLE,
    CONNECTING,
    LIVE,
    ERROR,
}

/**
 * Real-time bidirectional voice conversation sheet with Momo powered by
 * Gemini Live API (`gemini-4-live`) through Firebase AI Logic.
 */
@OptIn(ExperimentalMaterial3Api::class, PublicPreviewAPI::class)
@Composable
fun MomoVoiceSheet(
    nickname: String,
    items: List<ClothingItem>,
    styleNotes: String,
    onDismiss: () -> Unit,
    // QA-06: lets the caller count each voice session against the daily styling limit.
    // Return a failure with a user-facing message to block the session.
    onBeforeStart: suspend () -> Result<Unit> = { Result.success(Unit) },
) {
    val context = LocalContext.current
    val colors = ClosetTheme.colors
    val haptics = LocalHapticsManager.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var phase by remember { mutableStateOf(LiveVoicePhase.IDLE) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var userTranscript by remember { mutableStateOf("") }
    var momoTranscript by remember { mutableStateOf("") }
    var liveSession by remember { mutableStateOf<LiveSession?>(null) }
    var micBlocked by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(phase) {
        when (phase) {
            LiveVoicePhase.LIVE -> haptics?.slowRise()
            LiveVoicePhase.ERROR -> haptics?.reject()
            LiveVoicePhase.IDLE, LiveVoicePhase.CONNECTING -> Unit
        }
    }

    val wardrobeSummary = remember(items) {
        if (items.isEmpty()) {
            "The user has not added any clothes yet."
        } else {
            items.take(80).joinToString("; ") { item ->
                val col = item.colour.takeIf { it.isNotBlank() }?.let { "$it " }.orEmpty()
                "$col${item.name} (${item.category})"
            }
        }
    }

    val stopSession: () -> Unit = {
        val wasActive = phase == LiveVoicePhase.LIVE || phase == LiveVoicePhase.CONNECTING
        val current = liveSession
        liveSession = null
        if (current != null) {
            scope.launch {
                runCatching { current.stopAudioConversation() }
                runCatching { current.close() }
            }
        }
        phase = LiveVoicePhase.IDLE
        if (wasActive) haptics?.lowTick()
    }

    DisposableEffect(Unit) {
        onDispose {
            val current = liveSession
            liveSession = null
            if (current != null) {
                runCatching { current.stopAudioConversation() }
                scope.launch { runCatching { current.close() } }
            }
        }
    }

    @SuppressLint("MissingPermission")
    val startLiveSession: () -> Unit = {
        phase = LiveVoicePhase.CONNECTING
        errorMessage = null
        userTranscript = ""
        momoTranscript = ""
        scope.launch {
            val gate = onBeforeStart()
            if (gate.isFailure) {
                errorMessage = gate.exceptionOrNull()?.message ?: "That's all the styling for today."
                phase = LiveVoicePhase.ERROR
                return@launch
            }
            try {
                val systemText = buildString {
                    append("You are Momo, a warm, witty, concise personal wardrobe stylist cat talking out loud to ")
                    append(if (nickname.isNotBlank()) nickname else "the user")
                    append(". Keep replies brief (1-3 short spoken sentences) and conversational. ")
                    append("Suggest outfits using ONLY items from their wardrobe when recommending clothes. ")
                    if (styleNotes.isNotBlank()) {
                        append("Their persistent style preferences: $styleNotes. ")
                    }
                    append("Their current wardrobe: $wardrobeSummary")
                }

                val liveModel = Firebase.ai.liveModel(
                    modelName = LIVE_MODEL_NAME,
                    generationConfig = liveGenerationConfig {
                        responseModality = ResponseModality.AUDIO
                        inputAudioTranscription = AudioTranscriptionConfig()
                        outputAudioTranscription = AudioTranscriptionConfig()
                    },
                    systemInstruction = content { text(systemText) },
                )

                val session = liveModel.connect()
                liveSession = session
                session.startAudioConversation(
                    liveAudioConversationConfig = liveAudioConversationConfig {
                        enableInterruptions = true
                        transcriptHandler = { inputT, outputT ->
                            val uText = inputT?.text.orEmpty()
                            val mText = outputT?.text.orEmpty()
                            if (uText.isNotBlank()) {
                                userTranscript = uText
                            }
                            if (mText.isNotBlank()) {
                                momoTranscript = mText
                            }
                        }
                    },
                )
                phase = LiveVoicePhase.LIVE
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(LIVE_TAG, "Live voice session failed", e)
                liveSession?.let { s ->
                    runCatching { s.stopAudioConversation() }
                    runCatching { s.close() }
                }
                liveSession = null
                errorMessage = friendlyAiError(e, "Couldn't start live voice chat with Momo.")
                phase = LiveVoicePhase.ERROR
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted) {
            micBlocked = false
            startLiveSession()
        } else {
            micBlocked = isPermissionPermanentlyDenied(context, Manifest.permission.RECORD_AUDIO)
            errorMessage = if (micBlocked) {
                "Microphone access is off for Closet Stylist. Turn it on in Settings to talk to Momo."
            } else {
                "Allow microphone access to talk to Momo."
            }
            phase = LiveVoicePhase.ERROR
        }
    }

    val pulse = rememberInfiniteTransition(label = "momoVoiceRing").animateFloat(
        initialValue = 1f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "momoRingScale",
    )

    ModalBottomSheet(
        onDismissRequest = {
            stopSession()
            onDismiss()
        },
        sheetState = sheetState,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        containerColor = MaterialTheme.colorScheme.background,
        scrimColor = colors.scrim,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp)
                .padding(bottom = sheetBottomPadding(28.dp)),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(
                text = "Talk to Momo",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Text(
                text = when (phase) {
                    LiveVoicePhase.IDLE -> "Ask what to wear, check color combos, or plan your day out loud."
                    LiveVoicePhase.CONNECTING -> "Connecting to Momo…"
                    LiveVoicePhase.LIVE -> "Listening & talking live — speak naturally."
                    LiveVoicePhase.ERROR -> errorMessage ?: "Something went wrong."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = if (phase == LiveVoicePhase.ERROR) colors.destructive else colors.mutedForeground,
                textAlign = TextAlign.Center,
            )

            // Animated Momo inside a breathing voice ring
            Box(
                modifier = Modifier.size(144.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (phase == LiveVoicePhase.LIVE || phase == LiveVoicePhase.CONNECTING) {
                    Box(
                        modifier = Modifier
                            .size(128.dp)
                            .scale(if (phase == LiveVoicePhase.LIVE) pulse.value else 1f)
                            .clip(CircleShape)
                            .background(colors.coral.copy(alpha = 0.14f))
                            .border(
                                width = 1.5.dp,
                                color = colors.coral.copy(alpha = 0.45f),
                                shape = CircleShape,
                            ),
                    )
                }
                MomoMascot(
                    mood = when (phase) {
                        LiveVoicePhase.CONNECTING -> MascotMood.THINKING
                        LiveVoicePhase.LIVE -> MascotMood.HAPPY
                        LiveVoicePhase.ERROR -> MascotMood.SLEEPY
                        LiveVoicePhase.IDLE -> MascotMood.IDLE
                    },
                    size = 96.dp,
                )
            }

            // Live transcripts when active
            if (userTranscript.isNotBlank() || momoTranscript.isNotBlank()) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = colors.card,
                    border = androidx.compose.foundation.BorderStroke(1.dp, colors.border),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (userTranscript.isNotBlank()) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "You",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.mutedForeground,
                                )
                                Text(
                                    text = userTranscript,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                        if (momoTranscript.isNotBlank()) {
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = "Momo",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    text = momoTranscript,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            when (phase) {
                LiveVoicePhase.LIVE -> Button(
                    onClick = stopSession,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.destructive,
                        contentColor = Color.White,
                    ),
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("momo_voice_end_button"),
                ) {
                    Icon(Icons.Rounded.CallEnd, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("End conversation", style = MaterialTheme.typography.titleSmall)
                }

                LiveVoicePhase.CONNECTING -> Button(
                    onClick = stopSession,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.muted,
                        contentColor = MaterialTheme.colorScheme.onBackground,
                    ),
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.width(10.dp))
                    Text("Cancel", style = MaterialTheme.typography.titleSmall)
                }

                LiveVoicePhase.IDLE, LiveVoicePhase.ERROR -> Button(
                    onClick = {
                        val granted = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO,
                        ) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            startLiveSession()
                        } else if (micBlocked) {
                            openAppPermissionSettings(context)
                        } else {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.coral,
                        contentColor = colors.coralForeground,
                    ),
                    shape = CircleShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("momo_voice_start_button"),
                ) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = when {
                            micBlocked -> "Open settings"
                            phase == LiveVoicePhase.ERROR -> "Try again"
                            else -> "Start talking"
                        },
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
            }
        }
    }
}

/**
 * Subtle pill button placed beneath Momo's speech bubble to launch a live voice session.
 */
@Composable
fun TalkToMomoPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ClosetTheme.colors
    Row(
        modifier = modifier
            .heightIn(min = 44.dp)
            .clip(CircleShape)
            .background(colors.card)
            .border(1.dp, colors.border, CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .semantics { contentDescription = "Talk to Momo with live voice" }
            .testTag("talk_to_momo_button"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.GraphicEq,
            contentDescription = null,
            tint = colors.coral,
            modifier = Modifier.size(16.dp),
        )
        Text(
            text = "Talk to Momo",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}
