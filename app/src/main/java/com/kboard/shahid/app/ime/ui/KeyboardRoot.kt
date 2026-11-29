package com.kboard.shahid.app.ime.ui

import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.kboard.shahid.app.data.preferences.OneHandedMode
import com.kboard.shahid.app.data.repository.EmojiRepository
import com.kboard.shahid.app.ime.ImeController
import com.kboard.shahid.app.ime.ImePanel
import com.kboard.shahid.app.ui.theme.KBoardTheme
import com.kboard.shahid.app.ui.theme.ThemePresets
import com.kboard.shahid.app.util.ImeStatusHelper

@Composable
fun KeyboardRoot(
    controller: ImeController,
    emojiRepository: EmojiRepository
) {
    val state by controller.state.collectAsState()
    val context = LocalContext.current
    val reduceAnimations = remember { ImeStatusHelper.areAnimationsReduced(context) }

    KBoardTheme(themeSettings = state.settings.theme) {
        val isDark = isSystemInDarkTheme()
        val palette = ThemePresets.paletteFor(
            preset = state.settings.theme.preset,
            materialScheme = MaterialTheme.colorScheme,
            isSystemDark = isDark
        )

        val rgbModifier = if (state.settings.theme.rgbBorderEnabled && !reduceAnimations) {
            val infinite = rememberInfiniteTransition(label = "rgb")
            val phase by infinite.animateFloat(
                initialValue = 0f,
                targetValue = 360f,
                animationSpec = infiniteRepeatable(tween(3600, easing = LinearEasing), RepeatMode.Restart),
                label = "rgbPhase"
            )
            val colors = listOf(
                Color.hsv((phase + 0f) % 360f, 0.9f, 1f),
                Color.hsv((phase + 120f) % 360f, 0.9f, 1f),
                Color.hsv((phase + 240f) % 360f, 0.9f, 1f),
                Color.hsv((phase + 0f) % 360f, 0.9f, 1f)
            )
            Modifier.border(2.5.dp, Brush.sweepGradient(colors), RoundedCornerShape(topStart = 12.dp, topEnd = 12.dp))
        } else {
            Modifier
        }

        val bgModifier = if (palette.backgroundGradient != null) {
            Modifier.background(palette.backgroundGradient)
        } else {
            Modifier.background(palette.background)
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(bgModifier)
                .then(rgbModifier)
                .navigationBarsPadding()
            .animateContentSize()
        ) {
            // Optional Custom Photo Background with blur + dim
            val photoUri = state.settings.theme.customPhotoUri
            if (!photoUri.isNullOrBlank()) {
                AsyncImage(
                    model = Uri.parse(photoUri),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .matchParentSize()
                        .blur(state.settings.theme.photoBlur.dp)
                )
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(Color.Black.copy(alpha = state.settings.theme.photoDim.coerceIn(0f, 0.85f)))
                )
            }

            // One-handed wrapper
            val oneHanded = state.settings.typing.oneHandedMode
            Row(modifier = Modifier.fillMaxWidth()) {
                if (oneHanded == OneHandedMode.RIGHT) {
                    OneHandedSideRail(
                        isDockedRight = true,
                        paletteColor = palette.subText,
                        onSwitchSide = { controller.setOneHandedMode(OneHandedMode.LEFT) },
                        onExpand = { controller.setOneHandedMode(OneHandedMode.OFF) }
                    )
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(bottom = 4.dp)
                ) {
                    // Top Strip (AI toolbar + suggestions / clipboard / undo / error / mic)
                    SuggestionAndAiStrip(
                        state = state,
                        palette = palette,
                        controller = controller
                    )

                    // Live Translate Bar (above keyboard)
                    AnimatedVisibility(visible = state.liveTranslateOpen && !state.isPasswordField) {
                        LiveTranslateBar(
                            state = state,
                            palette = palette,
                            controller = controller
                        )
                    }

                    // Active panel / Keyboard body
                    AnimatedContent(
                        targetState = state.activePanel,
                        label = "imePanelTransition"
                    ) { panel ->
                        when (panel) {
                            ImePanel.VOICE -> VoiceTypingOverlay(state, palette, controller)
                            ImePanel.CLIPBOARD -> ClipboardPanel(state, palette, controller)
                            ImePanel.TONE_REWRITE -> ToneRewritePanel(state, palette, controller)
                            ImePanel.EMOJI -> Column {
                                EmojiPanel(state, emojiRepository, palette, controller)
                                if (state.emojiSearchFocused) {
                                    KeyGrid(
                                        page = state.page,
                                        shiftState = state.shiftState,
                                        showNumberRow = false,
                                        enterLabel = "Done",
                                        keyboardHeight = state.settings.typing.keyboardHeight,
                                        longPressDelayMs = state.settings.typing.longPressDelayMs,
                                        showKeyPreview = state.settings.typing.showKeyPreview,
                                        themeSettings = state.settings.theme,
                                        palette = palette,
                                        reduceAnimations = reduceAnimations,
                                        onKeyPress = { controller.onKeyPress(it) },
                                        onAlternateSelected = { controller.onAlternateSelected(it) },
                                        onBackspaceRepeat = { controller.handleBackspace() },
                                        onCursorSlide = { controller.moveCursorBy(it) }
                                    )
                                }
                            }
                            ImePanel.GIF -> Column {
                                GifPanel(state, palette, controller)
                                if (state.gifSearchFocused) {
                                    KeyGrid(
                                        page = state.page,
                                        shiftState = state.shiftState,
                                        showNumberRow = false,
                                        enterLabel = "Search",
                                        keyboardHeight = state.settings.typing.keyboardHeight,
                                        longPressDelayMs = state.settings.typing.longPressDelayMs,
                                        showKeyPreview = state.settings.typing.showKeyPreview,
                                        themeSettings = state.settings.theme,
                                        palette = palette,
                                        reduceAnimations = reduceAnimations,
                                        onKeyPress = { controller.onKeyPress(it) },
                                        onAlternateSelected = { controller.onAlternateSelected(it) },
                                        onBackspaceRepeat = { controller.handleBackspace() },
                                        onCursorSlide = { controller.moveCursorBy(it) }
                                    )
                                }
                            }
                            ImePanel.AI_CHAT -> Column {
                                AiChatPanel(state, palette, controller)
                                KeyGrid(
                                    page = state.page,
                                    shiftState = state.shiftState,
                                    showNumberRow = false,
                                    enterLabel = "Send",
                                    keyboardHeight = state.settings.typing.keyboardHeight,
                                    longPressDelayMs = state.settings.typing.longPressDelayMs,
                                    showKeyPreview = state.settings.typing.showKeyPreview,
                                    themeSettings = state.settings.theme,
                                    palette = palette,
                                    reduceAnimations = reduceAnimations,
                                    onKeyPress = { controller.onKeyPress(it) },
                                    onAlternateSelected = { controller.onAlternateSelected(it) },
                                    onBackspaceRepeat = { controller.handleBackspace() },
                                    onCursorSlide = { controller.moveCursorBy(it) }
                                )
                            }
                            ImePanel.NONE -> KeyGrid(
                                page = state.page,
                                shiftState = state.shiftState,
                                showNumberRow = state.settings.typing.showNumberRow,
                                enterLabel = if (state.liveTranslateOpen) "Insert" else state.enterAction.label,
                                keyboardHeight = state.settings.typing.keyboardHeight,
                                longPressDelayMs = state.settings.typing.longPressDelayMs,
                                showKeyPreview = state.settings.typing.showKeyPreview,
                                themeSettings = state.settings.theme,
                                palette = palette,
                                reduceAnimations = reduceAnimations,
                                onKeyPress = { controller.onKeyPress(it) },
                                onAlternateSelected = { controller.onAlternateSelected(it) },
                                onBackspaceRepeat = { controller.handleBackspace() },
                                onCursorSlide = { controller.moveCursorBy(it) }
                            )
                        }
                    }
                }

                if (oneHanded == OneHandedMode.LEFT) {
                    OneHandedSideRail(
                        isDockedRight = false,
                        paletteColor = palette.subText,
                        onSwitchSide = { controller.setOneHandedMode(OneHandedMode.RIGHT) },
                        onExpand = { controller.setOneHandedMode(OneHandedMode.OFF) }
                    )
                }
            }
        }
    }
}

@Composable
private fun OneHandedSideRail(
    isDockedRight: Boolean,
    paletteColor: Color,
    onSwitchSide: () -> Unit,
    onExpand: () -> Unit
) {
    Column(
        modifier = Modifier
            .width(56.dp)
            .padding(vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = if (isDockedRight) Icons.AutoMirrored.Rounded.KeyboardArrowLeft else Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = "Switch side",
            tint = paletteColor.copy(alpha = 0.7f),
            modifier = Modifier
                .size(24.dp)
                .clickable(onClick = onSwitchSide)
        )
        Icon(
            imageVector = Icons.Rounded.OpenInFull,
            contentDescription = "Expand",
            tint = paletteColor.copy(alpha = 0.7f),
            modifier = Modifier
                .size(20.dp)
                .clickable(onClick = onExpand)
        )
    }
}
