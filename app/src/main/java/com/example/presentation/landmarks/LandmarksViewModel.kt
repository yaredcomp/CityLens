package com.example.presentation.landmarks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.CitySummary
import com.example.domain.model.Landmark
import com.example.domain.model.LandmarkCategory
import com.example.domain.model.NearbyPlace
import com.example.domain.model.NearbyPlaceType
import com.example.domain.model.RoutePreview
import com.example.domain.model.UiResource
import com.example.domain.repository.CitySessionRepository
import com.example.domain.usecase.GetLandmarksAndRouteUseCase
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChangedBy
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Display mode for the Landmarks & Maps tab on compact devices.
 */
enum class LandmarksDisplayMode {
    LIST,
    MAP
}

/**
 * Immutable UI state for the Landmark Explorer, Interactive Map, and TomTom Routing screen.
 */
data class LandmarksUiState(
    val activeCity: CitySummary? = null,
    val landmarksResource: UiResource<List<Landmark>> = UiResource.Loading,
    val selectedCategory: LandmarkCategory = LandmarkCategory.ALL,
    val displayMode: LandmarksDisplayMode = LandmarksDisplayMode.LIST,
    val selectedLandmark: Landmark? = null,
    val selectedNearbyType: NearbyPlaceType = NearbyPlaceType.ATTRACTIONS,
    val nearbyPlaces: List<NearbyPlace> = emptyList(),
    val isLoadingNearby: Boolean = false,
    val routePreview: RoutePreview? = null,
    val isCalculatingRoute: Boolean = false,
    val routeError: String? = null
) {
    val filteredLandmarks: List<Landmark>
        get() {
            val all = (landmarksResource as? UiResource.Success)?.data ?: return emptyList()
            return if (selectedCategory == LandmarkCategory.ALL) {
                all
            } else {
                all.filter { it.category == selectedCategory }
            }
        }
}

