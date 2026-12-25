package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ClothingItem
import com.example.data.MascotMood
import com.example.data.OCCASION_LABELS
import com.example.data.SavedLook
import com.example.data.UiState
import com.example.ui.components.ClosetChip
import com.example.ui.components.Collage
import com.example.ui.components.MomoMascot
import com.example.ui.components.ScreenScaffold
import com.example.ui.components.ShimmerBox
import com.example.ui.theme.ClosetTheme

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun LooksScreen(
    looksState: UiState<List<SavedLook>>,
    items: List<ClothingItem>,
    selectedOccasion: String?,
    onOccasionSelect: (String?) -> Unit,
    onGoToToday: () -> Unit,
    onLookClick: (SavedLook) -> Unit,
    onLookLongPress: (SavedLook) -> Unit,
) {
    val colors = ClosetTheme.colors
    val haptic = LocalHapticFeedback.current
    val itemMap = remember(items) { items.associateBy { it.id } }
    val count = (looksState as? UiState.Success)?.data?.size ?: 0
    val eyebrow = if (looksState is UiState.Success && count > 0) "$count saved" else null

    ScreenScaffold(
        title = "Looks",
        eyebrow = eyebrow,
    ) {
        when (looksState) {
            is UiState.Loading -> {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 20.dp, top = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    repeat(2) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            repeat(2) {
                                ShimmerBox(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(0.8f),
                                    shape = RoundedCornerShape(28.dp),
                                )
                            }
                        }
                    }
                }
            }

            is UiState.Error -> {
                Text(
                    text = "Your looks couldn't be loaded. Please try again shortly.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.mutedForeground,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp),
                )
            }

            is UiState.Success -> {
                val looks = looksState.data
                if (looks.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 32.dp, end = 32.dp, top = 56.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        MomoMascot(mood = MascotMood.HAPPY, size = 124.dp)
                        Spacer(Modifier.height(24.dp))
                        Text(
                            text = "No saved looks yet",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Tap the heart on an outfit you like and it lands here.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = colors.mutedForeground,
                            textAlign = TextAlign.Center,
                        )
                        Spacer(Modifier.height(24.dp))
                        Button(
                            onClick = onGoToToday,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = colors.coral,
                                contentColor = colors.coralForeground,
                            ),
                            shape = CircleShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(56.dp),
                        ) {
                            Text("Style me", style = MaterialTheme.typography.titleSmall)
                        }
                    }
                } else {
                    val occasionsInUse = remember(looks) {
                        val set = looks.map { it.occasion }.toSet()
                        OCCASION_LABELS.filter { it in set }
                    }
                    val filtered = remember(looks, selectedOccasion) {
                        if (selectedOccasion == null) looks
                        else looks.filter { it.occasion == selectedOccasion }
                    }

                    if (occasionsInUse.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(start = 20.dp, end = 20.dp, bottom = 4.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            ClosetChip(
                                label = "All",
                                selected = selectedOccasion == null,
                                onClick = { onOccasionSelect(null) },
                            )
                            occasionsInUse.forEach { occ ->
                                ClosetChip(
                                    label = occ,
                                    selected = selectedOccasion == occ,
                                    onClick = { onOccasionSelect(occ) },
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        filtered.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                pair.forEach { look ->
                                    val lookItems = look.itemIds.mapNotNull { itemMap[it] }
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .shadow(
                                                elevation = 8.dp,
                                                shape = RoundedCornerShape(28.dp),
                                                ambientColor = Color.Black.copy(alpha = 0.06f),
                                                spotColor = Color.Black.copy(alpha = 0.12f),
                                            )
                                            .clip(RoundedCornerShape(28.dp))
                                            .combinedClickable(
                                                onClick = { onLookClick(look) },
                                                onLongClick = {
                                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                                    onLookLongPress(look)
                                                },
                                            ),
                                        shape = RoundedCornerShape(28.dp),
                                        color = colors.card,
                                    ) {
                                        Column(modifier = Modifier.padding(8.dp)) {
                                            Collage(
                                                items = lookItems,
                                                showNames = false,
                                                tileRadius = 18.dp,
                                                outerRadius = 24.dp,
                                            )
                                            Spacer(Modifier.height(8.dp))
                                            Text(
                                                text = look.title,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 4.dp),
                                            )
                                            Text(
                                                text = look.occasion,
                                                style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                                                color = colors.mutedForeground,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(start = 4.dp, end = 4.dp, bottom = 4.dp),
                                            )
                                        }
                                    }
                                }
                                if (pair.size == 1) {
                                    Spacer(modifier = Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(20.dp))
                    Text(
                        text = "Press and hold a look to delete it.",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = colors.mutedForeground,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
