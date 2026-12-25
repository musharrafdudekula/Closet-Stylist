package com.example.ui.components

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.alpha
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.LocationCity
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import com.example.notifications.NotificationSettings
import com.example.notifications.NudgeFrequency
import com.example.ui.theme.ClosetTheme
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsCard(
    settings: NotificationSettings,
    permissionDenied: Boolean,
    onToggleNudges: (Boolean) -> Unit,
    onSelectFrequency: (NudgeFrequency) -> Unit,
    onSelectTime: (hour: Int, minute: Int) -> Unit,
    onSaveWeatherCity: (String) -> Unit,
    onToggleAiNudges: (Boolean) -> Unit,
    onToggleTrends: (Boolean) -> Unit,
    onSendTestNudge: () -> Unit,
    onOpenSystemSettings: () -> Unit,
) {
    val colors = ClosetTheme.colors
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current

    var showTimePicker by rememberSaveable { mutableStateOf(false) }
    var cityDraft by remember { mutableStateOf(settings.weatherCity) }
    LaunchedEffect(settings.weatherCity) {
        cityDraft = settings.weatherCity
    }
    val cityDirty = cityDraft.trim() != settings.weatherCity.trim()

    val is24Hour = remember(context) { DateFormat.is24HourFormat(context) }
    val formattedTime = remember(settings.hour, settings.minute, context) {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, settings.hour)
            set(Calendar.MINUTE, settings.minute)
        }
        DateFormat.getTimeFormat(context).format(cal.time)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(8.dp, RoundedCornerShape(28.dp))
            .testTag("notifications_card"),
        shape = RoundedCornerShape(28.dp),
        color = colors.card,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = "Notifications",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 6.dp),
            )

            // Style nudges master toggle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Notifications,
                    contentDescription = null,
                    tint = colors.mutedForeground,
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Style nudges",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Witty outfit reminders from your closet",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mutedForeground,
                    )
                }
                Switch(
                    checked = settings.nudgesEnabled,
                    onCheckedChange = onToggleNudges,
                    modifier = Modifier.testTag("notifications_nudges_toggle"),
                )
            }

            if (permissionDenied) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 52.dp, end = 20.dp, bottom = 10.dp),
                ) {
                    Text(
                        text = "Turn on in Settings",
                        style = MaterialTheme.typography.labelMedium.copy(
                            textDecoration = TextDecoration.Underline,
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable(onClick = onOpenSystemSettings)
                            .padding(vertical = 12.dp)
                            .testTag("notifications_open_settings_link"),
                    )
                }
            }

            HorizontalDivider(color = colors.border)

            // How often segmented control
            // QA-32: these controls only apply to style nudges, so dim and lock them when nudges are off.
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (settings.nudgesEnabled) 1f else 0.4f)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "How often",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.mutedForeground,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(CircleShape)
                        .background(colors.muted)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    val options = listOf(
                        NudgeFrequency.DAILY to "Daily",
                        NudgeFrequency.THREE_PER_WEEK to "3× a week",
                    )
                    options.forEach { (freq, label) ->
                        val selected = settings.frequency == freq
                        Surface(
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 48.dp)
                                .clip(CircleShape)
                                .clickable(enabled = settings.nudgesEnabled) { onSelectFrequency(freq) }
                                .testTag("notifications_freq_${freq.key}"),
                            shape = CircleShape,
                            color = if (selected) MaterialTheme.colorScheme.primary else colors.muted,
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = colors.border)

            // Time row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .alpha(if (settings.nudgesEnabled) 1f else 0.4f)
                    .clickable(enabled = settings.nudgesEnabled) { showTimePicker = true }
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .testTag("notifications_time_row"),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Schedule,
                    contentDescription = null,
                    tint = colors.mutedForeground,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = "Time",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Text(
                    text = formattedTime,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = null,
                    tint = colors.mutedForeground,
                    modifier = Modifier.size(20.dp),
                )
            }

            HorizontalDivider(color = colors.border)

            // City for weather
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(if (settings.nudgesEnabled) 1f else 0.4f)
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedTextField(
                    enabled = settings.nudgesEnabled,
                    value = cityDraft,
                    onValueChange = { if (it.length <= 60) cityDraft = it },
                    singleLine = true,
                    label = { Text("City for weather (optional)") },
                    placeholder = { Text("e.g. Mumbai", color = colors.mutedForeground) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.LocationCity,
                            contentDescription = null,
                            tint = colors.mutedForeground,
                            modifier = Modifier.size(18.dp),
                        )
                    },
                    trailingIcon = {
                        AnimatedVisibility(visible = cityDirty) {
                            IconButton(
                                onClick = {
                                    onSaveWeatherCity(cityDraft)
                                    focusManager.clearFocus()
                                },
                                modifier = Modifier.testTag("notifications_save_city_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = "Save city",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            onSaveWeatherCity(cityDraft)
                            focusManager.clearFocus()
                        },
                    ),
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.background,
                        unfocusedContainerColor = MaterialTheme.colorScheme.background,
                        focusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f) /* QA-10 */,
                        unfocusedBorderColor = colors.inputBorder,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("notifications_city_input"),
                )
                Text(
                    text = "Used only for weather-based suggestions",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedForeground,
                    modifier = Modifier.padding(start = 6.dp),
                )
            }

            HorizontalDivider(color = colors.border)

            // AI-written nudges switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .alpha(if (settings.nudgesEnabled) 1f else 0.4f)
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = colors.mutedForeground,
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "AI-written nudges",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Fresh quips tailored to your closet",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mutedForeground,
                    )
                }
                Switch(
                    enabled = settings.nudgesEnabled,
                    checked = settings.aiNudgesEnabled,
                    onCheckedChange = onToggleAiNudges,
                    modifier = Modifier.testTag("notifications_ai_toggle"),
                )
            }

            HorizontalDivider(color = colors.border)

            // Trend alerts switch
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 60.dp)
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Campaign,
                    contentDescription = null,
                    tint = colors.mutedForeground,
                    modifier = Modifier.size(20.dp),
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Trend alerts",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Occasional seasonal picks & updates",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.mutedForeground,
                    )
                }
                Switch(
                    checked = settings.trendsEnabled,
                    onCheckedChange = onToggleTrends,
                    modifier = Modifier.testTag("notifications_trends_toggle"),
                )
            }

            HorizontalDivider(color = colors.border)

            // Send a test nudge button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                contentAlignment = Alignment.Center,
            ) {
                TextButton(
                    onClick = onSendTestNudge,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("notifications_test_button"),
                ) {
                    Text(
                        text = "Send a test nudge",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }

    if (showTimePicker) {
        val pickerState = rememberTimePickerState(
            initialHour = settings.hour,
            initialMinute = settings.minute,
            is24Hour = is24Hour,
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Nudge time") },
            text = {
                // QA-04: nudges are skipped during quiet hours (10 PM–8 AM), so don't let a time
                // in that window be saved silently.
                val inQuietHours = com.example.notifications.NudgePhraseBank.isQuietHours(pickerState.hour)
                androidx.compose.foundation.layout.Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    TimePicker(state = pickerState)
                    if (inQuietHours) {
                        Text(
                            text = "Nudges are paused from 10 PM to 8 AM. Pick a time between 8:00 AM and 9:59 PM.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSelectTime(pickerState.hour, pickerState.minute)
                        showTimePicker = false
                    },
                    enabled = !com.example.notifications.NudgePhraseBank.isQuietHours(pickerState.hour),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) {
                    Text("Cancel")
                }
            },
        )
    }
}

@Composable
fun NotificationExplanationDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Notifications,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Text(
                text = "Turn on notifications?",
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            Text(
                text = "Get witty outfit nudges and trend alerts. You can change the schedule or turn them off anytime in Profile.",
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier.testTag("notif_permission_confirm_button"),
            ) {
                Text("Allow")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("notif_permission_dismiss_button"),
            ) {
                Text("Not now")
            }
        },
    )
}
