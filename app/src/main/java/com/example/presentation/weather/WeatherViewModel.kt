package com.example.presentation.weather

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.service.CityLanguageCatalog
import com.example.data.service.LocationService
import com.example.domain.model.CityPhoto
import com.example.domain.model.CitySummary
import com.example.domain.model.TemperatureUnit
import com.example.domain.model.ThemeMode
import com.example.domain.model.UiResource
import com.example.domain.model.UserPreferences
import com.example.domain.model.WeatherForecast
import com.example.domain.repository.CitySessionRepository
import com.example.domain.usecase.DetectLocationCityUseCase
import com.example.domain.usecase.GetCityPhotosUseCase
import com.example.domain.usecase.GetWeatherUseCase
import com.example.domain.usecase.SearchCitiesUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.inject.Inject

/**
 * Immutable UI state for the Weather & Global City Search screen.
 */
data class WeatherUiState(
    val activeCity: CitySummary? = null,
    val weatherResource: UiResource<WeatherForecast> = UiResource.Loading,
    val heroPhotoUrl: String? = null,
    val recentCities: List<CitySummary> = emptyList(),
    val searchQuery: String = "",
    val searchResults: List<CitySummary> = emptyList(),
    val isSearching: Boolean = false,
    val isSearchSheetOpen: Boolean = false,
    val isRefreshing: Boolean = false,
    val hasLocationPermission: Boolean = false,
    val showLocationRationale: Boolean = false,
    val locationStatusMessage: String? = null,
    val preferences: UserPreferences = UserPreferences()
)

/**
 * ViewModel managing location-aware weather forecasting, global city search,
 * pull-to-refresh, and traveler preferences.
 */
