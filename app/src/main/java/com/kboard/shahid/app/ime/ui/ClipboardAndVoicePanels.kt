package com.kboard.shahid.app.ime.ui

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kboard.shahid.app.data.preferences.VoiceLanguage
import com.kboard.shahid.app.ime.ImeController
import com.kboard.shahid.app.ime.ImePanel
import com.kboard.shahid.app.ime.ImeUiState
import com.kboard.shahid.app.ui.theme.KeyboardPalette

@Composable
fun ClipboardPanel(
    state: ImeUiState,
    palette: KeyboardPalette,
    controller: ImeController
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(255.dp)
            .background(palette.background.copy(alpha = 0.96f))
            .padding(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = if (state.isIncognitoEffective) "Clipboard (Paused in Incognito)" else "Clipboard (${state.clipboardItems.size})",
                color = palette.keyText,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { controller.clearClipboardUnpinned() }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.DeleteSweep, contentDescription = "Clear unpinned", tint = palette.subText, modifier = Modifier.size(18.dp))
                }
                IconButton(onClick = { controller.togglePanel(ImePanel.CLIPBOARD) }, modifier = Modifier.size(30.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.subText, modifier = Modifier.size(18.dp))
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        if (state.clipboardItems.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Copied items will appear here", color = palette.subText, fontSize = 13.sp)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(state.clipboardItems, key = { it.id }) { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(palette.keyBackground)
                            .clickable { controller.commitClipboardItem(item) }
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item.text,
                            color = palette.keyText,
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(onClick = { controller.togglePinClipboard(item) }, modifier = Modifier.size(28.dp)) {
                            Icon(
                                Icons.Rounded.PushPin,
                                contentDescription = "Pin",
                                tint = if (item.isPinned) palette.accentBackground else palette.subText,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        IconButton(onClick = { controller.deleteClipboardItem(item.id) }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = palette.subText, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun VoiceTypingOverlay(
    state: ImeUiState,
    palette: KeyboardPalette,
    controller: ImeController
) {
    val infinite = rememberInfiniteTransition(label = "voicePulse")
    val basePulse by infinite.animateFloat(
        initialValue = 0.92f,
        targetValue = 1.15f,
        animationSpec = infiniteRepeatable(tween(750, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "orbPulse"
    )
    val rmsScale by animateFloatAsState(targetValue = 1f + state.voiceRmsLevel * 0.45f, label = "rms")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(235.dp)
            .background(palette.background.copy(alpha = 0.97f))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Top row: language pills + Voice->Translate toggle + Close
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                VoiceLanguage.entries.forEach { lang ->
                    val selected = state.settings.typing.voiceLanguage == lang
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) palette.accentBackground else palette.keyBackground)
                            .clickable { controller.setVoiceLanguage(lang) }
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = when (lang) {
                                VoiceLanguage.ENGLISH_IN -> "en-IN"
                                VoiceLanguage.HINDI_IN -> "hi-IN"
                                VoiceLanguage.DEVICE_DEFAULT -> "Auto"
                            },
                            color = if (selected) palette.accentText else palette.keyText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (!state.isPasswordField) {
                    val vt = state.settings.typing.voiceTranslateEnabled
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (vt) palette.accentBackground else palette.keyBackground)
                            .clickable { controller.toggleVoiceTranslate() }
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Rounded.Translate,
                            contentDescription = null,
                            tint = if (vt) palette.accentText else palette.accentBackground,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = "→ ${state.translateTarget.code.uppercase()}",
                            color = if (vt) palette.accentText else palette.keyText,
                            fontSize = 11.sp
                        )
                    }
                }
                IconButton(onClick = { controller.stopVoiceTyping() }, modifier = Modifier.size(28.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close voice", tint = palette.subText)
                }
            }
        }

        // Pulsing Waveform Orb
        Box(contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .scale(basePulse * rmsScale)
                    .clip(CircleShape)
                    .background(palette.accentBackground.copy(alpha = 0.22f))
            )
            Box(
                modifier = Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(palette.accentBackground)
                    .clickable { controller.startVoiceTyping() },
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Mic, contentDescription = "Listening", tint = palette.accentText, modifier = Modifier.size(30.dp))
            }
        }

        // Streaming partial transcript / status
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                text = state.voicePartialText.ifBlank { state.voiceStatusMessage },
                color = palette.keyText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "Tap orb to restart • Tap ✕ to return to keyboard",
                color = palette.subText,
                fontSize = 11.sp
            )
        }
    }
}
