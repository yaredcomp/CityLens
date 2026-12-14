package com.example.data.worker

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.domain.repository.CitySessionRepository
import com.example.domain.repository.WeatherRepository
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import timber.log.Timber

/**
 * Periodic WorkManager job that refreshes cached weather for recent cities
 * under unmetered network and battery-not-low constraints.
 */
@HiltWorker
class WeatherSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val sessionRepository: CitySessionRepository,
    private val weatherRepository: WeatherRepository
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        return try {
            val recent = sessionRepository.getSavedRecentCities().take(3)
            recent.forEach { city ->
                weatherRepository.refreshWeather(city, forceRemote = true)
            }
            Result.success()
        } catch (e: Exception) {
            Timber.w(e, "Background weather sync failed")
            if (runAttemptCount < 2) Result.retry() else Result.failure()
        }
    }

    companion object {
        const val UNIQUE_WORK_NAME = "citylens_periodic_weather_sync"
    }
}
