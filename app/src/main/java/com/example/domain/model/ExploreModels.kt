package com.example.domain.model

import kotlinx.serialization.Serializable

/**
 * Comprehensive AI-generated cultural, historical, and practical travel guide for a city.
 */
@Serializable
data class CityGuide(
    val cityId: String,
    val cityName: String,
    val country: String,
    val region: String,
    val population: String,
    val introduction: String,
    val shortOverview: String,
    val nameMeaning: CityNameMeaning,
    val history: CityHistory,
    val knownFor: KnownForSummary,
    val travelInsights: TravelInsights,
    val detectedLanguageName: String,
    val detectedLanguageCode: String,
    val generatedAtEpochMs: Long,
    val isFromCache: Boolean = false
)

/**
 * Etymology and linguistic origin of the city's name.
 */
@Serializable
data class CityNameMeaning(
    val meaning: String,
    val originalLanguage: String,
    val originStory: String
)

/**
 * Founding details and historical context for a city.
 */
@Serializable
data class CityHistory(
    val founded: String,
    val founder: String,
    val historicalEvents: List<String>,
    val significance: String
)

/**
 * Highlights defining the city's identity, culture, and appeal.
 */
@Serializable
data class KnownForSummary(
    val culturalImportance: String,
    val cuisine: String,
    val touristAppeal: String,
    val artsAndMusic: String,
    val economyAndTraditions: String
)

/**
 * Practical guidance curated for travelers visiting the city.
 */
@Serializable
data class TravelInsights(
    val bestTimeToVisit: String,
    val mustTryFoods: List<String>,
    val localCustoms: List<String>,
    val culturalEtiquette: String,
    val transportationGuide: String,
    val safetyTips: List<String>,
    val localFestivals: List<String>,
    val hiddenGems: List<String>,
    val thingsToAvoid: List<String>
)

/**
 * Curated city photograph sourced from Wikimedia Commons, Unsplash, or Pexels.
 */
@Serializable
data class CityPhoto(
    val id: String,
    val cityId: String,
    val imageUrl: String,
    val thumbnailUrl: String,
    val title: String,
    val category: String,
    val sourceName: String,
    val attribution: String
)
