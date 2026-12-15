package com.example.data.remote.ai

import android.content.Context
import com.example.domain.model.CityGuide
import com.example.domain.model.CityHistory
import com.example.domain.model.CityNameMeaning
import com.example.domain.model.CitySummary
import com.example.domain.model.KnownForSummary
import com.example.domain.model.Landmark
import com.example.domain.model.LandmarkCategory
import com.example.domain.model.PhraseCategory
import com.example.domain.model.PhraseItem
import com.example.domain.model.TravelInsights
import com.example.domain.model.UiResource
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout
import dagger.hilt.android.qualifiers.ApplicationContext
import org.json.JSONObject
import timber.log.Timber
import javax.inject.Inject
import javax.inject.Singleton

private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded"
)

/**
 * Keyless Firebase AI Logic client powering CityLens cultural exploration,
 * landmark curation, 25+ local phrase generation, and translation fallback.
 */
@Singleton
class GeminiCityAiService @Inject constructor(
    @ApplicationContext private val appContext: Context
) {

    private val cityGuideSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "region" to Schema.string("Geographic region or continent"),
                "population" to Schema.string("Approximate metro/city population with units"),
                "introduction" to Schema.string("Engaging 2-3 sentence editorial city introduction"),
                "shortOverview" to Schema.string("Concise 1-paragraph overview of vibe and layout"),
                "nameMeaning" to Schema.obj(
                    properties = mapOf(
                        "meaning" to Schema.string("Literal English meaning of the city name"),
                        "originalLanguage" to Schema.string("Origin language of the city name"),
                        "originStory" to Schema.string("Brief story behind how the city got its name")
                    )
                ),
                "history" to Schema.obj(
                    properties = mapOf(
                        "founded" to Schema.string("Founding era or year"),
                        "founder" to Schema.string("Founder name or 'Ancient / Unknown'"),
                        "historicalEvents" to Schema.array(Schema.string(), "3-5 pivotal historical events"),
                        "significance" to Schema.string("Historical importance of the city")
                    )
                ),
                "knownFor" to Schema.obj(
                    properties = mapOf(
                        "culturalImportance" to Schema.string("Role in national or world culture"),
                        "cuisine" to Schema.string("Signature dishes and food culture"),
                        "touristAppeal" to Schema.string("Why travelers love visiting"),
                        "artsAndMusic" to Schema.string("Notable arts, architecture, or music heritage"),
                        "economyAndTraditions" to Schema.string("Key industries and living traditions")
                    )
                ),
                "travelInsights" to Schema.obj(
                    properties = mapOf(
                        "bestTimeToVisit" to Schema.string("Best seasons and weather advice"),
                        "mustTryFoods" to Schema.array(Schema.string(), "4-6 specific local dishes/drinks"),
                        "localCustoms" to Schema.array(Schema.string(), "3-5 important local customs"),
                        "culturalEtiquette" to Schema.string("Respectful etiquette guidance"),
                        "transportationGuide" to Schema.string("How to get around efficiently"),
                        "safetyTips" to Schema.array(Schema.string(), "3-5 practical traveler safety tips"),
                        "localFestivals" to Schema.array(Schema.string(), "2-4 major annual festivals"),
                        "hiddenGems" to Schema.array(Schema.string(), "3-4 lesser-known local spots"),
                        "thingsToAvoid" to Schema.array(Schema.string(), "3-4 common visitor pitfalls")
                    )
                ),
                "detectedLanguageName" to Schema.string("Primary local language name, e.g. Amharic"),
                "detectedLanguageCode" to Schema.string("ISO 639-1 code, e.g. am")
            )
        )
    }

    private val landmarksSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "landmarks" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "name" to Schema.string("Official landmark name"),
                            "category" to Schema.enumeration(
                                values = listOf(
                                    "HISTORICAL",
                                    "RELIGIOUS",
                                    "ARCHITECTURE",
                                    "MUSEUMS",
                                    "UNESCO",
                                    "NATURE",
                                    "CULTURAL"
                                )
                            ),
                            "description" to Schema.string("2-sentence engaging description"),
                            "historicalSignificance" to Schema.string("Why this site matters historically"),
                            "address" to Schema.string("Street or district address in the city"),
                            "latitude" to Schema.double("Accurate decimal latitude"),
                            "longitude" to Schema.double("Accurate decimal longitude"),
                            "visitingTips" to Schema.string("Best time of day, tickets, or dress code"),
                            "estimatedVisitDuration" to Schema.string("e.g., 1.5 - 2 hours")
                        )
                    ),
                    description = "7 to 9 notable landmarks across diverse categories"
                )
            )
        )
    }

    private val phrasesSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "phrases" to Schema.array(
                    items = Schema.obj(
                        properties = mapOf(
                            "category" to Schema.enumeration(
                                values = listOf(
                                    "GREETINGS",
                                    "RESTAURANTS",
                                    "TRANSPORTATION",
                                    "SHOPPING",
                                    "EMERGENCY"
                                )
                            ),
                            "englishText" to Schema.string("English phrase"),
                            "localText" to Schema.string("Accurate translation in local script"),
                            "pronunciation" to Schema.string("Easy phonetic pronunciation guide")
                        )
                    ),
                    description = "At least 25 essential phrases, 5 per category"
                )
            )
        )
    }

    private val translationSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "translatedText" to Schema.string("Natural translation in target language script"),
                "pronunciation" to Schema.string("Readable phonetic pronunciation for a traveler")
            )
        )
    }

    private val guideSystemInstruction by lazy {
        content {
            text(
                "You are CityLens, an authoritative editorial travel historian and cultural expert. " +
                    "Provide accurate, verifiable, culturally respectful details for travelers. Output valid JSON strictly matching the schema."
            )
        }
    }

    private val primaryGuideModel by lazy { createModel(PRIMARY_MODEL, ThinkingLevel.LOW, cityGuideSchema, 8192, guideSystemInstruction) }
    private val fallbackGuideModel by lazy { createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, cityGuideSchema, 8192, guideSystemInstruction) }

    private val primaryLandmarksModel by lazy { createModel(PRIMARY_MODEL, ThinkingLevel.LOW, landmarksSchema, 8192, guideSystemInstruction) }
    private val fallbackLandmarksModel by lazy { createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, landmarksSchema, 8192, guideSystemInstruction) }

    private val primaryPhrasesModel by lazy { createModel(PRIMARY_MODEL, ThinkingLevel.LOW, phrasesSchema, 8192, guideSystemInstruction) }
    private val fallbackPhrasesModel by lazy { createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, phrasesSchema, 8192, guideSystemInstruction) }

    private val fastTranslationModel by lazy {
        createModel(
            modelName = FALLBACK_MODEL,
            level = ThinkingLevel.MINIMAL,
            schema = translationSchema,
            maxTokens = 2048,
            sysInstruction = content {
                text("You are a precise bilingual travel translator. Translate naturally and include phonetic pronunciation.")
            }
        )
    }

    private fun ensureFirebaseInitialized() {
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            FirebaseApp.initializeApp(appContext)
        }
        if (FirebaseApp.getApps(appContext).isEmpty()) {
            throw IllegalStateException(
                "Firebase is not configured for ${appContext.packageName}. " +
                    "Add app/google-services.json in Android Studio and sync Gradle."
            )
        }
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        schema: Schema,
        maxTokens: Int,
        sysInstruction: com.google.firebase.ai.type.Content? = null
    ): GenerativeModel {
        ensureFirebaseInitialized()
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = maxTokens
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = sysInstruction
        )
    }

    private fun isTransientFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (isStreamSerializationFailure(e)) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_PHRASES.any { it in msg }
        }
        return false
    }

    private fun isStreamSerializationFailure(e: Throwable): Boolean {
        var current: Throwable? = e
        while (current != null) {
            val className = current::class.java.name.lowercase()
            val msg = current.message.orEmpty().lowercase()
            if ("serialization" in className ||
                "jsondecoding" in className ||
                "json input" in msg ||
                "unexpected json token" in msg
            ) {
                return true
            }
            current = current.cause
        }
        return false
    }

    private suspend fun collectModelText(
        model: GenerativeModel,
        prompt: String,
        onProgress: (suspend (Int) -> Unit)? = null
    ): String {
        val buffer = StringBuilder()
        return try {
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                    onProgress?.invoke(buffer.length)
                }
            }
            buffer.toString()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isStreamSerializationFailure(e)) {
                Timber.w(e, "Streaming response returned non-SSE JSON; falling back to unary generateContent")
                val unary = model.generateContent(prompt)
                unary.text.orEmpty()
            } else {
                throw e
            }
        }
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Timber.w(e, "Primary Gemini model timed out; falling back to %s", FALLBACK_MODEL)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientFailure(e)) throw e
            Timber.w(e, "Primary Gemini model hit transient failure; falling back to %s", FALLBACK_MODEL)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    /**
     * Streams a structured cultural and historical city guide using Firebase AI Logic.
     */
    fun streamCityGuide(city: CitySummary): Flow<UiResource<CityGuide>> = flow {
        emit(UiResource.Loading)
        val prompt = buildString {
            append("Generate a detailed cultural, historical, etymological, and practical travel guide for ")
            append(city.name)
            if (city.country.isNotBlank()) append(", ${city.country}")
            append(" (coordinates ${city.latitude}, ${city.longitude}). ")
            append("Include accurate founding history, literal name meaning and original language, ")
            append("what the city is known for, and practical travel insights.")
        }

        try {
            val jsonString = runWithFallback(primaryGuideModel, fallbackGuideModel) { model ->
                collectModelText(model, prompt) { charCount ->
                    emit(UiResource.Streaming(partialText = "Crafting cultural dossier… ($charCount chars)"))
                }
            }

            if (jsonString.isBlank()) {
                emit(UiResource.Error("Gemini returned an empty city guide response."))
                return@flow
            }

            val guide = parseCityGuideJson(city, jsonString.trim())
            emit(UiResource.Success(guide))
        } catch (e: TimeoutCancellationException) {
            Timber.e(e, "City guide generation timed out")
            emit(UiResource.Error("Cultural guide request timed out. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "Failed to generate city guide via Firebase AI")
            emit(UiResource.Error(e.localizedMessage ?: "Failed to load AI cultural guide."))
        }
    }

    /**
     * Generates 7-9 curated landmarks with coordinates and visiting guidance for a city.
     */
    suspend fun generateLandmarks(city: CitySummary): List<Landmark> {
        val prompt = "List 8 iconic and culturally important landmarks in ${city.name}, ${city.country} " +
            "(near ${city.latitude}, ${city.longitude}). Cover diverse categories including Historical, " +
            "Religious, Architecture, Museums, UNESCO Sites (if applicable), Nature, and Cultural Attractions. " +
            "Provide accurate latitude and longitude coordinates within the city."

        val jsonString = runWithFallback(primaryLandmarksModel, fallbackLandmarksModel) { model ->
            collectModelText(model, prompt)
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Empty landmarks response from Gemini.")
        }

        val root = JSONObject(jsonString.trim())
        val array = root.optJSONArray("landmarks") ?: return emptyList()
        val results = mutableListOf<Landmark>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val name = item.optString("name").takeIf { it.isNotBlank() } ?: continue
            val categoryStr = item.optString("category", "CULTURAL")
            val category = LandmarkCategory.entries.firstOrNull { it.name == categoryStr }
                ?: LandmarkCategory.CULTURAL
            results += Landmark(
                id = "${city.id}_lm_${name.lowercase().replace(Regex("[^a-z0-9]+"), "_")}",
                cityId = city.id,
                name = name,
                category = category,
                photoUrl = "",
                description = item.optString("description", ""),
                historicalSignificance = item.optString("historicalSignificance", ""),
                address = item.optString("address", city.name),
                latitude = item.optDouble("latitude", city.latitude),
                longitude = item.optDouble("longitude", city.longitude),
                visitingTips = item.optString("visitingTips", ""),
                estimatedVisitDuration = item.optString("estimatedVisitDuration", "1–2 hours"),
                isSaved = false
            )
        }
        return results
    }

    /**
     * Generates at least 25 essential travel phrases in the city's local language across 5 categories.
     */
    suspend fun generateEssentialPhrases(
        city: CitySummary,
        languageCode: String,
        languageName: String
    ): List<PhraseItem> {
        val prompt = "Generate exactly 25 essential travel phrases for visiting ${city.name}, ${city.country} " +
            "in $languageName (language code: $languageCode). Include 5 phrases in each of the 5 categories: " +
            "GREETINGS (e.g., Hello, Good morning, Thank you, Excuse me, Goodbye), " +
            "RESTAURANTS (e.g., Can I see the menu?, Water please, Delicious, The bill please, Vegetarian?), " +
            "TRANSPORTATION (e.g., Where is the station?, Take me here, How far is it?, Stop here, Airport), " +
            "SHOPPING (e.g., How much does this cost?, Too expensive, Can I pay by card?, Just looking, Receipt please), " +
            "EMERGENCY (e.g., I need help, Where is the hospital?, Call the police, I am lost, Do you speak English?). " +
            "Include accurate $languageName script and a clear phonetic pronunciation guide."

        val jsonString = runWithFallback(primaryPhrasesModel, fallbackPhrasesModel) { model ->
            collectModelText(model, prompt)
        }

        if (jsonString.isBlank()) {
            throw IllegalStateException("Empty phrasebook response from Gemini.")
        }

        val root = JSONObject(jsonString.trim())
        val array = root.optJSONArray("phrases") ?: return emptyList()
        val phrases = mutableListOf<PhraseItem>()
        for (i in 0 until array.length()) {
            val item = array.optJSONObject(i) ?: continue
            val categoryStr = item.optString("category", "GREETINGS")
            val category = PhraseCategory.entries.firstOrNull { it.name == categoryStr }
                ?: PhraseCategory.GREETINGS
            val english = item.optString("englishText").takeIf { it.isNotBlank() } ?: continue
            phrases += PhraseItem(
                id = "${city.id}_${languageCode}_$i",
                cityId = city.id,
                languageCode = languageCode,
                languageName = languageName,
                category = category,
                englishText = english,
                localText = item.optString("localText", english),
                pronunciation = item.optString("pronunciation", ""),
                isSaved = false
            )
        }
        return phrases
    }

    /**
     * Translates arbitrary text using fast gemini-3.5-flash-lite when ML Kit lacks language support
     * (e.g., Amharic) or when phonetic pronunciation is requested.
     */
    suspend fun translateWithPhonetics(
        text: String,
        sourceLanguageName: String,
        targetLanguageName: String
    ): Pair<String, String> {
        val prompt = "Translate the following phrase from $sourceLanguageName to $targetLanguageName " +
            "and provide a clear phonetic pronunciation guide: \"$text\""
        val jsonString = withTimeout(PRIMARY_TIMEOUT_MS) {
            collectModelText(fastTranslationModel, prompt)
        }
        if (jsonString.isBlank()) {
            throw IllegalStateException("Empty translation response from Gemini.")
        }
        val obj = JSONObject(jsonString.trim())
        return obj.optString("translatedText", text) to obj.optString("pronunciation", "")
    }

    private fun parseCityGuideJson(city: CitySummary, jsonString: String): CityGuide {
        val root = JSONObject(jsonString)
        val nameMeaningObj = root.optJSONObject("nameMeaning") ?: JSONObject()
        val historyObj = root.optJSONObject("history") ?: JSONObject()
        val knownForObj = root.optJSONObject("knownFor") ?: JSONObject()
        val insightsObj = root.optJSONObject("travelInsights") ?: JSONObject()

        fun JSONObject.stringList(key: String): List<String> {
            val arr = optJSONArray(key) ?: return emptyList()
            return (0 until arr.length()).mapNotNull { idx -> arr.optString(idx).takeIf { it.isNotBlank() } }
        }

        return CityGuide(
            cityId = city.id,
            cityName = city.name,
            country = city.country,
            region = root.optString("region", city.region),
            population = root.optString("population", "N/A"),
            introduction = root.optString("introduction", ""),
            shortOverview = root.optString("shortOverview", ""),
            nameMeaning = CityNameMeaning(
                meaning = nameMeaningObj.optString("meaning", ""),
                originalLanguage = nameMeaningObj.optString("originalLanguage", city.localLanguageName),
                originStory = nameMeaningObj.optString("originStory", "")
            ),
            history = CityHistory(
                founded = historyObj.optString("founded", ""),
                founder = historyObj.optString("founder", "Historical records vary"),
                historicalEvents = historyObj.stringList("historicalEvents"),
                significance = historyObj.optString("significance", "")
            ),
            knownFor = KnownForSummary(
                culturalImportance = knownForObj.optString("culturalImportance", ""),
                cuisine = knownForObj.optString("cuisine", ""),
                touristAppeal = knownForObj.optString("touristAppeal", ""),
                artsAndMusic = knownForObj.optString("artsAndMusic", ""),
                economyAndTraditions = knownForObj.optString("economyAndTraditions", "")
            ),
            travelInsights = TravelInsights(
                bestTimeToVisit = insightsObj.optString("bestTimeToVisit", ""),
                mustTryFoods = insightsObj.stringList("mustTryFoods"),
                localCustoms = insightsObj.stringList("localCustoms"),
                culturalEtiquette = insightsObj.optString("culturalEtiquette", ""),
                transportationGuide = insightsObj.optString("transportationGuide", ""),
                safetyTips = insightsObj.stringList("safetyTips"),
                localFestivals = insightsObj.stringList("localFestivals"),
                hiddenGems = insightsObj.stringList("hiddenGems"),
                thingsToAvoid = insightsObj.stringList("thingsToAvoid")
            ),
            detectedLanguageName = root.optString("detectedLanguageName", city.localLanguageName),
            detectedLanguageCode = root.optString("detectedLanguageCode", city.localLanguageCode),
            generatedAtEpochMs = System.currentTimeMillis(),
            isFromCache = false
        )
    }
}
