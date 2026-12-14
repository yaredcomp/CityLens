package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.model.TemperatureUnit
import com.example.domain.model.ThemeMode
import com.example.domain.model.UserPreferences
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.cityLensDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "citylens_preferences"
)

/**
 * DataStore-backed manager for user display preferences and active city selection.
 */
@Singleton
class PreferencesManager @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val TEMPERATURE_UNIT = stringPreferencesKey("temperature_unit")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DYNAMIC_COLOR = booleanPreferencesKey("dynamic_color_enabled")
        val ACTIVE_CITY_ID = stringPreferencesKey("active_city_id")
    }

    val preferencesFlow: Flow<UserPreferences> = context.cityLensDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            val unit = runCatching {
                TemperatureUnit.valueOf(prefs[Keys.TEMPERATURE_UNIT] ?: TemperatureUnit.CELSIUS.name)
            }.getOrDefault(TemperatureUnit.CELSIUS)

            val theme = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name)
            }.getOrDefault(ThemeMode.SYSTEM)

            UserPreferences(
                temperatureUnit = unit,
                themeMode = theme,
                dynamicColorEnabled = prefs[Keys.DYNAMIC_COLOR] ?: false,
                activeCityId = prefs[Keys.ACTIVE_CITY_ID]
            )
        }

    suspend fun setTemperatureUnit(unit: TemperatureUnit) {
        context.cityLensDataStore.edit { it[Keys.TEMPERATURE_UNIT] = unit.name }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.cityLensDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setDynamicColorEnabled(enabled: Boolean) {
        context.cityLensDataStore.edit { it[Keys.DYNAMIC_COLOR] = enabled }
    }

    suspend fun setActiveCityId(cityId: String) {
        context.cityLensDataStore.edit { it[Keys.ACTIVE_CITY_ID] = cityId }
    }
}
