package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.StyleColourSwatch
import com.example.data.StyleProfileOptions
import com.example.data.cmToFeetInches
import com.example.data.feetInchesToCm
import com.example.ui.LocalHapticsManager
import com.example.ui.components.BodyTypeIllustration
import com.example.ui.components.FaceShapeIllustration
import com.example.ui.theme.ClosetTheme

@Composable
internal fun SurveyStepHeader(title: String, subtitle: String) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onBackground,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = ClosetTheme.colors.mutedForeground,
        )
        Spacer(Modifier.height(12.dp))
    }
}

@Composable
internal fun GenderSurveyStep(
    selected: String,
    onSelect: (String) -> Unit,
) {
    Column {
        SurveyStepHeader(
            title = "First, how should Momo tailor your silhouettes?",
            subtitle = "Every question is optional — share only what helps you get better outfits.",
        )
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            StyleProfileOptions.GENDERS.forEach { option ->
                SelectableOptionCard(
                    label = option,
                    selected = selected == option,
                    onClick = { onSelect(if (selected == option) "" else option) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SingleChoiceSurveyStep(
    title: String,
    subtitle: String,
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit,
) {
    Column {
        SurveyStepHeader(title = title, subtitle = subtitle)
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            options.forEach { option ->
                SelectableOptionCard(
                    label = option,
                    selected = selected == option,
                    onClick = { onSelect(if (selected == option) "" else option) },
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MultiChoiceSurveyStep(
    title: String,
    subtitle: String,
    options: List<String>,
    selected: List<String>,
    onToggle: (String) -> Unit,
) {
    Column {
        SurveyStepHeader(title = title, subtitle = subtitle)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            options.forEach { option ->
                val isSelected = option in selected
                SelectableChipCard(
                    label = option,
                    selected = isSelected,
                    onClick = { onToggle(option) },
                )
            }
        }
    }
}

@Composable
internal fun HeightSurveyStep(
    heightCm: Int?,
    heightUnit: String,
    onChange: (Int?, String) -> Unit,
) {
    val colors = ClosetTheme.colors
    val effectiveCm = heightCm ?: 168

    Column {
        SurveyStepHeader(
            title = "How tall are you?",
            subtitle = "Helps Momo nail trouser breaks, dress lengths, and proportions. Skip if you'd rather not say.",
        )

        // Unit toggle: cm vs ft / in
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(colors.muted)
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            listOf("cm" to "Centimetres (cm)", "ft" to "Feet & inches").forEach { (unitKey, label) ->
                val active = heightUnit == unitKey
                Surface(
                    onClick = { onChange(heightCm, unitKey) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = if (active) colors.card else Color.Transparent,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                            ),
                            color = if (active) MaterialTheme.colorScheme.onSurface else colors.mutedForeground,
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            color = colors.card,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                if (heightUnit == "ft") {
                    val (ft, inch) = cmToFeetInches(effectiveCm)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(18.dp),
                    ) {
                        HeightStepperColumn(
                            label = "Feet",
                            valueText = "$ft ft",
                            onMinus = { onChange(feetInchesToCm((ft - 1).coerceAtLeast(3), inch), "ft") },
                            onPlus = { onChange(feetInchesToCm((ft + 1).coerceAtMost(8), inch), "ft") },
                        )
                        HeightStepperColumn(
                            label = "Inches",
                            valueText = "$inch in",
                            onMinus = {
                                val nextInch = if (inch == 0) 11 else inch - 1
                                val nextFt = if (inch == 0) (ft - 1).coerceAtLeast(3) else ft
                                onChange(feetInchesToCm(nextFt, nextInch), "ft")
                            },
                            onPlus = {
                                val nextInch = if (inch == 11) 0 else inch + 1
                                val nextFt = if (inch == 11) (ft + 1).coerceAtMost(8) else ft
                                onChange(feetInchesToCm(nextFt, nextInch), "ft")
                            },
                        )
                    }
                    Text(
                        text = if (heightCm == null) "Tap + or − to set ($effectiveCm cm preview)" else "$effectiveCm cm",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.mutedForeground,
                    )
                } else {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(24.dp),
                    ) {
                        IconButton(
                            onClick = { onChange((effectiveCm - 1).coerceAtLeast(StyleProfileOptions.MIN_HEIGHT_CM), "cm") },
                        ) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Decrease height")
                        }
                        Text(
                            text = if (heightCm == null) "— cm" else "$heightCm cm",
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        IconButton(
                            onClick = { onChange((effectiveCm + 1).coerceAtMost(StyleProfileOptions.MAX_HEIGHT_CM), "cm") },
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = "Increase height")
                        }
                    }
                    val (ft, inch) = cmToFeetInches(effectiveCm)
                    Text(
                        text = if (heightCm == null) "Tap + or − to set (about $ft'$inch\")" else "About $ft ft $inch in",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.mutedForeground,
                    )
                }

                if (heightCm != null) {
                    TextButton(
                        onClick = { onChange(null, heightUnit) },
                        modifier = Modifier.minimumInteractiveComponentSize(),
                    ) {
                        Text("Clear height", color = colors.mutedForeground)
                    }
                }
            }
        }
    }
}

@Composable
private fun HeightStepperColumn(
    label: String,
    valueText: String,
    onMinus: () -> Unit,
    onPlus: () -> Unit,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = ClosetTheme.colors.mutedForeground,
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onMinus) {
                Icon(Icons.Rounded.Remove, contentDescription = "Decrease $label")
            }
            Text(
                text = valueText,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            IconButton(onClick = onPlus) {
                Icon(Icons.Rounded.Add, contentDescription = "Increase $label")
            }
        }
    }
}

@Composable
internal fun BodyTypeSurveyStep(
    gender: String,
    selected: String,
    source: String = "",
    onSelect: (String) -> Unit,
    onDetectWithPhoto: () -> Unit = {},
) {
    val colors = ClosetTheme.colors
    val options = StyleProfileOptions.bodyTypesForGender(gender)

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SurveyStepHeader(
            title = "Which shape feels closest to yours?",
            subtitle = "Momo uses this to suggest styles that suit you. Choose Not sure anytime — you always have the final say.",
        )

        DetectWithPhotoBanner(
            label = "Detect body type with a photo",
            testTag = "survey_detect_body_type_button",
            onClick = onDetectWithPhoto,
        )

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            options.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    rowItems.forEach { shape ->
                        val active = selected == shape
                        val borderColor = if (active) MaterialTheme.colorScheme.primary else colors.border
                        val bg = if (active) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                        } else {
                            colors.card
                        }
                        val haptics = LocalHapticsManager.current
                        Surface(
                            onClick = {
                                haptics?.tick()
                                onSelect(if (active) "" else shape)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 124.dp)
                                .border(if (active) 2.dp else 1.dp, borderColor, RoundedCornerShape(22.dp))
                                .testTag("body_type_${shape.lowercase().replace(' ', '_')}"),
                            shape = RoundedCornerShape(22.dp),
                            color = bg,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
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
                                Text(
                                    text = shape,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                )
                                if (active && source.isNotBlank()) {
                                    SourcePillBadge(source = source)
                                }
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

@Composable
internal fun FaceShapeSurveyStep(
    selected: String,
    source: String = "",
    onSelect: (String) -> Unit,
    onDetectWithPhoto: () -> Unit = {},
) {
    val colors = ClosetTheme.colors
    val options = StyleProfileOptions.FACE_SHAPES

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SurveyStepHeader(
            title = "What's your face shape?",
            subtitle = "Helps Momo highlight necklines, collars, and styles that suit you. Totally optional.",
        )

        DetectWithPhotoBanner(
            label = "Detect face shape with a photo",
            testTag = "survey_detect_face_shape_button",
            onClick = onDetectWithPhoto,
        )

        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            options.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    rowItems.forEach { shape ->
                        val active = selected == shape
                        val borderColor = if (active) MaterialTheme.colorScheme.primary else colors.border
                        val bg = if (active) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.08f)
                        } else {
                            colors.card
                        }
                        val haptics = LocalHapticsManager.current
                        Surface(
                            onClick = {
                                haptics?.tick()
                                onSelect(if (active) "" else shape)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 124.dp)
                                .border(if (active) 2.dp else 1.dp, borderColor, RoundedCornerShape(22.dp))
                                .testTag("face_shape_${shape.lowercase().replace(' ', '_')}"),
                            shape = RoundedCornerShape(22.dp),
                            color = bg,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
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
                                Text(
                                    text = shape,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    textAlign = TextAlign.Center,
                                )
                                if (active && source.isNotBlank()) {
                                    SourcePillBadge(source = source)
                                }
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

@Composable
private fun DetectWithPhotoBanner(
    label: String,
    testTag: String,
    onClick: () -> Unit,
) {
    val colors = ClosetTheme.colors
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 60.dp)
            .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.30f), RoundedCornerShape(20.dp))
            .testTag(testTag),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.CameraAlt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(19.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        tint = colors.mutedForeground,
                        modifier = Modifier.size(12.dp),
                    )
                    Text(
                        text = "On your phone only · never uploaded or saved",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mutedForeground,
                    )
                }
            }
        }
    }
}

