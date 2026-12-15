package com.example.data.repository

import com.example.BuildConfig
import com.example.data.local.dao.CityPhotoDao
import com.example.data.mapper.toDomain
import com.example.data.mapper.toDomainPhoto
import com.example.data.mapper.toEntity
import com.example.data.remote.api.PexelsApi
import com.example.data.remote.api.UnsplashApi
import com.example.data.remote.api.WikimediaCommonsApi
import com.example.domain.model.CityPhoto
import com.example.domain.model.CitySummary
import com.example.domain.repository.ImageGalleryRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Fetches 3–10 curated city photographs prioritizing Wikimedia Commons, Unsplash, and Pexels,
 * caching metadata in Room for offline resilience.
 */
@Singleton
class ImageGalleryRepositoryImpl @Inject constructor(
    private val wikimediaApi: WikimediaCommonsApi,
    private val unsplashApi: UnsplashApi,
    private val pexelsApi: PexelsApi,
    private val cityPhotoDao: CityPhotoDao
) : ImageGalleryRepository {

    override fun observeCityPhotos(cityId: String): Flow<List<CityPhoto>> =
        cityPhotoDao.observePhotos(cityId).map { list -> list.map { it.toDomain() } }

    override suspend fun refreshCityPhotos(
        city: CitySummary,
        forceRefresh: Boolean
    ): Result<List<CityPhoto>> {
        val cached = cityPhotoDao.getPhotos(city.id).map { it.toDomain() }
        if (!forceRefresh && cached.size >= 3) {
            return Result.success(cached)
        }

        return try {
            val fetched = fetchCityPhotos(city)
            if (fetched.isNotEmpty()) {
                cityPhotoDao.deletePhotosForCity(city.id)
                cityPhotoDao.insertPhotos(fetched.mapIndexed { idx, photo -> photo.toEntity(idx) })
                Result.success(fetched)
            } else if (cached.isNotEmpty()) {
                Result.success(cached)
            } else {
                Result.success(emptyList())
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to load city photos for %s", city.name)
            if (cached.isNotEmpty()) Result.success(cached) else Result.failure(e)
        }
    }

    private suspend fun fetchCityPhotos(city: CitySummary): List<CityPhoto> = coroutineScope {
        val cityWithCountry = listOf(city.name, city.country)
            .filter { it.isNotBlank() }
            .joinToString(" ")
        val queries = listOf(
            cityWithCountry to "City View",
            "${city.name} skyline" to "Skyline",
            "${city.name} landmarks" to "Attractions"
        )

        val wikimediaTask = async {
            queries.flatMap { (query, category) ->
                runCatching {
                    val response = wikimediaApi.searchImages(query = query, limit = 5)
                    response.query?.pages?.values
                        ?.mapNotNull { it.toDomainPhoto(city.id, category) }
                        ?.filterNot { photo ->
                            val lowerTitle = photo.title.lowercase()
                            "flag of" in lowerTitle ||
                                "coat of arms" in lowerTitle ||
                                "locator map" in lowerTitle ||
                                "location map" in lowerTitle
                        }
                        .orEmpty()
                }.getOrElse { emptyList() }
            }
        }

        val unsplashKey = BuildConfig.UNSPLASH_API_KEY.trim()
        val unsplashTask = async {
            if (unsplashKey.isNotBlank() && !unsplashKey.startsWith("YOUR_")) {
                runCatching {
                    unsplashApi.searchPhotos(
                        query = cityWithCountry,
                        perPage = 6,
                        authHeader = "Client-ID $unsplashKey"
                    ).results.map { it.toDomainPhoto(city.id, "Editorial") }
                }.getOrElse { emptyList() }
            } else {
                emptyList()
            }
        }

        val pexelsKey = BuildConfig.PEXELS_API_KEY.trim()
        val pexelsTask = async {
            if (pexelsKey.isNotBlank() && !pexelsKey.startsWith("YOUR_")) {
                runCatching {
                    pexelsApi.searchPhotos(
                        query = cityWithCountry,
                        perPage = 6,
                        apiKey = pexelsKey
                    ).photos.map { it.toDomainPhoto(city.id, "Cityscape") }
                }.getOrElse { emptyList() }
            } else {
                emptyList()
            }
        }

        (wikimediaTask.await() + unsplashTask.await() + pexelsTask.await())
            .distinctBy { it.imageUrl }
            .take(10)
    }
}
