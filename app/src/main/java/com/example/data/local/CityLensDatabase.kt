package com.example.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.data.local.dao.CityDao
import com.example.data.local.dao.CityGuideDao
import com.example.data.local.dao.CityPhotoDao
import com.example.data.local.dao.LandmarkDao
import com.example.data.local.dao.PhraseDao
import com.example.data.local.dao.WeatherDao
import com.example.data.local.entity.CityEntity
import com.example.data.local.entity.CityGuideCacheEntity
import com.example.data.local.entity.CityPhotoEntity
import com.example.data.local.entity.LandmarkEntity
import com.example.data.local.entity.PhraseEntity
import com.example.data.local.entity.WeatherCacheEntity

/**
 * Local Room database persisting offline cities, weather caches, AI guides, photos,
 * landmarks, and travel phrases.
 */
@Database(
    entities = [
        CityEntity::class,
        WeatherCacheEntity::class,
        CityGuideCacheEntity::class,
        CityPhotoEntity::class,
        LandmarkEntity::class,
        PhraseEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class CityLensDatabase : RoomDatabase() {
    abstract fun cityDao(): CityDao
    abstract fun weatherDao(): WeatherDao
    abstract fun cityGuideDao(): CityGuideDao
    abstract fun cityPhotoDao(): CityPhotoDao
    abstract fun landmarkDao(): LandmarkDao
    abstract fun phraseDao(): PhraseDao
}
