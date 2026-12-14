package com.example.data.service

import com.google.mlkit.common.model.DownloadConditions
import com.google.mlkit.nl.translate.TranslateLanguage
import com.google.mlkit.nl.translate.Translation
import com.google.mlkit.nl.translate.TranslatorOptions
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

/**
 * On-device ML Kit Translation wrapper. Returns null when a language pair is unsupported
 * by ML Kit (e.g., Amharic) so callers can seamlessly invoke Gemini fallback.
 */
@Singleton
class MlKitTranslatorService @Inject constructor() {

    fun isLanguageSupported(languageCode: String): Boolean =
        TranslateLanguage.fromLanguageTag(languageCode) != null

    suspend fun translateIfSupported(
        text: String,
        sourceCode: String,
        targetCode: String
    ): String? {
        val sourceTag = TranslateLanguage.fromLanguageTag(sourceCode) ?: return null
        val targetTag = TranslateLanguage.fromLanguageTag(targetCode) ?: return null

        val options = TranslatorOptions.Builder()
            .setSourceLanguage(sourceTag)
            .setTargetLanguage(targetTag)
            .build()

        val translator = Translation.getClient(options)
        return try {
            val conditions = DownloadConditions.Builder().build()
            withTimeout(20_000L) {
                translator.downloadModelIfNeeded(conditions).await()
                translator.translate(text).await()
            }
        } catch (e: Exception) {
            Timber.w(e, "ML Kit translation unavailable for %s -> %s", sourceCode, targetCode)
            null
        } finally {
            runCatching { translator.close() }
        }
    }
}
