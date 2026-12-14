package com.example.domain.model

import kotlinx.serialization.Serializable

/**
 * Categories supported by the CityLens Landmark Explorer.
 */
enum class LandmarkCategory(val displayName: String) {
    ALL("All"),
    HISTORICAL("Historical"),
    RELIGIOUS("Religious"),
    ARCHITECTURE("Architecture"),
    MUSEUMS("Museums"),
    UNESCO("UNESCO Sites"),
    NATURE("Nature"),
    CULTURAL("Cultural")
}

/**
 * Geographic coordinate pair in decimal degrees.
 */
@Serializable
data class LatLngPoint(
    val latitude: Double,
    val longitude: Double
)

/**
 * Notable landmark or cultural attraction within a city.
 */
@Serializable
data class Landmark(
    val id: String,
    val cityId: String,
    val name: String,
    val category: LandmarkCategory,
    val photoUrl: String,
    val description: String,
    val historicalSignificance: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val visitingTips: String,
    val estimatedVisitDuration: String,
    val isSaved: Boolean = false
)

/**
 * Types of nearby places searchable on the CityLens map.
 */
enum class NearbyPlaceType(val displayLabel: String, val tomtomCategory: String, val osmTag: String) {
    ATTRACTIONS("Attractions", "tourist attraction", "tourism=attraction"),
    LANDMARKS("Landmarks", "monument", "historic=monument"),
    HOTELS("Hotels", "hotel", "tourism=hotel"),
    RESTAURANTS("Restaurants", "restaurant", "amenity=restaurant")
}

/**
 * Nearby point of interest returned by TomTom Search or OSM/Nominatim fallback.
 */
@Serializable
data class NearbyPlace(
    val id: String,
    val name: String,
    val type: NearbyPlaceType,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val distanceMeters: Double? = null,
    val categoryLabel: String = ""
)

/**
 * Calculated driving/walking route summary between origin and destination landmark.
 */
@Serializable
data class RoutePreview(
    val origin: LatLngPoint,
    val destination: LatLngPoint,
    val destinationName: String,
    val distanceMeters: Int,
    val travelTimeSeconds: Int,
    val polylinePoints: List<LatLngPoint>,
    val providerName: String
)
