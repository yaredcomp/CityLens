package com.example.domain

import com.example.data.mapper.toDomainCity
import com.example.data.mapper.toDomainPhoto
import com.example.data.mapper.toDomainWeather
import com.example.data.mapper.toRoutePreview
import com.example.data.remote.api.OneCallCurrentDto
import com.example.data.remote.api.OneCallDailyDto
import com.example.data.remote.api.OneCallHourlyDto
import com.example.data.remote.api.OpenMeteoCurrentDto
import com.example.data.remote.api.OpenMeteoDailyDto
import com.example.data.remote.api.OpenMeteoForecastDto
import com.example.data.remote.api.OpenMeteoHourlyDto
import com.example.data.remote.api.OpenWeatherAirPollutionDto
import com.example.data.remote.api.OpenWeatherGeoDto
import com.example.data.remote.api.OpenWeatherOneCallDto
import com.example.data.remote.api.OsrmGeometryDto
import com.example.data.remote.api.OsrmRouteDto
import com.example.data.remote.api.OwAqiItemDto
import com.example.data.remote.api.OwAqiMainDto
import com.example.data.remote.api.OwDailyTempDto
import com.example.data.remote.api.OwWeatherDescDto
import com.example.data.remote.api.TomTomRouteDto
import com.example.data.remote.api.TomTomRouteLegDto
import com.example.data.remote.api.TomTomRoutePointDto
import com.example.data.remote.api.TomTomRouteSummaryDto
import com.example.data.remote.api.WikimediaImageInfoDto
import com.example.data.remote.api.WikimediaPageDto
import com.example.data.service.CityLanguageCatalog
import com.example.domain.model.CitySummary
import com.example.domain.model.LatLngPoint
import com.example.domain.model.PhraseItem
import com.example.domain.model.TemperatureUnit
import com.example.domain.model.ThemeMode
import com.example.domain.model.TranslationResult
import com.example.domain.model.UserPreferences
import com.example.domain.model.WeatherForecast
import com.example.domain.repository.CitySessionRepository
import com.example.domain.repository.WeatherRepository
import com.example.domain.usecase.DetectLocationCityUseCase
import com.example.domain.usecase.SearchCitiesUseCase
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CityLensUnitTests {

    @Test
    fun `language catalog detects expected languages for global cities`() {
        assertEquals("am" to "Amharic", CityLanguageCatalog.detectLanguage("Addis Ababa", "Ethiopia"))
        assertEquals("fr" to "French", CityLanguageCatalog.detectLanguage("Paris", "France"))
        assertEquals("it" to "Italian", CityLanguageCatalog.detectLanguage("Rome", "Italy"))
        assertEquals("ja" to "Japanese", CityLanguageCatalog.detectLanguage("Tokyo", "Japan"))
        assertEquals("es" to "Spanish", CityLanguageCatalog.detectLanguage("Madrid", "ES"))
    }

    @Test
    fun `openweather one call dto maps accurately to WeatherForecast`() {
        val city = CityLanguageCatalog.defaultFeaturedCities.first()
        val dto = OpenWeatherOneCallDto(
            timezoneOffset = 10800,
            current = OneCallCurrentDto(
                dt = 1_700_000_000L,
                sunrise = 1_699_980_000L,
                sunset = 1_700_020_000L,
                temp = 24.0,
                feelsLike = 23.5,
                pressure = 1018,
                humidity = 48,
                uvi = 6.2,
                visibility = 10000,
                windSpeed = 3.0,
                windDeg = 120,
                weather = listOf(OwWeatherDescDto(802, "Clouds", "partly cloudy", "02d"))
            ),
            hourly = listOf(OneCallHourlyDto(1_700_003_600L, 25.0, 0.2, listOf(OwWeatherDescDto()))),
            daily = listOf(OneCallDailyDto(1_700_000_000L, OwDailyTempDto(13.0, 25.0), 4.0, 0.15, listOf(OwWeatherDescDto())))
        )
        val aqi = OpenWeatherAirPollutionDto(list = listOf(OwAqiItemDto(OwAqiMainDto(1))))

        val weather = dto.toDomainWeather(city, aqi)
        assertEquals(24.0, weather.temperatureCelsius, 0.01)
        assertEquals("Good", weather.airQuality?.label)
        assertEquals(20, weather.hourly.first().rainProbabilityPercent)
        assertEquals(15, weather.daily.first().rainProbabilityPercent)
        assertEquals("OpenWeather One Call", weather.providerName)
    }

    @Test
    fun `open-meteo fallback dto maps cleanly to WeatherForecast`() {
        val city = CityLanguageCatalog.defaultFeaturedCities[1]
        val dto = OpenMeteoForecastDto(
            utcOffsetSeconds = 3600,
            current = OpenMeteoCurrentDto(
                time = 1_700_000_000L,
                temperature2m = 18.2,
                humidity = 65,
                apparentTemp = 17.5,
                isDay = 1,
                weatherCode = 2,
                pressure = 1012.0,
                windSpeed = 14.0,
                windDir = 240,
                visibility = 12000.0
            ),
            hourly = OpenMeteoHourlyDto(
                time = listOf(1_700_000_000L, 1_700_003_600L),
                temperature2m = listOf(18.2, 19.0),
                precipitationProb = listOf(10, 20),
                weatherCode = listOf(2, 0),
                isDay = listOf(1, 1)
            ),
            daily = OpenMeteoDailyDto(
                time = listOf(1_700_000_000L),
                weatherCode = listOf(2),
                tempMax = listOf(21.0),
                tempMin = listOf(11.0),
                sunrise = listOf(1_699_980_000L),
                sunset = listOf(1_700_018_000L),
                uvMax = listOf(4.5),
                popMax = listOf(20),
                windMax = listOf(18.0)
            )
        )
        val weather = dto.toDomainWeather(city, null)
        assertEquals("Partly Cloudy", weather.conditionTitle)
        assertEquals(18.2, weather.temperatureCelsius, 0.01)
        assertEquals(1, weather.daily.size)
        assertTrue(weather.providerName.contains("Open-Meteo"))
    }

    @Test
    fun `tomtom and osrm route mappers produce valid RoutePreview`() {
        val origin = LatLngPoint(9.03, 38.74)
        val dest = LatLngPoint(9.04, 38.76)

        val tomtom = TomTomRouteDto(
            summary = TomTomRouteSummaryDto(lengthInMeters = 4200, travelTimeInSeconds = 720),
            legs = listOf(TomTomRouteLegDto(listOf(TomTomRoutePointDto(9.03, 38.74), TomTomRoutePointDto(9.04, 38.76))))
        ).toRoutePreview(origin, dest, "National Museum")
        assertEquals(4200, tomtom.distanceMeters)
        assertEquals("TomTom Routing", tomtom.providerName)

        val osrm = OsrmRouteDto(
            distance = 4500.0,
            duration = 800.0,
            geometry = OsrmGeometryDto(listOf(listOf(38.74, 9.03), listOf(38.76, 9.04)))
        ).toRoutePreview(origin, dest, "National Museum")
        assertEquals(4500, osrm.distanceMeters)
        assertEquals(2, osrm.polylinePoints.size)
    }

    @Test
    fun `wikimedia photo mapper filters out non-image files`() {
        val pdfPage = WikimediaPageDto(
            pageid = 1L,
            title = "File:Guide.pdf",
            imageinfo = listOf(WikimediaImageInfoDto(url = "https://upload.wikimedia.org/guide.pdf"))
        )
        assertNull(pdfPage.toDomainPhoto("city_1", "Historic"))

        val jpgPage = WikimediaPageDto(
            pageid = 2L,
            title = "File:Addis_Ababa_Skyline.jpg",
            imageinfo = listOf(WikimediaImageInfoDto(url = "https://upload.wikimedia.org/addis.jpg", thumburl = "https://upload.wikimedia.org/thumb.jpg"))
        )
        val photo = jpgPage.toDomainPhoto("city_1", "Skyline")
        assertNotNull(photo)
        assertEquals("Addis Ababa Skyline", photo?.title)
    }

    @Test
    fun `search use case skips short queries and detect location selects city`() = runTest {
        val fakeWeatherRepo = FakeWeatherRepo()
        val fakeSessionRepo = FakeSessionRepo()

        val searchUseCase = SearchCitiesUseCase(fakeWeatherRepo)
        assertTrue(searchUseCase("a").getOrThrow().isEmpty())
        assertEquals(1, searchUseCase("Addis").getOrThrow().size)

        val detectUseCase = DetectLocationCityUseCase(fakeWeatherRepo, fakeSessionRepo)
        val detected = detectUseCase().getOrThrow()
        assertTrue(detected.isCurrentLocation)
        assertEquals("Addis Ababa", fakeSessionRepo.selected?.name)
    }

    @Test
    fun `openweather geo dto maps country code to readable name`() {
        val dto = OpenWeatherGeoDto(name = "Addis Ababa", lat = 9.03, lon = 38.74, country = "ET")
        val city = dto.toDomainCity()
        assertEquals("Ethiopia", city.country)
        assertEquals("am", city.localLanguageCode)
    }

    private class FakeSessionRepo : CitySessionRepository {
        var selected: CitySummary? = null
        override val activeCity: Flow<CitySummary?> = MutableStateFlow(null)
        override val recentCities: Flow<List<CitySummary>> = flowOf(emptyList())
        override val userPreferences: Flow<UserPreferences> = flowOf(UserPreferences())
        override suspend fun selectActiveCity(city: CitySummary) { selected = city }
        override suspend fun setTemperatureUnit(unit: TemperatureUnit) = Unit
        override suspend fun setThemeMode(mode: ThemeMode) = Unit
        override suspend fun setDynamicColorEnabled(enabled: Boolean) = Unit
        override suspend fun getSavedRecentCities(): List<CitySummary> = emptyList()
    }

    private class FakeWeatherRepo : WeatherRepository {
        private val sampleCity = CityLanguageCatalog.defaultFeaturedCities.first()
        override suspend fun detectCurrentDeviceLocation(): LatLngPoint = LatLngPoint(9.03, 38.74)
        override suspend fun reverseGeocodeCity(latitude: Double, longitude: Double): Result<CitySummary> =
            Result.success(sampleCity)
        override suspend fun searchCities(query: String): Result<List<CitySummary>> =
            Result.success(listOf(sampleCity))
        override fun observeWeather(cityId: String): Flow<WeatherForecast?> = flowOf(null)
        override suspend fun refreshWeather(city: CitySummary, forceRemote: Boolean): Result<WeatherForecast> =
            Result.failure(UnsupportedOperationException("Not needed in this test"))
    }
}
