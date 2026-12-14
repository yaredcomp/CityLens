package com.example.data.service

import com.example.domain.model.CitySummary
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Resolves local language metadata and deterministic identifiers for global cities.
 */
object CityLanguageCatalog {

    private val countryCodeToLanguage = mapOf(
        "ET" to ("am" to "Amharic"),
        "FR" to ("fr" to "French"),
        "IT" to ("it" to "Italian"),
        "JP" to ("ja" to "Japanese"),
        "ES" to ("es" to "Spanish"),
        "MX" to ("es" to "Spanish"),
        "AR" to ("es" to "Spanish"),
        "CO" to ("es" to "Spanish"),
        "DE" to ("de" to "German"),
        "AT" to ("de" to "German"),
        "CH" to ("de" to "German"),
        "BR" to ("pt" to "Portuguese"),
        "PT" to ("pt" to "Portuguese"),
        "EG" to ("ar" to "Arabic"),
        "AE" to ("ar" to "Arabic"),
        "SA" to ("ar" to "Arabic"),
        "MA" to ("ar" to "Arabic"),
        "CN" to ("zh" to "Chinese"),
        "TW" to ("zh" to "Chinese"),
        "KR" to ("ko" to "Korean"),
        "TH" to ("th" to "Thai"),
        "TR" to ("tr" to "Turkish"),
        "IN" to ("hi" to "Hindi"),
        "KE" to ("sw" to "Swahili"),
        "TZ" to ("sw" to "Swahili"),
        "GR" to ("el" to "Greek"),
        "NL" to ("nl" to "Dutch"),
        "SE" to ("sv" to "Swedish"),
        "NO" to ("no" to "Norwegian"),
        "VN" to ("vi" to "Vietnamese"),
        "ID" to ("id" to "Indonesian"),
        "RU" to ("ru" to "Russian"),
        "PL" to ("pl" to "Polish"),
        "US" to ("en" to "English"),
        "GB" to ("en" to "English"),
        "CA" to ("en" to "English"),
        "AU" to ("en" to "English")
    )

    private val countryNameToLanguage = mapOf(
        "ethiopia" to ("am" to "Amharic"),
        "france" to ("fr" to "French"),
        "italy" to ("it" to "Italian"),
        "japan" to ("ja" to "Japanese"),
        "spain" to ("es" to "Spanish"),
        "mexico" to ("es" to "Spanish"),
        "germany" to ("de" to "German"),
        "brazil" to ("pt" to "Portuguese"),
        "portugal" to ("pt" to "Portuguese"),
        "egypt" to ("ar" to "Arabic"),
        "united arab emirates" to ("ar" to "Arabic"),
        "morocco" to ("ar" to "Arabic"),
        "china" to ("zh" to "Chinese"),
        "south korea" to ("ko" to "Korean"),
        "thailand" to ("th" to "Thai"),
        "turkey" to ("tr" to "Turkish"),
        "türkiye" to ("tr" to "Turkish"),
        "india" to ("hi" to "Hindi"),
        "kenya" to ("sw" to "Swahili"),
        "greece" to ("el" to "Greek"),
        "netherlands" to ("nl" to "Dutch"),
        "vietnam" to ("vi" to "Vietnamese")
    )

    fun detectLanguage(cityName: String, country: String): Pair<String, String> {
        val normalizedCity = cityName.trim().lowercase(Locale.ROOT)
        when {
            "addis ababa" in normalizedCity -> return "am" to "Amharic"
            "paris" in normalizedCity -> return "fr" to "French"
            "rome" in normalizedCity || "roma" in normalizedCity -> return "it" to "Italian"
            "tokyo" in normalizedCity -> return "ja" to "Japanese"
            "barcelona" in normalizedCity || "madrid" in normalizedCity -> return "es" to "Spanish"
            "cairo" in normalizedCity || "dubai" in normalizedCity -> return "ar" to "Arabic"
        }

        val normalizedCountry = country.trim()
        countryCodeToLanguage[normalizedCountry.uppercase(Locale.ROOT)]?.let { return it }
        countryNameToLanguage[normalizedCountry.lowercase(Locale.ROOT)]?.let { return it }

        return "en" to "English"
    }

    fun buildCityId(latitude: Double, longitude: Double): String {
        val latKey = (latitude * 100.0).roundToInt() / 100.0
        val lonKey = (longitude * 100.0).roundToInt() / 100.0
        return "${latKey}_${lonKey}"
    }

    val defaultFeaturedCities: List<CitySummary> = listOf(
        CitySummary(
            id = buildCityId(9.0320, 38.7469),
            name = "Addis Ababa",
            country = "Ethiopia",
            region = "East Africa",
            latitude = 9.0320,
            longitude = 38.7469,
            localLanguageCode = "am",
            localLanguageName = "Amharic"
        ),
        CitySummary(
            id = buildCityId(48.8566, 2.3522),
            name = "Paris",
            country = "France",
            region = "Île-de-France",
            latitude = 48.8566,
            longitude = 2.3522,
            localLanguageCode = "fr",
            localLanguageName = "French"
        ),
        CitySummary(
            id = buildCityId(41.9028, 12.4964),
            name = "Rome",
            country = "Italy",
            region = "Lazio",
            latitude = 41.9028,
            longitude = 12.4964,
            localLanguageCode = "it",
            localLanguageName = "Italian"
        ),
        CitySummary(
            id = buildCityId(35.6762, 139.6503),
            name = "Tokyo",
            country = "Japan",
            region = "Kanto",
            latitude = 35.6762,
            longitude = 139.6503,
            localLanguageCode = "ja",
            localLanguageName = "Japanese"
        ),
        CitySummary(
            id = buildCityId(40.7128, -74.0060),
            name = "New York",
            country = "United States",
            region = "New York",
            latitude = 40.7128,
            longitude = -74.0060,
            localLanguageCode = "en",
            localLanguageName = "English"
        )
    )
}
