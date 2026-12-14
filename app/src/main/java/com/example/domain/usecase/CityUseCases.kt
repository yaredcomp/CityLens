package com.example.domain.usecase

import com.example.domain.model.CityGuide
import com.example.domain.model.CityPhoto
import com.example.domain.model.CitySummary
import com.example.domain.model.Landmark
import com.example.domain.model.LatLngPoint
import com.example.domain.model.NearbyPlace
import com.example.domain.model.NearbyPlaceType
import com.example.domain.model.PhraseItem
import com.example.domain.model.RoutePreview
import com.example.domain.model.TranslationResult
import com.example.domain.model.UiResource
import com.example.domain.model.WeatherForecast
import com.example.domain.repository.CityGuideRepository
import com.example.domain.repository.CitySessionRepository
import com.example.domain.repository.ImageGalleryRepository
import com.example.domain.repository.LandmarkMapRepository
import com.example.domain.repository.LanguageRepository
import com.example.domain.repository.WeatherRepository
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject

/**
 * Detects device coordinates, resolves the current city via reverse geocoding,
 * updates the active city session, and loads live weather data.
 */
class DetectLocationCityUseCase @Inject constructor(
    private val weatherRepository: WeatherRepository,
    private val sessionRepository: CitySessionRepository
) {
    suspend operator fun invoke(): Result<CitySummary> {
        val point = weatherRepository.detectCurrentDeviceLocation()
            ?: return Result.failure(IllegalStateException("Device location unavailable"))
        val resolved = weatherRepository.reverseGeocodeCity(point.latitude, point.longitude)
        resolved.onSuccess { city ->
            val currentCity = city.copy(isCurrentLocation = true)
            sessionRepository.selectActiveCity(currentCity)
            weatherRepository.refreshWeather(currentCity, forceRemote = true)
        }
        return resolved.map { it.copy(isCurrentLocation = true) }
    }
}

/**
 * Searches global cities by name via OpenWeather Geocoding with Nominatim fallback.
 */
class SearchCitiesUseCase @Inject constructor(
    private val weatherRepository: WeatherRepository
) {
    suspend operator fun invoke(query: String): Result<List<CitySummary>> {
        val trimmed = query.trim()
        if (trimmed.length < 2) return Result.success(emptyList())
        return weatherRepository.searchCities(trimmed)
    }
}

/**
 * Observes cached weather and triggers live forecast updates for a city.
 */
class GetWeatherUseCase @Inject constructor(
    private val weatherRepository: WeatherRepository
) {
    fun observe(cityId: String): Flow<WeatherForecast?> = weatherRepository.observeWeather(cityId)

    suspend fun refresh(city: CitySummary, forceRemote: Boolean = false): Result<WeatherForecast> =
        weatherRepository.refreshWeather(city, forceRemote)
}

/**
 * Streams or retrieves cached cultural, historical, and travel insights for a city.
 */
class GetCityGuideUseCase @Inject constructor(
    private val cityGuideRepository: CityGuideRepository
) {
    fun observeCached(cityId: String): Flow<CityGuide?> = cityGuideRepository.observeCityGuide(cityId)

    operator fun invoke(city: CitySummary, forceRefresh: Boolean = false): Flow<UiResource<CityGuide>> =
        cityGuideRepository.loadOrStreamCityGuide(city, forceRefresh)
}

/**
 * Retrieves and caches curated city photographs from Wikimedia Commons, Unsplash, and Pexels.
 */
class GetCityPhotosUseCase @Inject constructor(
    private val imageGalleryRepository: ImageGalleryRepository
) {
    fun observe(cityId: String): Flow<List<CityPhoto>> = imageGalleryRepository.observeCityPhotos(cityId)

    suspend fun refresh(city: CitySummary, forceRefresh: Boolean = false): Result<List<CityPhoto>> =
        imageGalleryRepository.refreshCityPhotos(city, forceRefresh)
}

/**
 * Retrieves landmarks, nearby POIs, and route previews for a city.
 */
class GetLandmarksAndRouteUseCase @Inject constructor(
    private val landmarkMapRepository: LandmarkMapRepository,
    private val weatherRepository: WeatherRepository
) {
    fun observeLandmarks(cityId: String): Flow<List<Landmark>> =
        landmarkMapRepository.observeLandmarks(cityId)

    suspend fun refreshLandmarks(city: CitySummary, forceRefresh: Boolean = false): Result<List<Landmark>> =
        landmarkMapRepository.refreshLandmarks(city, forceRefresh)

    suspend fun toggleSaveLandmark(landmarkId: String, saved: Boolean) =
        landmarkMapRepository.toggleSaveLandmark(landmarkId, saved)

    suspend fun searchNearby(
        latitude: Double,
        longitude: Double,
        type: NearbyPlaceType
    ): Result<List<NearbyPlace>> = landmarkMapRepository.searchNearbyPlaces(latitude, longitude, type)

    suspend fun calculateRouteToLandmark(
        city: CitySummary,
        landmark: Landmark
    ): Result<RoutePreview> {
        val origin = weatherRepository.detectCurrentDeviceLocation()
            ?: LatLngPoint(city.latitude, city.longitude)
        return landmarkMapRepository.calculateRoute(
            origin = origin,
            destination = LatLngPoint(landmark.latitude, landmark.longitude),
            destinationName = landmark.name
        )
    }
}

/**
 * Loads categorized essential local phrases and executes hybrid ML Kit + Gemini translation.
 */
class LanguageAssistantUseCase @Inject constructor(
    private val languageRepository: LanguageRepository
) {
    fun detectLanguage(city: CitySummary): Pair<String, String> =
        languageRepository.detectCityLanguage(city)

    fun observePhrases(cityId: String): Flow<List<PhraseItem>> =
        languageRepository.observePhrases(cityId)

    suspend fun loadPhrases(city: CitySummary, forceRefresh: Boolean = false): Result<List<PhraseItem>> =
        languageRepository.ensurePhrasesLoaded(city, forceRefresh)

    suspend fun toggleSavePhrase(phraseId: String, saved: Boolean) =
        languageRepository.toggleSavePhrase(phraseId, saved)

    suspend fun translate(
        text: String,
        sourceLanguageCode: String,
        targetLanguageCode: String,
        targetLanguageName: String
    ): Result<TranslationResult> = languageRepository.translateText(
        text = text,
        sourceLanguageCode = sourceLanguageCode,
        targetLanguageCode = targetLanguageCode,
        targetLanguageName = targetLanguageName
    )
}
