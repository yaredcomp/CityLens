package com.example.data.remote.api

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * TomTom Search, Reverse Geocoding, and Routing APIs.
 */
interface TomTomApi {

    @GET("search/2/search/{query}.json")
    suspend fun searchNearby(
        @Path("query") query: String,
        @Query("lat") lat: Double,
        @Query("lon") lon: Double,
        @Query("radius") radiusMeters: Int = 8000,
        @Query("limit") limit: Int = 10,
        @Query("key") apiKey: String
    ): TomTomSearchResponseDto

    @GET("search/2/reverseGeocode/{position}.json")
    suspend fun reverseGeocode(
        @Path("position") position: String,
        @Query("key") apiKey: String
    ): TomTomReverseResponseDto

    @GET("routing/1/calculateRoute/{routePoints}/json")
    suspend fun calculateRoute(
        @Path("routePoints") routePoints: String,
        @Query("travelMode") travelMode: String = "car",
        @Query("key") apiKey: String
    ): TomTomRouteResponseDto
}

/**
 * Keyless OSRM Routing API fallback when TOMTOM_API_KEY is not yet configured.
 */
interface OsrmApi {
    @GET("route/v1/driving/{coordinates}")
    suspend fun calculateRoute(
        @Path("coordinates") coordinates: String,
        @Query("overview") overview: String = "simplified",
        @Query("geometries") geometries: String = "geojson"
    ): OsrmRouteResponseDto
}

/**
 * Keyless OpenStreetMap Overpass/Nominatim POI search fallback.
 */
interface NominatimPoiApi {
    @GET("search")
    suspend fun searchPoi(
        @Query("q") query: String,
        @Query("format") format: String = "jsonv2",
        @Query("viewbox") viewbox: String,
        @Query("bounded") bounded: Int = 1,
        @Query("limit") limit: Int = 10,
        @Header("User-Agent") userAgent: String = "CityLensAndroid/1.0"
    ): List<NominatimPlaceDto>
}

@JsonClass(generateAdapter = true)
data class TomTomSearchResponseDto(
    val results: List<TomTomSearchResultDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TomTomSearchResultDto(
    val id: String = "",
    val dist: Double? = null,
    val poi: TomTomPoiDto? = null,
    val address: TomTomAddressDto? = null,
    val position: TomTomPositionDto? = null
)

@JsonClass(generateAdapter = true)
data class TomTomPoiDto(
    val name: String = "",
    val categories: List<String> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TomTomAddressDto(
    val freeformAddress: String = "",
    val municipality: String? = null,
    val countrySubdivision: String? = null,
    val country: String? = null
)

@JsonClass(generateAdapter = true)
data class TomTomPositionDto(
    val lat: Double = 0.0,
    val lon: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class TomTomReverseResponseDto(
    val addresses: List<TomTomReverseAddressWrapperDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TomTomReverseAddressWrapperDto(
    val address: TomTomAddressDto? = null
)

@JsonClass(generateAdapter = true)
data class TomTomRouteResponseDto(
    val routes: List<TomTomRouteDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TomTomRouteDto(
    val summary: TomTomRouteSummaryDto,
    val legs: List<TomTomRouteLegDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TomTomRouteSummaryDto(
    val lengthInMeters: Int = 0,
    val travelTimeInSeconds: Int = 0
)

@JsonClass(generateAdapter = true)
data class TomTomRouteLegDto(
    val points: List<TomTomRoutePointDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class TomTomRoutePointDto(
    val latitude: Double,
    val longitude: Double
)

@JsonClass(generateAdapter = true)
data class OsrmRouteResponseDto(
    val routes: List<OsrmRouteDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class OsrmRouteDto(
    val distance: Double = 0.0,
    val duration: Double = 0.0,
    val geometry: OsrmGeometryDto? = null
)

@JsonClass(generateAdapter = true)
data class OsrmGeometryDto(
    val coordinates: List<List<Double>> = emptyList()
)
