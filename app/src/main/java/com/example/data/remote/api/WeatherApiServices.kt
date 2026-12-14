package com.example.data.remote.api

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import retrofit2.http.GET
import retrofit2.http.Header
import retrofit2.http.Query

/**
 * OpenWeather Geocoding, One Call 3.0, Forecast 2.5, and Air Pollution APIs.
 */
interface OpenWeatherApi {

    @GET("geo/1.0/direct")
    suspend fun searchCities(
        @Query("q") query: String,
        @Query("limit") limit: Int = 8,
        @Query("appid") apiKey: String
    ): List<OpenWeatherGeoDto>

    @GET("geo/1.0/reverse")
    suspend fun reverseGeocode(
        @Query("lat") lat: Double,
        @Query("lon") lon: Double,
        @Query("limit") limit: Int = 1,
        @Query("appid") apiKey: String
    ): List<OpenWeatherGeoDto>

    @GET("data/3.0/onecall")
    suspend fun getOneCall(
        @Query("lat") lat: Double,
        @Query("lon") lon: Double,
        @Query("units") units: String = "metric",
        @Query("exclude") exclude: String = "minutely",
        @Query("appid") apiKey: String
    ): OpenWeatherOneCallDto

    @GET("data/2.5/weather")
    suspend fun getCurrentWeatherFallback(
        @Query("lat") lat: Double,
        @Query("lon") lon: Double,
        @Query("units") units: String = "metric",
        @Query("appid") apiKey: String
    ): OpenWeatherCurrent25Dto

    @GET("data/2.5/forecast")
    suspend fun getForecastFallback(
        @Query("lat") lat: Double,
        @Query("lon") lon: Double,
        @Query("units") units: String = "metric",
        @Query("appid") apiKey: String
    ): OpenWeatherForecast25Dto

    @GET("data/2.5/air_pollution")
    suspend fun getAirPollution(
        @Query("lat") lat: Double,
        @Query("lon") lon: Double,
        @Query("appid") apiKey: String
    ): OpenWeatherAirPollutionDto
}

/**
 * Keyless Open-Meteo Forecast API used when OPENWEATHER_API_KEY is not yet configured.
 */
interface OpenMeteoApi {
    @GET("v1/forecast")
    suspend fun getForecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,surface_pressure,wind_speed_10m,wind_direction_10m,visibility",
        @Query("hourly") hourly: String = "temperature_2m,precipitation_probability,weather_code,is_day",
        @Query("daily") daily: String = "weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,uv_index_max,precipitation_probability_max,wind_speed_10m_max",
        @Query("timezone") timezone: String = "auto",
        @Query("timeformat") timeformat: String = "unixtime",
        @Query("forecast_days") forecastDays: Int = 7
    ): OpenMeteoForecastDto
}

/**
 * Keyless Open-Meteo Air Quality API fallback.
 */
interface OpenMeteoAirQualityApi {
    @GET("v1/air-quality")
    suspend fun getAirQuality(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "european_aqi,pm2_5"
    ): OpenMeteoAirQualityDto
}

/**
 * Keyless OpenStreetMap Nominatim Geocoding fallback.
 */
interface NominatimApi {
    @GET("search")
    suspend fun searchCities(
        @Query("q") query: String,
        @Query("format") format: String = "jsonv2",
        @Query("addressdetails") addressDetails: Int = 1,
        @Query("limit") limit: Int = 8,
        @Header("User-Agent") userAgent: String = "CityLensAndroid/1.0"
    ): List<NominatimPlaceDto>

    @GET("reverse")
    suspend fun reverseGeocode(
        @Query("lat") lat: Double,
        @Query("lon") lon: Double,
        @Query("format") format: String = "jsonv2",
        @Query("addressdetails") addressDetails: Int = 1,
        @Header("User-Agent") userAgent: String = "CityLensAndroid/1.0"
    ): NominatimPlaceDto
}

@JsonClass(generateAdapter = true)
data class OpenWeatherGeoDto(
    val name: String,
    val lat: Double,
    val lon: Double,
    val country: String = "",
    val state: String? = null
)