/**
 * ViewModel managing landmark discovery, category filtering, TomTom/OSM nearby POIs,
 * offline bookmarking, and route calculation.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LandmarksViewModel @Inject constructor(
    private val sessionRepository: CitySessionRepository,
    private val landmarksUseCase: GetLandmarksAndRouteUseCase
) : ViewModel() {

    private val _selectedCategory = MutableStateFlow(LandmarkCategory.ALL)
    private val _displayMode = MutableStateFlow(LandmarksDisplayMode.LIST)
    private val _selectedLandmark = MutableStateFlow<Landmark?>(null)
    private val _isLoadingLandmarks = MutableStateFlow(false)
    private val _landmarksError = MutableStateFlow<String?>(null)
    private val _nearbyType = MutableStateFlow(NearbyPlaceType.ATTRACTIONS)
    private val _nearbyPlaces = MutableStateFlow<List<NearbyPlace>>(emptyList())
    private val _isLoadingNearby = MutableStateFlow(false)
    private val _routePreview = MutableStateFlow<RoutePreview?>(null)
    private val _isCalculatingRoute = MutableStateFlow(false)
    private val _routeError = MutableStateFlow<String?>(null)

    private val landmarksFlow = sessionRepository.activeCity.flatMapLatest { city ->
        if (city == null) flowOf(emptyList()) else landmarksUseCase.observeLandmarks(city.id)
    }

    private val listMetaFlow = combine(
        _selectedCategory,
        _displayMode,
        _selectedLandmark,
        _isLoadingLandmarks,
        _landmarksError
    ) { cat, mode, sel, loading, err ->
        ListMeta(cat, mode, sel, loading, err)
    }

    private val mapMetaFlow = combine(
        _nearbyType,
        _nearbyPlaces,
        _isLoadingNearby,
        _routePreview,
        combine(_isCalculatingRoute, _routeError) { calc, err -> calc to err }
    ) { type, places, loadingNearby, route, (calcRoute, routeErr) ->
        MapMeta(type, places, loadingNearby, route, calcRoute, routeErr)
    }

    val uiState: StateFlow<LandmarksUiState> = combine(
        sessionRepository.activeCity,
        landmarksFlow,
        listMetaFlow,
        mapMetaFlow
    ) { city, landmarks, listMeta, mapMeta ->
        val resource = when {
            landmarks.isNotEmpty() -> UiResource.Success(landmarks)
            listMeta.isLoading -> UiResource.Loading
            listMeta.error != null -> UiResource.Error(listMeta.error)
            city == null -> UiResource.Idle
            else -> UiResource.Loading
        }
        val latestSelected = listMeta.selected?.let { current ->
            landmarks.firstOrNull { it.id == current.id } ?: current
        }
        LandmarksUiState(
            activeCity = city,
            landmarksResource = resource,
            selectedCategory = listMeta.category,
            displayMode = listMeta.displayMode,
            selectedLandmark = latestSelected,
            selectedNearbyType = mapMeta.nearbyType,
            nearbyPlaces = mapMeta.nearbyPlaces,
            isLoadingNearby = mapMeta.isLoadingNearby,
            routePreview = mapMeta.routePreview,
            isCalculatingRoute = mapMeta.isCalculatingRoute,
            routeError = mapMeta.routeError
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LandmarksUiState()
    )

    init {
        viewModelScope.launch {
            sessionRepository.activeCity
                .distinctUntilChangedBy { it?.id }
                .collect { city ->
                    if (city != null) {
                        _selectedLandmark.value = null
                        _routePreview.value = null
                        _routeError.value = null
                        launch { loadLandmarks(city, forceRefresh = false) }
                        launch { loadNearby(city, _nearbyType.value) }
                    }
                }
        }
    }

    fun selectCategory(category: LandmarkCategory) {
        _selectedCategory.value = category
    }

    fun setDisplayMode(mode: LandmarksDisplayMode) {
        _displayMode.value = mode
    }

    fun selectLandmark(landmark: Landmark?) {
        _selectedLandmark.value = landmark
        _routePreview.value = null
        _routeError.value = null
    }

    fun refreshLandmarks() {
        val city = uiState.value.activeCity ?: return
        viewModelScope.launch { loadLandmarks(city, forceRefresh = true) }
    }

    fun toggleSaveLandmark(landmark: Landmark) {
        viewModelScope.launch {
            landmarksUseCase.toggleSaveLandmark(landmark.id, !landmark.isSaved)
        }
    }

    fun selectNearbyType(type: NearbyPlaceType) {
        _nearbyType.value = type
        val city = uiState.value.activeCity ?: return
        viewModelScope.launch { loadNearby(city, type) }
    }

    fun calculateRoute(landmark: Landmark) {
        val city = uiState.value.activeCity ?: return
        viewModelScope.launch {
            _isCalculatingRoute.value = true
            _routeError.value = null
            landmarksUseCase.calculateRouteToLandmark(city, landmark)
                .onSuccess { preview ->
                    _routePreview.value = preview
                }
                .onFailure { err ->
                    _routeError.value = err.localizedMessage ?: "Failed to calculate route."
                }
            _isCalculatingRoute.value = false
        }
    }

    fun clearRoutePreview() {
        _routePreview.value = null
        _routeError.value = null
    }

    private suspend fun loadLandmarks(city: CitySummary, forceRefresh: Boolean) {
        _isLoadingLandmarks.value = true
        _landmarksError.value = null
        landmarksUseCase.refreshLandmarks(city, forceRefresh)
            .onFailure { err ->
                _landmarksError.value = err.localizedMessage ?: "Failed to load landmarks."
            }
        _isLoadingLandmarks.value = false
    }

    private suspend fun loadNearby(city: CitySummary, type: NearbyPlaceType) {
        _isLoadingNearby.value = true
        landmarksUseCase.searchNearby(city.latitude, city.longitude, type)
            .onSuccess { list -> _nearbyPlaces.value = list }
        _isLoadingNearby.value = false
    }

    private data class ListMeta(
        val category: LandmarkCategory,
        val displayMode: LandmarksDisplayMode,
        val selected: Landmark?,
        val isLoading: Boolean,
        val error: String?
    )

    private data class MapMeta(
        val nearbyType: NearbyPlaceType,
        val nearbyPlaces: List<NearbyPlace>,
        val isLoadingNearby: Boolean,
        val routePreview: RoutePreview?,
        val isCalculatingRoute: Boolean,
        val routeError: String?
    )
}
