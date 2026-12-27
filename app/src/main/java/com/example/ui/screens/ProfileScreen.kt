package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Face
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Mail
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Vibration
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.platform.testTag
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.BuildConfig
import com.example.data.ClothingItem
import com.example.data.SavedLook
import com.example.data.StyleProfile
import com.example.data.StyleProfileOptions
import com.example.data.UiState
import com.example.data.UserProfile
import androidx.compose.foundation.rememberScrollState
import com.example.notifications.NotificationSettings
import com.example.notifications.NudgeFrequency
import com.example.ui.LocalHapticsManager
import com.example.ui.components.ClosetAvatar
import com.example.ui.components.GLASS_TOP_BAR_CONTENT_TOP_PADDING
import com.example.ui.components.NotificationsCard
import com.example.ui.components.ObserveNavBarScrollVisibility
import com.example.ui.components.OpenMeteoAttributionLink
import com.example.ui.components.SCREEN_BOTTOM_EXTRA_PADDING
import com.example.ui.components.ScreenScaffold
import com.example.ui.components.ShimmerBox
import com.example.ui.components.VoiceTranscribeIconButton
import com.example.ui.components.WardrobeAnalyticsCard
import com.example.ui.theme.ClosetTheme

@Composable
fun ProfileScreen(
    email: String,
    hasEmailPasswordAuth: Boolean,
    profileState: UiState<UserProfile?>,
    itemsState: UiState<List<ClothingItem>>,
    looksState: UiState<List<SavedLook>>,
    anySheetOpen: Boolean = false,
    onNavBarVisibilityChange: (Boolean) -> Unit = {},
    onEditProfile: (UserProfile) -> Unit,
    onSaveStyleNotes: (String) -> Unit,
    onRemoveSampleItems: () -> Unit,
    onChangeEmail: () -> Unit,
    onChangePassword: () -> Unit,
    onSignOut: () -> Unit,
    onDeleteAccount: () -> Unit,
    onOpenFavorites: () -> Unit = {},
    onOpenItem: (String) -> Unit = {},
    isExempt: Boolean = false,
    styleUsed: Int = 0,
    styleLimit: Int = 15,
    tagUsed: Int = 0,
    tagLimit: Int = 30,
    resetTimeLabel: String = "",
    holidayAnimationsEnabled: Boolean = true,
    onToggleHolidayAnimations: (Boolean) -> Unit = {},
    seasonalScenesSubtitle: String = "Now: Winter",
    onPreviewSeasonalScene: () -> Unit = {},
    hapticsEnabled: Boolean = true,
    onToggleHaptics: (Boolean) -> Unit = {},
    onOpenWhatsNew: () -> Unit = {},
    styleProfileSummary: String = "Tell Momo your fit, styles & colours",
    styleProfile: StyleProfile? = null,
    onOpenStyleSurvey: () -> Unit = {},
    onDetectBodyType: () -> Unit = {},
    onDetectFaceShape: () -> Unit = {},
    onVoiceError: (String) -> Unit = {},
    notificationSettings: NotificationSettings = NotificationSettings(),
    notificationPermissionDenied: Boolean = false,
    notificationPermissionGranted: Boolean = true,
    onToggleNudges: (Boolean) -> Unit = {},
    onSelectNudgeFrequency: (NudgeFrequency) -> Unit = {},
    onToggleAiNudges: (Boolean) -> Unit = {},
    onToggleTrendAlerts: (Boolean) -> Unit = {},
    onSendTestNudge: () -> Unit = {},
    onOpenNotificationSettings: () -> Unit = {},
    onBack: () -> Unit = {},
) {
    val colors = ClosetTheme.colors
    val haptics = LocalHapticsManager.current
    val scrollState = rememberScrollState()
    val profile = (profileState as? UiState.Success)?.data
    val items = (itemsState as? UiState.Success)?.data.orEmpty()
    val looks = (looksState as? UiState.Success)?.data.orEmpty()

    ObserveNavBarScrollVisibility(
        scrollState = scrollState,
        sheetOpen = anySheetOpen,
        onVisibilityChange = onNavBarVisibilityChange,
    )

    var draftNotes by rememberSaveable { mutableStateOf("") }
    LaunchedEffect(profile?.styleNotes) {
        draftNotes = profile?.styleNotes.orEmpty()
    }
    val notesDirty = draftNotes.trim() != (profile?.styleNotes.orEmpty().trim())

    val piecesSubtitle = if (items.isNotEmpty()) {
        if (items.size == 1) "1 piece" else "${items.size} pieces"
    } else null

    ScreenScaffold(
        title = "Profile",
        subtitle = piecesSubtitle,
        onBack = onBack,
        showLargeHeader = false,
        showGlassTopBar = true,
        sheetOpen = anySheetOpen,
        backTestTag = "profile_back_button",
        scrollState = scrollState,
        topExtraPadding = GLASS_TOP_BAR_CONTENT_TOP_PADDING,
        bottomExtraPadding = SCREEN_BOTTOM_EXTRA_PADDING,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            // 1. Profile card
            if (profileState is UiState.Loading) {
                ShimmerBox(modifier = Modifier.fillMaxWidth().height(128.dp))
            } else {
                val activeProfile = profile ?: UserProfile(nickname = "", styleNotes = "", avatarStyle = 0)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(8.dp, RoundedCornerShape(28.dp)),
                    shape = RoundedCornerShape(28.dp),
                    color = colors.card,
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                        ) {
                            ClosetAvatar(
                                styleIndex = activeProfile.avatarStyle,
                                avatarBase64 = activeProfile.avatarBase64,
                                size = 72.dp,
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = activeProfile.nickname.ifBlank { "Add a nickname" },
                                    style = MaterialTheme.typography.titleLarge.copy(fontSize = 20.sp),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = email.ifBlank { "Google account" },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.mutedForeground,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Button(
                            onClick = { onEditProfile(activeProfile) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.accent,
                                contentColor = colors.accentForeground,
                            ),
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Edit profile", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            // 2. Style notes
            if (profileState is UiState.Loading) {
                ShimmerBox(modifier = Modifier.fillMaxWidth().height(112.dp))
            } else {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(8.dp, RoundedCornerShape(28.dp)),
                    shape = RoundedCornerShape(28.dp),
                    color = colors.card,
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(
                            text = "Style notes",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "The stylist follows these every time.",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.mutedForeground,
                        )
                        Spacer(Modifier.height(12.dp))
                        OutlinedTextField(
                            value = draftNotes,
                            onValueChange = { if (it.length <= 600) draftNotes = it },
                            placeholder = {
                                Text(
                                    "slim fits, earthy colours, no shorts at work",
                                    color = colors.mutedForeground,
                                )
                            },
                            shape = RoundedCornerShape(24.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.background,
                                unfocusedContainerColor = MaterialTheme.colorScheme.background,
                                focusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f) /* QA-10 */,
                                unfocusedBorderColor = colors.inputBorder,
                            ),
                            textStyle = MaterialTheme.typography.bodyLarge,
                            trailingIcon = {
                                VoiceTranscribeIconButton(
                                    onTranscribed = { spoken ->
                                        val next = if (draftNotes.isBlank()) spoken else "${draftNotes.trimEnd()} $spoken"
                                        draftNotes = next.take(600)
                                    },
                                    onError = onVoiceError,
                                    testTag = "style_notes_voice_button",
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 112.dp),
                        )
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = { onSaveStyleNotes(draftNotes) },
                            enabled = notesDirty,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                                disabledContentColor = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                            ),
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                        ) {
                            Text("Save notes", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }

            // 2b. Style profile survey entry card + private shape check shortcuts
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(8.dp, RoundedCornerShape(28.dp))
                    .testTag("profile_style_survey_card"),
                shape = RoundedCornerShape(28.dp),
                color = colors.card,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenStyleSurvey)
                            .heightIn(min = 64.dp)
                            .padding(horizontal = 20.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Style profile",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = styleProfileSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.mutedForeground,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Edit style profile",
                            tint = colors.mutedForeground,
                            modifier = Modifier.size(20.dp),
                        )
                    }

                    HorizontalDivider(
                        color = colors.border.copy(alpha = 0.6f),
                        modifier = Modifier.padding(horizontal = 20.dp),
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ProfileShapeCheckChip(
                            icon = Icons.Rounded.AccessibilityNew,
                            title = if (styleProfile?.bodyType.isNullOrBlank()) "Body type" else styleProfile!!.bodyType,
                            sourceLabel = shapeSourceTag(styleProfile?.bodyType.orEmpty(), styleProfile?.bodyTypeSource.orEmpty()),
                            onClick = onDetectBodyType,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_detect_body_type"),
                        )
                        ProfileShapeCheckChip(
                            icon = Icons.Rounded.Face,
                            title = if (styleProfile?.faceShape.isNullOrBlank()) "Face shape" else styleProfile!!.faceShape,
                            sourceLabel = shapeSourceTag(styleProfile?.faceShape.orEmpty(), styleProfile?.faceShapeSource.orEmpty()),
                            onClick = onDetectFaceShape,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_detect_face_shape"),
                        )
                    }
                }
            }

            // 3. Wardrobe breakdown charts (category, color, most worn)
            if (itemsState is UiState.Loading) {
                ShimmerBox(modifier = Modifier.fillMaxWidth().height(260.dp))
            } else {
                WardrobeAnalyticsCard(
                    items = items,
                    looksCount = looks.size,
                    onRemoveSampleItems = onRemoveSampleItems,
                    onItemClick = onOpenItem,
                )
            }

            // 3b. Today's AI use card (exempt users see no counters)
            if (!isExempt) {
                val styleFrac = (styleUsed.toFloat() / styleLimit.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                val tagFrac = (tagUsed.toFloat() / tagLimit.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .shadow(8.dp, RoundedCornerShape(28.dp))
                        .testTag("ai_usage_card"),
                    shape = RoundedCornerShape(28.dp),
                    color = colors.card,
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom,
                        ) {
                            Text(
                                text = "Today's AI use",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (resetTimeLabel.isNotBlank()) {
                                Text(
                                    text = "Resets at $resetTimeLabel",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.mutedForeground,
                                )
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Styling",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "$styleUsed/$styleLimit",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.mutedForeground,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape)
                                    .background(colors.muted),
                            ) {
                                if (styleFrac > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(styleFrac)
                                            .height(8.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(
                                    text = "Photo reads",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "$tagUsed/$tagLimit",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.mutedForeground,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(CircleShape)
                                    .background(colors.muted),
                            ) {
                                if (tagFrac > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(tagFrac)
                                            .height(8.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 3b. Seasonal scenes toggle + Preview button
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(8.dp, RoundedCornerShape(28.dp)),
                shape = RoundedCornerShape(28.dp),
                color = colors.card,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .padding(start = 20.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NightsStay,
                        contentDescription = null,
                        tint = colors.mutedForeground,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Seasonal scenes",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = seasonalScenesSubtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedForeground,
                        )
                    }
                    TextButton(
                        onClick = {
                            haptics?.tick()
                            onPreviewSeasonalScene()
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("seasonal_scenes_preview_button"),
                    ) {
                        Text(
                            text = "Preview",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                    Switch(
                        checked = holidayAnimationsEnabled,
                        onCheckedChange = { enabled ->
                            haptics?.toggle(enabled)
                            onToggleHolidayAnimations(enabled)
                        },
                        modifier = Modifier.testTag("seasonal_scenes_toggle"),
                    )
                }
            }

            // 3b-ii. Haptics toggle
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(8.dp, RoundedCornerShape(28.dp)),
                shape = RoundedCornerShape(28.dp),
                color = colors.card,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 64.dp)
                        .padding(start = 20.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Vibration,
                        contentDescription = null,
                        tint = colors.mutedForeground,
                        modifier = Modifier.size(20.dp),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Haptics",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Subtle touch feedback across taps and saves",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedForeground,
                        )
                    }
                    Switch(
                        checked = hapticsEnabled,
                        onCheckedChange = { enabled ->
                            haptics?.enabled = enabled
                            if (enabled) haptics?.toggle(true)
                            onToggleHaptics(enabled)
                        },
                        modifier = Modifier.testTag("haptics_toggle"),
                    )
                }
            }

            // 3c. Notifications settings
            NotificationsCard(
                settings = notificationSettings,
                permissionDenied = notificationPermissionDenied,
                hasPermission = notificationPermissionGranted,
                onToggleNudges = onToggleNudges,
                onSelectFrequency = onSelectNudgeFrequency,
                onToggleAiNudges = onToggleAiNudges,
                onToggleTrends = onToggleTrendAlerts,
                onSendTestNudge = onSendTestNudge,
                onOpenSystemSettings = onOpenNotificationSettings,
            )

            // 4. Account card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(8.dp, RoundedCornerShape(28.dp)),
                shape = RoundedCornerShape(28.dp),
                color = colors.card,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Account",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp),
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .clickable(onClick = onOpenFavorites)
                            .padding(horizontal = 20.dp)
                            .testTag("profile_favorites_row"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = Color(0xFFF5B400),
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Favorites",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        val favCount = looks.count { it.favorite }
                        if (favCount > 0) {
                            Text(
                                text = favCount.toString(),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.mutedForeground,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = colors.mutedForeground,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    HorizontalDivider(color = colors.border)
                    if (hasEmailPasswordAuth) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .clickable(onClick = onChangeEmail)
                                .padding(horizontal = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Mail,
                                contentDescription = null,
                                tint = colors.mutedForeground,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "Change email",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = colors.mutedForeground,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        HorizontalDivider(color = colors.border)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp)
                                .clickable(onClick = onChangePassword)
                                .padding(horizontal = 20.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = null,
                                tint = colors.mutedForeground,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "Change password",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = colors.mutedForeground,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.padding(start = 20.dp, end = 20.dp, bottom = 20.dp, top = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AccountCircle,
                                contentDescription = null,
                                tint = colors.mutedForeground,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = if (email.isNotBlank()) "Signed in with Google ($email)" else "Signed in with Google",
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.mutedForeground,
                            )
                        }
                    }
                }
            }

            // 4b. About & attribution card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(8.dp, RoundedCornerShape(28.dp))
                    .testTag("profile_about_card"),
                shape = RoundedCornerShape(28.dp),
                color = colors.card,
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(
                            text = "About",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "Closet Stylist · Version ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.mutedForeground,
                            modifier = Modifier.testTag("profile_version_label"),
                        )
                        OpenMeteoAttributionLink()
                    }
                    HorizontalDivider(color = colors.border)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 52.dp)
                            .clickable {
                                haptics?.tick()
                                onOpenWhatsNew()
                            }
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                            .testTag("profile_whats_new_row"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "What's new",
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f),
                        )
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = colors.mutedForeground,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            // 5. Sign out
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(
                    containerColor = colors.card,
                    contentColor = colors.destructive,
                ),
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp)
                    .shadow(6.dp, CircleShape),
            ) {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("Sign out", style = MaterialTheme.typography.titleSmall)
            }

            // 6. Delete account
            Button(
                onClick = onDeleteAccount,
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color.Transparent,
                    contentColor = colors.destructive,
                ),
                elevation = ButtonDefaults.buttonElevation(0.dp, 0.dp),
                shape = CircleShape,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .alpha(0.95f),
            ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Delete account", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

private fun shapeSourceTag(value: String, source: String): String {
    if (value.isBlank()) return "Private check"
    return when (source) {
        StyleProfileOptions.SOURCE_DETECTED -> "Detected"
        StyleProfileOptions.SOURCE_CHOSEN -> "Chosen"
        else -> "Tap to check"
    }
}

@Composable
private fun ProfileShapeCheckChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    sourceLabel: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = ClosetTheme.colors
    Surface(
        onClick = onClick,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .heightIn(min = 52.dp),
        shape = RoundedCornerShape(18.dp),
        color = colors.muted.copy(alpha = 0.7f),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = sourceLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.mutedForeground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

