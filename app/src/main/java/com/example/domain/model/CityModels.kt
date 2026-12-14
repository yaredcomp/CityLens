package com.example.domain.model

import kotlinx.serialization.Serializable

/**
 * Represents a global city selected or detected for exploration in CityLens.
 *
 * @property id Deterministic unique key derived from coordinates or normalized city name.
 * @property name Human-readable city name (e.g., "Addis Ababa").
 * @property country Country name or ISO code (e.g., "Ethiopia").
 * @property region State, province, or region if available.
 * @property latitude Geographic latitude in decimal degrees.
 * @property longitude Geographic longitude in decimal degrees.
 * @property localLanguageCode ISO-639-1 language code for the city's primary local language.
 * @property localLanguageName Human-readable name of the primary local language (e.g., "Amharic").
 * @property isCurrentLocation True when this city corresponds to the user's live GPS location.
 * @property lastUpdatedEpochMs Timestamp of the last selection or refresh in epoch milliseconds.
 */
@Serializable
data class CitySummary(
    val id: String,
    val name: String,
    val country: String,
    val region: String = "",
    val latitude: Double,
    val longitude: Double,
    val localLanguageCode: String = "en",
    val localLanguageName: String = "English",
    val isCurrentLocation: Boolean = false,
    val lastUpdatedEpochMs: Long = System.currentTimeMillis()
) {
    val displayTitle: String
        get() = if (country.isNotBlank()) "$name, $country" else name
}

/**
 * Supported display units for temperature values across CityLens.
 */
enum class TemperatureUnit {
    CELSIUS,
    FAHRENHEIT
}

/**
 * User-selectable appearance mode overriding or following the system theme.
 */
enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

/**
 * Persisted user preferences stored in DataStore.
 */
data class UserPreferences(
    val temperatureUnit: TemperatureUnit = TemperatureUnit.CELSIUS,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColorEnabled: Boolean = false,
    val activeCityId: String? = null
)

/**
 * Complete current, 24-hour, and 7-day weather forecast for a city.
 */
@Serializable
data class WeatherForecast(
    val cityId: String,
    val cityName: String,
    val country: String,
    val temperatureCelsius: Double,
    val feelsLikeCelsius: Double,
    val conditionTitle: String,
    val conditionDescription: String,
    val conditionCode: Int,
    val isDaytime: Boolean,
    val humidityPercent: Int,
    val windSpeedKmh: Double,
    val windDirectionDegrees: Int,
    val visibilityKm: Double,
    val pressureHpa: Int,
    val uvIndex: Double,
    val airQuality: AirQualityInfo?,
    val sunriseEpochSec: Long,
    val sunsetEpochSec: Long,
    val timezoneOffsetSeconds: Int,
    val hourly: List<HourlyForecast>,
    val daily: List<DailyForecast>,
    val alerts: List<WeatherAlert>,
    val providerName: String,
    val fetchedAtEpochMs: Long,
    val isFromCache: Boolean = false
)

/**
 * Air Quality Index summary for the city.
 */
@Serializable
data class AirQualityInfo(
    val aqiIndex: Int,
    val label: String,
    val pm25: Double? = null
)

/**
 * Single hour forecast entry for the next 24 hours.
 */
@Serializable
data class HourlyForecast(
    val epochSeconds: Long,
    val temperatureCelsius: Double,
    val conditionCode: Int,
    val conditionTitle: String,
    val rainProbabilityPercent: Int,
    val isDaytime: Boolean
)

/**
 * Single day forecast entry for the 7-day outlook.
 */
@Serializable
data class DailyForecast(
    val epochSeconds: Long,
    val minTempCelsius: Double,
    val maxTempCelsius: Double,
    val conditionCode: Int,
    val conditionTitle: String,
    val rainProbabilityPercent: Int,
    val windSpeedKmh: Double
)

/**
 * Active severe weather alert or advisory if reported by the weather provider.
 */
@Serializable
data class WeatherAlert(
    val title: String,
    val senderName: String,
    val description: String,
    val startEpochSec: Long,
    val endEpochSec: Long
)
