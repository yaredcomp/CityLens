package com.example.presentation.language

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.domain.model.PhraseCategory
import com.example.domain.model.PhraseItem
import com.example.domain.model.UiResource
import com.example.presentation.components.EmptyAtlasCard
import com.example.presentation.components.ErrorStateCard
import com.example.presentation.components.ShimmerBox

/**
 * Local Language Assistant featuring 25+ categorized essential travel phrases,
 * TTS pronunciation, live SpeechRecognizer voice dictation, and ML Kit / Gemini translation.
 */
@Composable
fun LanguageScreen(
    uiState: LanguageUiState,
    onSelectSubTab: (LanguageSubTab) -> Unit,
    onSelectCategory: (PhraseCategory) -> Unit,
    onToggleSavePhrase: (PhraseItem) -> Unit,
    onSpeak: (text: String, langCode: String, pronunciation: String) -> Unit,
    onRefreshPhrases: () -> Unit,
    onInputTextChanged: (String) -> Unit,
    onSwapDirection: () -> Unit,
    onTranslate: () -> Unit,
    onStartSpeech: () -> Unit,
    onStopSpeech: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onStartSpeech()
        } else {
            Toast.makeText(context, R.string.mic_permission_rationale, Toast.LENGTH_LONG).show()
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .testTag("language_screen_root")
    ) {
        if (uiState.activeCity == null) {
            Box(modifier = Modifier.padding(16.dp)) {
                EmptyAtlasCard(
                    title = "Local Language Assistant",
                    subtitle = stringResource(R.string.empty_state_hint)
                )
            }
            return
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "${stringResource(R.string.language_detected_prefix)} ${uiState.localLanguageName}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.testTag("detected_language_badge")
                    )
                    Text(
                        text = "${uiState.activeCity.name} Companion",
                        style = MaterialTheme.typography.headlineMedium
                    )
                }
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = uiState.activeSubTab == LanguageSubTab.PHRASEBOOK,
                    onClick = { onSelectSubTab(LanguageSubTab.PHRASEBOOK) },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    modifier = Modifier.testTag("language_phrasebook_tab")
                ) {
                    Text(stringResource(R.string.language_phrasebook_tab))
                }
                SegmentedButton(
                    selected = uiState.activeSubTab == LanguageSubTab.TRANSLATOR,
                    onClick = { onSelectSubTab(LanguageSubTab.TRANSLATOR) },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    modifier = Modifier.testTag("language_translator_tab")
                ) {
                    Text(stringResource(R.string.language_translator_tab))
                }
            }
        }

        when (uiState.activeSubTab) {
            LanguageSubTab.PHRASEBOOK -> PhrasebookPane(
                uiState = uiState,
                onSelectCategory = onSelectCategory,
                onToggleSave = onToggleSavePhrase,
                onSpeak = onSpeak,
                onCopy = { text -> copyToClipboard(context, text) },
                onRefresh = onRefreshPhrases
            )

            LanguageSubTab.TRANSLATOR -> LiveTranslatorPane(
                uiState = uiState,
                onInputChanged = onInputTextChanged,
                onSwapDirection = onSwapDirection,
                onTranslate = onTranslate,
                onMicClick = {
                    if (uiState.isListeningSpeech) {
                        onStopSpeech()
                    } else {
                        val hasAudio = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                        if (hasAudio) {
                            onStartSpeech()
                        } else {
                            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                },
                onSpeak = onSpeak,
                onCopy = { text -> copyToClipboard(context, text) }
            )
        }
    }
}

