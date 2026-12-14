package com.example.data.mapper

import com.example.data.local.entity.CityEntity
import com.example.data.local.entity.CityPhotoEntity
import com.example.data.local.entity.LandmarkEntity
import com.example.data.local.entity.PhraseEntity
import com.example.data.remote.api.NominatimPlaceDto
import com.example.data.remote.api.OpenMeteoAirQualityDto
import com.example.data.remote.api.OpenMeteoForecastDto
import com.example.data.remote.api.OpenWeatherAirPollutionDto
import com.example.data.remote.api.OpenWeatherCurrent25Dto
import com.example.data.remote.api.OpenWeatherForecast25Dto
import com.example.data.remote.api.OpenWeatherGeoDto
import com.example.data.remote.api.OpenWeatherOneCallDto
import com.example.data.remote.api.OsrmRouteDto
import com.example.data.remote.api.PexelsPhotoDto
import com.example.data.remote.api.TomTomRouteDto
import com.example.data.remote.api.TomTomSearchResultDto
import com.example.data.remote.api.UnsplashPhotoDto
import com.example.data.remote.api.WikimediaPageDto
import com.example.data.service.CityLanguageCatalog
import com.example.domain.model.AirQualityInfo
import com.example.domain.model.CityPhoto
import com.example.domain.model.CitySummary
import com.example.domain.model.DailyForecast
import com.example.domain.model.HourlyForecast
import com.example.domain.model.Landmark
import com.example.domain.model.LandmarkCategory
import com.example.domain.model.LatLngPoint
import com.example.domain.model.NearbyPlace
import com.example.domain.model.NearbyPlaceType
import com.example.domain.model.PhraseCategory
import com.example.domain.model.PhraseItem
import com.example.domain.model.RoutePreview
import com.example.domain.model.WeatherAlert
import com.example.domain.model.WeatherForecast
import java.util.Locale
import kotlin.math.roundToInt

fun CityEntity.toDomain(): CitySummary = CitySummary(
    id = id,
    name = name,
    country = country,
    region = region,
    latitude = latitude,
    longitude = longitude,
    localLanguageCode = localLanguageCode,
    localLanguageName = localLanguageName,
    isCurrentLocation = isCurrentLocation,
    lastUpdatedEpochMs = lastUpdatedEpochMs
)

fun CitySummary.toEntity(): CityEntity = CityEntity(
    id = id,
    name = name,
    country = country,
    region = region,
    latitude = latitude,
    longitude = longitude,
    localLanguageCode = localLanguageCode,
    localLanguageName = localLanguageName,
    isCurrentLocation = isCurrentLocation,
    lastUpdatedEpochMs = lastUpdatedEpochMs
)

fun CityPhotoEntity.toDomain(): CityPhoto = CityPhoto(
    id = id,
    cityId = cityId,
    imageUrl = imageUrl,
    thumbnailUrl = thumbnailUrl,
    title = title,
    category = category,
    sourceName = sourceName,
    attribution = attribution
)

fun CityPhoto.toEntity(sortOrder: Int): CityPhotoEntity = CityPhotoEntity(
    id = id,
    cityId = cityId,
    imageUrl = imageUrl,
    thumbnailUrl = thumbnailUrl,
    title = title,
    category = category,
    sourceName = sourceName,
    attribution = attribution,
    sortOrder = sortOrder
)

fun LandmarkEntity.toDomain(): Landmark = Landmark(
    id = id,
    cityId = cityId,
    name = name,
    category = runCatching { LandmarkCategory.valueOf(category) }.getOrDefault(LandmarkCategory.CULTURAL),
    photoUrl = photoUrl,
    description = description,
    historicalSignificance = historicalSignificance,
    address = address,
    latitude = latitude,
    longitude = longitude,
    visitingTips = visitingTips,
    estimatedVisitDuration = estimatedVisitDuration,
    isSaved = isSaved
)

fun Landmark.toEntity(sortOrder: Int): LandmarkEntity = LandmarkEntity(
    id = id,
    cityId = cityId,
    name = name,
    category = category.name,
    photoUrl = photoUrl,
    description = description,
    historicalSignificance = historicalSignificance,
    address = address,
    latitude = latitude,
    longitude = longitude,
    visitingTips = visitingTips,
    estimatedVisitDuration = estimatedVisitDuration,
    isSaved = isSaved,
    sortOrder = sortOrder
)

