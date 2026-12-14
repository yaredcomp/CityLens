package com.example.domain.repository

import com.example.domain.model.CityGuide
import com.example.domain.model.CityPhoto
import com.example.domain.model.CitySummary
import com.example.domain.model.Landmark
import com.example.domain.model.LatLngPoint
import com.example.domain.model.NearbyPlace
import com.example.domain.model.NearbyPlaceType
import com.example.domain.model.PhraseItem
import com.example.domain.model.RoutePreview
import com.example.domain.model.TemperatureUnit
import com.example.domain.model.ThemeMode
import com.example.domain.model.TranslationResult
import com.example.domain.model.UiResource
import com.example.domain.model.UserPreferences
import com.example.domain.model.WeatherForecast
import kotlinx.coroutines.flow.Flow

/**
 * Manages the active city context, recent city history, and traveler preferences.
 */
interface CitySessionRepository {
    val activeCity: Flow<CitySummary?>
    val recentCities: Flow<List<CitySummary>>
    val userPreferences: Flow<UserPreferences>

    suspend fun selectActiveCity(city: CitySummary)
    suspend fun setTemperatureUnit(unit: TemperatureUnit)
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setDynamicColorEnabled(enabled: Boolean)
    suspend fun getSavedRecentCities(): List<CitySummary>
}

/**
 * Provides geocoding search, reverse geocoding, and weather forecasting with Room offline caching.
 */
interface WeatherRepository {
    suspend fun detectCurrentDeviceLocation(): LatLngPoint?
    suspend fun reverseGeocodeCity(latitude: Double, longitude: Double): Result<CitySummary>
    suspend fun searchCities(query: String): Result<List<CitySummary>>
    fun observeWeather(cityId: String): Flow<WeatherForecast?>
    suspend fun refreshWeather(city: CitySummary, forceRemote: Boolean = false): Result<WeatherForecast>
}

/**
 * Generates and caches structured cultural, historical, and practical travel guides via Firebase AI Logic.
 */
interface CityGuideRepository {
    fun observeCityGuide(cityId: String): Flow<CityGuide?>
    fun loadOrStreamCityGuide(city: CitySummary, forceRefresh: Boolean = false): Flow<UiResource<CityGuide>>
}

/**
 * Fetches and caches curated city photographs from Wikimedia Commons, Unsplash, and Pexels.
 */
interface ImageGalleryRepository {
    fun observeCityPhotos(cityId: String): Flow<List<CityPhoto>>
    suspend fun refreshCityPhotos(city: CitySummary, forceRefresh: Boolean = false): Result<List<CityPhoto>>
}

/**
 * Provides landmark discovery, TomTom/OSM nearby POI search, route calculation, and offline bookmarking.
 */
interface LandmarkMapRepository {
    fun observeLandmarks(cityId: String): Flow<List<Landmark>>
    fun observeSavedLandmarks(): Flow<List<Landmark>>
    suspend fun refreshLandmarks(city: CitySummary, forceRefresh: Boolean = false): Result<List<Landmark>>
    suspend fun toggleSaveLandmark(landmarkId: String, saved: Boolean)
    suspend fun searchNearbyPlaces(
        latitude: Double,
        longitude: Double,
        type: NearbyPlaceType
    ): Result<List<NearbyPlace>>
    suspend fun calculateRoute(
        origin: LatLngPoint,
        destination: LatLngPoint,
        destinationName: String
    ): Result<RoutePreview>
}

/**
 * Provides local language detection, 25+ essential phrases, and hybrid ML Kit + Gemini translation.
 */
interface LanguageRepository {
    fun detectCityLanguage(city: CitySummary): Pair<String, String>
    fun observePhrases(cityId: String): Flow<List<PhraseItem>>
    fun observeSavedPhrases(): Flow<List<PhraseItem>>
    suspend fun ensurePhrasesLoaded(city: CitySummary, forceRefresh: Boolean = false): Result<List<PhraseItem>>
    suspend fun toggleSavePhrase(phraseId: String, saved: Boolean)
    suspend fun translateText(
        text: String,
        sourceLanguageCode: String,
        targetLanguageCode: String,
        targetLanguageName: String
    ): Result<TranslationResult>
}
