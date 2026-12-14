package com.example.data.repository

import com.example.data.local.PreferencesManager
import com.example.data.local.dao.CityDao
import com.example.data.mapper.toDomain
import com.example.data.mapper.toEntity
import com.example.data.service.CityLanguageCatalog
import com.example.domain.model.CitySummary
import com.example.domain.model.TemperatureUnit
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserPreferences
import com.example.domain.repository.CitySessionRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Coordinates the active city selection, recent city history in Room,
 * and traveler preferences in DataStore.
 */
@Singleton
class CitySessionRepositoryImpl @Inject constructor(
    private val cityDao: CityDao,
    private val preferencesManager: PreferencesManager
) : CitySessionRepository {

    override val userPreferences: Flow<UserPreferences> = preferencesManager.preferencesFlow

    override val recentCities: Flow<List<CitySummary>> =
        cityDao.observeRecentCities().map { entities ->
            if (entities.isEmpty()) {
                CityLanguageCatalog.defaultFeaturedCities
            } else {
                entities.map { it.toDomain() }
            }
        }

    @OptIn(ExperimentalCoroutinesApi::class)
    override val activeCity: Flow<CitySummary?> = preferencesManager.preferencesFlow
        .flatMapLatest { prefs ->
            val activeId = prefs.activeCityId
            if (activeId.isNullOrBlank()) {
                cityDao.observeRecentCities().map { list ->
                    list.firstOrNull()?.toDomain()
                }
            } else {
                cityDao.observeCity(activeId).flatMapLatest { entity ->
                    if (entity != null) {
                        flowOf(entity.toDomain())
                    } else {
                        cityDao.observeRecentCities().map { list ->
                            list.firstOrNull()?.toDomain()
                        }
                    }
                }
            }
        }

    override suspend fun selectActiveCity(city: CitySummary) {
        if (city.isCurrentLocation) {
            cityDao.clearCurrentLocationFlags()
        }
        val stamped = city.copy(lastUpdatedEpochMs = System.currentTimeMillis())
        cityDao.upsertCity(stamped.toEntity())
        preferencesManager.setActiveCityId(stamped.id)
    }

    override suspend fun setTemperatureUnit(unit: TemperatureUnit) =
        preferencesManager.setTemperatureUnit(unit)

    override suspend fun setThemeMode(mode: ThemeMode) =
        preferencesManager.setThemeMode(mode)

    override suspend fun setDynamicColorEnabled(enabled: Boolean) =
        preferencesManager.setDynamicColorEnabled(enabled)

    override suspend fun getSavedRecentCities(): List<CitySummary> =
        cityDao.getRecentCities().map { it.toDomain() }
}
