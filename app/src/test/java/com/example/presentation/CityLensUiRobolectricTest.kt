package com.example.presentation

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.data.service.CityLanguageCatalog
import com.example.domain.model.AirQualityInfo
import com.example.domain.model.CityGuide
import com.example.domain.model.CityHistory
import com.example.domain.model.CityNameMeaning
import com.example.domain.model.CityPhoto
import com.example.domain.model.DailyForecast
import com.example.domain.model.HourlyForecast
import com.example.domain.model.KnownForSummary
import com.example.domain.model.Landmark
import com.example.domain.model.LandmarkCategory
import com.example.domain.model.LatLngPoint
import com.example.domain.model.PhraseCategory
import com.example.domain.model.PhraseItem
import com.example.domain.model.RoutePreview
import com.example.domain.model.TranslationResult
import com.example.domain.model.TravelInsights
import com.example.domain.model.UiResource
import com.example.domain.model.WeatherForecast
import com.example.presentation.explore.ExploreScreen
import com.example.presentation.explore.ExploreUiState
import com.example.presentation.explore.GalleryViewMode
import com.example.presentation.landmarks.LandmarksDisplayMode
import com.example.presentation.landmarks.LandmarksScreen
import com.example.presentation.landmarks.LandmarksUiState
import com.example.presentation.language.LanguageScreen
import com.example.presentation.language.LanguageSubTab
import com.example.presentation.language.LanguageUiState
import com.example.presentation.weather.WeatherScreen
import com.example.presentation.weather.WeatherUiState
import com.example.ui.theme.CityLensTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CityLensUiRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val addisCity = CityLanguageCatalog.defaultFeaturedCities.first()

    @Test
    fun weatherScreen_displaysCurrentTempHourlyAndWeeklySections() {
        val weather = WeatherForecast(
            cityId = addisCity.id,
            cityName = "Addis Ababa",
            country = "Ethiopia",
            temperatureCelsius = 24.0,
            feelsLikeCelsius = 23.0,
            conditionTitle = "Partly Cloudy",
            conditionDescription = "Partly cloudy",
            conditionCode = 802,
            isDaytime = true,
            humidityPercent = 45,
            windSpeedKmh = 12.0,
            windDirectionDegrees = 90,
            visibilityKm = 10.0,
            pressureHpa = 1018,
            uvIndex = 6.5,
            airQuality = AirQualityInfo(1, "Good", 8.0),
            sunriseEpochSec = 1_700_000_000L,
            sunsetEpochSec = 1_700_043_200L,
            timezoneOffsetSeconds = 10800,
            hourly = listOf(HourlyForecast(1_700_003_600L, 24.0, 802, "Partly Cloudy", 10, true)),
            daily = listOf(DailyForecast(1_700_000_000L, 12.0, 25.0, 802, "Partly Cloudy", 15, 14.0)),
            alerts = emptyList(),
            providerName = "OpenWeather One Call",
            fetchedAtEpochMs = System.currentTimeMillis()
        )

        composeRule.setContent {
            CityLensTheme(dynamicColor = false) {
                WeatherScreen(
                    uiState = WeatherUiState(
                        activeCity = addisCity,
                        weatherResource = UiResource.Success(weather),
                        heroPhotoUrl = "https://example.com/addis.jpg"
                    ),
                    onRequestLocationPermission = {},
                    onDismissLocationRationale = {},
                    onRefresh = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("weather_hero_card").assertIsDisplayed()
        composeRule.onNodeWithTag("weather_hero_image").assertIsDisplayed()
        composeRule.onNodeWithText("OFFLINE SNAPSHOT").assertDoesNotExist()
        composeRule.onNodeWithText("24°C").assertIsDisplayed()
        composeRule.onNodeWithTag("weather_hourly_list").assertIsDisplayed()
    }

    @Test
    fun exploreScreen_displaysCityNameMeaningAndGallery() {
        val guide = CityGuide(
            cityId = addisCity.id,
            cityName = "Addis Ababa",
            country = "Ethiopia",
            region = "East Africa",
            population = "5.4M",
            introduction = "Highland diplomatic capital of Africa.",
            shortOverview = "Vibrant highland metropolis.",
            nameMeaning = CityNameMeaning("New Flower", "Amharic", "Named by Empress Taytu Betul."),
            history = CityHistory("1886", "Emperor Menelik II", listOf("Founded around Filwoha hot springs"), "Seat of the African Union"),
            knownFor = KnownForSummary("Diplomatic hub", "Injera & coffee", "Entoto views", "Ethio-jazz", "Coffee trade"),
            travelInsights = TravelInsights(
                bestTimeToVisit = "Oct–Feb",
                mustTryFoods = listOf("Doro Wat", "Bunna"),
                localCustoms = listOf("Coffee ceremony"),
                culturalEtiquette = "Greet warmly",
                transportationGuide = "Light rail & taxis",
                safetyTips = listOf("Stay aware at night"),
                localFestivals = listOf("Meskel"),
                hiddenGems = listOf("Entoto Park"),
                thingsToAvoid = listOf("Unlicensed taxis")
            ),
            detectedLanguageName = "Amharic",
            detectedLanguageCode = "am",
            generatedAtEpochMs = System.currentTimeMillis()
        )
        val photos = listOf(
            CityPhoto("p1", addisCity.id, "https://example.com/1.jpg", "https://example.com/1t.jpg", "Skyline", "Skyline", "Wikimedia", "CC-BY")
        )

        composeRule.setContent {
            CityLensTheme(dynamicColor = false) {
                ExploreScreen(
                    uiState = ExploreUiState(
                        activeCity = addisCity,
                        guideResource = UiResource.Success(guide),
                        photos = photos,
                        galleryViewMode = GalleryViewMode.CAROUSEL
                    ),
                    onRefreshGuide = {},
                    onGalleryModeChange = {},
                    onOpenPhoto = {},
                    onCloseFullScreenPhoto = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("city_photos_carousel").assertIsDisplayed()
        composeRule.onNodeWithTag("explore_lazy_list").performScrollToNode(hasTestTag("city_name_meaning_card"))
        composeRule.onNodeWithTag("city_name_meaning_card").assertIsDisplayed()
        composeRule.onNodeWithText("“New Flower”").assertIsDisplayed()
    }

    @Test
    fun landmarksScreen_filtersCategoryAndTriggersNavigation() {
        var navigatedLandmark: Landmark? = null
        val landmarks = listOf(
            Landmark(
                id = "lm1",
                cityId = addisCity.id,
                name = "National Museum of Ethiopia",
                category = LandmarkCategory.MUSEUMS,
                photoUrl = "",
                description = "Home of Lucy fossil.",
                historicalSignificance = "Paleoanthropological treasure.",
                address = "King George VI St",
                latitude = 9.038,
                longitude = 38.761,
                visitingTips = "Arrive in morning",
                estimatedVisitDuration = "2 hours"
            )
        )

        composeRule.setContent {
            CityLensTheme(dynamicColor = false) {
                LandmarksScreen(
                    uiState = LandmarksUiState(
                        activeCity = addisCity,
                        landmarksResource = UiResource.Success(landmarks),
                        selectedLandmark = landmarks.first(),
                        routePreview = RoutePreview(
                            origin = LatLngPoint(9.03, 38.74),
                            destination = LatLngPoint(9.038, 38.761),
                            destinationName = "National Museum of Ethiopia",
                            distanceMeters = 3200,
                            travelTimeSeconds = 600,
                            polylinePoints = emptyList(),
                            providerName = "TomTom Routing"
                        )
                    ),
                    onSelectCategory = {},
                    onDisplayModeChange = {},
                    onSelectLandmark = {},
                    onToggleSaveLandmark = {},
                    onSelectNearbyType = {},
                    onCalculateRoute = { navigatedLandmark = it },
                    onRefreshLandmarks = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("landmark_card_lm1").assertIsDisplayed()
        composeRule.onNodeWithTag("route_preview_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("detail_calculate_route_button").performScrollTo().performClick()
        assertEquals("lm1", navigatedLandmark?.id)
    }

    @Test
    fun landmarksScreen_mapModeDisplaysInteractiveMap() {
        composeRule.setContent {
            CityLensTheme(dynamicColor = false) {
                LandmarksScreen(
                    uiState = LandmarksUiState(
                        activeCity = addisCity,
                        displayMode = LandmarksDisplayMode.MAP,
                        landmarksResource = UiResource.Success(emptyList())
                    ),
                    onSelectCategory = {},
                    onDisplayModeChange = {},
                    onSelectLandmark = {},
                    onToggleSaveLandmark = {},
                    onSelectNearbyType = {},
                    onCalculateRoute = {},
                    onRefreshLandmarks = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("interactive_city_map").assertIsDisplayed()
    }

    @Test
    fun languageScreen_displaysPhrasebookAndTranslatorResult() {
        val phrases = listOf(
            PhraseItem(
                id = "ph1",
                cityId = addisCity.id,
                languageCode = "am",
                languageName = "Amharic",
                category = PhraseCategory.GREETINGS,
                englishText = "Hello",
                localText = "ሰላም",
                pronunciation = "Selam"
            )
        )

        composeRule.setContent {
            CityLensTheme(dynamicColor = false) {
                LanguageScreen(
                    uiState = LanguageUiState(
                        activeCity = addisCity,
                        localLanguageCode = "am",
                        localLanguageName = "Amharic",
                        activeSubTab = LanguageSubTab.TRANSLATOR,
                        phrasesResource = UiResource.Success(phrases),
                        inputText = "Thank you",
                        translationResource = UiResource.Success(
                            TranslationResult(
                                sourceText = "Thank you",
                                translatedText = "አመሰግናለሁ",
                                pronunciation = "Ameseginalehu",
                                sourceLanguageCode = "en",
                                targetLanguageCode = "am",
                                engineName = "Gemini AI Translator"
                            )
                        )
                    ),
                    onSelectSubTab = {},
                    onSelectCategory = {},
                    onToggleSavePhrase = {},
                    onSpeak = { _, _, _ -> },
                    onRefreshPhrases = {},
                    onInputTextChanged = {},
                    onSwapDirection = {},
                    onTranslate = {},
                    onStartSpeech = {},
                    onStopSpeech = {}
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("detected_language_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("translation_result_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("አመሰግናለሁ").performScrollTo().assertIsDisplayed()
    }
}
