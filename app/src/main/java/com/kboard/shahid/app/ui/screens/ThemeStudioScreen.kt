package com.kboard.shahid.app.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kboard.shahid.app.AppContainer
import com.kboard.shahid.app.data.preferences.AppSettings
import com.kboard.shahid.app.data.preferences.KeyShape
import com.kboard.shahid.app.data.preferences.SoundPack
import com.kboard.shahid.app.data.preferences.ThemeMode
import com.kboard.shahid.app.data.preferences.ThemePreset
import com.kboard.shahid.app.data.preferences.ThemeSettings
import com.kboard.shahid.app.ime.KeyboardPage
import com.kboard.shahid.app.ime.ShiftState
import com.kboard.shahid.app.ime.ui.KeyGrid
import com.kboard.shahid.app.ui.theme.ThemePresets
import com.kboard.shahid.app.util.ImeStatusHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ThemeStudioScreen(
    container: AppContainer,
    settings: AppSettings
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val theme = settings.theme
    val reduceAnim = remember { ImeStatusHelper.areAnimationsReduced(context) }

    fun updateTheme(block: (ThemeSettings) -> ThemeSettings) {
        scope.launch {
            container.settingsRepository.updateSettings { it.copy(theme = block(it.theme)) }
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch(Dispatchers.IO) {
                try {
                    val dir = File(context.filesDir, "themes").apply { mkdirs() }
                    val out = File(dir, "custom_bg_${System.currentTimeMillis()}.jpg")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        out.outputStream().use { output -> input.copyTo(output) }
                    }
                    // Clean older background files
                    dir.listFiles()?.filter { it != out }?.forEach { it.delete() }
                    val savedUri = Uri.fromFile(out).toString()
                    withContext(Dispatchers.Main) {
                        updateTheme { it.copy(customPhotoUri = savedUri) }
                    }
                } catch (_: Exception) {
                    // ignore copy failure
                }
            }
        }
    }

    val palette = ThemePresets.paletteFor(
        preset = theme.preset,
        materialScheme = MaterialTheme.colorScheme,
        isSystemDark = isSystemInDarkTheme()
    )

    Column(modifier = Modifier.fillMaxSize()) {
        // Live Keyboard Preview pinned at top
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text("Theme Studio", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(6.dp))

            val rgbBorder = if (theme.rgbBorderEnabled && !reduceAnim) {
                val infinite = rememberInfiniteTransition(label = "previewRgb")
                val phase by infinite.animateFloat(
                    initialValue = 0f,
                    targetValue = 360f,
                    animationSpec = infiniteRepeatable(tween(3600, easing = LinearEasing), RepeatMode.Restart),
                    label = "pPhase"
                )
                Modifier.border(
                    2.5.dp,
                    Brush.sweepGradient(
                        listOf(
                            Color.hsv((phase + 0f) % 360f, 0.9f, 1f),
                            Color.hsv((phase + 120f) % 360f, 0.9f, 1f),
                            Color.hsv((phase + 240f) % 360f, 0.9f, 1f),
                            Color.hsv((phase + 0f) % 360f, 0.9f, 1f)
                        )
                    ),
                    RoundedCornerShape(14.dp)
                )
            } else Modifier

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .then(if (palette.backgroundGradient != null) Modifier.background(palette.backgroundGradient) else Modifier.background(palette.background))
                    .then(rgbBorder)
            ) {
                if (!theme.customPhotoUri.isNullOrBlank()) {
                    AsyncImage(
                        model = Uri.parse(theme.customPhotoUri),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .matchParentSize()
                            .blur(theme.photoBlur.dp)
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(Color.Black.copy(alpha = theme.photoDim.coerceIn(0f, 0.85f)))
                    )
                }
                KeyGrid(
                    page = KeyboardPage.QWERTY,
                    shiftState = ShiftState.OFF,
                    showNumberRow = settings.typing.showNumberRow,
                    enterLabel = "↵",
                    keyboardHeight = settings.typing.keyboardHeight,
                    longPressDelayMs = settings.typing.longPressDelayMs,
                    showKeyPreview = settings.typing.showKeyPreview,
                    themeSettings = theme,
                    palette = palette,
                    reduceAnimations = reduceAnim,
                    onKeyPress = {
                        container.soundManager.playClick(theme.soundEnabled, theme.soundPack, theme.soundVolume, false)
                        container.hapticManager.vibrateKey(theme.hapticEnabled, theme.hapticStrength)
                    },
                    onAlternateSelected = {},
                    onBackspaceRepeat = {},
                    onCursorSlide = {}
                )
            }
        }

        // Controls
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Presets
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Preset Themes", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ThemePreset.entries.forEach { preset ->
                            FilterChip(
                                selected = theme.preset == preset,
                                onClick = { updateTheme { it.copy(preset = preset) } },
                                label = { Text(preset.displayName) }
                            )
                        }
                    }

                    Text("App & Material You Mode", style = MaterialTheme.typography.labelLarge)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ThemeMode.entries.forEach { mode ->
                            FilterChip(
                                selected = theme.themeMode == mode,
                                onClick = { updateTheme { it.copy(themeMode = mode) } },
                                label = { Text(mode.label) }
                            )
                        }
                    }
                    ThemeSwitchRow("Material You Dynamic Colors (Android 12+)", theme.useDynamicColor) { v ->
                        updateTheme { it.copy(useDynamicColor = v) }
                    }
                }
            }

            // Custom Photo Background
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Custom Photo Background", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }) { Text("Pick Photo") }
                        if (!theme.customPhotoUri.isNullOrBlank()) {
                            OutlinedButton(onClick = { updateTheme { it.copy(customPhotoUri = null) } }) {
                                Text("Clear Photo")
                            }
                        }
                    }
                    Text("Blur: ${theme.photoBlur.toInt()} dp")
                    Slider(value = theme.photoBlur, onValueChange = { v -> updateTheme { it.copy(photoBlur = v) } }, valueRange = 0f..25f)
                    Text("Dim Overlay: ${(theme.photoDim * 100).toInt()}%")
                    Slider(value = theme.photoDim, onValueChange = { v -> updateTheme { it.copy(photoDim = v) } }, valueRange = 0f..0.85f)
                    Text("Key Opacity: ${(theme.keyTransparency * 100).toInt()}%")
                    Slider(value = theme.keyTransparency, onValueChange = { v -> updateTheme { it.copy(keyTransparency = v) } }, valueRange = 0.25f..1f)
                }
            }

            // Key Style & RGB Effects
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Keys & Animated Effects", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        KeyShape.entries.forEach { shape ->
                            FilterChip(
                                selected = theme.keyShape == shape,
                                onClick = { updateTheme { it.copy(keyShape = shape) } },
                                label = { Text(shape.label) }
                            )
                        }
                    }
                    ThemeSwitchRow("Show Key Borders", theme.showKeyBorder) { v -> updateTheme { it.copy(showKeyBorder = v) } }
                    ThemeSwitchRow("Animated RGB Border", theme.rgbBorderEnabled) { v -> updateTheme { it.copy(rgbBorderEnabled = v) } }
                    ThemeSwitchRow("Key-Press Glow", theme.keyGlowEnabled) { v -> updateTheme { it.copy(keyGlowEnabled = v) } }
                    ThemeSwitchRow("Key Ripple", theme.keyRippleEnabled) { v -> updateTheme { it.copy(keyRippleEnabled = v) } }
                    ThemeSwitchRow("Bouncy Key Scale (Spring)", theme.keyBounceEnabled) { v -> updateTheme { it.copy(keyBounceEnabled = v) } }
                }
            }

            // Sound & Haptics
            Card(modifier = Modifier.fillMaxWidth()) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Sound & Haptics", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    ThemeSwitchRow("Keypress Sound", theme.soundEnabled) { v -> updateTheme { it.copy(soundEnabled = v) } }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        SoundPack.entries.forEach { pack ->
                            FilterChip(
                                selected = theme.soundPack == pack,
                                onClick = {
                                    updateTheme { it.copy(soundPack = pack) }
                                    container.soundManager.playClick(true, pack, theme.soundVolume, false)
                                },
                                label = { Text(pack.label) }
                            )
                        }
                    }
                    Text("Sound Volume: ${(theme.soundVolume * 100).toInt()}%")
                    Slider(value = theme.soundVolume, onValueChange = { v -> updateTheme { it.copy(soundVolume = v) } }, valueRange = 0f..1f)

                    ThemeSwitchRow("Haptic Vibration", theme.hapticEnabled) { v -> updateTheme { it.copy(hapticEnabled = v) } }
                    Text("Haptic Strength: ${(theme.hapticStrength * 100).toInt()}%")
                    Slider(
                        value = theme.hapticStrength,
                        onValueChange = { v -> updateTheme { it.copy(hapticStrength = v) } },
                        onValueChangeFinished = { container.hapticManager.vibrateKey(theme.hapticEnabled, theme.hapticStrength) },
                        valueRange = 0.05f..1f
                    )
                }
            }
        }
    }
}

@Composable
private fun ThemeSwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
