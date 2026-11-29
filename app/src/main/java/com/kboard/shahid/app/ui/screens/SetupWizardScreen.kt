package com.kboard.shahid.app.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.kboard.shahid.app.AppContainer
import com.kboard.shahid.app.data.preferences.AiProviderType
import com.kboard.shahid.app.util.ImeStatusHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun SetupWizardScreen(
    container: AppContainer,
    initialStep: Int,
    onDone: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var step by remember { mutableIntStateOf(initialStep.coerceIn(0, 4)) }
    var isEnabled by remember { mutableStateOf(ImeStatusHelper.isKBoardEnabled(context)) }
    var isDefault by remember { mutableStateOf(ImeStatusHelper.isKBoardDefault(context)) }
    var micGranted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var selectedProvider by remember { mutableStateOf(AiProviderType.GEMINI) }
    var apiKeyInput by remember { mutableStateOf("") }

    val micLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        micGranted = granted
        if (granted && step == 2) step = 3
    }

    // Auto-detect Enable & Default status whenever returning to the app
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                isEnabled = ImeStatusHelper.isKBoardEnabled(context)
                isDefault = ImeStatusHelper.isKBoardDefault(context)
                micGranted = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED
                if (step == 0 && isEnabled) step = 1
                if (step == 1 && isDefault) step = 2
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Poll briefly while on step 1 since InputMethodPicker doesn't pause the Activity
    LaunchedEffect(step) {
        if (step == 1) {
            repeat(60) {
                delay(500)
                if (ImeStatusHelper.isKBoardDefault(context)) {
                    isDefault = true
                    step = 2
                    return@LaunchedEffect
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Column {
            Text("Setup KBoard", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))
            Text(
                text = if (step < 4) "Step ${step + 1} of 4" else "All set!",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            LinearProgressIndicator(
                progress = { ((step + 1).coerceAtMost(4)) / 4f },
                modifier = Modifier.fillMaxWidth()
            )
        }

        AnimatedContent(targetState = step, label = "wizardStep") { current ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    when (current) {
                        0 -> {
                            Icon(Icons.Rounded.Keyboard, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
                            Text("1. Enable KBoard", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("Open Android's On-screen Keyboard settings and turn on KBoard AI Keyboard. We'll detect it automatically when you come back.")
                            if (isEnabled) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Text("KBoard is enabled!", fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Button(
                                onClick = { ImeStatusHelper.openInputMethodSettings(context) },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Open Keyboard Settings") }
                        }

                        1 -> {
                            Icon(Icons.Rounded.Keyboard, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
                            Text("2. Set as Default Keyboard", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("Pick KBoard from the input method chooser so it appears across all your apps.")
                            if (isDefault) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Text("KBoard is your default keyboard!", fontWeight = FontWeight.SemiBold)
                                }
                            }
                            Button(
                                onClick = { ImeStatusHelper.showInputMethodPicker(context) },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text("Choose Input Method") }
                        }

                        2 -> {
                            Icon(Icons.Rounded.Mic, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
                            Text("3. Microphone Permission (Optional)", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("Allow microphone access for English, Hindi, and Voice → Translate typing right from the keyboard.")
                            if (micGranted) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Microphone permission granted!", fontWeight = FontWeight.SemiBold)
                                }
                            } else {
                                Button(
                                    onClick = { micLauncher.launch(Manifest.permission.RECORD_AUDIO) },
                                    modifier = Modifier.fillMaxWidth()
                                ) { Text("Grant Microphone Permission") }
                            }
                        }

                        3 -> {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(40.dp))
                            Text("4. Connect an AI Provider (Optional)", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("Add an API key for live translation, grammar fix, tone rewrite, smart reply, and AI chat. Keys are encrypted in Android Keystore.")
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(AiProviderType.GEMINI, AiProviderType.GROQ, AiProviderType.OPENROUTER).forEach { p ->
                                    FilterChip(
                                        selected = selectedProvider == p,
                                        onClick = { selectedProvider = p },
                                        label = { Text(p.displayName) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = apiKeyInput,
                                onValueChange = { apiKeyInput = it },
                                label = { Text("${selectedProvider.displayName} API Key") },
                                visualTransformation = PasswordVisualTransformation(),
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    scope.launch {
                                        if (apiKeyInput.isNotBlank()) {
                                            container.settingsRepository.saveApiKey(selectedProvider.name, apiKeyInput)
                                            container.settingsRepository.updateSettings {
                                                it.copy(
                                                    onboardingCompleted = true,
                                                    ai = it.ai.copy(activeProvider = selectedProvider)
                                                )
                                            }
                                        } else {
                                            container.settingsRepository.updateSettings { it.copy(onboardingCompleted = true) }
                                        }
                                        step = 4
                                    }
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) { Text(if (apiKeyInput.isNotBlank()) "Save Key & Finish" else "Finish Setup") }
                        }

                        else -> {
                            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(56.dp))
                            Text("KBoard is Ready!", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            Text("Start typing in any app. You can customize themes, AI providers, and shortcuts anytime from the companion app.")
                            Button(onClick = onDone, modifier = Modifier.fillMaxWidth()) {
                                Text("Go to Home")
                            }
                        }
                    }
                }
            }
        }

        if (step < 4) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (step > 0) {
                    OutlinedButton(onClick = { step -= 1 }) { Text("Back") }
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                TextButton(
                    onClick = {
                        if (step < 3) {
                            step += 1
                        } else {
                            scope.launch {
                                container.settingsRepository.updateSettings { it.copy(onboardingCompleted = true) }
                                onDone()
                            }
                        }
                    }
                ) {
                    Text(if (step == 3) "Skip & Finish" else "Next / Skip")
                }
            }
        } else {
            Spacer(Modifier.height(1.dp))
        }
    }
}
