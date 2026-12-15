package com.example.di

import android.content.Context
import androidx.room.Room
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.BuildConfig
import com.example.data.local.CityLensDatabase
import com.example.data.local.dao.CityDao
import com.example.data.local.dao.CityGuideDao
import com.example.data.local.dao.CityPhotoDao
import com.example.data.local.dao.LandmarkDao
import com.example.data.local.dao.PhraseDao
import com.example.data.local.dao.WeatherDao
import com.example.data.remote.api.NominatimApi
import com.example.data.remote.api.NominatimPoiApi
import com.example.data.remote.api.OpenMeteoAirQualityApi
import com.example.data.remote.api.OpenMeteoApi
import com.example.data.remote.api.OpenWeatherApi
import com.example.data.remote.api.OsrmApi
import com.example.data.remote.api.PexelsApi
import com.example.data.remote.api.TomTomApi
import com.example.data.remote.api.UnsplashApi
import com.example.data.remote.api.WikimediaCommonsApi
import com.example.data.repository.CityGuideRepositoryImpl
import com.example.data.repository.CitySessionRepositoryImpl
import com.example.data.repository.ImageGalleryRepositoryImpl
import com.example.data.repository.LandmarkMapRepositoryImpl
import com.example.data.repository.LanguageRepositoryImpl
import com.example.data.repository.WeatherRepositoryImpl
import com.example.domain.repository.CityGuideRepository
import com.example.domain.repository.CitySessionRepository
import com.example.domain.repository.ImageGalleryRepository
import com.example.domain.repository.LandmarkMapRepository
import com.example.domain.repository.LanguageRepository
import com.example.domain.repository.WeatherRepository
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import kotlinx.serialization.json.Json
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): CityLensDatabase =
        Room.databaseBuilder(context, CityLensDatabase::class.java, "citylens.db")
            .fallbackToDestructiveMigration(dropAllTables = true)
            .build()

    @Provides fun provideCityDao(db: CityLensDatabase): CityDao = db.cityDao()
    @Provides fun provideWeatherDao(db: CityLensDatabase): WeatherDao = db.weatherDao()
    @Provides fun provideCityGuideDao(db: CityLensDatabase): CityGuideDao = db.cityGuideDao()
    @Provides fun provideCityPhotoDao(db: CityLensDatabase): CityPhotoDao = db.cityPhotoDao()
    @Provides fun provideLandmarkDao(db: CityLensDatabase): LandmarkDao = db.landmarkDao()
    @Provides fun providePhraseDao(db: CityLensDatabase): PhraseDao = db.phraseDao()
}

@Module
@InstallIn(SingletonComponent::class)
object NetworkModule {

    @Provides
    @Singleton
    fun provideJson(): Json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    @Provides
    @Singleton
    fun provideMoshi(): Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    @Provides
    @Singleton
    fun provideOkHttpClient(): OkHttpClient {
        val logging = HttpLoggingInterceptor().apply {
            level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
        }
        return OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val original = chain.request()
                val request = if (original.header("User-Agent") == null) {
                    original.newBuilder()
                        .header("User-Agent", "CityLensAndroid/1.0 (https://citylens.app)")
                        .build()
                } else {
                    original
                }
                chain.proceed(request)
            }
            .addInterceptor(logging)
            .build()
    }

    @Provides
    @Singleton
    fun provideCoilImageLoader(
        @ApplicationContext context: Context,
        okHttpClient: OkHttpClient
    ): ImageLoader = ImageLoader.Builder(context)
        .okHttpClient(okHttpClient)
        .memoryCache {
            MemoryCache.Builder(context)
                // Bounded to 15% of app heap for smooth performance on 2GB RAM Android 8 devices
                .maxSizePercent(0.15)
                .build()
        }
        .diskCache {
            DiskCache.Builder()
                .directory(context.cacheDir.resolve("citylens_image_cache"))
                .maxSizeBytes(50L * 1024L * 1024L)
                .build()
        }
        .crossfade(true)
        .build()

    private fun buildRetrofit(baseUrl: String, client: OkHttpClient, moshi: Moshi): Retrofit =
        Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()

    @Provides @Singleton
    fun provideOpenWeatherApi(client: OkHttpClient, moshi: Moshi): OpenWeatherApi =
        buildRetrofit("https://api.openweathermap.org/", client, moshi).create(OpenWeatherApi::class.java)

    @Provides @Singleton
    fun provideOpenMeteoApi(client: OkHttpClient, moshi: Moshi): OpenMeteoApi =
        buildRetrofit("https://api.open-meteo.com/", client, moshi).create(OpenMeteoApi::class.java)

    @Provides @Singleton
    fun provideOpenMeteoAirQualityApi(client: OkHttpClient, moshi: Moshi): OpenMeteoAirQualityApi =
        buildRetrofit("https://air-quality-api.open-meteo.com/", client, moshi).create(OpenMeteoAirQualityApi::class.java)

    @Provides @Singleton
    fun provideNominatimApi(client: OkHttpClient, moshi: Moshi): NominatimApi =
        buildRetrofit("https://nominatim.openstreetmap.org/", client, moshi).create(NominatimApi::class.java)

    @Provides @Singleton
    fun provideNominatimPoiApi(client: OkHttpClient, moshi: Moshi): NominatimPoiApi =
        buildRetrofit("https://nominatim.openstreetmap.org/", client, moshi).create(NominatimPoiApi::class.java)

    @Provides @Singleton
    fun provideTomTomApi(client: OkHttpClient, moshi: Moshi): TomTomApi =
        buildRetrofit("https://api.tomtom.com/", client, moshi).create(TomTomApi::class.java)

    @Provides @Singleton
    fun provideOsrmApi(client: OkHttpClient, moshi: Moshi): OsrmApi =
        buildRetrofit("https://router.project-osrm.org/", client, moshi).create(OsrmApi::class.java)

    @Provides @Singleton
    fun provideWikimediaCommonsApi(client: OkHttpClient, moshi: Moshi): WikimediaCommonsApi =
        buildRetrofit("https://commons.wikimedia.org/", client, moshi).create(WikimediaCommonsApi::class.java)

    @Provides @Singleton
    fun provideUnsplashApi(client: OkHttpClient, moshi: Moshi): UnsplashApi =
        buildRetrofit("https://api.unsplash.com/", client, moshi).create(UnsplashApi::class.java)

    @Provides @Singleton
    fun providePexelsApi(client: OkHttpClient, moshi: Moshi): PexelsApi =
        buildRetrofit("https://api.pexels.com/", client, moshi).create(PexelsApi::class.java)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds @Singleton
    abstract fun bindCitySessionRepository(impl: CitySessionRepositoryImpl): CitySessionRepository

    @Binds @Singleton
    abstract fun bindWeatherRepository(impl: WeatherRepositoryImpl): WeatherRepository

    @Binds @Singleton
    abstract fun bindCityGuideRepository(impl: CityGuideRepositoryImpl): CityGuideRepository

    @Binds @Singleton
    abstract fun bindImageGalleryRepository(impl: ImageGalleryRepositoryImpl): ImageGalleryRepository

    @Binds @Singleton
    abstract fun bindLandmarkMapRepository(impl: LandmarkMapRepositoryImpl): LandmarkMapRepository

    @Binds @Singleton
    abstract fun bindLanguageRepository(impl: LanguageRepositoryImpl): LanguageRepository
}
