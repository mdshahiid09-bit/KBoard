package com.kboard.shahid.app.ime.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Backspace
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import coil.compose.AsyncImage
import com.kboard.shahid.app.data.repository.EmojiItem
import com.kboard.shahid.app.data.repository.EmojiRepository
import com.kboard.shahid.app.ime.ImeController
import com.kboard.shahid.app.ime.ImePanel
import com.kboard.shahid.app.ime.ImeUiState
import com.kboard.shahid.app.ui.theme.KeyboardPalette

private val EMOJI_CATEGORIES = listOf(
    "recents" to "🕒",
    "smileys" to "😀",
    "people" to "👋",
    "nature" to "🌿",
    "food" to "🍕",
    "activity" to "⚽",
    "travel" to "✈️",
    "objects" to "💡",
    "symbols" to "✅",
    "flags" to "🇮🇳"
)

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun EmojiPanel(
    state: ImeUiState,
    emojiRepository: EmojiRepository,
    palette: KeyboardPalette,
    controller: ImeController
) {
    val allEmojis by emojiRepository.allEmojis.collectAsState()
    val recents by emojiRepository.recentEmojis.collectAsState()
    var selectedCategory by remember { mutableStateOf("smileys") }
    var skinToneTarget by remember { mutableStateOf<EmojiItem?>(null) }

    val filtered = remember(allEmojis, recents, selectedCategory, state.emojiSearchQuery) {
        val q = state.emojiSearchQuery.trim().lowercase()
        if (q.isNotEmpty()) {
            allEmojis.filter { it.name.lowercase().contains(q) || it.keywords.lowercase().contains(q) }
        } else if (selectedCategory == "recents") {
            recents.map { ch -> allEmojis.firstOrNull { it.char == ch } ?: EmojiItem(ch, "", "", "recents", false) }
        } else {
            allEmojis.filter { it.category == selectedCategory }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (state.emojiSearchFocused) 150.dp else 255.dp)
            .background(palette.background.copy(alpha = 0.96f))
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        // Search + Close + Backspace bar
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
                    .clickable { controller.setEmojiSearchFocused(!state.emojiSearchFocused) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.subText, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = state.emojiSearchQuery.ifEmpty {
                        if (state.emojiSearchFocused) "Type below to search emoji…" else "Search emojis"
                    },
                    color = if (state.emojiSearchQuery.isEmpty()) palette.subText else palette.keyText,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f)
                )
                if (state.emojiSearchQuery.isNotEmpty()) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Clear",
                        tint = palette.subText,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { controller.updateEmojiQuery("") }
                    )
                }
            }
            IconButton(onClick = { controller.handleBackspace() }, modifier = Modifier.size(30.dp)) {
                Icon(Icons.AutoMirrored.Rounded.Backspace, contentDescription = "Backspace", tint = palette.keyText, modifier = Modifier.size(18.dp))
            }
            IconButton(onClick = { controller.togglePanel(ImePanel.EMOJI) }, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Back to keyboard", tint = palette.subText, modifier = Modifier.size(18.dp))
            }
        }

        // Category tabs
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            EMOJI_CATEGORIES.forEach { (id, icon) ->
                val active = selectedCategory == id && state.emojiSearchQuery.isEmpty()
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (active) palette.accentBackground.copy(alpha = 0.3f) else palette.keyBackground.copy(alpha = 0.4f))
                        .clickable {
                            selectedCategory = id
                            controller.updateEmojiQuery("")
                        }
                        .padding(horizontal = 9.dp, vertical = 4.dp)
                ) {
                    Text(icon, fontSize = 16.sp)
                }
            }
        }

        // Emoji Grid
        Box(modifier = Modifier.weight(1f)) {
            LazyVerticalGrid(
                columns = GridCells.Fixed(8),
                contentPadding = PaddingValues(2.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(filtered, key = { "${selectedCategory}_${it.char}_${it.name}" }) { item ->
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .combinedClickable(
                                onClick = { controller.commitEmoji(item.char) },
                                onLongClick = { if (item.skinTone) skinToneTarget = item }
                            )
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(text = item.char, fontSize = 24.sp)
                    }
                }
            }

            skinToneTarget?.let { target ->
                Popup(
                    alignment = Alignment.Center,
                    offset = IntOffset(0, -40),
                    onDismissRequest = { skinToneTarget = null },
                    properties = PopupProperties(focusable = true)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = palette.stripBackground,
                        border = BorderStroke(1.dp, palette.keyBorder),
                        shadowElevation = 8.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            emojiRepository.skinToneModifiers.forEach { mod ->
                                val toned = emojiRepository.applySkinTone(target.char, mod)
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(palette.keyBackground)
                                        .clickable {
                                            controller.commitEmoji(toned)
                                            skinToneTarget = null
                                        }
                                        .padding(6.dp)
                                ) {
                                    Text(toned, fontSize = 24.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun GifPanel(
    state: ImeUiState,
    palette: KeyboardPalette,
    controller: ImeController
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .height(if (state.gifSearchFocused) 150.dp else 255.dp)
            .background(palette.background.copy(alpha = 0.96f))
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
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
                    .clickable { controller.setGifSearchFocused(!state.gifSearchFocused) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = palette.subText, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    text = state.gifSearchQuery.ifEmpty {
                        if (state.gifSearchFocused) "Type below to search Giphy…" else "Search GIFs (Powered by GIPHY)"
                    },
                    color = if (state.gifSearchQuery.isEmpty()) palette.subText else palette.keyText,
                    fontSize = 12.sp,
                    modifier = Modifier.weight(1f)
                )
                if (state.gifSearchQuery.isNotEmpty()) {
                    Icon(
                        Icons.Rounded.Close,
                        contentDescription = "Clear",
                        tint = palette.subText,
                        modifier = Modifier
                            .size(16.dp)
                            .clickable { controller.updateGifQuery("") }
                    )
                }
            }
            IconButton(onClick = { controller.togglePanel(ImePanel.GIF) }, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Close GIF panel", tint = palette.subText, modifier = Modifier.size(18.dp))
            }
        }

        Spacer(Modifier.height(6.dp))

        Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
            when {
                !state.hasGiphyKey -> {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Text("Add your free Giphy API key", color = palette.keyText, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                        Text(
                            "Enter a Giphy key in AI & Services settings to browse trending GIFs and search.",
                            color = palette.subText,
                            fontSize = 12.sp
                        )
                        Button(onClick = { controller.openCompanionRoute("ai") }) {
                            Text("Open AI & Services Settings")
                        }
                    }
                }
                state.gifLoading -> CircularProgressIndicator(color = palette.accentBackground)
                state.gifError != null -> Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(state.gifError, color = palette.subText, fontSize = 12.sp)
                    Spacer(Modifier.height(6.dp))
                    Text(
                        "Retry",
                        color = palette.accentBackground,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable { controller.triggerGifSearch(state.gifSearchQuery) }
                    )
                }
                else -> LazyVerticalStaggeredGrid(
                    columns = StaggeredGridCells.Fixed(2),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalItemSpacing = 6.dp,
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(state.gifItems, key = { it.id }) { gif ->
                        AsyncImage(
                            model = gif.previewUrl,
                            contentDescription = gif.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(1.35f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(palette.keyBackground)
                                .clickable { controller.onGifSelected(gif) }
                        )
                    }
                }
            }
        }
    }
}
