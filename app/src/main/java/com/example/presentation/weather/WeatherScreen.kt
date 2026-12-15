package com.example.presentation.weather

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Air
import androidx.compose.material.icons.filled.Compress
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NightsStay
import androidx.compose.material.icons.filled.Opacity
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.domain.model.DailyForecast
import com.example.domain.model.HourlyForecast
import com.example.domain.model.TemperatureUnit
import com.example.domain.model.UiResource
import com.example.domain.model.WeatherForecast
import com.example.presentation.components.EditorialSectionHeader
import com.example.presentation.components.EmptyAtlasCard
import com.example.presentation.components.ErrorStateCard
import com.example.presentation.components.ShimmerBox
import com.example.presentation.components.formatShortTemp
import com.example.presentation.components.formatTemperature
import com.example.presentation.components.weatherIconForCode
import com.example.ui.theme.LocalEditorialTokens
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Location-aware Weather Dashboard showing current conditions, atmospheric metrics,
 * 24-hour forecast, 7-day outlook, and weather advisories.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherScreen(
    uiState: WeatherUiState,
    onRequestLocationPermission: () -> Unit,
    onDismissLocationRationale: () -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier
) {
    PullToRefreshBox(
        isRefreshing = uiState.isRefreshing,
        onRefresh = onRefresh,
        modifier = modifier
            .fillMaxSize()
            .testTag("weather_screen_root")
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isWide = maxWidth >= 700.dp

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (uiState.showLocationRationale) {
                    item(key = "location_rationale") {
                        LocationRationaleBanner(
                            onGrant = onRequestLocationPermission,
                            onDismiss = onDismissLocationRationale
                        )
                    }
                }

                if (!uiState.locationStatusMessage.isNullOrBlank()) {
                    item(key = "location_status") {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = uiState.locationStatusMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                            )
                        }
                    }
                }

                when (val resource = uiState.weatherResource) {
                    is UiResource.Loading, is UiResource.Idle -> {
                        item(key = "weather_skeleton") {
                            WeatherLoadingSkeleton()
                        }
                    }

                    is UiResource.Error -> {
                        item(key = "weather_error") {
                            ErrorStateCard(
                                message = resource.message,
                                onRetry = onRefresh
                            )
                        }
                    }

                    is UiResource.Streaming -> Unit

                    is UiResource.Success -> {
                        val weather = resource.data
                        val unit = uiState.preferences.temperatureUnit

                        item(key = "weather_hero") {
                            WeatherHeroCard(
                                weather = weather,
                                unit = unit,
                                isCurrentLocation = uiState.activeCity?.isCurrentLocation == true,
                                heroPhotoUrl = uiState.heroPhotoUrl
                            )
                        }

                        if (weather.alerts.isNotEmpty()) {
                            item(key = "weather_alerts") {
                                WeatherAlertsBanner(weather = weather)
                            }
                        }

                        if (weather.hourly.isNotEmpty()) {
                            item(key = "hourly_section") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    EditorialSectionHeader(
                                        title = stringResource(R.string.weather_hourly_title),
                                        badge = "24H Trajectory"
                                    )
                                    HourlyForecastStrip(
                                        hourly = weather.hourly,
                                        timezoneOffsetSec = weather.timezoneOffsetSeconds,
                                        unit = unit
                                    )
                                }
                            }
                        }

                        if (isWide) {
                            item(key = "wide_details_and_weekly") {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        EditorialSectionHeader(
                                            title = stringResource(R.string.weather_weekly_title),
                                            badge = "7-Day Outlook"
                                        )
                                        WeeklyForecastCard(
                                            daily = weather.daily,
                                            timezoneOffsetSec = weather.timezoneOffsetSeconds,
                                            unit = unit
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        EditorialSectionHeader(
                                            title = stringResource(R.string.weather_details_title),
                                            badge = "Telemetry"
                                        )
                                        AtmosphericMetricsGrid(weather = weather, columns = 2)
                                    }
                                }
                            }
                        } else {
                            item(key = "weekly_section") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    EditorialSectionHeader(
                                        title = stringResource(R.string.weather_weekly_title),
                                        badge = "7-Day Outlook"
                                    )
                                    WeeklyForecastCard(
                                        daily = weather.daily,
                                        timezoneOffsetSec = weather.timezoneOffsetSeconds,
                                        unit = unit
                                    )
                                }
                            }

                            item(key = "atmospheric_section") {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    EditorialSectionHeader(
                                        title = stringResource(R.string.weather_details_title),
                                        badge = "Telemetry"
                                    )
                                    AtmosphericMetricsGrid(weather = weather, columns = 2)
                                }
                            }
                        }
                    }
                }

                if (uiState.activeCity == null && uiState.weatherResource !is UiResource.Loading) {
                    item(key = "empty_city") {
                        EmptyAtlasCard(
                            title = stringResource(R.string.app_name),
                            subtitle = stringResource(R.string.empty_state_hint)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LocationRationaleBanner(
    onGrant: () -> Unit,
    onDismiss: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.location_permission_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Text(
                text = stringResource(R.string.location_permission_rationale),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onGrant,
                    modifier = Modifier.testTag("grant_location_button")
                ) {
                    Text(stringResource(R.string.grant_location_permission))
                }
                TextButton(onClick = onDismiss) {
                    Text("Not now")
                }
            }
        }
    }
}

