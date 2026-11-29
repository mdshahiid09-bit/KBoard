package com.kboard.shahid.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kboard.shahid.app.AppContainer
import com.kboard.shahid.app.data.preferences.AppSettings
import com.kboard.shahid.app.data.preferences.KeyboardHeight
import com.kboard.shahid.app.data.preferences.OneHandedMode
import com.kboard.shahid.app.data.preferences.TypingSettings
import com.kboard.shahid.app.data.preferences.VoiceLanguage
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TypingSettingsScreen(
    container: AppContainer,
    settings: AppSettings,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val typing = settings.typing

    fun update(block: (TypingSettings) -> TypingSettings) {
        scope.launch { container.settingsRepository.updateSettings { it.copy(typing = block(it.typing)) } }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Typing Settings") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } }
            )
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Smart Typing", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    SettingSwitch("Autocorrect on Space", typing.autocorrect) { v -> update { it.copy(autocorrect = v) } }
                    SettingSwitch("Auto-Capitalization", typing.autoCaps) { v -> update { it.copy(autoCaps = v) } }
                    SettingSwitch("Double-Space Period (\". \")", typing.doubleSpacePeriod) { v -> update { it.copy(doubleSpacePeriod = v) } }
                    SettingSwitch("Show Number Row", typing.showNumberRow) { v -> update { it.copy(showNumberRow = v) } }
                    SettingSwitch("Key Press Preview Popup", typing.showKeyPreview) { v -> update { it.copy(showKeyPreview = v) } }
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Layout & Ergonomics", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Keyboard Height", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KeyboardHeight.entries.forEach { h ->
                            FilterChip(selected = typing.keyboardHeight == h, onClick = { update { it.copy(keyboardHeight = h) } }, label = { Text(h.label) })
                        }
                    }
                    Text("One-Handed Mode", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OneHandedMode.entries.forEach { m ->
                            FilterChip(selected = typing.oneHandedMode == m, onClick = { update { it.copy(oneHandedMode = m) } }, label = { Text(m.label) })
                        }
                    }
                    Text("Long-Press Delay: ${typing.longPressDelayMs} ms")
                    Slider(
                        value = typing.longPressDelayMs.toFloat(),
                        onValueChange = { v -> update { it.copy(longPressDelayMs = v.toInt()) } },
                        valueRange = 200f..600f
                    )
                }
            }

            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Voice Typing", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        VoiceLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = typing.voiceLanguage == lang,
                                onClick = { update { it.copy(voiceLanguage = lang) } },
                                label = { Text(lang.label.substringBefore(" ")) }
                            )
                        }
                    }
                    SettingSwitch("Voice → Translate by default", typing.voiceTranslateEnabled) { v ->
                        update { it.copy(voiceTranslateEnabled = v) }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitch(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
