package com.example.ui.components

import android.text.format.DateFormat
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbCloudy
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.LocalHapticsManager
import com.example.ui.theme.ClosetTheme
import com.example.weather.CitySearchResult
import com.example.weather.LiveWeatherClient
import com.example.weather.WeatherIconKind
import com.example.weather.WeatherMode
import com.example.weather.WeatherUiState
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

fun weatherIconVector(kind: WeatherIconKind?): ImageVector = when (kind) {
    WeatherIconKind.CLEAR -> Icons.Rounded.WbSunny
    WeatherIconKind.PARTLY_CLOUDY -> Icons.Rounded.WbCloudy
    WeatherIconKind.CLOUDY -> Icons.Rounded.Cloud
    WeatherIconKind.FOG -> Icons.Rounded.Cloud
    WeatherIconKind.DRIZZLE -> Icons.Rounded.Grain
    WeatherIconKind.RAIN -> Icons.Rounded.WaterDrop
    WeatherIconKind.SNOW -> Icons.Rounded.AcUnit
    WeatherIconKind.THUNDERSTORM -> Icons.Rounded.Thunderstorm
    null -> Icons.Rounded.EditNote
}

@Composable
fun LocationExplanationDialog(
    onAllow: () -> Unit,
    onEnterCityInstead: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onEnterCityInstead,
        icon = {
            Icon(
                imageVector = Icons.Rounded.LocationOn,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Text(
                text = "Use approximate location for weather?",
                style = MaterialTheme.typography.titleMedium,
            )
        },
        text = {
            Text(
                text = "Closet Stylist only uses your rough area (not GPS) to check local weather so outfits match the day. You can always type any city instead.",
                style = MaterialTheme.typography.bodyMedium,
            )
        },
        confirmButton = {
            Button(
                onClick = onAllow,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                ),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("location_permission_allow_button"),
            ) {
                Text("Allow")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onEnterCityInstead,
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("location_permission_city_button"),
            ) {
                Text("Enter city instead")
            }
        },
    )
}