@Composable
private fun WeatherHeroCard(
    weather: WeatherForecast,
    unit: TemperatureUnit,
    isCurrentLocation: Boolean,
    heroPhotoUrl: String?
) {
    val tokens = LocalEditorialTokens.current
    val context = LocalContext.current
    val fallbackPainter = painterResource(id = R.drawable.img_atlas_hero_1797282727907)
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("weather_hero_card"),
        shape = MaterialTheme.shapes.large
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(250.dp)
        ) {
            if (!heroPhotoUrl.isNullOrBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(heroPhotoUrl)
                        .crossfade(true)
                        .build(),
                    placeholder = fallbackPainter,
                    error = fallbackPainter,
                    fallback = fallbackPainter,
                    contentDescription = "${weather.cityName} city skyline banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("weather_hero_image")
                )
            } else {
                Image(
                    painter = fallbackPainter,
                    contentDescription = "${weather.cityName} atmospheric banner",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("weather_hero_image")
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(tokens.heroScrimStart, tokens.heroScrimEnd, tokens.heroScrimStart)
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (isCurrentLocation) {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondary,
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.current_location_badge).uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondary,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            if (weather.isFromCache) {
                                Surface(
                                    color = Color.White.copy(alpha = 0.22f),
                                    shape = RoundedCornerShape(8.dp)
                                ) {
                                    Text(
                                        text = stringResource(R.string.offline_cached_badge).uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (weather.country.isNotBlank()) "${weather.cityName}, ${weather.country}" else weather.cityName,
                            style = MaterialTheme.typography.headlineLarge,
                            color = Color.White
                        )
                        Text(
                            text = weather.conditionDescription,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                    Icon(
                        imageVector = weatherIconForCode(weather.conditionCode, weather.isDaytime),
                        contentDescription = weather.conditionTitle,
                        tint = tokens.sunlitAccent,
                        modifier = Modifier.size(44.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            text = formatTemperature(weather.temperatureCelsius, unit),
                            style = MaterialTheme.typography.displayLarge,
                            color = Color.White,
                            modifier = Modifier.testTag("weather_current_temp")
                        )
                        Text(
                            text = stringResource(
                                R.string.weather_feels_like,
                                formatTemperature(weather.feelsLikeCelsius, unit)
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White.copy(alpha = 0.88f)
                        )
                    }
                    Surface(
                        color = Color.Black.copy(alpha = 0.35f),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = weather.providerName,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.9f),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherAlertsBanner(weather: WeatherForecast) {
    val first = weather.alerts.first()
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Warning,
                contentDescription = stringResource(R.string.weather_alerts_title),
                tint = MaterialTheme.colorScheme.error
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = first.title.ifBlank { stringResource(R.string.weather_alerts_title) },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
                Text(
                    text = first.description.take(220),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onErrorContainer
                )
            }
        }
    }
}

@Composable
private fun HourlyForecastStrip(
    hourly: List<HourlyForecast>,
    timezoneOffsetSec: Int,
    unit: TemperatureUnit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.testTag("weather_hourly_list")
    ) {
        items(hourly) { item ->
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = MaterialTheme.shapes.medium
            ) {
                Column(
                    modifier = Modifier
                        .width(78.dp)
                        .padding(vertical = 12.dp, horizontal = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = formatEpochHour(item.epochSeconds, timezoneOffsetSec),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Icon(
                        imageVector = weatherIconForCode(item.conditionCode, item.isDaytime),
                        contentDescription = item.conditionTitle,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = formatShortTemp(item.temperatureCelsius, unit),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${item.rainProbabilityPercent}%",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
    }
}

@Composable
private fun WeeklyForecastCard(
    daily: List<DailyForecast>,
    timezoneOffsetSec: Int,
    unit: TemperatureUnit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.testTag("weather_weekly_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            daily.forEach { day ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = formatEpochWeekday(day.epochSeconds, timezoneOffsetSec),
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.width(84.dp)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = weatherIconForCode(day.conditionCode, true),
                            contentDescription = day.conditionTitle,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "${day.rainProbabilityPercent}% • ${day.windSpeedKmh.roundToInt()} km/h",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "${formatShortTemp(day.minTempCelsius, unit)} / ${formatShortTemp(day.maxTempCelsius, unit)}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun AtmosphericMetricsGrid(
    weather: WeatherForecast,
    columns: Int
) {
    val metrics = listOf(
        MetricItem(stringResource(R.string.metric_humidity), "${weather.humidityPercent}%", Icons.Filled.Opacity),
        MetricItem(stringResource(R.string.metric_wind), "${weather.windSpeedKmh.roundToInt()} km/h", Icons.Filled.Air),
        MetricItem(stringResource(R.string.metric_visibility), "${"%.1f".format(weather.visibilityKm)} km", Icons.Filled.Visibility),
        MetricItem(stringResource(R.string.metric_pressure), "${weather.pressureHpa} hPa", Icons.Filled.Compress),
        MetricItem(stringResource(R.string.metric_uv_index), "${"%.1f".format(weather.uvIndex)}", Icons.Filled.WbSunny),
        MetricItem(
            stringResource(R.string.metric_air_quality),
            weather.airQuality?.let { "${it.label} (AQI ${it.aqiIndex})" } ?: "Unavailable",
            Icons.Filled.Eco
        ),
        MetricItem(
            stringResource(R.string.metric_sunrise),
            formatEpochHour(weather.sunriseEpochSec, weather.timezoneOffsetSeconds),
            Icons.Filled.WbTwilight
        ),
        MetricItem(
            stringResource(R.string.metric_sunset),
            formatEpochHour(weather.sunsetEpochSec, weather.timezoneOffsetSeconds),
            Icons.Filled.NightsStay
        )
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        metrics.chunked(columns).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { item ->
                    Card(
                        modifier = Modifier.weight(1f),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = item.icon,
                                    contentDescription = item.label,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = item.value,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WeatherLoadingSkeleton() {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ShimmerBox(modifier = Modifier.fillMaxWidth().height(230.dp), cornerRadius = 24.dp)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(4) {
                ShimmerBox(modifier = Modifier.width(78.dp).height(110.dp), cornerRadius = 16.dp)
            }
        }
        ShimmerBox(modifier = Modifier.fillMaxWidth().height(200.dp), cornerRadius = 18.dp)
    }
}

private data class MetricItem(
    val label: String,
    val value: String,
    val icon: ImageVector
)

private fun formatEpochHour(epochSeconds: Long, offsetSeconds: Int): String {
    if (epochSeconds <= 0L) return "—"
    val zone = ZoneOffset.ofTotalSeconds(offsetSeconds.coerceIn(-43200, 50400))
    return Instant.ofEpochSecond(epochSeconds)
        .atOffset(zone)
        .format(DateTimeFormatter.ofPattern("HH:mm", Locale.getDefault()))
}

private fun formatEpochWeekday(epochSeconds: Long, offsetSeconds: Int): String {
    if (epochSeconds <= 0L) return "—"
    val zone = ZoneOffset.ofTotalSeconds(offsetSeconds.coerceIn(-43200, 50400))
    return Instant.ofEpochSecond(epochSeconds)
        .atOffset(zone)
        .format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.getDefault()))
}
