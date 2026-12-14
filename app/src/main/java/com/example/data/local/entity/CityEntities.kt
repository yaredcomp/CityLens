package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Persisted city summary for recent cities and quick offline switching.
 */
@Entity(tableName = "cities")
data class CityEntity(
    @PrimaryKey val id: String,
    val name: String,
    val country: String,
    val region: String,
    val latitude: Double,
    val longitude: Double,
    val localLanguageCode: String,
    val localLanguageName: String,
    val isCurrentLocation: Boolean,
    val lastUpdatedEpochMs: Long
)

/**
 * Cached weather forecast serialized as JSON for offline availability.
 */
@Entity(tableName = "weather_cache")
data class WeatherCacheEntity(
    @PrimaryKey val cityId: String,
    val payloadJson: String,
    val fetchedAtEpochMs: Long
)

/**
 * Cached AI-generated cultural guide serialized as JSON.
 */
@Entity(tableName = "city_guides_cache")
data class CityGuideCacheEntity(
    @PrimaryKey val cityId: String,
    val payloadJson: String,
    val generatedAtEpochMs: Long
)

/**
 * Cached city gallery photograph entry.
 */
@Entity(tableName = "city_photos")
data class CityPhotoEntity(
    @PrimaryKey val id: String,
    val cityId: String,
    val imageUrl: String,
    val thumbnailUrl: String,
    val title: String,
    val category: String,
    val sourceName: String,
    val attribution: String,
    val sortOrder: Int
)

/**
 * Cached and user-saved landmark entry.
 */
@Entity(tableName = "landmarks")
data class LandmarkEntity(
    @PrimaryKey val id: String,
    val cityId: String,
    val name: String,
    val category: String,
    val photoUrl: String,
    val description: String,
    val historicalSignificance: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val visitingTips: String,
    val estimatedVisitDuration: String,
    val isSaved: Boolean,
    val sortOrder: Int
)

/**
 * Cached and user-saved local language phrase entry.
 */
@Entity(tableName = "phrases")
data class PhraseEntity(
    @PrimaryKey val id: String,
    val cityId: String,
    val languageCode: String,
    val languageName: String,
    val category: String,
    val englishText: String,
    val localText: String,
    val pronunciation: String,
    val isSaved: Boolean,
    val sortOrder: Int
)
