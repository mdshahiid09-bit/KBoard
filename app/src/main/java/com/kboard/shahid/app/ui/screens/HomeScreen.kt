package com.kboard.shahid.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kboard.shahid.app.AppContainer
import com.kboard.shahid.app.data.preferences.AppSettings
import com.kboard.shahid.app.util.ImeStatusHelper
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    container: AppContainer,
    settings: AppSettings,
    onOpenWizard: () -> Unit,
    onOpenPlayground: () -> Unit,
    onOpenAiSettings: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var isEnabled by remember { mutableStateOf(ImeStatusHelper.isKBoardEnabled(context)) }
    var isDefault by remember { mutableStateOf(ImeStatusHelper.isKBoardDefault(context)) }
    var tryText by remember { mutableStateOf("") }

    val activeKeyId = settings.ai.activeProviderKeyId()
    val aiConnected by container.settingsRepository.observeApiKeyPresence(activeKeyId).collectAsState(initial = false)

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isEnabled = ImeStatusHelper.isKBoardEnabled(context)
                isDefault = ImeStatusHelper.isKBoardDefault(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("KBoard", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)

        // Status cards
        StatusCard(
            title = "Keyboard Enabled",
            subtitle = if (isEnabled) "Active in system settings" else "Tap to enable in Android settings",
            ok = isEnabled,
            actionLabel = if (isEnabled) null else "Enable",
            onAction = { ImeStatusHelper.openInputMethodSettings(context) }
        )
        StatusCard(
            title = "Default Keyboard",
            subtitle = if (isDefault) "KBoard is your active keyboard" else "Tap to switch default keyboard",
            ok = isDefault,
            actionLabel = if (isDefault) null else "Switch",
            onAction = { ImeStatusHelper.showInputMethodPicker(context) }
        )
        StatusCard(
            title = "AI Provider (${settings.ai.activeProvider.displayName})",
            subtitle = if (aiConnected) "API key configured & encrypted" else "Add an API key to unlock AI tools",
            ok = aiConnected,
            actionLabel = if (aiConnected) "Manage" else "Set Key",
            onAction = onOpenAiSettings
        )

        // Quick actions
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onOpenPlayground, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("AI Playground")
            }
            OutlinedButton(onClick = onOpenWizard, modifier = Modifier.weight(1f)) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                Spacer(Modifier.width(6.dp))
                Text("Setup Wizard")
            }
        }

        // Try Keyboard field
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Keyboard, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("Try KBoard", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                OutlinedTextField(
                    value = tryText,
                    onValueChange = { tryText = it },
                    placeholder = { Text("Tap here to test typing, Hinglish suggestions & AI toolbar…") },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Quick toggles
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Quick Toggles", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                QuickToggleRow("Incognito Mode", settings.privacy.incognitoMode) { v ->
                    scope.launch { container.settingsRepository.updateSettings { it.copy(privacy = it.privacy.copy(incognitoMode = v)) } }
                }
                QuickToggleRow("Number Row", settings.typing.showNumberRow) { v ->
                    scope.launch { container.settingsRepository.updateSettings { it.copy(typing = it.typing.copy(showNumberRow = v)) } }
                }
                QuickToggleRow("Autocorrect", settings.typing.autocorrect) { v ->
                    scope.launch { container.settingsRepository.updateSettings { it.copy(typing = it.typing.copy(autocorrect = v)) } }
                }
                QuickToggleRow("RGB Keyboard Border", settings.theme.rgbBorderEnabled) { v ->
                    scope.launch { container.settingsRepository.updateSettings { it.copy(theme = it.theme.copy(rgbBorderEnabled = v)) } }
                }
            }
        }
    }
}

@Composable
private fun StatusCard(
    title: String,
    subtitle: String,
    ok: Boolean,
    actionLabel: String?,
    onAction: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (ok) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
            else MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Icon(
                    imageVector = if (ok) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                    contentDescription = null,
                    tint = if (ok) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                )
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(title, fontWeight = FontWeight.SemiBold)
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            if (actionLabel != null) {
                OutlinedButton(onClick = onAction) { Text(actionLabel) }
            }
        }
    }
}

@Composable
private fun QuickToggleRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
