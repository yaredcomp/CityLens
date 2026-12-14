package com.example.presentation.language

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.service.SpeechAndTtsManager
import com.example.domain.model.CitySummary
import com.example.domain.model.PhraseCategory
import com.example.domain.model.PhraseItem
import com.example.domain.model.TranslationResult
import com.example.domain.model.UiResource
import com.example.domain.repository.CitySessionRepository
import com.example.domain.usecase.LanguageAssistantUseCase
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
 * Sub-tabs within the Local Language Assistant.
 */
enum class LanguageSubTab {
    PHRASEBOOK,
    TRANSLATOR
}

/**
 * UI state for the Phrasebook & Live Speech Translator screen.
 */
data class LanguageUiState(
    val activeCity: CitySummary? = null,
    val localLanguageCode: String = "en",
    val localLanguageName: String = "English",
    val activeSubTab: LanguageSubTab = LanguageSubTab.PHRASEBOOK,
    val selectedCategory: PhraseCategory = PhraseCategory.ALL,
    val phrasesResource: UiResource<List<PhraseItem>> = UiResource.Loading,
    val inputText: String = "",
    val isEnglishToLocal: Boolean = true,
    val translationResource: UiResource<TranslationResult> = UiResource.Idle,
    val isListeningSpeech: Boolean = false,
    val speechError: String? = null
) {
    val filteredPhrases: List<PhraseItem>
        get() {
            val all = (phrasesResource as? UiResource.Success)?.data ?: return emptyList()
            return if (selectedCategory == PhraseCategory.ALL) {
                all
            } else {
                all.filter { it.category == selectedCategory }
            }
        }
}

