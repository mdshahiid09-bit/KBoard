package com.kboard.shahid.app.ime.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Gif
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Quickreply
import androidx.compose.material.icons.rounded.Spellcheck
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kboard.shahid.app.domain.Suggestion
import com.kboard.shahid.app.ime.ImeController
import com.kboard.shahid.app.ime.ImePanel
import com.kboard.shahid.app.ime.ImeUiState
import com.kboard.shahid.app.ui.theme.KeyboardPalette

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SuggestionAndAiStrip(
    state: ImeUiState,
    palette: KeyboardPalette,
    controller: ImeController
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(palette.stripBackground.copy(alpha = 0.92f))
            .animateContentSize()
    ) {
        // Collapsible AI Toolbar (hidden in password fields!)
        if (!state.isPasswordField) {
            AnimatedVisibility(visible = state.aiToolbarExpanded) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 6.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ToolbarChip(
                        icon = Icons.Rounded.Translate,
                        label = "Translate",
                        active = state.liveTranslateOpen,
                        palette = palette,
                        onClick = { controller.toggleLiveTranslateBar() }
                    )
                    ToolbarChip(
                        icon = Icons.Rounded.AutoAwesome,
                        label = "1-Tap",
                        active = false,
                        palette = palette,
                        onClick = { controller.oneTapTranslateReplace() }
                    )
                    ToolbarChip(
                        icon = Icons.Rounded.Spellcheck,
                        label = "Grammar",
                        active = false,
                        palette = palette,
                        onClick = { controller.runGrammarFix() }
                    )
                    ToolbarChip(
                        icon = Icons.Rounded.AutoFixHigh,
                        label = "Tone",
                        active = state.activePanel == ImePanel.TONE_REWRITE,
                        palette = palette,
                        onClick = {
                            if (state.activePanel == ImePanel.TONE_REWRITE) controller.togglePanel(ImePanel.TONE_REWRITE)
                            else controller.openTonePanel()
                        }
                    )
                    ToolbarChip(
                        icon = Icons.Rounded.Quickreply,
                        label = "Reply",
                        active = state.smartReplies.isNotEmpty(),
                        palette = palette,
                        onClick = { controller.triggerSmartReply(useClipboardSource = false) }
                    )
                    ToolbarChip(
                        icon = Icons.Rounded.Chat,
                        label = "AI Chat",
                        active = state.activePanel == ImePanel.AI_CHAT,
                        palette = palette,
                        onClick = { controller.togglePanel(ImePanel.AI_CHAT) }
                    )
                    ToolbarChip(
                        icon = Icons.Rounded.ContentPaste,
                        label = "Clip",
                        active = state.activePanel == ImePanel.CLIPBOARD,
                        palette = palette,
                        onClick = { controller.togglePanel(ImePanel.CLIPBOARD) }
                    )
                    ToolbarChip(
                        icon = Icons.Rounded.Gif,
                        label = "GIF",
                        active = state.activePanel == ImePanel.GIF,
                        palette = palette,
                        onClick = { controller.togglePanel(ImePanel.GIF) }
                    )
                    ToolbarChip(
                        icon = Icons.Rounded.VisibilityOff,
                        label = if (state.isIncognitoEffective) "Incognito ON" else "Incognito",
                        active = state.isIncognitoEffective,
                        palette = palette,
                        onClick = { controller.toggleIncognito() }
                    )
                }
            }
        }

        // Smart Reply generated chips row
        if (state.smartReplies.isNotEmpty() && !state.isPasswordField) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                state.smartReplies.forEach { reply ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(palette.accentBackground.copy(alpha = 0.22f))
                            .clickable { controller.commitSmartReply(reply) }
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = reply,
                            color = palette.keyText,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(onClick = { controller.dismissSmartReplies() }, modifier = Modifier.size(26.dp)) {
                    Icon(Icons.Rounded.Close, contentDescription = "Dismiss", tint = palette.subText, modifier = Modifier.size(16.dp))
                }
            }
        }

        // Status / Error / Undo / Suggestion strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(38.dp)
                .padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Expand/Collapse AI toolbar chevron
            if (!state.isPasswordField) {
                IconButton(
                    onClick = { controller.toggleAiToolbar() },
                    modifier = Modifier.size(30.dp)
                ) {
                    Icon(
                        imageVector = if (state.aiToolbarExpanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = "Toggle AI toolbar",
                        tint = palette.accentBackground,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            if (state.isIncognitoEffective) {
                Icon(
                    imageVector = Icons.Rounded.VisibilityOff,
                    contentDescription = "Incognito active",
                    tint = palette.accentBackground,
                    modifier = Modifier.size(16.dp)
                )
            }

            Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                when {
                    // 1. Shimmer Loading
                    state.aiLoadingLabel != null -> {
                        ShimmerLoadingStrip(
                            label = state.aiLoadingLabel,
                            palette = palette,
                            onCancel = { controller.cancelActiveAi() }
                        )
                    }
                    // 2. AI Error chip with "Fix" action
                    state.aiError != null -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFF7F1D1D).copy(alpha = 0.85f))
                                .padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = state.aiError.message,
                                color = Color.White,
                                fontSize = 11.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            if (state.aiError.canOpenSettings) {
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Fix",
                                    color = Color(0xFFFDE047),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .clickable {
                                            controller.dismissAiError()
                                            controller.openCompanionRoute("ai")
                                        }
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss error",
                                tint = Color.White.copy(alpha = 0.8f),
                                modifier = Modifier
                                    .size(16.dp)
                                    .clickable { controller.dismissAiError() }
                            )
                        }
                    }
                    // 3. 5-second Undo chip
                    state.undoSnapshot != null -> {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.accentBackground.copy(alpha = 0.22f))
                                .padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = state.undoSnapshot.label,
                                color = palette.keyText,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.accentBackground)
                                    .clickable { controller.performUndo() }
                                    .padding(horizontal = 8.dp, vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Undo, contentDescription = "Undo", tint = palette.accentText, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(3.dp))
                                Text("Undo", color = palette.accentText, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                    // 4. Password field notice
                    state.isPasswordField -> {
                        Text(
                            text = "Password field — suggestions & AI disabled",
                            color = palette.subText,
                            fontSize = 11.sp,
                            maxLines = 1
                        )
                    }
                    // 5. Recent clipboard chip + Smart Reply offer
                    state.recentClipForStrip != null -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(palette.keyBackground)
                                    .clickable {
                                        controller.insertTextIntoApp(state.recentClipForStrip)
                                        controller.dismissClipStripChip()
                                    }
                                    .padding(horizontal = 8.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.ContentPaste, contentDescription = null, tint = palette.accentBackground, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(
                                    text = state.recentClipForStrip,
                                    color = palette.keyText,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (state.smartReplySourceText != null) {
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(palette.accentBackground)
                                        .clickable { controller.triggerSmartReply(useClipboardSource = true) }
                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                ) {
                                    Text("Smart Reply", color = palette.accentText, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                    // 6. Three suggestion chips
                    else -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            state.suggestions.take(3).forEachIndexed { idx, suggestion ->
                                SuggestionChipItem(
                                    suggestion = suggestion,
                                    isCenter = idx == 1 || (state.suggestions.size == 1 && idx == 0),
                                    palette = palette,
                                    onTap = { controller.onSuggestionTap(suggestion) },
                                    onRemove = { controller.onSuggestionRemove(suggestion) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Voice typing mic button
            IconButton(
                onClick = {
                    if (state.activePanel == ImePanel.VOICE) controller.stopVoiceTyping()
                    else controller.startVoiceTyping()
                },
                modifier = Modifier.size(30.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Mic,
                    contentDescription = "Voice typing",
                    tint = if (state.activePanel == ImePanel.VOICE) palette.accentBackground else palette.keyText,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun ToolbarChip(
    icon: ImageVector,
    label: String,
    active: Boolean,
    palette: KeyboardPalette,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (active) palette.accentBackground else palette.keyBackground.copy(alpha = 0.85f))
            .clickable(onClick = onClick)
            .padding(horizontal = 9.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (active) palette.accentText else palette.accentBackground,
            modifier = Modifier.size(14.dp)
        )
        Text(
            text = label,
            color = if (active) palette.accentText else palette.keyText,
            fontSize = 11.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun SuggestionChipItem(
    suggestion: Suggestion,
    isCenter: Boolean,
    palette: KeyboardPalette,
    onTap: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showMenu by remember { mutableStateOf(false) }
    Box(
        modifier = modifier
            .padding(horizontal = 2.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(if (isCenter && suggestion.isAutocorrect) palette.keyBackground.copy(alpha = 0.65f) else Color.Transparent)
            .combinedClickable(
                onClick = onTap,
                onLongClick = { showMenu = true }
            )
            .padding(horizontal = 6.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = suggestion.text,
            color = if (suggestion.isShortcut) palette.accentBackground else palette.keyText,
            fontSize = 13.sp,
            fontWeight = if (isCenter || suggestion.isAutocorrect) FontWeight.Bold else FontWeight.Normal,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
            DropdownMenuItem(
                text = { Text("Remove \"${suggestion.text}\" from suggestions") },
                onClick = {
                    showMenu = false
                    onRemove()
                }
            )
        }
    }
}

@Composable
private fun ShimmerLoadingStrip(
    label: String,
    palette: KeyboardPalette,
    onCancel: () -> Unit
) {
    val transition = rememberInfiniteTransition(label = "shimmer")
    val offset by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Reverse),
        label = "shimmerOffset"
    )
    val brush = Brush.horizontalGradient(
        colors = listOf(
            palette.accentBackground.copy(alpha = 0.18f + 0.2f * offset),
            palette.accentBackground.copy(alpha = 0.45f),
            palette.accentBackground.copy(alpha = 0.18f + 0.2f * (1f - offset))
        )
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(brush)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(text = label, color = palette.keyText, fontSize = 12.sp, fontWeight = FontWeight.Medium)
        Box(
            modifier = Modifier
                .clip(CircleShape)
                .background(palette.keyBackground.copy(alpha = 0.8f))
                .clickable(onClick = onCancel)
                .padding(horizontal = 8.dp, vertical = 2.dp)
        ) {
            Text("Cancel", color = palette.keyText, fontSize = 11.sp)
        }
    }
}