fun PhraseEntity.toDomain(): PhraseItem = PhraseItem(
    id = id,
    cityId = cityId,
    languageCode = languageCode,
    languageName = languageName,
    category = runCatching { PhraseCategory.valueOf(category) }.getOrDefault(PhraseCategory.GREETINGS),
    englishText = englishText,
    localText = localText,
    pronunciation = pronunciation,
    isSaved = isSaved
)

fun PhraseItem.toEntity(sortOrder: Int): PhraseEntity = PhraseEntity(
    id = id,
    cityId = cityId,
    languageCode = languageCode,
    languageName = languageName,
    category = category.name,
    englishText = englishText,
    localText = localText,
    pronunciation = pronunciation,
    isSaved = isSaved,
    sortOrder = sortOrder
)

fun OpenWeatherGeoDto.toDomainCity(): CitySummary {
    val countryName = if (country.length == 2) {
        Locale.Builder().setRegion(country).build().displayCountry.ifBlank { country }
    } else {
        country
    }
    val (langCode, langName) = CityLanguageCatalog.detectLanguage(name, country.ifBlank { countryName })
    return CitySummary(
        id = CityLanguageCatalog.buildCityId(lat, lon),
        name = name,
        country = countryName,
        region = state.orEmpty(),
        latitude = lat,
        longitude = lon,
        localLanguageCode = langCode,
        localLanguageName = langName
    )
}

fun NominatimPlaceDto.toDomainCity(): CitySummary {
    val latDouble = lat.toDoubleOrNull() ?: 0.0
    val lonDouble = lon.toDoubleOrNull() ?: 0.0
    val resolvedName = address?.city
        ?: address?.town
        ?: address?.village
        ?: name
        ?: displayName.substringBefore(",").trim()
    val countryName = address?.country.orEmpty()
    val countryCode = address?.countryCode.orEmpty()
    val (langCode, langName) = CityLanguageCatalog.detectLanguage(
        resolvedName,
        countryCode.ifBlank { countryName }
    )
    return CitySummary(
        id = CityLanguageCatalog.buildCityId(latDouble, lonDouble),
        name = resolvedName.ifBlank { "Selected Location" },
        country = countryName,
        region = address?.state.orEmpty(),
        latitude = latDouble,
        longitude = lonDouble,
        localLanguageCode = langCode,
        localLanguageName = langName
    )
}

fun OpenWeatherOneCallDto.toDomainWeather(
    city: CitySummary,
    aqiDto: OpenWeatherAirPollutionDto?
): WeatherForecast {
    val currentDesc = current.weather.firstOrNull()
    val aqiItem = aqiDto?.list?.firstOrNull()
    val aqiInfo = aqiItem?.let {
        val label = when (it.main.aqi) {
            1 -> "Good"
            2 -> "Fair"
            3 -> "Moderate"
            4 -> "Poor"
            else -> "Very Poor"
        }
        AirQualityInfo(aqiIndex = it.main.aqi, label = label, pm25 = it.components?.pm25)
    }

    return WeatherForecast(
        cityId = city.id,
        cityName = city.name,
        country = city.country,
        temperatureCelsius = current.temp,
        feelsLikeCelsius = current.feelsLike,
        conditionTitle = currentDesc?.main ?: "Clear",
        conditionDescription = currentDesc?.description?.replaceFirstChar { it.uppercase() } ?: "Clear sky",
        conditionCode = currentDesc?.id ?: 800,
        isDaytime = current.dt in current.sunrise..current.sunset || current.sunrise == 0L,
        humidityPercent = current.humidity,
        windSpeedKmh = current.windSpeed * 3.6,
        windDirectionDegrees = current.windDeg,
        visibilityKm = current.visibility / 1000.0,
        pressureHpa = current.pressure,
        uvIndex = current.uvi,
        airQuality = aqiInfo,
        sunriseEpochSec = current.sunrise,
        sunsetEpochSec = current.sunset,
        timezoneOffsetSeconds = timezoneOffset,
        hourly = hourly.take(24).map { item ->
            val desc = item.weather.firstOrNull()
            HourlyForecast(
                epochSeconds = item.dt,
                temperatureCelsius = item.temp,
                conditionCode = desc?.id ?: 800,
                conditionTitle = desc?.main ?: "Clear",
                rainProbabilityPercent = (item.pop * 100).roundToInt(),
                isDaytime = desc?.icon?.endsWith("d") ?: true
            )
        },
        daily = daily.take(7).map { day ->
            val desc = day.weather.firstOrNull()
            DailyForecast(
                epochSeconds = day.dt,
                minTempCelsius = day.temp.min,
                maxTempCelsius = day.temp.max,
                conditionCode = desc?.id ?: 800,
                conditionTitle = desc?.main ?: "Clear",
                rainProbabilityPercent = (day.pop * 100).roundToInt(),
                windSpeedKmh = day.windSpeed * 3.6
            )
        },
        alerts = alerts.map { alert ->
            WeatherAlert(
                title = alert.event,
                senderName = alert.senderName,
                description = alert.description,
                startEpochSec = alert.start,
                endEpochSec = alert.end
            )
        },
        providerName = "OpenWeather One Call",
        fetchedAtEpochMs = System.currentTimeMillis()
    )
}

