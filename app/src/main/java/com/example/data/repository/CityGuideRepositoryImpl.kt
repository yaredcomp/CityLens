package com.example.data.repository

import com.example.data.local.dao.CityGuideDao
import com.example.data.local.entity.CityGuideCacheEntity
import com.example.data.remote.ai.GeminiCityAiService
import com.example.domain.model.CityGuide
import com.example.domain.model.CitySummary
import com.example.domain.model.UiResource
import com.example.domain.repository.CityGuideRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Streams and caches AI-generated city cultural dossiers using Firebase AI Logic and Room.
 */
@Singleton
class CityGuideRepositoryImpl @Inject constructor(
    private val geminiAiService: GeminiCityAiService,
    private val cityGuideDao: CityGuideDao,
    private val json: Json
) : CityGuideRepository {

    override fun observeCityGuide(cityId: String): Flow<CityGuide?> =
        cityGuideDao.observeGuide(cityId).map { entity ->
            entity?.let {
                runCatching {
                    json.decodeFromString<CityGuide>(it.payloadJson).copy(isFromCache = true)
                }.getOrNull()
            }
        }

    override fun loadOrStreamCityGuide(
        city: CitySummary,
        forceRefresh: Boolean
    ): Flow<UiResource<CityGuide>> = flow {
        val cached = cityGuideDao.getGuide(city.id)?.let { entity ->
            runCatching {
                json.decodeFromString<CityGuide>(entity.payloadJson).copy(isFromCache = true)
            }.getOrNull()
        }

        if (!forceRefresh && cached != null) {
            emit(UiResource.Success(cached))
            return@flow
        }

        geminiAiService.streamCityGuide(city).collect { resource ->
            when (resource) {
                is UiResource.Success -> {
                    cityGuideDao.upsertGuide(
                        CityGuideCacheEntity(
                            cityId = city.id,
                            payloadJson = json.encodeToString(resource.data),
                            generatedAtEpochMs = resource.data.generatedAtEpochMs
                        )
                    )
                    emit(resource)
                }
                is UiResource.Error -> {
                    if (cached != null) {
                        emit(UiResource.Success(cached))
                    } else {
                        emit(resource)
                    }
                }
                else -> emit(resource)
            }
        }
    }
}
