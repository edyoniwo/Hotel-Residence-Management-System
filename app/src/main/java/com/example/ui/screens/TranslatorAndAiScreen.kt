package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.core.AppLanguage
import com.example.core.LocalizationCatalog
import com.example.core.LocalizedLabels
import com.example.data.model.TranslationLog
import com.example.ui.AiPanelState
import com.example.ui.UiState

@Composable
fun TranslatorAndAiScreen(
    labels: LocalizedLabels,
    translatorState: AiPanelState,
    conciergeState: AiPanelState,
    historyState: UiState<List<TranslationLog>>,
    onTranslate: (String, AppLanguage) -> Unit,
    onAskConcierge: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var sourceText by remember { mutableStateOf("Welcome! Your digital room key is ready.") }
    var targetLang by remember { mutableStateOf(AppLanguage.FRENCH) }
    var conciergePrompt by remember { mutableStateOf("") }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = modifier.fillMaxSize()
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.Translate, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(labels.translatorTitle, style = MaterialTheme.typography.titleLarge)
                    }
                    Text(
                        "Hybrid Engine: Offline Hospitality Phrasebook (0ms, no Wi-Fi) + Gemini Cloud AI for custom guest dialogue.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    // Preset Offline-Capable Hospitality Phrases
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LocalizationCatalog.offlineHospitalityPhrasebook.keys.forEachIndexed { idx, phrase ->
                            FilterChip(
                                selected = sourceText == phrase,
                                onClick = { sourceText = phrase },
                                label = { Text("Preset ${idx + 1}") }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = sourceText,
                        onValueChange = { sourceText = it },
                        label = { Text("Staff or Guest Message") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("translator_input")
                    )

                    Text("Target Guest Language", style = MaterialTheme.typography.labelMedium)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.take(3).forEach { lang ->
                            FilterChip(
                                selected = targetLang == lang,
                                onClick = { targetLang = lang },
                                label = { Text(lang.displayName) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        AppLanguage.entries.drop(3).forEach { lang ->
                            FilterChip(
                                selected = targetLang == lang,
                                onClick = { targetLang = lang },
                                label = { Text(lang.displayName) }
                            )
                        }
                    }

                    Button(
                        onClick = { onTranslate(sourceText, targetLang) },
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("translate_button")
                    ) {
                        Text("Translate to ${targetLang.displayName}")
                    }

                    AiResultBox(state = translatorState)
                }
            }
        }

        // AI Concierge & Operations Assistant
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("Gemini AI Concierge & Ops Desk", style = MaterialTheme.typography.titleLarge)
                    }
                    OutlinedTextField(
                        value = conciergePrompt,
                        onValueChange = { conciergePrompt = it },
                        label = { Text("Ask AI about lease renewals, VIP welcome, or yield strategy") },
                        modifier = Modifier.fillMaxWidth().testTag("concierge_input")
                    )
                    OutlinedButton(
                        onClick = { onAskConcierge(conciergePrompt) },
                        modifier = Modifier.fillMaxWidth().height(48.dp).testTag("concierge_button")
                    ) {
                        Text("Generate AI Response")
                    }
                    AiResultBox(state = conciergeState)
                }
            }
        }

        item {
            Text("Recent Translation History", style = MaterialTheme.typography.titleMedium)
        }

        when (historyState) {
            is UiState.Success -> {
                items(historyState.data, key = { it.id }) { log ->
                    Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                        Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("-> ${log.targetLang.uppercase()}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                Text(log.mode, style = MaterialTheme.typography.labelSmall)
                            }
                            Text(log.sourceText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(log.translatedText, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
            }
            is UiState.Error -> item {
                Text(historyState.message, color = MaterialTheme.colorScheme.error)
            }
            UiState.Loading -> Unit
        }
    }
}

@Composable
private fun AiResultBox(state: AiPanelState) {
    when (state) {
        AiPanelState.Idle -> Unit
        AiPanelState.Loading -> Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(vertical = 8.dp)
        ) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            Text("Streaming response...", style = MaterialTheme.typography.bodyMedium)
        }
        is AiPanelState.Streaming -> ResultSurface(state.text, state.mode)
        is AiPanelState.Done -> ResultSurface(state.text, state.mode)
        is AiPanelState.Error -> Surface(
            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(state.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(12.dp))
        }
    }
}

@Composable
private fun ResultSurface(text: String, mode: String) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(mode, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            Text(text, style = MaterialTheme.typography.bodyLarge)
        }
    }
}