/**
 * ViewModel powering automatic local language detection, 25+ categorized phrases,
 * live SpeechRecognizer input, ML Kit / Gemini translation, and TextToSpeech pronunciation.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class LanguageViewModel @Inject constructor(
    private val sessionRepository: CitySessionRepository,
    private val languageUseCase: LanguageAssistantUseCase,
    private val speechAndTtsManager: SpeechAndTtsManager
) : ViewModel() {

    private val _subTab = MutableStateFlow(LanguageSubTab.PHRASEBOOK)
    private val _selectedCategory = MutableStateFlow(PhraseCategory.ALL)
    private val _isLoadingPhrases = MutableStateFlow(false)
    private val _phrasesError = MutableStateFlow<String?>(null)
    private val _inputText = MutableStateFlow("")
    private val _isEnglishToLocal = MutableStateFlow(true)
    private val _translationResource = MutableStateFlow<UiResource<TranslationResult>>(UiResource.Idle)
    private val _speechError = MutableStateFlow<String?>(null)

    private val phrasesFlow = sessionRepository.activeCity.flatMapLatest { city ->
        if (city == null) flowOf(emptyList()) else languageUseCase.observePhrases(city.id)
    }

    private val phraseMetaFlow = combine(
        _subTab,
        _selectedCategory,
        _isLoadingPhrases,
        _phrasesError
    ) { tab, cat, loading, err ->
        PhraseMeta(tab, cat, loading, err)
    }

    private val translatorMetaFlow = combine(
        _inputText,
        _isEnglishToLocal,
        _translationResource,
        speechAndTtsManager.isListening,
        _speechError
    ) { input, dir, transRes, listening, speechErr ->
        TranslatorMeta(input, dir, transRes, listening, speechErr)
    }

    val uiState: StateFlow<LanguageUiState> = combine(
        sessionRepository.activeCity,
        phrasesFlow,
        phraseMetaFlow,
        translatorMetaFlow
    ) { city, phrases, phraseMeta, transMeta ->
        val (langCode, langName) = if (city != null) {
            languageUseCase.detectLanguage(city)
        } else {
            "en" to "English"
        }

        val phrasesResource = when {
            phrases.isNotEmpty() -> UiResource.Success(phrases)
            phraseMeta.isLoading -> UiResource.Loading
            phraseMeta.error != null -> UiResource.Error(phraseMeta.error)
            city == null -> UiResource.Idle
            else -> UiResource.Loading
        }

        LanguageUiState(
            activeCity = city,
            localLanguageCode = langCode,
            localLanguageName = langName,
            activeSubTab = phraseMeta.subTab,
            selectedCategory = phraseMeta.category,
            phrasesResource = phrasesResource,
            inputText = transMeta.inputText,
            isEnglishToLocal = transMeta.isEnglishToLocal,
            translationResource = transMeta.translationResource,
            isListeningSpeech = transMeta.isListening,
            speechError = transMeta.speechError
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LanguageUiState()
    )

    init {
        viewModelScope.launch {
            sessionRepository.activeCity
                .distinctUntilChangedBy { it?.id }
                .collect { city ->
                    if (city != null) {
                        _translationResource.value = UiResource.Idle
                        loadPhrases(city, forceRefresh = false)
                    }
                }
        }
    }

    fun selectSubTab(tab: LanguageSubTab) {
        _subTab.value = tab
    }

    fun selectCategory(category: PhraseCategory) {
        _selectedCategory.value = category
    }

    fun refreshPhrases() {
        val city = uiState.value.activeCity ?: return
        viewModelScope.launch { loadPhrases(city, forceRefresh = true) }
    }

    fun toggleSavePhrase(phrase: PhraseItem) {
        viewModelScope.launch {
            languageUseCase.toggleSavePhrase(phrase.id, !phrase.isSaved)
        }
    }

    fun speakPhrase(text: String, languageCode: String, pronunciation: String = "") {
        speechAndTtsManager.speak(text, languageCode, pronunciation)
    }

    fun onInputTextChanged(text: String) {
        _inputText.value = text
    }

    fun swapTranslationDirection() {
        _isEnglishToLocal.value = !_isEnglishToLocal.value
        _translationResource.value = UiResource.Idle
    }

    fun translateCurrentInput() {
        val state = uiState.value
        val sourceCode = if (state.isEnglishToLocal) "en" else state.localLanguageCode
        val targetCode = if (state.isEnglishToLocal) state.localLanguageCode else "en"
        val targetName = if (state.isEnglishToLocal) state.localLanguageName else "English"

        viewModelScope.launch {
            _translationResource.value = UiResource.Loading
            languageUseCase.translate(
                text = state.inputText,
                sourceLanguageCode = sourceCode,
                targetLanguageCode = targetCode,
                targetLanguageName = targetName
            ).onSuccess { result ->
                _translationResource.value = UiResource.Success(result)
            }.onFailure { err ->
                _translationResource.value = UiResource.Error(err.localizedMessage ?: "Translation failed.")
            }
        }
    }

    fun startSpeechCapture() {
        val state = uiState.value
        val spokenLang = if (state.isEnglishToLocal) "en-US" else state.localLanguageCode
        _speechError.value = null
        speechAndTtsManager.startListening(
            languageCode = spokenLang,
            onResult = { recognized ->
                _inputText.value = recognized
                translateCurrentInput()
            },
            onError = { err ->
                _speechError.value = err
            }
        )
    }

    fun stopSpeechCapture() {
        speechAndTtsManager.stopListening()
    }

    private suspend fun loadPhrases(city: CitySummary, forceRefresh: Boolean) {
        _isLoadingPhrases.value = true
        _phrasesError.value = null
        languageUseCase.loadPhrases(city, forceRefresh)
            .onFailure { err ->
                _phrasesError.value = err.localizedMessage ?: "Failed to generate phrasebook."
            }
        _isLoadingPhrases.value = false
    }

    private data class PhraseMeta(
        val subTab: LanguageSubTab,
        val category: PhraseCategory,
        val isLoading: Boolean,
        val error: String?
    )

    private data class TranslatorMeta(
        val inputText: String,
        val isEnglishToLocal: Boolean,
        val translationResource: UiResource<TranslationResult>,
        val isListening: Boolean,
        val speechError: String?
    )
}
