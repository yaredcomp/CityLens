package com.example.data.repository

import com.example.BuildConfig
import com.example.data.local.dao.WeatherDao
import com.example.data.local.entity.WeatherCacheEntity
import com.example.data.mapper.mapOpenWeather25ToDomain
import com.example.data.mapper.toDomainCity
import com.example.data.mapper.toDomainWeather
import com.example.data.remote.api.NominatimApi
import com.example.data.remote.api.OpenMeteoAirQualityApi
import com.example.data.remote.api.OpenMeteoApi
import com.example.data.remote.api.OpenWeatherApi
import com.example.data.service.LocationService
import com.example.domain.model.CitySummary
import com.example.domain.model.LatLngPoint
import com.example.domain.model.WeatherForecast
import com.example.domain.repository.WeatherRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

private const val WEATHER_CACHE_TTL_MS = 20 * 60 * 1000L

/**
 * Weather & Geocoding repository combining OpenWeather APIs (when configured via Secrets panel)
 * with keyless Open-Meteo / Nominatim fallbacks and Room offline persistence.
 */
@Singleton
class WeatherRepositoryImpl @Inject constructor(
    private val openWeatherApi: OpenWeatherApi,
    private val openMeteoApi: OpenMeteoApi,
    private val openMeteoAirQualityApi: OpenMeteoAirQualityApi,
    private val nominatimApi: NominatimApi,
    private val locationService: LocationService,
    private val weatherDao: WeatherDao,
    private val json: Json
) : WeatherRepository {

    private val offlineFallbackCityIds = MutableStateFlow<Set<String>>(emptySet())

    private val openWeatherKey: String
        get() = BuildConfig.OPENWEATHER_API_KEY.trim()

    private fun hasOpenWeatherKey(): Boolean =
        openWeatherKey.isNotBlank() && !openWeatherKey.startsWith("YOUR_") && !openWeatherKey.startsWith("MY_")

    override suspend fun detectCurrentDeviceLocation(): LatLngPoint? =
        locationService.getCurrentCoordinates()

    override suspend fun reverseGeocodeCity(latitude: Double, longitude: Double): Result<CitySummary> =
        try {
            if (hasOpenWeatherKey()) {
                val results = runCatching {
                    openWeatherApi.reverseGeocode(latitude, longitude, 1, openWeatherKey)
                }.getOrNull()
                val first = results?.firstOrNull()
                if (first != null) {
                    return Result.success(first.toDomainCity())
                }
            }
            val place = nominatimApi.reverseGeocode(latitude, longitude)
            Result.success(place.toDomainCity())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Reverse geocoding failed")
            Result.failure(e)
        }

    override suspend fun searchCities(query: String): Result<List<CitySummary>> =
        try {
            if (hasOpenWeatherKey()) {
                val results = runCatching {
                    openWeatherApi.searchCities(query = query, limit = 8, apiKey = openWeatherKey)
                }.getOrNull()
                if (!results.isNullOrEmpty()) {
                    return Result.success(results.map { it.toDomainCity() }.distinctBy { it.id })
                }
            }
            val nominatimResults = nominatimApi.searchCities(query = query, limit = 8)
            Result.success(nominatimResults.map { it.toDomainCity() }.distinctBy { it.id })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "City search failed for query=%s", query)
            Result.failure(e)
        }

    override fun observeWeather(cityId: String): Flow<WeatherForecast?> =
        combine(
            weatherDao.observeWeather(cityId),
            offlineFallbackCityIds
        ) { entity, offlineIds ->
            entity?.let {
                runCatching {
                    json.decodeFromString<WeatherForecast>(it.payloadJson)
                        .copy(isFromCache = cityId in offlineIds)
                }.getOrNull()
            }
        }

    override suspend fun refreshWeather(
        city: CitySummary,
        forceRemote: Boolean
    ): Result<WeatherForecast> {
        val cached = weatherDao.getWeather(city.id)
        val cachedDomain = cached?.let {
            runCatching { json.decodeFromString<WeatherForecast>(it.payloadJson) }.getOrNull()
        }

        val cacheFresh = cached != null &&
            (System.currentTimeMillis() - cached.fetchedAtEpochMs) < WEATHER_CACHE_TTL_MS
        if (!forceRemote && cacheFresh && cachedDomain != null) {
            offlineFallbackCityIds.update { it - city.id }
            return Result.success(cachedDomain.copy(isFromCache = false))
        }

        return try {
            val fresh = fetchRemoteWeather(city).copy(isFromCache = false)
            offlineFallbackCityIds.update { it - city.id }
            weatherDao.upsertWeather(
                WeatherCacheEntity(
                    cityId = city.id,
                    payloadJson = json.encodeToString(fresh),
                    fetchedAtEpochMs = fresh.fetchedAtEpochMs
                )
            )
            Result.success(fresh)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Remote weather fetch failed for %s", city.name)
            if (cachedDomain != null) {
                offlineFallbackCityIds.update { it + city.id }
                Result.success(cachedDomain.copy(isFromCache = true))
            } else {
                Result.failure(e)
            }
        }
    }

    private suspend fun fetchRemoteWeather(city: CitySummary): WeatherForecast = coroutineScope {
        if (hasOpenWeatherKey()) {
            val aqiDeferred = async {
                runCatching {
                    openWeatherApi.getAirPollution(city.latitude, city.longitude, openWeatherKey)
                }.getOrNull()
            }
            val oneCall = runCatching {
                openWeatherApi.getOneCall(city.latitude, city.longitude, apiKey = openWeatherKey)
            }.getOrNull()
            if (oneCall != null) {
                return@coroutineScope oneCall.toDomainWeather(city, aqiDeferred.await())
            }

            val fallback25 = runCatching {
                val cur = openWeatherApi.getCurrentWeatherFallback(city.latitude, city.longitude, apiKey = openWeatherKey)
                val fcast = openWeatherApi.getForecastFallback(city.latitude, city.longitude, apiKey = openWeatherKey)
                mapOpenWeather25ToDomain(city, cur, fcast, aqiDeferred.await())
            }.getOrNull()
            if (fallback25 != null) {
                return@coroutineScope fallback25
            }
        }

        val meteoDeferred = async {
            openMeteoApi.getForecast(city.latitude, city.longitude)
        }
        val aqiDeferred = async {
            runCatching {
                openMeteoAirQualityApi.getAirQuality(city.latitude, city.longitude)
            }.getOrNull()
        }
        meteoDeferred.await().toDomainWeather(city, aqiDeferred.await())
    }
}
