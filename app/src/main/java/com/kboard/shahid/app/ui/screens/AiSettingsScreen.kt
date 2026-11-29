package com.kboard.shahid.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kboard.shahid.app.AppContainer
import com.kboard.shahid.app.ai.AiModelInfo
import com.kboard.shahid.app.ai.AiResult
import com.kboard.shahid.app.data.preferences.AiProviderType
import com.kboard.shahid.app.data.preferences.AppSettings
import com.kboard.shahid.app.data.preferences.CustomProviderConfig
import com.kboard.shahid.app.data.preferences.HindiScript
import com.kboard.shahid.app.data.preferences.TranslateLanguage
import kotlinx.coroutines.launch
import java.util.UUID

private fun recommendedModelsFor(provider: AiProviderType): List<String> = when (provider) {
    AiProviderType.GEMINI -> listOf("gemini-2.5-flash", "gemini-2.5-flash-lite", "gemini-2.5-pro")
    AiProviderType.GROQ -> listOf("llama-3.3-70b-versatile", "llama-3.1-8b-instant")
    AiProviderType.OPENROUTER -> listOf("google/gemini-2.5-flash", "openai/gpt-4o-mini")
    AiProviderType.CUSTOM -> emptyList()
}

@Composable
fun AiSettingsScreen(
    container: AppContainer,
    settings: AppSettings,
    onOpenPlayground: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val ai = settings.ai
    val activeKeyId = ai.activeProviderKeyId()

    var apiKeyField by remember(activeKeyId) { mutableStateOf("") }
    var keySavedNotice by remember(activeKeyId) { mutableStateOf<String?>(null) }
    var showApiKey by remember { mutableStateOf(false) }
    var manualModelField by remember(activeKeyId) { mutableStateOf(ai.manualModels[activeKeyId].orEmpty()) }
    var fetchedModels by remember(activeKeyId) { mutableStateOf<List<AiModelInfo>>(emptyList()) }
    var modelSearch by remember { mutableStateOf("") }
    var modelMenuExpanded by remember { mutableStateOf(false) }
    var fetchingModels by remember { mutableStateOf(false) }
    var testStatus by remember(activeKeyId) { mutableStateOf<String?>(null) }
    var testIsError by remember(activeKeyId) { mutableStateOf(false) }
    var testing by remember { mutableStateOf(false) }
    var advancedExpanded by remember { mutableStateOf(false) }
    var showAddCustomDialog by remember { mutableStateOf(false) }
    var giphyKeyField by remember { mutableStateOf("") }
    var giphySavedNotice by remember { mutableStateOf<String?>(null) }
    var showGiphyKey by remember { mutableStateOf(false) }
    var langMenuOpen by remember { mutableStateOf(false) }

    LaunchedEffect(activeKeyId) {
        apiKeyField = container.settingsRepository.getApiKey(activeKeyId)
        manualModelField = ai.manualModels[activeKeyId].orEmpty()
    }
    LaunchedEffect(Unit) {
        giphyKeyField = container.settingsRepository.getGiphyKey()
    }

    val activeEffectiveModel = ai.resolvedModelFor(
        activeKeyId,
        if (ai.activeProvider == AiProviderType.CUSTOM) {
            ai.customProviders.firstOrNull { it.id == ai.activeCustomProviderId }?.modelId.orEmpty()
        } else ai.activeProvider.defaultModel
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("AI & Services", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            OutlinedButton(
                onClick = onOpenPlayground,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.height(40.dp)
            ) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Playground", maxLines = 1)
            }
        }

        // 1. Active Provider Selector (Uniform equal-width buttons!)
        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Active AI Provider", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(AiProviderType.GEMINI, AiProviderType.GROQ, AiProviderType.OPENROUTER).forEach { provider ->
                        val selected = ai.activeProvider == provider
                        FilterChip(
                            selected = selected,
                            onClick = {
                                scope.launch {
                                    container.settingsRepository.updateSettings {
                                        it.copy(ai = it.ai.copy(activeProvider = provider, activeCustomProviderId = null))
                                    }
                                }
                            },
                            label = {
                                Text(
                                    provider.displayName,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.weight(1f).height(40.dp)
                        )
                    }
                }

                if (ai.customProviders.isNotEmpty()) {
                    Text("Custom Providers", style = MaterialTheme.typography.labelLarge)
                    ai.customProviders.forEach { custom ->
                        val selected = ai.activeProvider == AiProviderType.CUSTOM && ai.activeCustomProviderId == custom.id
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    scope.launch {
                                        container.settingsRepository.updateSettings {
                                            it.copy(ai = it.ai.copy(activeProvider = AiProviderType.CUSTOM, activeCustomProviderId = custom.id))
                                        }
                                    }
                                },
                                label = { Text("${custom.name} (${custom.baseUrl.take(24)})", maxLines = 1) },
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = {
                                scope.launch {
                                    container.settingsRepository.saveApiKey("custom_${custom.id}", "")
                                    container.settingsRepository.updateSettings { cur ->
                                        val remaining = cur.ai.customProviders.filterNot { it.id == custom.id }
                                        cur.copy(
                                            ai = cur.ai.copy(
                                                customProviders = remaining,
                                                activeProvider = if (selected) AiProviderType.GEMINI else cur.ai.activeProvider,
                                                activeCustomProviderId = if (selected) null else cur.ai.activeCustomProviderId
                                            )
                                        )
                                    }
                                }
                            }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Delete custom provider")
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = { showAddCustomDialog = true },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(44.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add Custom OpenAI-Compatible Provider", maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // 2. Provider Key + Recommended Models + Fetch + Manual + Test Connection
        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                val providerLabel = if (ai.activeProvider == AiProviderType.CUSTOM) {
                    ai.customProviders.firstOrNull { it.id == ai.activeCustomProviderId }?.name ?: "Custom"
                } else ai.activeProvider.displayName

                Text("$providerLabel Configuration", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)

                OutlinedTextField(
                    value = apiKeyField,
                    onValueChange = {
                        apiKeyField = it
                        keySavedNotice = null
                    },
                    label = { Text("$providerLabel API Key") },
                    supportingText = {
                        Text(
                            keySavedNotice ?: if (apiKeyField.isNotBlank()) "Masked: ${container.crypto.maskKey(apiKeyField)}" else "Paste your key and tap Save Key"
                        )
                    },
                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showApiKey = !showApiKey }) {
                            Icon(if (showApiKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = "Toggle visibility")
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = {
                        scope.launch {
                            container.settingsRepository.saveApiKey(activeKeyId, apiKeyField.trim())
                            val check = container.settingsRepository.getApiKey(activeKeyId)
                            keySavedNotice = if (apiKeyField.isBlank()) "Key cleared"
                            else if (check.isNotBlank()) "Saved & encrypted in Android Keystore"
                            else "Failed to save key — please retry"
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(44.dp)
                ) {
                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Save API Key")
                }

                // Quick Recommended Model Chips
                val recommended = recommendedModelsFor(ai.activeProvider)
                if (recommended.isNotEmpty()) {
                    Text("Recommended Models (Active: $activeEffectiveModel)", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        recommended.forEach { modelId ->
                            FilterChip(
                                selected = activeEffectiveModel == modelId,
                                onClick = {
                                    manualModelField = ""
                                    scope.launch {
                                        container.settingsRepository.updateSettings {
                                            it.copy(
                                                ai = it.ai.copy(
                                                    selectedModels = it.ai.selectedModels + (activeKeyId to modelId),
                                                    manualModels = it.ai.manualModels - activeKeyId
                                                )
                                            )
                                        }
                                    }
                                },
                                label = { Text(modelId, maxLines = 1) }
                            )
                        }
                    }
                }

                // Equal-width Fetch Models & Test Connection row!
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            scope.launch {
                                fetchingModels = true
                                testStatus = null
                                // Always persist current text box before fetching
                                if (apiKeyField.isNotBlank()) {
                                    container.settingsRepository.saveApiKey(activeKeyId, apiKeyField.trim())
                                }
                                val cfg = container.aiProviderRouter.resolveConfig()
                                when (val res = container.aiProviderRouter.fetchModels(cfg)) {
                                    is AiResult.Success -> {
                                        fetchedModels = res.data
                                        modelMenuExpanded = true
                                        testIsError = false
                                        testStatus = "Loaded ${res.data.size} models. Pick one from the dropdown."
                                    }
                                    is AiResult.Failure -> {
                                        testIsError = true
                                        testStatus = res.error.message
                                    }
                                }
                                fetchingModels = false
                            }
                        },
                        enabled = !fetchingModels,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        if (fetchingModels) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text("Fetch Models", maxLines = 1)
                    }

                    Button(
                        onClick = {
                            scope.launch {
                                testing = true
                                testStatus = null
                                if (apiKeyField.isNotBlank()) {
                                    container.settingsRepository.saveApiKey(activeKeyId, apiKeyField.trim())
                                }
                                val cfg = container.aiProviderRouter.resolveConfig()
                                when (val res = container.aiProviderRouter.testConnection(cfg)) {
                                    is AiResult.Success -> {
                                        testIsError = false
                                        testStatus = "Connected (${res.latencyMs} ms) — Model: ${cfg.modelId}"
                                    }
                                    is AiResult.Failure -> {
                                        testIsError = true
                                        testStatus = res.error.message
                                    }
                                }
                                testing = false
                            }
                        },
                        enabled = !testing,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f).height(46.dp)
                    ) {
                        if (testing) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(6.dp))
                        }
                        Text("Test Connection", maxLines = 1)
                    }
                }

                // Fetched Models Dropdown
                if (fetchedModels.isNotEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { modelMenuExpanded = true },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(44.dp)
                        ) {
                            Text("Selected Model: $activeEffectiveModel ▾", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        DropdownMenu(expanded = modelMenuExpanded, onDismissRequest = { modelMenuExpanded = false }) {
                            OutlinedTextField(
                                value = modelSearch,
                                onValueChange = { modelSearch = it },
                                placeholder = { Text("Search models…") },
                                singleLine = true,
                                modifier = Modifier.padding(8.dp)
                            )
                            fetchedModels.filter {
                                modelSearch.isBlank() || it.id.contains(modelSearch, ignoreCase = true)
                            }.take(30).forEach { model ->
                                DropdownMenuItem(
                                    text = { Text(model.displayName) },
                                    onClick = {
                                        modelMenuExpanded = false
                                        manualModelField = ""
                                        scope.launch {
                                            container.settingsRepository.updateSettings {
                                                it.copy(
                                                    ai = it.ai.copy(
                                                        selectedModels = it.ai.selectedModels + (activeKeyId to model.id),
                                                        manualModels = it.ai.manualModels - activeKeyId
                                                    )
                                                )
                                            }
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                // Manual Model ID override
                OutlinedTextField(
                    value = manualModelField,
                    onValueChange = { value ->
                        manualModelField = value
                        scope.launch {
                            container.settingsRepository.updateSettings {
                                it.copy(ai = it.ai.copy(manualModels = it.ai.manualModels + (activeKeyId to value.trim())))
                            }
                        }
                    },
                    label = { Text("Manual Model ID (optional override)") },
                    placeholder = { Text(ai.activeProvider.defaultModel.ifBlank { "e.g. gemini-2.5-flash" }) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Clear status / error box
                testStatus?.let { status ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (testIsError) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer
                        )
                    ) {
                        Text(
                            text = status,
                            color = if (testIsError) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                // Collapsible Advanced
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { advancedExpanded = !advancedExpanded }
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("Advanced (Temperature & Max Tokens)", style = MaterialTheme.typography.labelLarge)
                    Icon(if (advancedExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, contentDescription = null)
                }
                AnimatedVisibility(visible = advancedExpanded) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Temperature: ${"%.2f".format(ai.temperature)}")
                        Slider(
                            value = ai.temperature,
                            onValueChange = { v ->
                                scope.launch {
                                    container.settingsRepository.updateSettings { it.copy(ai = it.ai.copy(temperature = v)) }
                                }
                            },
                            valueRange = 0f..1.5f
                        )
                        OutlinedTextField(
                            value = ai.maxTokens.toString(),
                            onValueChange = { raw ->
                                val parsed = raw.filter { it.isDigit() }.toIntOrNull()?.coerceIn(128, 4096) ?: return@OutlinedTextField
                                scope.launch {
                                    container.settingsRepository.updateSettings { it.copy(ai = it.ai.copy(maxTokens = parsed)) }
                                }
                            },
                            label = { Text("Max Tokens (128 – 4096)") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }

        // 3. Translate Defaults
        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Translate Defaults", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedButton(
                        onClick = { langMenuOpen = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(44.dp)
                    ) {
                        Text("Target Language: ${ai.translateTarget.displayName} ▾")
                    }
                    DropdownMenu(expanded = langMenuOpen, onDismissRequest = { langMenuOpen = false }) {
                        TranslateLanguage.entries.forEach { lang ->
                            DropdownMenuItem(
                                text = { Text(lang.displayName) },
                                onClick = {
                                    langMenuOpen = false
                                    scope.launch {
                                        container.settingsRepository.updateSettings { it.copy(ai = it.ai.copy(translateTarget = lang)) }
                                    }
                                }
                            )
                        }
                    }
                }
                if (ai.translateTarget == TranslateLanguage.HINDI) {
                    Text("Hindi Output Script", style = MaterialTheme.typography.labelLarge)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HindiScript.entries.forEach { script ->
                            FilterChip(
                                selected = ai.hindiScript == script,
                                onClick = {
                                    scope.launch {
                                        container.settingsRepository.updateSettings { it.copy(ai = it.ai.copy(hindiScript = script)) }
                                    }
                                },
                                label = { Text(script.label, maxLines = 1) },
                                modifier = Modifier.weight(1f).height(40.dp)
                            )
                        }
                    }
                }
            }
        }

        // 4. Giphy API Key
        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Giphy GIF Search", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                OutlinedTextField(
                    value = giphyKeyField,
                    onValueChange = {
                        giphyKeyField = it
                        giphySavedNotice = null
                    },
                    label = { Text("Giphy API Key (Optional)") },
                    supportingText = { giphySavedNotice?.let { Text(it) } },
                    visualTransformation = if (showGiphyKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showGiphyKey = !showGiphyKey }) {
                            Icon(if (showGiphyKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility, contentDescription = null)
                        }
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            container.settingsRepository.saveGiphyKey(giphyKeyField.trim())
                            giphySavedNotice = if (giphyKeyField.isBlank()) "Giphy key cleared" else "Giphy key saved!"
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth().height(44.dp)
                ) { Text("Save Giphy Key") }
            }
        }
    }

    if (showAddCustomDialog) {
        AddCustomProviderDialog(
            onDismiss = { showAddCustomDialog = false },
            onSave = { name, baseUrl, key, model, headers ->
                val id = UUID.randomUUID().toString().take(8)
                val cfg = CustomProviderConfig(id = id, name = name, baseUrl = baseUrl, modelId = model, extraHeaders = headers)
                scope.launch {
                    if (key.isNotBlank()) container.settingsRepository.saveApiKey("custom_$id", key)
                    container.settingsRepository.updateSettings {
                        it.copy(
                            ai = it.ai.copy(
                                customProviders = it.ai.customProviders + cfg,
                                activeProvider = AiProviderType.CUSTOM,
                                activeCustomProviderId = id
                            )
                        )
                    }
                }
                showAddCustomDialog = false
            }
        )
    }
}

@Composable
private fun AddCustomProviderDialog(
    onDismiss: () -> Unit,
    onSave: (String, String, String, String, Map<String, String>) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var baseUrl by remember { mutableStateOf("https://") }
    var apiKey by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("") }
    var extraHeaderLine by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Custom Provider") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Provider Name") }, singleLine = true)
                OutlinedTextField(value = baseUrl, onValueChange = { baseUrl = it }, label = { Text("Base URL (https://.../v1)") }, singleLine = true)
                OutlinedTextField(value = apiKey, onValueChange = { apiKey = it }, label = { Text("API Key") }, visualTransformation = PasswordVisualTransformation(), singleLine = true)
                OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text("Default Model ID") }, singleLine = true)
                OutlinedTextField(value = extraHeaderLine, onValueChange = { extraHeaderLine = it }, label = { Text("Extra Headers (Key:Value)") }, singleLine = true)
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val headers = extraHeaderLine.split(",")
                        .mapNotNull { part ->
                            val idx = part.indexOf(':')
                            if (idx > 0) part.substring(0, idx).trim() to part.substring(idx + 1).trim() else null
                        }.toMap()
                    onSave(name.ifBlank { "Custom" }, baseUrl.trim(), apiKey.trim(), model.trim(), headers)
                },
                enabled = baseUrl.startsWith("https://")
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
