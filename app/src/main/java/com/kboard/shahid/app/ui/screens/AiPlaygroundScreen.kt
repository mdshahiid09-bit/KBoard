package com.kboard.shahid.app.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kboard.shahid.app.AppContainer
import com.kboard.shahid.app.ai.AiMessage
import com.kboard.shahid.app.ai.AiResult
import com.kboard.shahid.app.ai.ToneStyle
import com.kboard.shahid.app.data.preferences.AppSettings
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiPlaygroundScreen(
    container: AppContainer,
    settings: AppSettings,
    onBack: () -> Unit,
    onOpenAiSettings: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var inputText by remember { mutableStateOf("kal milte hai yaar, mujhe bohot kaam hai aaj") }
    var outputText by remember { mutableStateOf("") }
    var selectedTone by remember { mutableStateOf(ToneStyle.FRIENDLY) }
    var loading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun runTask(block: suspend () -> Unit) {
        scope.launch {
            loading = true
            errorMsg = null
            block()
            loading = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("AI Playground") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { pad ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                label = { Text("Test Input (English, Hindi, or Hinglish)") },
                minLines = 3,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    enabled = !loading,
                    onClick = {
                        runTask {
                            when (val r = container.aiService.translate(inputText, settings.ai.translateTarget, settings.ai.hindiScript)) {
                                is AiResult.Success -> outputText = "[${r.data.detectedLanguage} → ${settings.ai.translateTarget.displayName}]\n${r.data.translatedText}"
                                is AiResult.Failure -> errorMsg = r.error.message
                            }
                        }
                    }
                ) { Text("Translate") }

                Button(
                    enabled = !loading,
                    onClick = {
                        runTask {
                            when (val r = container.aiService.fixGrammar(inputText)) {
                                is AiResult.Success -> outputText = r.data
                                is AiResult.Failure -> errorMsg = r.error.message
                            }
                        }
                    }
                ) { Text("Grammar Fix") }

                Button(
                    enabled = !loading,
                    onClick = {
                        runTask {
                            when (val r = container.aiService.rewriteTone(inputText, selectedTone)) {
                                is AiResult.Success -> outputText = "[${selectedTone.label}]\n${r.data}"
                                is AiResult.Failure -> errorMsg = r.error.message
                            }
                        }
                    }
                ) { Text("Tone Rewrite") }

                Button(
                    enabled = !loading,
                    onClick = {
                        runTask {
                            when (val r = container.aiService.smartReply(inputText, settings.ai.translateTarget)) {
                                is AiResult.Success -> outputText = r.data.replies.mapIndexed { i, s -> "${i + 1}. $s" }.joinToString("\n")
                                is AiResult.Failure -> errorMsg = r.error.message
                            }
                        }
                    }
                ) { Text("Smart Reply") }

                Button(
                    enabled = !loading,
                    onClick = {
                        runTask {
                            when (val r = container.aiService.chat(listOf(AiMessage("user", inputText)))) {
                                is AiResult.Success -> outputText = r.data
                                is AiResult.Failure -> errorMsg = r.error.message
                            }
                        }
                    }
                ) { Text("AI Chat") }
            }

            // Tone selector row
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                ToneStyle.entries.forEach { t ->
                    FilterChip(selected = selectedTone == t, onClick = { selectedTone = t }, label = { Text(t.label) })
                }
            }

            if (loading) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Calling ${settings.ai.activeProvider.displayName}…")
                }
            }

            errorMsg?.let { err ->
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(err, color = MaterialTheme.colorScheme.error)
                        OutlinedButton(onClick = onOpenAiSettings) { Text("Open AI & Services Settings") }
                    }
                }
            }

            if (outputText.isNotBlank()) {
                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("Result", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(outputText, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        }
    }
}