fun mapOpenWeather25ToDomain(
    city: CitySummary,
    current: OpenWeatherCurrent25Dto,
    forecast: OpenWeatherForecast25Dto,
    aqiDto: OpenWeatherAirPollutionDto?
): WeatherForecast {
    val desc = current.weather.firstOrNull()
    val aqiItem = aqiDto?.list?.firstOrNull()
    val aqiInfo = aqiItem?.let {
        val label = when (it.main.aqi) {
            1 -> "Good"
            2 -> "Fair"
            3 -> "Moderate"
            4 -> "Poor"
            else -> "Very Poor"
        }
        AirQualityInfo(aqiIndex = it.main.aqi, label = label, pm25 = it.components?.pm25)
    }

    val hourly = forecast.list.take(8).map { item ->
        val d = item.weather.firstOrNull()
        HourlyForecast(
            epochSeconds = item.dt,
            temperatureCelsius = item.main.temp,
            conditionCode = d?.id ?: 800,
            conditionTitle = d?.main ?: "Clear",
            rainProbabilityPercent = (item.pop * 100).roundToInt(),
            isDaytime = d?.icon?.endsWith("d") ?: true
        )
    }

    val daily = forecast.list
        .groupBy { it.dt / 86_400L }
        .values
        .take(7)
        .map { bucket ->
            val rep = bucket[bucket.size / 2]
            val d = rep.weather.firstOrNull()
            DailyForecast(
                epochSeconds = rep.dt,
                minTempCelsius = bucket.minOf { it.main.tempMin },
                maxTempCelsius = bucket.maxOf { it.main.tempMax },
                conditionCode = d?.id ?: 800,
                conditionTitle = d?.main ?: "Clear",
                rainProbabilityPercent = ((bucket.maxOfOrNull { it.pop } ?: 0.0) * 100).roundToInt(),
                windSpeedKmh = (bucket.maxOfOrNull { it.wind.speed } ?: 0.0) * 3.6
            )
        }

    return WeatherForecast(
        cityId = city.id,
        cityName = city.name,
        country = city.country,
        temperatureCelsius = current.main.temp,
        feelsLikeCelsius = current.main.feelsLike,
        conditionTitle = desc?.main ?: "Clear",
        conditionDescription = desc?.description?.replaceFirstChar { it.uppercase() } ?: "Clear sky",
        conditionCode = desc?.id ?: 800,
        isDaytime = current.dt in current.sys.sunrise..current.sys.sunset || current.sys.sunrise == 0L,
        humidityPercent = current.main.humidity,
        windSpeedKmh = current.wind.speed * 3.6,
        windDirectionDegrees = current.wind.deg,
        visibilityKm = current.visibility / 1000.0,
        pressureHpa = current.main.pressure,
        uvIndex = 0.0,
        airQuality = aqiInfo,
        sunriseEpochSec = current.sys.sunrise,
        sunsetEpochSec = current.sys.sunset,
        timezoneOffsetSeconds = current.timezone,
        hourly = hourly,
        daily = daily,
        alerts = emptyList(),
        providerName = "OpenWeather",
        fetchedAtEpochMs = System.currentTimeMillis()
    )
}