@Composable
private fun PhrasebookPane(
    uiState: LanguageUiState,
    onSelectCategory: (PhraseCategory) -> Unit,
    onToggleSave: (PhraseItem) -> Unit,
    onSpeak: (String, String, String) -> Unit,
    onCopy: (String) -> Unit,
    onRefresh: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(PhraseCategory.entries) { category ->
                FilterChip(
                    selected = uiState.selectedCategory == category,
                    onClick = { onSelectCategory(category) },
                    label = { Text(category.displayName) },
                    modifier = Modifier.testTag("phrase_category_${category.name.lowercase()}")
                )
            }
        }

        when (val res = uiState.phrasesResource) {
            is UiResource.Idle, is UiResource.Loading, is UiResource.Streaming -> {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    repeat(5) {
                        ShimmerBox(modifier = Modifier.fillMaxWidth().height(92.dp))
                    }
                }
            }
            is UiResource.Error -> {
                Box(modifier = Modifier.padding(16.dp)) {
                    ErrorStateCard(message = res.message, onRetry = onRefresh)
                }
            }
            is UiResource.Success -> {
                val phrases = uiState.filteredPhrases
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("phrasebook_list"),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(phrases, key = { it.id }) { phrase ->
                        PhraseCard(
                            phrase = phrase,
                            onCopy = { onCopy(phrase.localText) },
                            onSpeak = {
                                onSpeak(phrase.localText, phrase.languageCode, phrase.pronunciation)
                            },
                            onToggleSave = { onToggleSave(phrase) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PhraseCard(
    phrase: PhraseItem,
    onCopy: () -> Unit,
    onSpeak: () -> Unit,
    onToggleSave: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = MaterialTheme.shapes.medium,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = phrase.category.displayName,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                IconButton(onClick = onToggleSave) {
                    Icon(
                        imageVector = if (phrase.isSaved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                        contentDescription = "Save phrase",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Text(
                text = phrase.englishText,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = phrase.localText,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.primary
            )
            if (phrase.pronunciation.isNotBlank()) {
                Text(
                    text = "Pronunciation: ${phrase.pronunciation}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCopy,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.language_copy))
                }
                Button(
                    onClick = onSpeak,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(stringResource(R.string.language_speak))
                }
            }
        }
    }
}

@Composable
private fun LiveTranslatorPane(
    uiState: LanguageUiState,
    onInputChanged: (String) -> Unit,
    onSwapDirection: () -> Unit,
    onTranslate: () -> Unit,
    onMicClick: () -> Unit,
    onSpeak: (String, String, String) -> Unit,
    onCopy: (String) -> Unit
) {
    val sourceLabel = if (uiState.isEnglishToLocal) "English" else uiState.localLanguageName
    val targetLabel = if (uiState.isEnglishToLocal) uiState.localLanguageName else "English"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(sourceLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                IconButton(
                    onClick = onSwapDirection,
                    modifier = Modifier.testTag("swap_languages_button")
                ) {
                    Icon(
                        Icons.Filled.SwapHoriz,
                        contentDescription = stringResource(R.string.language_swap_action),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                Text(targetLabel, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
        }

        OutlinedTextField(
            value = uiState.inputText,
            onValueChange = onInputChanged,
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp)
                .testTag("translator_input_field"),
            placeholder = { Text(stringResource(R.string.language_translate_hint)) },
            shape = RoundedCornerShape(16.dp)
        )

        if (!uiState.speechError.isNullOrBlank()) {
            Text(
                text = uiState.speechError,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onMicClick,
                modifier = Modifier
                    .weight(1f)
                    .testTag("translator_mic_button")
            ) {
                Icon(
                    imageVector = if (uiState.isListeningSpeech) Icons.Filled.Stop else Icons.Filled.Mic,
                    contentDescription = stringResource(R.string.language_mic_action)
                )
                Spacer(Modifier.width(6.dp))
                Text(if (uiState.isListeningSpeech) "Listening…" else stringResource(R.string.language_mic_action))
            }
            Button(
                onClick = onTranslate,
                modifier = Modifier
                    .weight(1f)
                    .testTag("translator_submit_button")
            ) {
                Icon(Icons.Filled.Translate, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.language_translate_action))
            }
        }

        if (uiState.isListeningSpeech) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.GraphicEq, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text("Listening for speech in $sourceLabel…", style = MaterialTheme.typography.bodySmall)
            }
        }

        when (val res = uiState.translationResource) {
            is UiResource.Idle -> Unit
            is UiResource.Loading, is UiResource.Streaming -> {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }
            is UiResource.Error -> {
                ErrorStateCard(message = res.message, onRetry = onTranslate)
            }
            is UiResource.Success -> {
                val result = res.data
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("translation_result_card")
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = result.engineName.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        Text(
                            text = result.translatedText,
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                        if (result.pronunciation.isNotBlank()) {
                            Text(
                                text = "Pronunciation: ${result.pronunciation}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { onCopy(result.translatedText) }) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.language_copy))
                            }
                            Button(
                                onClick = {
                                    onSpeak(result.translatedText, result.targetLanguageCode, result.pronunciation)
                                }
                            ) {
                                Icon(Icons.AutoMirrored.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(stringResource(R.string.language_speak))
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText("CityLens Phrase", text))
    Toast.makeText(context, R.string.language_copied_toast, Toast.LENGTH_SHORT).show()
}
