package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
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
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.StyleProfile
import com.example.data.StyleProfileOptions
import com.example.detection.DetectionMode
import com.example.ui.LocalHapticsManager
import com.example.ui.theme.ClosetTheme

private const val TOTAL_SURVEY_STEPS = 11

/**
 * Full-screen 11-step Style profile survey (one question per screen).
 * Every question is optional; Skip advances past the current step, and users can
 * dismiss the full survey via "Skip for now" or return to edit anytime from Profile.
 */
@Composable
fun StyleSurveyScreen(
    initialProfile: StyleProfile,
    isEditingFromProfile: Boolean,
    saving: Boolean,
    onSave: (StyleProfile) -> Unit,
    onSkipAll: (StyleProfile) -> Unit,
    onClose: () -> Unit,
) {
    val colors = ClosetTheme.colors
    val haptics = LocalHapticsManager.current
    var draft by remember(initialProfile) { mutableStateOf(initialProfile) }
    var step by remember { mutableIntStateOf(0) }
    var goingForward by remember { mutableStateOf(true) }
    var activeDetectionMode by remember { mutableStateOf<DetectionMode?>(null) }

    val handleBack = {
        haptics?.softTick()
        if (step > 0) {
            goingForward = false
            step -= 1
        } else if (isEditingFromProfile) {
            onClose()
        } else {
            onSkipAll(draft)
        }
    }

    val advanceOrSave = {
        if (step < TOTAL_SURVEY_STEPS - 1) {
            haptics?.softTick()
            goingForward = true
            step += 1
        } else {
            onSave(draft)
        }
    }

    BackHandler(enabled = !saving, onBack = handleBack)

    val progressTarget = (step + 1).toFloat() / TOTAL_SURVEY_STEPS.toFloat()
    val animatedProgress by animateFloatAsState(
        targetValue = progressTarget,
        animationSpec = tween(260),
        label = "surveyProgress",
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
        ) {
            // Top bar: Back, Progress pill, Skip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                IconButton(
                    onClick = handleBack,
                    enabled = !saving,
                    modifier = Modifier.testTag("style_survey_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = if (step == 0) "Close" else "Back",
                        tint = MaterialTheme.colorScheme.onBackground,
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(CircleShape)
                            .background(colors.muted),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(animatedProgress.coerceIn(0f, 1f))
                                .height(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                    }
                    Text(
                        text = "Step ${step + 1} of $TOTAL_SURVEY_STEPS",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mutedForeground,
                    )
                }

                TextButton(
                    onClick = {
                        if (step < TOTAL_SURVEY_STEPS - 1) {
                            advanceOrSave()
                        } else {
                            onSave(draft)
                        }
                    },
                    enabled = !saving,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("style_survey_skip_button"),
                ) {
                    Text(
                        text = if (step < TOTAL_SURVEY_STEPS - 1) "Skip" else "Done",
                        color = colors.mutedForeground,
                    )
                }
            }

            // Question content with gentle horizontal slide
            val scrollState = rememberScrollState()
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(scrollState)
                    .padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = 28.dp),
            ) {
                AnimatedContent(
                    targetState = step,
                    transitionSpec = {
                        val dir = if (goingForward) 1 else -1
                        (slideInHorizontally(tween(240)) { it / 3 * dir } + fadeIn(tween(180))) togetherWith
                            (slideOutHorizontally(tween(200)) { -it / 3 * dir } + fadeOut(tween(140)))
                    },
                    label = "surveyStepTransition",
                ) { currentStep ->
                    when (currentStep) {
                        0 -> GenderSurveyStep(
                            selected = draft.gender,
                            onSelect = { chosen ->
                                val bodyTypes = StyleProfileOptions.bodyTypesForGender(chosen)
                                val keepBody = draft.bodyType in bodyTypes
                                draft = draft.copy(
                                    gender = chosen,
                                    bodyType = if (keepBody) draft.bodyType else "",
                                    bodyTypeSource = if (keepBody) draft.bodyTypeSource else "",
                                )
                            },
                        )
                        1 -> SingleChoiceSurveyStep(
                            title = "How old are you?",
                            subtitle = "Helps Momo balance trends, comfort, and polish — totally optional.",
                            options = StyleProfileOptions.AGE_RANGES,
                            selected = draft.ageRange,
                            onSelect = { draft = draft.copy(ageRange = it) },
                        )
                        2 -> HeightSurveyStep(
                            heightCm = draft.heightCm,
                            heightUnit = draft.heightUnit,
                            onChange = { cm, unit ->
                                draft = draft.copy(heightCm = cm, heightUnit = unit)
                            },
                        )
                        3 -> BodyTypeSurveyStep(
                            gender = draft.gender,
                            selected = draft.bodyType,
                            source = draft.bodyTypeSource,
                            onSelect = { chosen ->
                                draft = draft.copy(
                                    bodyType = chosen,
                                    bodyTypeSource = if (chosen.isNotBlank()) StyleProfileOptions.SOURCE_CHOSEN else "",
                                )
                            },
                            onDetectWithPhoto = { activeDetectionMode = DetectionMode.BODY_TYPE },
                        )
                        4 -> FaceShapeSurveyStep(
                            selected = draft.faceShape,
                            source = draft.faceShapeSource,
                            onSelect = { chosen ->
                                draft = draft.copy(
                                    faceShape = chosen,
                                    faceShapeSource = if (chosen.isNotBlank()) StyleProfileOptions.SOURCE_CHOSEN else "",
                                )
                            },
                            onDetectWithPhoto = { activeDetectionMode = DetectionMode.FACE_SHAPE },
                        )
                        5 -> SingleChoiceSurveyStep(
                            title = "What fit feels most like you?",
                            subtitle = "We'll lean into silhouettes you actually feel great wearing.",
                            options = StyleProfileOptions.FITS,
                            selected = draft.preferredFit,
                            onSelect = { draft = draft.copy(preferredFit = it) },
                        )
                        6 -> MultiChoiceSurveyStep(
                            title = "Which styles do you reach for?",
                            subtitle = "Pick as many as you like — mix and match is our favourite.",
                            options = StyleProfileOptions.STYLES,
                            selected = draft.styles,
                            onToggle = { opt ->
                                val next = draft.styles.toMutableList()
                                if (opt in next) next.remove(opt) else next.add(opt)
                                draft = draft.copy(styles = next)
                            },
                        )
                        7 -> ColoursSurveyStep(
                            loved = draft.lovedColours,
                            avoided = draft.avoidedColours,
                            onToggleLoved = { name ->
                                val nextLoved = draft.lovedColours.toMutableList()
                                val nextAvoided = draft.avoidedColours.toMutableList()
                                if (name in nextLoved) {
                                    nextLoved.remove(name)
                                } else {
                                    nextLoved.add(name)
                                    nextAvoided.remove(name)
                                }
                                draft = draft.copy(lovedColours = nextLoved, avoidedColours = nextAvoided)
                            },
                            onToggleAvoided = { name ->
                                val nextLoved = draft.lovedColours.toMutableList()
                                val nextAvoided = draft.avoidedColours.toMutableList()
                                if (name in nextAvoided) {
                                    nextAvoided.remove(name)
                                } else {
                                    nextAvoided.add(name)
                                    nextLoved.remove(name)
                                }
                                draft = draft.copy(lovedColours = nextLoved, avoidedColours = nextAvoided)
                            },
                        )
                        8 -> MultiChoiceSurveyStep(
                            title = "What are you dressing for most?",
                            subtitle = "Pick all the places you'll ask Momo for outfit ideas.",
                            options = StyleProfileOptions.PURPOSES,
                            selected = draft.purposes,
                            onToggle = { opt ->
                                val next = draft.purposes.toMutableList()
                                if (opt in next) next.remove(opt) else next.add(opt)
                                draft = draft.copy(purposes = next)
                            },
                        )
                        9 -> SingleChoiceSurveyStep(
                            title = "Budget for new buys (in ₹)?",
                            subtitle = "Whenever Momo spots a missing piece, we'll keep ideas realistic for you.",
                            options = StyleProfileOptions.BUDGETS,
                            selected = draft.budget,
                            onSelect = { draft = draft.copy(budget = it) },
                        )
                        else -> HairSurveyStep(
                            hairLength = draft.hairLength,
                            wantSuggestions = draft.wantHairstyleSuggestions,
                            onSelectLength = { draft = draft.copy(hairLength = it) },
                            onSelectWantSuggestions = { draft = draft.copy(wantHairstyleSuggestions = it) },
                        )
                    }
                }
            }

            // Bottom action bar
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Button(
                    onClick = advanceOrSave,
                    enabled = !saving,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 54.dp)
                        .testTag("style_survey_next_button"),
                    shape = RoundedCornerShape(18.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    if (saving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                    } else {
                        Text(
                            text = if (step < TOTAL_SURVEY_STEPS - 1) "Next" else "Save style profile",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        )
                    }
                }

                if (!isEditingFromProfile && step == 0) {
                    TextButton(
                        onClick = { onSkipAll(draft) },
                        enabled = !saving,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("style_survey_skip_all_button"),
                    ) {
                        Text(
                            text = "Skip for now — I'll do this later",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.mutedForeground,
                        )
                    }
                } else {
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }

    activeDetectionMode?.let { mode ->
        ShapeDetectionSheet(
            mode = mode,
            gender = draft.gender,
            currentValue = if (mode == DetectionMode.BODY_TYPE) draft.bodyType else draft.faceShape,
            onConfirm = { shape, source ->
                draft = if (mode == DetectionMode.BODY_TYPE) {
                    draft.copy(bodyType = shape, bodyTypeSource = source)
                } else {
                    draft.copy(faceShape = shape, faceShapeSource = source)
                }
                activeDetectionMode = null
            },
            onDismiss = { activeDetectionMode = null },
        )
    }
}