@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class WeatherViewModel @Inject constructor(
    private val sessionRepository: CitySessionRepository,
    private val detectLocationCityUseCase: DetectLocationCityUseCase,
    private val searchCitiesUseCase: SearchCitiesUseCase,
    private val getWeatherUseCase: GetWeatherUseCase,
    private val getCityPhotosUseCase: GetCityPhotosUseCase,
    private val locationService: LocationService
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    private val _searchResults = MutableStateFlow<List<CitySummary>>(emptyList())
    private val _isSearching = MutableStateFlow(false)
    private val _isSearchSheetOpen = MutableStateFlow(false)
    private val _isRefreshing = MutableStateFlow(false)
    private val _weatherError = MutableStateFlow<String?>(null)
    private val _hasPermission = MutableStateFlow(locationService.hasLocationPermission())
    private val _showRationale = MutableStateFlow(!locationService.hasLocationPermission())
    private val _locationStatus = MutableStateFlow<String?>(null)

    private val cachedWeatherFlow = sessionRepository.activeCity.flatMapLatest { city ->
        if (city == null) flowOf(null) else getWeatherUseCase.observe(city.id)
    }

    private val activeCityPhotosFlow = sessionRepository.activeCity.flatMapLatest { city ->
        if (city == null) flowOf(emptyList()) else getCityPhotosUseCase.observe(city.id)
    }

    private val weatherAndPhotoFlow = combine(
        cachedWeatherFlow,
        activeCityPhotosFlow
    ) { cachedWeather, photos ->
        cachedWeather to selectHeroPhotoUrl(photos)
    }

    private val coreSessionFlow = combine(
        sessionRepository.activeCity,
        sessionRepository.recentCities,
        sessionRepository.userPreferences,
        weatherAndPhotoFlow,
        _weatherError
    ) { city, recent, prefs, (cachedWeather, heroPhotoUrl), err ->
        CoreSessionData(city, recent, prefs, cachedWeather, heroPhotoUrl, err)
    }

    private val searchControlFlow = combine(
        _searchQuery,
        _searchResults,
        _isSearching,
        _isSearchSheetOpen,
        _isRefreshing
    ) { query, results, searching, open, refreshing ->
        SearchControlData(query, results, searching, open, refreshing)
    }

    val uiState: StateFlow<WeatherUiState> = combine(
        coreSessionFlow,
        searchControlFlow,
        _hasPermission,
        _showRationale,
        _locationStatus
    ) { session, search, hasPerm, showRat, locStatus ->
        val weatherResource = when {
            session.cachedWeather != null -> UiResource.Success(session.cachedWeather)
            session.error != null -> UiResource.Error(session.error)
            else -> UiResource.Loading
        }
        WeatherUiState(
            activeCity = session.activeCity,
            weatherResource = weatherResource,
            heroPhotoUrl = session.heroPhotoUrl,
            recentCities = session.recentCities,
            searchQuery = search.query,
            searchResults = search.results,
            isSearching = search.isSearching,
            isSearchSheetOpen = search.isSearchOpen,
            isRefreshing = search.isRefreshing,
            hasLocationPermission = hasPerm,
            showLocationRationale = showRat,
            locationStatusMessage = locStatus,
            preferences = session.preferences
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = WeatherUiState()
    )

    init {
        observeDebouncedSearch()
        observeActiveCityPhotos()
        bootstrapInitialCity()
    }

    private fun observeActiveCityPhotos() {
        viewModelScope.launch {
            sessionRepository.activeCity
                .distinctUntilChangedBy { it?.id }
                .collect { city ->
                    if (city != null) {
                        getCityPhotosUseCase.refresh(city, forceRefresh = false)
                    }
                }
        }
    }

    private fun observeDebouncedSearch() {
        viewModelScope.launch {
            _searchQuery
                .debounce(350L)
                .distinctUntilChanged()
                .collect { query ->
                    if (query.trim().length < 2) {
                        _searchResults.value = emptyList()
                        _isSearching.value = false
                    } else {
                        _isSearching.value = true
                        searchCitiesUseCase(query)
                            .onSuccess { list -> _searchResults.value = list }
                            .onFailure { err ->
                                Timber.w(err, "Search failed")
                                _searchResults.value = emptyList()
                            }
                        _isSearching.value = false
                    }
                }
        }
    }

    private fun bootstrapInitialCity() {
        viewModelScope.launch {
            val hasPerm = locationService.hasLocationPermission()
            _hasPermission.value = hasPerm
            if (hasPerm) {
                _showRationale.value = false
                val detected = detectLocationCityUseCase()
                if (detected.isSuccess) return@launch
            }
            val recent = sessionRepository.getSavedRecentCities()
            val fallbackCity = recent.firstOrNull() ?: CityLanguageCatalog.defaultFeaturedCities.first()
            sessionRepository.selectActiveCity(fallbackCity)
            loadWeatherFor(fallbackCity, forceRemote = false)
        }
    }

    fun onLocationPermissionResult(granted: Boolean) {
        _hasPermission.value = granted
        _showRationale.value = false
        if (granted) {
            returnToMyLocation()
        } else {
            _locationStatus.value = "Using selected city. You can search any city worldwide."
        }
    }

    fun dismissLocationRationale() {
        _showRationale.value = false
    }

    fun returnToMyLocation() {
        viewModelScope.launch {
            _isRefreshing.value = true
            _locationStatus.value = null
            detectLocationCityUseCase()
                .onSuccess { city ->
                    _weatherError.value = null
                    _locationStatus.value = "Detected ${city.displayTitle}"
                }
                .onFailure { err ->
                    Timber.w(err, "Return to my location failed")
                    _locationStatus.value = "Unable to lock GPS location right now."
                }
            _isRefreshing.value = false
        }
    }

    fun onSearchQueryChanged(query: String) {
        _searchQuery.value = query
    }

    fun setSearchSheetOpen(open: Boolean) {
        _isSearchSheetOpen.value = open
        if (!open) {
            _searchQuery.value = ""
            _searchResults.value = emptyList()
        }
    }

    fun selectCity(city: CitySummary) {
        viewModelScope.launch {
            _isSearchSheetOpen.value = false
            _searchQuery.value = ""
            _locationStatus.value = null
            sessionRepository.selectActiveCity(city)
            loadWeatherFor(city, forceRemote = true)
        }
    }

    fun refreshWeather() {
        val city = uiState.value.activeCity ?: return
        viewModelScope.launch {
            launch { loadWeatherFor(city, forceRemote = true) }
            launch {
                getCityPhotosUseCase.refresh(
                    city,
                    forceRefresh = uiState.value.heroPhotoUrl == null
                )
            }
        }
    }

    private suspend fun loadWeatherFor(city: CitySummary, forceRemote: Boolean) {
        _isRefreshing.value = true
        _weatherError.value = null
        try {
            getWeatherUseCase.refresh(city, forceRemote = forceRemote)
                .onFailure { err ->
                    _weatherError.value = err.localizedMessage ?: "Failed to load weather forecast."
                }
        } catch (e: CancellationException) {
            throw e
        } finally {
            _isRefreshing.value = false
        }
    }

    fun setTemperatureUnit(unit: TemperatureUnit) {
        viewModelScope.launch { sessionRepository.setTemperatureUnit(unit) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { sessionRepository.setThemeMode(mode) }
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        viewModelScope.launch { sessionRepository.setDynamicColorEnabled(enabled) }
    }

    private fun selectHeroPhotoUrl(photos: List<CityPhoto>): String? {
        val photo = photos.firstOrNull() ?: return null
        return if (photo.sourceName == "Wikimedia Commons") {
            photo.thumbnailUrl.ifBlank { photo.imageUrl }
        } else {
            photo.imageUrl.ifBlank { photo.thumbnailUrl }
        }.takeIf { it.isNotBlank() }
    }

    private data class CoreSessionData(
        val activeCity: CitySummary?,
        val recentCities: List<CitySummary>,
        val preferences: UserPreferences,
        val cachedWeather: WeatherForecast?,
        val heroPhotoUrl: String?,
        val error: String?
    )

    private data class SearchControlData(
        val query: String,
        val results: List<CitySummary>,
        val isSearching: Boolean,
        val isSearchOpen: Boolean,
        val isRefreshing: Boolean
    )
}