@JsonClass(generateAdapter = true)
data class OpenWeatherOneCallDto(
    @Json(name = "timezone_offset") val timezoneOffset: Int = 0,
    val current: OneCallCurrentDto,
    val hourly: List<OneCallHourlyDto> = emptyList(),
    val daily: List<OneCallDailyDto> = emptyList(),
    val alerts: List<OneCallAlertDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class OneCallCurrentDto(
    val dt: Long,
    val sunrise: Long = 0L,
    val sunset: Long = 0L,
    val temp: Double,
    @Json(name = "feels_like") val feelsLike: Double,
    val pressure: Int = 1013,
    val humidity: Int = 50,
    val uvi: Double = 0.0,
    val visibility: Int = 10000,
    @Json(name = "wind_speed") val windSpeed: Double = 0.0,
    @Json(name = "wind_deg") val windDeg: Int = 0,
    val weather: List<OwWeatherDescDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class OneCallHourlyDto(
    val dt: Long,
    val temp: Double,
    val pop: Double = 0.0,
    val weather: List<OwWeatherDescDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class OneCallDailyDto(
    val dt: Long,
    val temp: OwDailyTempDto,
    @Json(name = "wind_speed") val windSpeed: Double = 0.0,
    val pop: Double = 0.0,
    val weather: List<OwWeatherDescDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class OwDailyTempDto(
    val min: Double,
    val max: Double
)

@JsonClass(generateAdapter = true)
data class OneCallAlertDto(
    @Json(name = "sender_name") val senderName: String = "",
    val event: String = "",
    val start: Long = 0L,
    val end: Long = 0L,
    val description: String = ""
)

@JsonClass(generateAdapter = true)
data class OwWeatherDescDto(
    val id: Int = 800,
    val main: String = "Clear",
    val description: String = "clear sky",
    val icon: String = "01d"
)

@JsonClass(generateAdapter = true)
data class OpenWeatherCurrent25Dto(
    val weather: List<OwWeatherDescDto> = emptyList(),
    val main: OwMain25Dto,
    val visibility: Int = 10000,
    val wind: OwWind25Dto = OwWind25Dto(),
    val sys: OwSys25Dto = OwSys25Dto(),
    val timezone: Int = 0,
    val dt: Long = 0L
)

@JsonClass(generateAdapter = true)
data class OwMain25Dto(
    val temp: Double,
    @Json(name = "feels_like") val feelsLike: Double,
    @Json(name = "temp_min") val tempMin: Double = temp,
    @Json(name = "temp_max") val tempMax: Double = temp,
    val pressure: Int = 1013,
    val humidity: Int = 50
)

@JsonClass(generateAdapter = true)
data class OwWind25Dto(
    val speed: Double = 0.0,
    val deg: Int = 0
)

@JsonClass(generateAdapter = true)
data class OwSys25Dto(
    val sunrise: Long = 0L,
    val sunset: Long = 0L
)

@JsonClass(generateAdapter = true)
data class OpenWeatherForecast25Dto(
    val list: List<OwForecast25ItemDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class OwForecast25ItemDto(
    val dt: Long,
    val main: OwMain25Dto,
    val weather: List<OwWeatherDescDto> = emptyList(),
    val wind: OwWind25Dto = OwWind25Dto(),
    val pop: Double = 0.0
)

@JsonClass(generateAdapter = true)
data class OpenWeatherAirPollutionDto(
    val list: List<OwAqiItemDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class OwAqiItemDto(
    val main: OwAqiMainDto,
    val components: OwAqiComponentsDto? = null
)

@JsonClass(generateAdapter = true)
data class OwAqiMainDto(val aqi: Int = 1)

@JsonClass(generateAdapter = true)
data class OwAqiComponentsDto(@Json(name = "pm2_5") val pm25: Double? = null)

@JsonClass(generateAdapter = true)
data class OpenMeteoForecastDto(
    @Json(name = "utc_offset_seconds") val utcOffsetSeconds: Int = 0,
    val current: OpenMeteoCurrentDto? = null,
    val hourly: OpenMeteoHourlyDto? = null,
    val daily: OpenMeteoDailyDto? = null
)

@JsonClass(generateAdapter = true)
data class OpenMeteoCurrentDto(
    val time: Long = 0L,
    @Json(name = "temperature_2m") val temperature2m: Double = 0.0,
    @Json(name = "relative_humidity_2m") val humidity: Int = 50,
    @Json(name = "apparent_temperature") val apparentTemp: Double = 0.0,
    @Json(name = "is_day") val isDay: Int = 1,
    @Json(name = "weather_code") val weatherCode: Int = 0,
    @Json(name = "surface_pressure") val pressure: Double = 1013.0,
    @Json(name = "wind_speed_10m") val windSpeed: Double = 0.0,
    @Json(name = "wind_direction_10m") val windDir: Int = 0,
    val visibility: Double = 10000.0
)

@JsonClass(generateAdapter = true)
data class OpenMeteoHourlyDto(
    val time: List<Long> = emptyList(),
    @Json(name = "temperature_2m") val temperature2m: List<Double> = emptyList(),
    @Json(name = "precipitation_probability") val precipitationProb: List<Int?> = emptyList(),
    @Json(name = "weather_code") val weatherCode: List<Int> = emptyList(),
    @Json(name = "is_day") val isDay: List<Int> = emptyList()
)

@JsonClass(generateAdapter = true)
data class OpenMeteoDailyDto(
    val time: List<Long> = emptyList(),
    @Json(name = "weather_code") val weatherCode: List<Int> = emptyList(),
    @Json(name = "temperature_2m_max") val tempMax: List<Double> = emptyList(),
    @Json(name = "temperature_2m_min") val tempMin: List<Double> = emptyList(),
    val sunrise: List<Long> = emptyList(),
    val sunset: List<Long> = emptyList(),
    @Json(name = "uv_index_max") val uvMax: List<Double?> = emptyList(),
    @Json(name = "precipitation_probability_max") val popMax: List<Int?> = emptyList(),
    @Json(name = "wind_speed_10m_max") val windMax: List<Double> = emptyList()
)

@JsonClass(generateAdapter = true)
data class OpenMeteoAirQualityDto(
    val current: OpenMeteoAqiCurrentDto? = null
)

@JsonClass(generateAdapter = true)
data class OpenMeteoAqiCurrentDto(
    @Json(name = "european_aqi") val europeanAqi: Int? = null,
    @Json(name = "pm2_5") val pm25: Double? = null
)

@JsonClass(generateAdapter = true)
data class NominatimPlaceDto(
    @Json(name = "place_id") val placeId: Long = 0L,
    val lat: String = "0.0",
    val lon: String = "0.0",
    @Json(name = "display_name") val displayName: String = "",
    val name: String? = null,
    val address: NominatimAddressDto? = null
)

@JsonClass(generateAdapter = true)
data class NominatimAddressDto(
    val city: String? = null,
    val town: String? = null,
    val village: String? = null,
    val state: String? = null,
    val country: String? = null,
    @Json(name = "country_code") val countryCode: String? = null
)
