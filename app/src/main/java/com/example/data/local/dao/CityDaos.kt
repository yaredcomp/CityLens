package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.example.data.local.entity.CityEntity
import com.example.data.local.entity.CityGuideCacheEntity
import com.example.data.local.entity.CityPhotoEntity
import com.example.data.local.entity.LandmarkEntity
import com.example.data.local.entity.PhraseEntity
import com.example.data.local.entity.WeatherCacheEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CityDao {
    @Query("SELECT * FROM cities ORDER BY lastUpdatedEpochMs DESC LIMIT 15")
    fun observeRecentCities(): Flow<List<CityEntity>>

    @Query("SELECT * FROM cities ORDER BY lastUpdatedEpochMs DESC LIMIT 15")
    suspend fun getRecentCities(): List<CityEntity>

    @Query("SELECT * FROM cities WHERE id = :cityId LIMIT 1")
    fun observeCity(cityId: String): Flow<CityEntity?>

    @Query("SELECT * FROM cities WHERE id = :cityId LIMIT 1")
    suspend fun getCity(cityId: String): CityEntity?

    @Query("UPDATE cities SET isCurrentLocation = 0")
    suspend fun clearCurrentLocationFlags()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCity(city: CityEntity)
}

@Dao
interface WeatherDao {
    @Query("SELECT * FROM weather_cache WHERE cityId = :cityId LIMIT 1")
    fun observeWeather(cityId: String): Flow<WeatherCacheEntity?>

    @Query("SELECT * FROM weather_cache WHERE cityId = :cityId LIMIT 1")
    suspend fun getWeather(cityId: String): WeatherCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWeather(cache: WeatherCacheEntity)
}

@Dao
interface CityGuideDao {
    @Query("SELECT * FROM city_guides_cache WHERE cityId = :cityId LIMIT 1")
    fun observeGuide(cityId: String): Flow<CityGuideCacheEntity?>

    @Query("SELECT * FROM city_guides_cache WHERE cityId = :cityId LIMIT 1")
    suspend fun getGuide(cityId: String): CityGuideCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertGuide(cache: CityGuideCacheEntity)
}

@Dao
interface CityPhotoDao {
    @Query("SELECT * FROM city_photos WHERE cityId = :cityId ORDER BY sortOrder ASC")
    fun observePhotos(cityId: String): Flow<List<CityPhotoEntity>>

    @Query("SELECT * FROM city_photos WHERE cityId = :cityId ORDER BY sortOrder ASC")
    suspend fun getPhotos(cityId: String): List<CityPhotoEntity>

    @Query("DELETE FROM city_photos WHERE cityId = :cityId")
    suspend fun deletePhotosForCity(cityId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhotos(photos: List<CityPhotoEntity>)
}

@Dao
interface LandmarkDao {
    @Query("SELECT * FROM landmarks WHERE cityId = :cityId ORDER BY sortOrder ASC")
    fun observeLandmarks(cityId: String): Flow<List<LandmarkEntity>>

    @Query("SELECT * FROM landmarks WHERE cityId = :cityId ORDER BY sortOrder ASC")
    suspend fun getLandmarks(cityId: String): List<LandmarkEntity>

    @Query("SELECT * FROM landmarks WHERE isSaved = 1 ORDER BY name ASC")
    fun observeSavedLandmarks(): Flow<List<LandmarkEntity>>

    @Query("SELECT id FROM landmarks WHERE cityId = :cityId AND isSaved = 1")
    suspend fun getSavedLandmarkIds(cityId: String): List<String>

    @Query("UPDATE landmarks SET isSaved = :saved WHERE id = :landmarkId")
    suspend fun setSaved(landmarkId: String, saved: Boolean)

    @Query("DELETE FROM landmarks WHERE cityId = :cityId AND isSaved = 0")
    suspend fun deleteUnsavedForCity(cityId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLandmarks(landmarks: List<LandmarkEntity>)
}

@Dao
interface PhraseDao {
    @Query("SELECT * FROM phrases WHERE cityId = :cityId ORDER BY sortOrder ASC")
    fun observePhrases(cityId: String): Flow<List<PhraseEntity>>

    @Query("SELECT * FROM phrases WHERE cityId = :cityId ORDER BY sortOrder ASC")
    suspend fun getPhrases(cityId: String): List<PhraseEntity>

    @Query("SELECT * FROM phrases WHERE isSaved = 1 ORDER BY englishText ASC")
    fun observeSavedPhrases(): Flow<List<PhraseEntity>>

    @Query("SELECT id FROM phrases WHERE cityId = :cityId AND isSaved = 1")
    suspend fun getSavedPhraseIds(cityId: String): List<String>

    @Query("UPDATE phrases SET isSaved = :saved WHERE id = :phraseId")
    suspend fun setSaved(phraseId: String, saved: Boolean)

    @Query("DELETE FROM phrases WHERE cityId = :cityId AND isSaved = 0")
    suspend fun deleteUnsavedForCity(cityId: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPhrases(phrases: List<PhraseEntity>)
}