@Composable
fun OpenMeteoAttributionLink(
    modifier: Modifier = Modifier,
) {
    val uriHandler = LocalUriHandler.current
    val colors = ClosetTheme.colors
    Text(
        text = "Weather data by Open-Meteo.com",
        style = MaterialTheme.typography.labelSmall.copy(
            textDecoration = TextDecoration.Underline,
        ),
        color = colors.mutedForeground,
        modifier = modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable { uriHandler.openUri(LiveWeatherClient.OPEN_METEO_URL) }
            .heightIn(min = 48.dp)
            .padding(vertical = 14.dp, horizontal = 4.dp)
            .testTag("open_meteo_attribution_link"),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherSheet(
    state: WeatherUiState,
    onDismiss: () -> Unit,
    onSearchCities: (String) -> Unit,
    onSelectCity: (CitySearchResult) -> Unit,
    onSelectDateOffset: (Int) -> Unit,
    onSaveManualWeather: (String) -> Unit,
    onUseMyLocation: () -> Unit,
    onRetry: () -> Unit,
) {
    val colors = ClosetTheme.colors
    val haptics = LocalHapticsManager.current
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var cityQuery by remember { mutableStateOf("") }
    var manualDraft by remember { mutableStateOf(state.selection.manualText) }

    LaunchedEffect(state.selection.manualText) {
        if (state.selection.mode == WeatherMode.MANUAL && manualDraft.isBlank()) {
            manualDraft = state.selection.manualText
        }
    }

    LaunchedEffect(cityQuery) {
        val trimmed = cityQuery.trim()
        if (trimmed.length >= 2) {
            delay(350L)
            onSearchCities(trimmed)
        } else {
            onSearchCities("")
        }
    }

    val lastUpdatedText = remember(state.forecast?.fetchedAtMs, context) {
        val ts = state.forecast?.fetchedAtMs ?: 0L
        if (ts <= 0L) null else DateFormat.getTimeFormat(context).format(Date(ts))
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.card,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = sheetBottomPadding(20.dp)),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = weatherIconVector(state.activeIcon),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp),
                    )
                    Text(
                        text = "Weather",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = if (state.selection.isCustom) colors.accent else MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                ) {
                    Text(
                        text = state.badgeLabel,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (state.selection.isCustom) colors.accentForeground else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            // Active summary banner
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.background,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    val summary = state.summaryText
                    Text(
                        text = when {
                            state.isLoading && summary == null -> "Checking live weather…"
                            summary != null -> summary
                            else -> "No weather selected yet"
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (lastUpdatedText != null && state.selection.mode != WeatherMode.MANUAL) {
                        val prefix = if (state.isOffline) "Offline · last updated" else "Last updated"
                        Text(
                            text = "$prefix $lastUpdatedText",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.mutedForeground,
                        )
                    }
                    if (!state.errorMessage.isNullOrBlank()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = state.errorMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(
                                onClick = onRetry,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("weather_retry_button"),
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Retry")
                            }
                        }
                    }
                }
            }

            // Date selector (today up to 15 days ahead)
            if (state.selection.mode != WeatherMode.MANUAL) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Date",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.mutedForeground,
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        val cal = Calendar.getInstance()
                        val dayLabelFormat = remember { SimpleDateFormat("EEE d", Locale.getDefault()) }
                        for (offset in 0..LiveWeatherClient.MAX_FORECAST_DAY_OFFSET) {
                            val selected = state.selection.dateOffsetDays == offset
                            val dateCal = (cal.clone() as Calendar).apply {
                                add(Calendar.DAY_OF_YEAR, offset)
                            }
                            val label = when (offset) {
                                0 -> "Today"
                                1 -> "Tomorrow"
                                else -> dayLabelFormat.format(dateCal.time)
                            }
                            val dayForecast = state.forecast?.daily?.getOrNull(offset)
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = if (selected) MaterialTheme.colorScheme.primary else colors.muted,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        haptics?.softTick()
                                        onSelectDateOffset(offset)
                                    }
                                    .testTag("weather_day_chip_$offset"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                    )
                                    if (dayForecast != null) {
                                        Text(
                                            text = "${dayForecast.tempMinC.roundToInt()}–${dayForecast.tempMaxC.roundToInt()}°",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.88f) else colors.mutedForeground,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Use my location button
            OutlinedButton(
                onClick = {
                    focusManager.clearFocus()
                    onUseMyLocation()
                },
                shape = CircleShape,
                border = BorderStroke(1.dp, colors.border),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("weather_use_location_button"),
            ) {
                Icon(
                    imageVector = Icons.Rounded.MyLocation,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                Text("Use my location")
            }

            HorizontalDivider(color = colors.border)

            // City search
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Pick a city",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.mutedForeground,
                )
                OutlinedTextField(
                    value = cityQuery,
                    onValueChange = { if (it.length <= 60) cityQuery = it },
                    singleLine = true,
                    placeholder = { Text("Search city, e.g. Hyderabad", color = colors.mutedForeground) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = colors.mutedForeground,
                            modifier = Modifier.size(20.dp),
                        )
                    },
                    trailingIcon = {
                        if (state.citySearchLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                            )
                        }
                    },
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.background,
                        unfocusedContainerColor = MaterialTheme.colorScheme.background,
                        focusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        unfocusedBorderColor = colors.inputBorder,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("weather_city_search_input"),
                )

                state.citySearchError?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }

                AnimatedVisibility(visible = state.citySuggestions.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.background),
                    ) {
                        state.citySuggestions.forEachIndexed { idx, city ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clickable {
                                        haptics?.tick()
                                        focusManager.clearFocus()
                                        cityQuery = ""
                                        onSelectCity(city)
                                    }
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                                    .testTag("weather_city_result_$idx"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.LocationOn,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = city.displayLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (idx < state.citySuggestions.lastIndex) {
                                HorizontalDivider(color = colors.border)
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = colors.border)

            // Type weather by hand
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Or type the weather by hand",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.mutedForeground,
                )
                OutlinedTextField(
                    value = manualDraft,
                    onValueChange = { if (it.length <= 120) manualDraft = it },
                    singleLine = true,
                    placeholder = { Text("e.g. Chilly AC office, light drizzle outside", color = colors.mutedForeground) },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(
                        onDone = {
                            if (manualDraft.trim().isNotEmpty()) {
                                focusManager.clearFocus()
                                onSaveManualWeather(manualDraft)
                            }
                        },
                    ),
                    shape = RoundedCornerShape(20.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.background,
                        unfocusedContainerColor = MaterialTheme.colorScheme.background,
                        focusedBorderColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f),
                        unfocusedBorderColor = colors.inputBorder,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("weather_manual_input"),
                )
                Button(
                    onClick = {
                        focusManager.clearFocus()
                        onSaveManualWeather(manualDraft)
                    },
                    enabled = manualDraft.trim().isNotEmpty(),
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("weather_manual_save_button"),
                ) {
                    Text("Use custom weather")
                }
            }

            // Required Open-Meteo attribution
            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                OpenMeteoAttributionLink()
            }
        }
    }
}
