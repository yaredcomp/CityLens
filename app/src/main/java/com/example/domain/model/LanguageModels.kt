package com.example.domain.model

import kotlinx.serialization.Serializable

/**
 * Categories for essential travel phrases.
 */
enum class PhraseCategory(val displayName: String) {
    ALL("All"),
    GREETINGS("Greetings"),
    RESTAURANTS("Restaurants"),
    TRANSPORTATION("Transportation"),
    SHOPPING("Shopping"),
    EMERGENCY("Emergency")
}

/**
 * Essential travel phrase with English source, local script, and phonetic pronunciation.
 */
@Serializable
data class PhraseItem(
    val id: String,
    val cityId: String,
    val languageCode: String,
    val languageName: String,
    val category: PhraseCategory,
    val englishText: String,
    val localText: String,
    val pronunciation: String,
    val isSaved: Boolean = false
)

/**
 * Result of translating user-entered or spoken text between English and the city's local language.
 */
data class TranslationResult(
    val sourceText: String,
    val translatedText: String,
    val pronunciation: String,
    val sourceLanguageCode: String,
    val targetLanguageCode: String,
    val engineName: String
)

/**
 * Supported state wrapper for async UI flows.
 */
sealed interface UiResource<out T> {
    data object Idle : UiResource<Nothing>
    data object Loading : UiResource<Nothing>
    data class Streaming<out T>(val partialText: String = "", val data: T? = null) : UiResource<T>
    data class Success<out T>(val data: T) : UiResource<T>
    data class Error(val message: String, val recoverable: Boolean = true) : UiResource<Nothing>
}
