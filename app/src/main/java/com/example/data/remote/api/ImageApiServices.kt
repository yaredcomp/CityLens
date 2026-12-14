package com.example.data.remote.api

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query

/**
 * Wikimedia Commons MediaWiki API (keyless) for city and landmark photographs.
 */
interface WikimediaCommonsApi {
    @GET("w/api.php")
    suspend fun searchImages(
        @Query("action") action: String = "query",
        @Query("format") format: String = "json",
        @Query("generator") generator: String = "search",
        @Query("gsrnamespace") gsrNamespace: Int = 6,
        @Query("gsrsearch") query: String,
        @Query("gsrlimit") limit: Int = 12,
        @Query("prop") prop: String = "imageinfo",
        @Query("iiprop") iiProp: String = "url|extmetadata",
        @Query("iiurlwidth") thumbWidth: Int = 960,
        @Header("User-Agent") userAgent: String = "CityLensAndroid/1.0 (https://citylens.app)"
    ): WikimediaQueryResponseDto
}

/**
 * Unsplash Photo Search API (activated when UNSPLASH_API_KEY is configured).
 */
interface UnsplashApi {
    @GET("search/photos")
    suspend fun searchPhotos(
        @Query("query") query: String,
        @Query("per_page") perPage: Int = 10,
        @Query("orientation") orientation: String = "landscape",
        @Header("Authorization") authHeader: String
    ): UnsplashSearchResponseDto
}

/**
 * Pexels Photo Search API (activated when PEXELS_API_KEY is configured).
 */
interface PexelsApi {
    @GET("v1/search")
    suspend fun searchPhotos(
        @Query("query") query: String,
        @Query("per_page") perPage: Int = 10,
        @Query("orientation") orientation: String = "landscape",
        @Header("Authorization") apiKey: String
    ): PexelsSearchResponseDto
}

@JsonClass(generateAdapter = true)
data class WikimediaQueryResponseDto(
    val query: WikimediaPagesContainerDto? = null
)

@JsonClass(generateAdapter = true)
data class WikimediaPagesContainerDto(
    val pages: Map<String, WikimediaPageDto>? = null
)

@JsonClass(generateAdapter = true)
data class WikimediaPageDto(
    val pageid: Long = 0L,
    val title: String = "",
    val imageinfo: List<WikimediaImageInfoDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class WikimediaImageInfoDto(
    val url: String? = null,
    val thumburl: String? = null,
    val extmetadata: WikimediaExtMetadataDto? = null
)

@JsonClass(generateAdapter = true)
data class WikimediaExtMetadataDto(
    @Json(name = "Artist") val artist: WikimediaMetaValueDto? = null,
    @Json(name = "LicenseShortName") val license: WikimediaMetaValueDto? = null,
    @Json(name = "ObjectName") val objectName: WikimediaMetaValueDto? = null
)

@JsonClass(generateAdapter = true)
data class WikimediaMetaValueDto(
    val value: String? = null
)

@JsonClass(generateAdapter = true)
data class UnsplashSearchResponseDto(
    val results: List<UnsplashPhotoDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class UnsplashPhotoDto(
    val id: String,
    @Json(name = "alt_description") val altDescription: String? = null,
    val urls: UnsplashUrlsDto,
    val user: UnsplashUserDto
)

@JsonClass(generateAdapter = true)
data class UnsplashUrlsDto(
    val regular: String,
    val small: String
)

@JsonClass(generateAdapter = true)
data class UnsplashUserDto(
    val name: String = "Unsplash Photographer"
)

@JsonClass(generateAdapter = true)
data class PexelsSearchResponseDto(
    val photos: List<PexelsPhotoDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class PexelsPhotoDto(
    val id: Long,
    val alt: String? = null,
    val photographer: String = "Pexels Photographer",
    val src: PexelsSrcDto
)

@JsonClass(generateAdapter = true)
data class PexelsSrcDto(
    val large: String,
    val medium: String
)
