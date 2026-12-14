package com.example.data.repository

import com.example.data.local.dao.PhraseDao
import com.example.data.mapper.toDomain
import com.example.data.mapper.toEntity
import com.example.data.remote.ai.GeminiCityAiService
import com.example.data.service.CityLanguageCatalog
import com.example.data.service.MlKitTranslatorService
import com.example.domain.model.CitySummary
import com.example.domain.model.PhraseItem
import com.example.domain.model.TranslationResult
import com.example.domain.repository.LanguageRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import timber.log.Timber
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Manages local language detection, 25+ essential phrases cached in Room,
 * and hybrid on-device ML Kit + Gemini translation.
 */
@Singleton
class LanguageRepositoryImpl @Inject constructor(
    private val geminiAiService: GeminiCityAiService,
    private val mlKitTranslatorService: MlKitTranslatorService,
    private val phraseDao: PhraseDao
) : LanguageRepository {

    override fun detectCityLanguage(city: CitySummary): Pair<String, String> =
        if (city.localLanguageCode.isNotBlank() && city.localLanguageName.isNotBlank()) {
            city.localLanguageCode to city.localLanguageName
        } else {
            CityLanguageCatalog.detectLanguage(city.name, city.country)
        }

    override fun observePhrases(cityId: String): Flow<List<PhraseItem>> =
        phraseDao.observePhrases(cityId).map { list -> list.map { it.toDomain() } }

    override fun observeSavedPhrases(): Flow<List<PhraseItem>> =
        phraseDao.observeSavedPhrases().map { list -> list.map { it.toDomain() } }

    override suspend fun ensurePhrasesLoaded(
        city: CitySummary,
        forceRefresh: Boolean
    ): Result<List<PhraseItem>> {
        val cached = phraseDao.getPhrases(city.id).map { it.toDomain() }
        if (!forceRefresh && cached.size >= 25) {
            return Result.success(cached)
        }

        val (langCode, langName) = detectCityLanguage(city)
        return try {
            val generated = geminiAiService.generateEssentialPhrases(city, langCode, langName)
            val savedIds = phraseDao.getSavedPhraseIds(city.id).toSet()
            val merged = generated.map { item -> item.copy(isSaved = item.id in savedIds) }
            phraseDao.deleteUnsavedForCity(city.id)
            phraseDao.insertPhrases(merged.mapIndexed { idx, phrase -> phrase.toEntity(idx) })
            Result.success(phraseDao.getPhrases(city.id).map { it.toDomain() })
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to generate essential phrases for %s", city.name)
            if (cached.isNotEmpty()) Result.success(cached) else Result.failure(e)
        }
    }

    override suspend fun toggleSavePhrase(phraseId: String, saved: Boolean) {
        phraseDao.setSaved(phraseId, saved)
    }

    override suspend fun translateText(
        text: String,
        sourceLanguageCode: String,
        targetLanguageCode: String,
        targetLanguageName: String
    ): Result<TranslationResult> {
        val trimmed = text.trim()
        if (trimmed.isBlank()) {
            return Result.failure(IllegalArgumentException("Enter text or speak a phrase to translate."))
        }

        if (sourceLanguageCode == targetLanguageCode) {
            return Result.success(
                TranslationResult(
                    sourceText = trimmed,
                    translatedText = trimmed,
                    pronunciation = "",
                    sourceLanguageCode = sourceLanguageCode,
                    targetLanguageCode = targetLanguageCode,
                    engineName = "Direct"
                )
            )
        }

        return try {
            val mlKitResult = mlKitTranslatorService.translateIfSupported(
                text = trimmed,
                sourceCode = sourceLanguageCode,
                targetCode = targetLanguageCode
            )
            if (!mlKitResult.isNullOrBlank()) {
                return Result.success(
                    TranslationResult(
                        sourceText = trimmed,
                        translatedText = mlKitResult,
                        pronunciation = "",
                        sourceLanguageCode = sourceLanguageCode,
                        targetLanguageCode = targetLanguageCode,
                        engineName = "ML Kit On-Device"
                    )
                )
            }

            val sourceName = Locale.forLanguageTag(sourceLanguageCode).displayLanguage.ifBlank { "English" }
            val (translated, pronunciation) = geminiAiService.translateWithPhonetics(
                text = trimmed,
                sourceLanguageName = sourceName,
                targetLanguageName = targetLanguageName
            )
            Result.success(
                TranslationResult(
                    sourceText = trimmed,
                    translatedText = translated,
                    pronunciation = pronunciation,
                    sourceLanguageCode = sourceLanguageCode,
                    targetLanguageCode = targetLanguageCode,
                    engineName = "Gemini AI Translator"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Translation failed")
            Result.failure(e)
        }
    }
}
