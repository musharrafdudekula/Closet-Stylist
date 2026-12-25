package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.WardrobeCategoryTab
import com.example.data.WardrobeSort
import com.example.data.WardrobeWearFilter
import com.example.data.swatchFor
import com.example.ui.theme.ClosetTheme
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WardrobeFilterSheet(
    selectedCategory: WardrobeCategoryTab,
    selectedColour: String?,
    selectedPattern: String?,
    selectedWearFilter: WardrobeWearFilter,
    selectedSort: WardrobeSort,
    availableColours: List<String>,
    availablePatterns: List<String>,
    matchingCount: Int,
    onCategorySelect: (WardrobeCategoryTab) -> Unit,
    onColourSelect: (String?) -> Unit,
    onPatternSelect: (String?) -> Unit,
    onWearFilterSelect: (WardrobeWearFilter) -> Unit,
    onSortSelect: (WardrobeSort) -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit,
) {
    val colors = ClosetTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.card,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(topStart = 32.dp, topEnd = 32.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Filter & sort",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.semantics { contentDescription = "Close filters" },
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = colors.mutedForeground,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                // Category section
                FilterSection(title = "Category") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WardrobeCategoryTab.entries.forEach { tab ->
                            ClosetChip(
                                label = tab.label,
                                selected = selectedCategory == tab,
                                onClick = { onCategorySelect(tab) },
                            )
                        }
                    }
                }

                // Sort section
                FilterSection(title = "Sort by") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WardrobeSort.entries.forEach { sort ->
                            ClosetChip(
                                label = sort.label,
                                selected = selectedSort == sort,
                                onClick = { onSortSelect(sort) },
                            )
                        }
                    }
                }

                // Wear history section
                FilterSection(title = "Wear history") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        WardrobeWearFilter.entries.forEach { filter ->
                            ClosetChip(
                                label = filter.label,
                                selected = selectedWearFilter == filter,
                                onClick = { onWearFilterSelect(filter) },
                            )
                        }
                    }
                }

                // Colour section with swatch dots
                if (availableColours.isNotEmpty()) {
                    FilterSection(title = "Colour") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            availableColours.forEach { colour ->
                                val isSelected = selectedColour.equals(colour, ignoreCase = true)
                                val bg = if (isSelected) MaterialTheme.colorScheme.primary else colors.muted
                                val fg = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                val borderColor = if (isSelected) MaterialTheme.colorScheme.primary else colors.border
                                Row(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .height(44.dp)
                                        .clip(CircleShape)
                                        .background(bg)
                                        .border(1.dp, borderColor, CircleShape)
                                        .clickable(role = Role.Button) { onColourSelect(colour) }
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clip(CircleShape)
                                            .background(swatchFor(colour))
                                            .border(1.dp, colors.border, CircleShape),
                                    )
                                    Text(
                                        text = colour.replaceFirstChar {
                                            if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString()
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = fg,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }

                // Pattern section
                if (availablePatterns.isNotEmpty()) {
                    FilterSection(title = "Pattern") {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            availablePatterns.forEach { pattern ->
                                val isSelected = selectedPattern.equals(pattern, ignoreCase = true)
                                ClosetChip(
                                    label = pattern.replaceFirstChar {
                                        if (it.isLowerCase()) it.titlecase(Locale.US) else it.toString()
                                    },
                                    selected = isSelected,
                                    onClick = { onPatternSelect(pattern) },
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
            }

            HorizontalDivider(color = colors.border, modifier = Modifier.padding(vertical = 12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                TextButton(
                    onClick = onReset,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("filter_sheet_reset_button"),
                ) {
                    Text(
                        text = "Reset",
                        style = MaterialTheme.typography.labelLarge,
                        color = colors.mutedForeground,
                    )
                }

                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = colors.coral,
                        contentColor = colors.coralForeground,
                    ),
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("filter_sheet_apply_button"),
                ) {
                    val label = when (matchingCount) {
                        0 -> "Show 0 pieces"
                        1 -> "Show 1 piece"
                        else -> "Show $matchingCount pieces"
                    }
                    Text(
                        text = label,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    )
                }
            }
        }
    }
}

@Composable
private fun FilterSection(
    title: String,
    content: @Composable () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = ClosetTheme.colors.mutedForeground,
        )
        content()
    }
}
