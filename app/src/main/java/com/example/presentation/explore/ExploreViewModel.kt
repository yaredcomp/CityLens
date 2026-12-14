package com.example.presentation.explore

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.domain.model.CityGuide
import com.example.domain.model.CityPhoto
import com.example.domain.model.CitySummary
import com.example.domain.model.UiResource
import com.example.domain.repository.CitySessionRepository
import com.example.domain.usecase.GetCityGuideUseCase
import com.example.domain.usecase.GetCityPhotosUseCase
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
 * Display mode for the city visual gallery.
 */
enum class GalleryViewMode {
    CAROUSEL,
    GRID
}

/**
 * UI state for the AI City Explorer & Photo Atlas screen.
 */
data class ExploreUiState(
    val activeCity: CitySummary? = null,
    val guideResource: UiResource<CityGuide> = UiResource.Idle,
    val photos: List<CityPhoto> = emptyList(),
    val isLoadingPhotos: Boolean = false,
    val galleryViewMode: GalleryViewMode = GalleryViewMode.CAROUSEL,
    val fullScreenPhotoIndex: Int? = null
)

/**
 * ViewModel driving Gemini cultural dossiers and multi-source city photo galleries.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class ExploreViewModel @Inject constructor(
    private val sessionRepository: CitySessionRepository,
    private val getCityGuideUseCase: GetCityGuideUseCase,
    private val getCityPhotosUseCase: GetCityPhotosUseCase
) : ViewModel() {

    private val _guideResource = MutableStateFlow<UiResource<CityGuide>>(UiResource.Idle)
    private val _isLoadingPhotos = MutableStateFlow(false)
    private val _galleryMode = MutableStateFlow(GalleryViewMode.CAROUSEL)
    private val _fullScreenIndex = MutableStateFlow<Int?>(null)

    private val photosFlow = sessionRepository.activeCity.flatMapLatest { city ->
        if (city == null) flowOf(emptyList()) else getCityPhotosUseCase.observe(city.id)
    }

    val uiState: StateFlow<ExploreUiState> = combine(
        sessionRepository.activeCity,
        _guideResource,
        photosFlow,
        _isLoadingPhotos,
        combine(_galleryMode, _fullScreenIndex) { mode, idx -> mode to idx }
    ) { city, guideRes, photos, loadingPhotos, (mode, fullIdx) ->
        ExploreUiState(
            activeCity = city,
            guideResource = guideRes,
            photos = photos,
            isLoadingPhotos = loadingPhotos,
            galleryViewMode = mode,
            fullScreenPhotoIndex = fullIdx
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = ExploreUiState()
    )

    init {
        viewModelScope.launch {
            sessionRepository.activeCity
                .distinctUntilChangedBy { it?.id }
                .collect { city ->
                    if (city != null) {
                        launch { loadGuide(city, forceRefresh = false) }
                        launch { loadPhotos(city, forceRefresh = false) }
                    }
                }
        }
    }

    fun refreshGuide() {
        val city = uiState.value.activeCity ?: return
        viewModelScope.launch { loadGuide(city, forceRefresh = true) }
    }

    fun refreshPhotos() {
        val city = uiState.value.activeCity ?: return
        viewModelScope.launch { loadPhotos(city, forceRefresh = true) }
    }

    fun setGalleryViewMode(mode: GalleryViewMode) {
        _galleryMode.value = mode
    }

    fun openFullScreenPhoto(index: Int) {
        _fullScreenIndex.value = index
    }

    fun closeFullScreenPhoto() {
        _fullScreenIndex.value = null
    }

    private suspend fun loadGuide(city: CitySummary, forceRefresh: Boolean) {
        getCityGuideUseCase(city, forceRefresh).collect { resource ->
            _guideResource.value = resource
        }
    }

    private suspend fun loadPhotos(city: CitySummary, forceRefresh: Boolean) {
        _isLoadingPhotos.value = true
        getCityPhotosUseCase.refresh(city, forceRefresh)
        _isLoadingPhotos.value = false
    }
}