fun OpenMeteoForecastDto.toDomainWeather(
    city: CitySummary,
    aqiDto: OpenMeteoAirQualityDto?
): WeatherForecast {
    val cur = current
    val currentCode = cur?.weatherCode ?: 0
    val (title, desc) = wmoCodeToCondition(currentCode)

    val nowEpoch = cur?.time ?: (System.currentTimeMillis() / 1000L)
    val hourlyItems = buildList {
        val h = hourly ?: return@buildList
        val startIdx = h.time.indexOfFirst { it >= nowEpoch - 1800 }.coerceAtLeast(0)
        for (i in startIdx until minOf(h.time.size, startIdx + 24)) {
            val code = h.weatherCode.getOrElse(i) { 0 }
            add(
                HourlyForecast(
                    epochSeconds = h.time[i],
                    temperatureCelsius = h.temperature2m.getOrElse(i) { cur?.temperature2m ?: 20.0 },
                    conditionCode = wmoToOpenWeatherCode(code),
                    conditionTitle = wmoCodeToCondition(code).first,
                    rainProbabilityPercent = h.precipitationProb.getOrNull(i) ?: 0,
                    isDaytime = h.isDay.getOrElse(i) { 1 } == 1
                )
            )
        }
    }

    val dailyItems = buildList {
        val d = daily ?: return@buildList
        for (i in 0 until minOf(7, d.time.size)) {
            val code = d.weatherCode.getOrElse(i) { 0 }
            add(
                DailyForecast(
                    epochSeconds = d.time[i],
                    minTempCelsius = d.tempMin.getOrElse(i) { 12.0 },
                    maxTempCelsius = d.tempMax.getOrElse(i) { 24.0 },
                    conditionCode = wmoToOpenWeatherCode(code),
                    conditionTitle = wmoCodeToCondition(code).first,
                    rainProbabilityPercent = d.popMax.getOrNull(i) ?: 0,
                    windSpeedKmh = d.windMax.getOrElse(i) { 10.0 }
                )
            )
        }
    }

    val aqiValue = aqiDto?.current?.europeanAqi
    val aqiInfo = aqiValue?.let { eu ->
        val (idx, label) = when {
            eu <= 20 -> 1 to "Good"
            eu <= 40 -> 2 to "Fair"
            eu <= 60 -> 3 to "Moderate"
            eu <= 80 -> 4 to "Poor"
            else -> 5 to "Very Poor"
        }
        AirQualityInfo(aqiIndex = idx, label = label, pm25 = aqiDto.current.pm25)
    }

    return WeatherForecast(
        cityId = city.id,
        cityName = city.name,
        country = city.country,
        temperatureCelsius = cur?.temperature2m ?: 20.0,
        feelsLikeCelsius = cur?.apparentTemp ?: cur?.temperature2m ?: 20.0,
        conditionTitle = title,
        conditionDescription = desc,
        conditionCode = wmoToOpenWeatherCode(currentCode),
        isDaytime = (cur?.isDay ?: 1) == 1,
        humidityPercent = cur?.humidity ?: 50,
        windSpeedKmh = cur?.windSpeed ?: 10.0,
        windDirectionDegrees = cur?.windDir ?: 0,
        visibilityKm = (cur?.visibility ?: 10_000.0) / 1000.0,
        pressureHpa = (cur?.pressure ?: 1013.0).roundToInt(),
        uvIndex = daily?.uvMax?.firstOrNull() ?: 5.0,
        airQuality = aqiInfo,
        sunriseEpochSec = daily?.sunrise?.firstOrNull() ?: 0L,
        sunsetEpochSec = daily?.sunset?.firstOrNull() ?: 0L,
        timezoneOffsetSeconds = utcOffsetSeconds,
        hourly = hourlyItems,
        daily = dailyItems,
        alerts = emptyList(),
        providerName = "Open-Meteo (Keyless Fallback)",
        fetchedAtEpochMs = System.currentTimeMillis()
    )
}

fun wmoCodeToCondition(code: Int): Pair<String, String> = when (code) {
    0 -> "Clear" to "Clear sky"
    1, 2 -> "Partly Cloudy" to "Partly cloudy"
    3 -> "Cloudy" to "Overcast clouds"
    45, 48 -> "Fog" to "Mist and fog"
    51, 53, 55, 56, 57 -> "Drizzle" to "Light drizzle"
    61, 63, 65, 66, 67, 80, 81, 82 -> "Rain" to "Rain showers"
    71, 73, 75, 77, 85, 86 -> "Snow" to "Snowfall"
    95, 96, 99 -> "Thunderstorm" to "Thunderstorms"
    else -> "Partly Cloudy" to "Variable skies"
}