@Composable
private fun SourcePillBadge(source: String) {
    val label = when (source) {
        StyleProfileOptions.SOURCE_DETECTED -> "Detected"
        StyleProfileOptions.SOURCE_CHOSEN -> "Chosen"
        else -> return
    }
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ColoursSurveyStep(
    loved: List<String>,
    avoided: List<String>,
    onToggleLoved: (String) -> Unit,
    onToggleAvoided: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        SurveyStepHeader(
            title = "Colours you love & colours you skip",
            subtitle = "Tap swatches in each section — loving a colour automatically removes it from avoid.",
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Colours you love",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StyleProfileOptions.COLOURS.forEach { swatch ->
                    ColourSwatchChip(
                        swatch = swatch,
                        selected = swatch.name in loved,
                        isAvoid = false,
                        onClick = { onToggleLoved(swatch.name) },
                    )
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Colours you avoid",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground,
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                StyleProfileOptions.COLOURS.forEach { swatch ->
                    ColourSwatchChip(
                        swatch = swatch,
                        selected = swatch.name in avoided,
                        isAvoid = true,
                        onClick = { onToggleAvoided(swatch.name) },
                    )
                }
            }
        }
    }
}

@Composable
private fun ColourSwatchChip(
    swatch: StyleColourSwatch,
    selected: Boolean,
    isAvoid: Boolean,
    onClick: () -> Unit,
) {
    val colors = ClosetTheme.colors
    val haptics = LocalHapticsManager.current
    val borderColor = when {
        selected && isAvoid -> MaterialTheme.colorScheme.error
        selected -> MaterialTheme.colorScheme.primary
        else -> colors.border
    }
    Surface(
        onClick = {
            haptics?.tick()
            onClick()
        },
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .border(if (selected) 2.dp else 1.dp, borderColor, RoundedCornerShape(16.dp)),
        shape = RoundedCornerShape(16.dp),
        color = if (selected) borderColor.copy(alpha = 0.08f) else colors.card,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(Color(swatch.colorHex))
                    .border(1.dp, colors.border, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                if (selected) {
                    Icon(
                        imageVector = if (isAvoid) Icons.Rounded.Close else Icons.Rounded.Check,
                        contentDescription = null,
                        tint = if (swatch.needsLightCheck) Color.White else Color(0xFF18181B),
                        modifier = Modifier.size(13.dp),
                    )
                }
            }
            Text(
                text = swatch.name,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}

@Composable
internal fun HairSurveyStep(
    hairLength: String,
    wantSuggestions: Boolean?,
    onSelectLength: (String) -> Unit,
    onSelectWantSuggestions: (Boolean?) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
        SurveyStepHeader(
            title = "One last thing — your hair",
            subtitle = "We'll save this for our upcoming hairstyle matching feature.",
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Current hair length",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground,
            )
            StyleProfileOptions.HAIR_LENGTHS.forEach { length ->
                SelectableOptionCard(
                    label = length,
                    selected = hairLength == length,
                    onClick = { onSelectLength(if (hairLength == length) "" else length) },
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Want hairstyle suggestions later?",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onBackground,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SelectableOptionCard(
                    label = "Yes",
                    selected = wantSuggestions == true,
                    onClick = { onSelectWantSuggestions(if (wantSuggestions == true) null else true) },
                    modifier = Modifier.weight(1f),
                )
                SelectableOptionCard(
                    label = "No",
                    selected = wantSuggestions == false,
                    onClick = { onSelectWantSuggestions(if (wantSuggestions == false) null else false) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun SelectableOptionCard(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ClosetTheme.colors
    val haptics = LocalHapticsManager.current
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else colors.border
    Surface(
        onClick = {
            haptics?.tick()
            onClick()
        },
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 58.dp)
            .border(if (selected) 2.dp else 1.dp, borderColor, RoundedCornerShape(20.dp)),
        shape = RoundedCornerShape(20.dp),
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.08f) else colors.card,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectableChipCard(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    val colors = ClosetTheme.colors
    val haptics = LocalHapticsManager.current
    val borderColor = if (selected) MaterialTheme.colorScheme.primary else colors.border
    Surface(
        onClick = {
            haptics?.tick()
            onClick()
        },
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 48.dp)
            .border(if (selected) 2.dp else 1.dp, borderColor, RoundedCornerShape(18.dp)),
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.10f) else colors.card,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp),
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
