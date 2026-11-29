package com.kboard.shahid.app.ime.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kboard.shahid.app.ai.ToneStyle
import com.kboard.shahid.app.data.preferences.HindiScript
import com.kboard.shahid.app.data.preferences.TranslateLanguage
import com.kboard.shahid.app.ime.ImeController
import com.kboard.shahid.app.ime.ImePanel
import com.kboard.shahid.app.ime.ImeUiState
import com.kboard.shahid.app.ui.theme.KeyboardPalette

@Composable
fun LiveTranslateBar(
    state: ImeUiState,
    palette: KeyboardPalette,
    controller: ImeController
) {
    var langMenuOpen by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.stripBackground)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // Header row: Detected -> Target language picker + Hindi script toggle + Swap + Close
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = state.liveTranslateDetectedLang.ifBlank { "Auto" },
                    color = palette.subText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
                IconButton(onClick = { controller.swapTranslateTarget() }, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = "Swap", tint = palette.accentBackground, modifier = Modifier.size(16.dp))
                }
                Box {
                    Text(
                        text = "${state.translateTarget.displayName} ▾",
                        color = palette.accentBackground,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.keyBackground)
                            .clickable { langMenuOpen = true }
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                    DropdownMenu(expanded = langMenuOpen, onDismissRequest = { langMenuOpen = false }) {
                        TranslateLanguage.entries.forEach { lang ->
                            DropdownMenuItem(
                                text = { Text(lang.displayName) },
                                onClick = {
                                    langMenuOpen = false
                                    controller.setTranslateTarget(lang)
                                }
                            )
                        }
                    }
                }
                if (state.translateTarget == TranslateLanguage.HINDI) {
                    val isRoman = state.hindiScript == HindiScript.ROMAN
                    Text(
                        text = if (isRoman) "Roman" else "हिन्दी",
                        color = palette.keyText,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.specialKeyBackground)
                            .clickable {
                                controller.setHindiScript(if (isRoman) HindiScript.DEVANAGARI else HindiScript.ROMAN)
                            }
                            .padding(horizontal = 7.dp, vertical = 3.dp)
                    )
                }
            }
            IconButton(onClick = { controller.toggleLiveTranslateBar() }, modifier = Modifier.size(24.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Close translate", tint = palette.subText, modifier = Modifier.size(16.dp))
            }
        }

        // Input box (keys type directly here!)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.keyBackground)
                .padding(horizontal = 10.dp, vertical = 7.dp)
        ) {
            Text(
                text = state.liveTranslateInput.ifEmpty { "Type to translate live (e.g. kal milte hai yaar)…" },
                color = if (state.liveTranslateInput.isEmpty()) palette.subText else palette.keyText,
                fontSize = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Live translation preview + Insert button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.accentBackground.copy(alpha = 0.16f))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box(modifier = Modifier.weight(1f)) {
                when {
                    state.liveTranslateLoading -> Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp, color = palette.accentBackground)
                        Spacer(Modifier.width(6.dp))
                        Text("Translating…", color = palette.subText, fontSize = 12.sp)
                    }
                    state.liveTranslateOutput.isNotBlank() -> Text(
                        text = state.liveTranslateOutput,
                        color = palette.keyText,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    else -> Text(
                        text = "Translation appears here",
                        color = palette.subText,
                        fontSize = 12.sp
                    )
                }
            }
            Spacer(Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(palette.accentBackground)
                    .clickable(enabled = state.liveTranslateOutput.isNotBlank() || state.liveTranslateInput.isNotBlank()) {
                        controller.insertLiveTranslation()
                    }
                    .padding(horizontal = 12.dp, vertical = 5.dp)
            ) {
                Text("Insert", color = palette.accentText, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
fun ToneRewritePanel(
    state: ImeUiState,
    palette: KeyboardPalette,
    controller: ImeController
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.stripBackground)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Tone Rewrite", color = palette.keyText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            IconButton(onClick = { controller.togglePanel(ImePanel.TONE_REWRITE) }, modifier = Modifier.size(26.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.subText, modifier = Modifier.size(18.dp))
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ToneStyle.entries.forEach { tone ->
                val selected = state.selectedTone == tone
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (selected) palette.accentBackground else palette.keyBackground)
                        .clickable { controller.selectTone(tone) }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(
                        text = tone.label,
                        color = if (selected) palette.accentText else palette.keyText,
                        fontSize = 12.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp, max = 110.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.keyBackground)
                .padding(10.dp)
        ) {
            when {
                state.toneLoading -> Row(verticalAlignment = Alignment.CenterVertically) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = palette.accentBackground)
                    Spacer(Modifier.width(8.dp))
                    Text("Rewriting in ${state.selectedTone?.label ?: ""} tone…", color = palette.subText, fontSize = 13.sp)
                }
                state.tonePreviewText.isNotBlank() -> Text(
                    text = state.tonePreviewText,
                    color = palette.keyText,
                    fontSize = 13.sp
                )
                else -> Text(
                    text = if (state.toneSourceText.isBlank()) "Type text in the field, then pick a tone above."
                    else "Pick a tone to rewrite: \"${state.toneSourceText.take(80)}\"",
                    color = palette.subText,
                    fontSize = 12.sp
                )
            }
        }

        if (state.tonePreviewText.isNotBlank()) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(palette.accentBackground)
                        .clickable { controller.applyTonePreview() }
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text("Replace Text", color = palette.accentText, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
fun AiChatPanel(
    state: ImeUiState,
    palette: KeyboardPalette,
    controller: ImeController
) {
    val listState = rememberLazyListState()
    LaunchedEffect(state.aiChatMessages.size) {
        if (state.aiChatMessages.isNotEmpty()) {
            listState.animateScrollToItem(state.aiChatMessages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.stripBackground)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("KBoard AI Chat", color = palette.keyText, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (state.settings.ai.keepChatHistory) "Keep History: ON" else "Keep History: OFF",
                    color = if (state.settings.ai.keepChatHistory) palette.accentBackground else palette.subText,
                    fontSize = 10.sp,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.keyBackground)
                        .clickable { controller.toggleKeepChatHistory() }
                        .padding(horizontal = 6.dp, vertical = 3.dp)
                )
                IconButton(onClick = { controller.clearAiChat() }, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Clear chat", tint = palette.subText, modifier = Modifier.size(16.dp))
                }
                IconButton(onClick = { controller.togglePanel(ImePanel.AI_CHAT) }, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close chat", tint = palette.subText, modifier = Modifier.size(16.dp))
                }
            }
        }

        // Messages area (compact so keyboard stays visible below for typing!)
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxWidth()
                .height(145.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(palette.background.copy(alpha = 0.65f))
                .padding(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (state.aiChatMessages.isEmpty()) {
                item {
                    Text(
                        text = "Ask anything in English, Hindi, or Hinglish. Tap Insert on any answer to put it in your app.",
                        color = palette.subText,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
            itemsIndexed(state.aiChatMessages) { idx, msg ->
                val isUser = msg.role == "user"
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = if (isUser) Alignment.End else Alignment.Start
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isUser) palette.accentBackground else palette.keyBackground)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = formatMarkdownLite(msg.content),
                            color = if (isUser) palette.accentText else palette.keyText,
                            fontSize = 12.sp
                        )
                    }
                    if (!isUser) {
                        Row(
                            modifier = Modifier.padding(top = 3.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Insert",
                                color = palette.accentBackground,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.clickable { controller.insertTextIntoApp(msg.content) }
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.clickable { controller.copyTextToClipboard(msg.content) }
                            ) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = palette.subText, modifier = Modifier.size(12.dp))
                                Spacer(Modifier.width(2.dp))
                                Text("Copy", color = palette.subText, fontSize = 11.sp)
                            }
                            if (idx == state.aiChatMessages.lastIndex) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.clickable { controller.regenerateLastAiAnswer() }
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null, tint = palette.subText, modifier = Modifier.size(12.dp))
                                    Spacer(Modifier.width(2.dp))
                                    Text("Regenerate", color = palette.subText, fontSize = 11.sp)
                                }
                            }
                        }
                    }
                }
            }
            if (state.aiChatLoading) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(4.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(13.dp), strokeWidth = 2.dp, color = palette.accentBackground)
                        Spacer(Modifier.width(6.dp))
                        Text("Thinking…", color = palette.subText, fontSize = 11.sp)
                    }
                }
            }
        }

        // Chat input display + Send button (keys on keyboard below type directly into this!)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(palette.keyBackground)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = state.aiChatInput.ifEmpty { "Type a prompt below…" },
                color = if (state.aiChatInput.isEmpty()) palette.subText else palette.keyText,
                fontSize = 13.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = { controller.sendAiChatMessage() },
                enabled = state.aiChatInput.isNotBlank() && !state.aiChatLoading,
                modifier = Modifier.size(28.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send", tint = palette.accentBackground, modifier = Modifier.size(18.dp))
            }
        }
    }
}

fun formatMarkdownLite(raw: String) = buildAnnotatedString {
    var i = 0
    while (i < raw.length) {
        if (i + 1 < raw.length && raw[i] == '*' && raw[i + 1] == '*') {
            val end = raw.indexOf("**", i + 2)
            if (end != -1) {
                withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(raw.substring(i + 2, end))
                }
                i = end + 2
                continue
            }
        }
        if (raw[i] == '`') {
            val end = raw.indexOf('`', i + 1)
            if (end != -1) {
                withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) {
                    append(raw.substring(i + 1, end))
                }
                i = end + 1
                continue
            }
        }
        append(raw[i])
        i++
    }
}