fun wmoToOpenWeatherCode(wmo: Int): Int = when (wmo) {
    0 -> 800
    1, 2 -> 802
    3 -> 804
    45, 48 -> 741
    in 51..57 -> 300
    in 61..67, in 80..82 -> 501
    in 71..77, 85, 86 -> 601
    in 95..99 -> 211
    else -> 802
}

fun WikimediaPageDto.toDomainPhoto(cityId: String, category: String): CityPhoto? {
    val info = imageinfo.firstOrNull() ?: return null
    val fullUrl = info.url ?: return null
    val lower = fullUrl.lowercase(Locale.ROOT)
    if (!lower.endsWith(".jpg") && !lower.endsWith(".jpeg") && !lower.endsWith(".png") && !lower.endsWith(".webp")) {
        return null
    }
    val thumb = info.thumburl ?: fullUrl
    val cleanTitle = title.removePrefix("File:").substringBeforeLast(".").replace("_", " ")
    val rawArtist = info.extmetadata?.artist?.value?.replace(Regex("<[^>]*>"), "")?.trim().orEmpty()
    val license = info.extmetadata?.license?.value?.trim().orEmpty()
    val credit = listOf(rawArtist, license).filter { it.isNotBlank() }.joinToString(" • ")
        .ifBlank { "Wikimedia Commons" }
    return CityPhoto(
        id = "${cityId}_wm_$pageid",
        cityId = cityId,
        imageUrl = fullUrl,
        thumbnailUrl = thumb,
        title = cleanTitle,
        category = category,
        sourceName = "Wikimedia Commons",
        attribution = credit
    )
}

fun UnsplashPhotoDto.toDomainPhoto(cityId: String, category: String): CityPhoto = CityPhoto(
    id = "${cityId}_un_$id",
    cityId = cityId,
    imageUrl = urls.regular,
    thumbnailUrl = urls.small,
    title = altDescription?.replaceFirstChar { it.uppercase() } ?: "$category view",
    category = category,
    sourceName = "Unsplash",
    attribution = "Photo by ${user.name} on Unsplash"
)

fun PexelsPhotoDto.toDomainPhoto(cityId: String, category: String): CityPhoto = CityPhoto(
    id = "${cityId}_px_$id",
    cityId = cityId,
    imageUrl = src.large,
    thumbnailUrl = src.medium,
    title = alt?.takeIf { it.isNotBlank() } ?: "$category view",
    category = category,
    sourceName = "Pexels",
    attribution = "Photo by $photographer on Pexels"
)

fun TomTomSearchResultDto.toNearbyPlace(type: NearbyPlaceType): NearbyPlace? {
    val pos = position ?: return null
    val placeName = poi?.name?.takeIf { it.isNotBlank() } ?: return null
    return NearbyPlace(
        id = id.ifBlank { "${pos.lat}_${pos.lon}" },
        name = placeName,
        type = type,
        address = address?.freeformAddress.orEmpty(),
        latitude = pos.lat,
        longitude = pos.lon,
        distanceMeters = dist,
        categoryLabel = poi.categories.firstOrNull().orEmpty()
    )
}

fun TomTomRouteDto.toRoutePreview(
    origin: LatLngPoint,
    destination: LatLngPoint,
    destinationName: String
): RoutePreview {
    val points = legs.flatMap { leg ->
        leg.points.map { LatLngPoint(it.latitude, it.longitude) }
    }.ifEmpty { listOf(origin, destination) }
    return RoutePreview(
        origin = origin,
        destination = destination,
        destinationName = destinationName,
        distanceMeters = summary.lengthInMeters,
        travelTimeSeconds = summary.travelTimeInSeconds,
        polylinePoints = points,
        providerName = "TomTom Routing"
    )
}

fun OsrmRouteDto.toRoutePreview(
    origin: LatLngPoint,
    destination: LatLngPoint,
    destinationName: String
): RoutePreview {
    val points = geometry?.coordinates?.mapNotNull { pair ->
        if (pair.size >= 2) LatLngPoint(pair[1], pair[0]) else null
    }.orEmpty().ifEmpty { listOf(origin, destination) }
    return RoutePreview(
        origin = origin,
        destination = destination,
        destinationName = destinationName,
        distanceMeters = distance.roundToInt(),
        travelTimeSeconds = duration.roundToInt(),
        polylinePoints = points,
        providerName = "OSRM Routing (Keyless Fallback)"
    )
}
