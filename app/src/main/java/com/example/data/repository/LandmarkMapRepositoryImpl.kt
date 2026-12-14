package com.example.data.repository

import com.example.BuildConfig
import com.example.data.local.dao.LandmarkDao
import com.example.data.mapper.toDomain
import com.example.data.mapper.toDomainPhoto
import com.example.data.mapper.toEntity
import com.example.data.mapper.toNearbyPlace
import com.example.data.mapper.toRoutePreview
import com.example.data.remote.ai.GeminiCityAiService
import com.example.data.remote.api.NominatimPoiApi
import com.example.data.remote.api.OsrmApi
import com.example.data.remote.api.TomTomApi
import com.example.data.remote.api.WikimediaCommonsApi
import com.example.domain.model.CitySummary
import com.example.domain.model.Landmark
import com.example.domain.model.LatLngPoint
import com.example.domain.model.NearbyPlace
import com.example.domain.model.NearbyPlaceType
import com.example.domain.model.RoutePreview
import com.example.domain.repository.LandmarkMapRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Provides curated landmark discovery (Gemini + Wikimedia Commons photos + Room cache),
 * nearby POI search (TomTom Search with Nominatim fallback), and routing (TomTom Routing with OSRM fallback).
 */
@Singleton
class LandmarkMapRepositoryImpl @Inject constructor(
    private val geminiAiService: GeminiCityAiService,
    private val wikimediaApi: WikimediaCommonsApi,
    private val tomTomApi: TomTomApi,
    private val osrmApi: OsrmApi,
    private val nominatimPoiApi: NominatimPoiApi,
    private val landmarkDao: LandmarkDao
) : LandmarkMapRepository {

    private val tomTomKey: String
        get() = BuildConfig.TOMTOM_API_KEY.trim()

    private fun hasTomTomKey(): Boolean =
        tomTomKey.isNotBlank() && !tomTomKey.startsWith("YOUR_") && !tomTomKey.startsWith("MY_")

    override fun observeLandmarks(cityId: String): Flow<List<Landmark>> =
        landmarkDao.observeLandmarks(cityId).map { list -> list.map { it.toDomain() } }

    override fun observeSavedLandmarks(): Flow<List<Landmark>> =
        landmarkDao.observeSavedLandmarks().map { list -> list.map { it.toDomain() } }

    override suspend fun refreshLandmarks(
        city: CitySummary,
        forceRefresh: Boolean
    ): Result<List<Landmark>> {
        val cached = landmarkDao.getLandmarks(city.id).map { it.toDomain() }
        if (!forceRefresh && cached.isNotEmpty()) {
            return Result.success(cached)
        }

        return try {
            val generated = geminiAiService.generateLandmarks(city)
            val savedIds = landmarkDao.getSavedLandmarkIds(city.id).toSet()
            val enriched = enrichLandmarksWithPhotos(city, generated).map { lm ->
                lm.copy(isSaved = lm.id in savedIds)
            }
            landmarkDao.deleteUnsavedForCity(city.id)
            landmarkDao.insertLandmarks(enriched.mapIndexed { idx, lm -> lm.toEntity(idx) })
            Result.success(landmarkDao.getLandmarks(city.id).map { it.toDomain() })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to refresh landmarks for %s", city.name)
            if (cached.isNotEmpty()) Result.success(cached) else Result.failure(e)
        }
    }

    private suspend fun enrichLandmarksWithPhotos(
        city: CitySummary,
        landmarks: List<Landmark>
    ): List<Landmark> = coroutineScope {
        landmarks.map { landmark ->
            async {
                val photoUrl = runCatching {
                    val response = wikimediaApi.searchImages(
                        query = "${landmark.name} ${city.name}",
                        limit = 2
                    )
                    response.query?.pages?.values
                        ?.mapNotNull { it.toDomainPhoto(city.id, landmark.category.displayName) }
                        ?.firstOrNull()
                        ?.thumbnailUrl
                        .orEmpty()
                }.getOrDefault("")
                landmark.copy(photoUrl = photoUrl)
            }
        }.awaitAll()
    }

    override suspend fun toggleSaveLandmark(landmarkId: String, saved: Boolean) {
        landmarkDao.setSaved(landmarkId, saved)
    }

    override suspend fun searchNearbyPlaces(
        latitude: Double,
        longitude: Double,
        type: NearbyPlaceType
    ): Result<List<NearbyPlace>> {
        return try {
            if (hasTomTomKey()) {
                val tomtom = runCatching {
                    tomTomApi.searchNearby(
                        query = type.tomtomCategory,
                        lat = latitude,
                        lon = longitude,
                        apiKey = tomTomKey
                    ).results.mapNotNull { it.toNearbyPlace(type) }
                }.getOrNull()
                if (!tomtom.isNullOrEmpty()) {
                    return Result.success(tomtom)
                }
            }

            val delta = 0.08
            val viewbox = "${longitude - delta},${latitude + delta},${longitude + delta},${latitude - delta}"
            val osmResults = nominatimPoiApi.searchPoi(
                query = type.tomtomCategory,
                viewbox = viewbox
            ).mapNotNull { place ->
                val pLat = place.lat.toDoubleOrNull() ?: return@mapNotNull null
                val pLon = place.lon.toDoubleOrNull() ?: return@mapNotNull null
                val title = place.name?.takeIf { it.isNotBlank() }
                    ?: place.displayName.substringBefore(",").trim()
                if (title.isBlank()) return@mapNotNull null
                NearbyPlace(
                    id = "osm_${place.placeId}",
                    name = title,
                    type = type,
                    address = place.displayName.substringAfter(",").trim(),
                    latitude = pLat,
                    longitude = pLon,
                    distanceMeters = haversineMeters(latitude, longitude, pLat, pLon),
                    categoryLabel = type.displayLabel
                )
            }
            Result.success(osmResults)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Nearby POI search failed for type=%s", type)
            Result.failure(e)
        }
    }

    override suspend fun calculateRoute(
        origin: LatLngPoint,
        destination: LatLngPoint,
        destinationName: String
    ): Result<RoutePreview> {
        return try {
            if (hasTomTomKey()) {
                val routePoints = "${origin.latitude},${origin.longitude}:${destination.latitude},${destination.longitude}"
                val tomTomRoute = runCatching {
                    tomTomApi.calculateRoute(routePoints = routePoints, apiKey = tomTomKey)
                        .routes.firstOrNull()
                        ?.toRoutePreview(origin, destination, destinationName)
                }.getOrNull()
                if (tomTomRoute != null) {
                    return Result.success(tomTomRoute)
                }
            }

            val coords = "${origin.longitude},${origin.latitude};${destination.longitude},${destination.latitude}"
            val osrmRoute = osrmApi.calculateRoute(coords)
                .routes.firstOrNull()
                ?.toRoutePreview(origin, destination, destinationName)
            if (osrmRoute != null) {
                Result.success(osrmRoute)
            } else {
                val straightDist = haversineMeters(
                    origin.latitude,
                    origin.longitude,
                    destination.latitude,
                    destination.longitude
                ).toInt()
                Result.success(
                    RoutePreview(
                        origin = origin,
                        destination = destination,
                        destinationName = destinationName,
                        distanceMeters = straightDist,
                        travelTimeSeconds = (straightDist / 8.5).toInt().coerceAtLeast(60),
                        polylinePoints = listOf(origin, destination),
                        providerName = "Direct Distance Estimate"
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Route calculation failed")
            Result.failure(e)
        }
    }

    private fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2).pow(2)
        return 2 * r * atan2(sqrt(a), sqrt(1 - a))
    }
}
