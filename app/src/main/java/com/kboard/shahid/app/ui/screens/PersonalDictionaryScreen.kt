package com.kboard.shahid.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kboard.shahid.app.AppContainer
import com.kboard.shahid.app.data.local.TextShortcutEntity
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PersonalDictionaryScreen(
    container: AppContainer,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val words by container.dictionaryRepository.personalWordsFlow.collectAsState(initial = emptyList())
    val shortcuts by container.dictionaryRepository.shortcutsFlow.collectAsState(initial = emptyList())

    var tabIndex by remember { mutableIntStateOf(0) }
    var showAddWordDialog by remember { mutableStateOf(false) }
    var editingShortcut by remember { mutableStateOf<TextShortcutEntity?>(null) }
    var showShortcutDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Dictionary & Shortcuts") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back") } }
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = {
                if (tabIndex == 0) showAddWordDialog = true
                else {
                    editingShortcut = null
                    showShortcutDialog = true
                }
            }) {
                Icon(Icons.Rounded.Add, contentDescription = "Add")
            }
        }
    ) { pad ->
        Column(modifier = Modifier.fillMaxSize().padding(pad)) {
            TabRow(selectedTabIndex = tabIndex) {
                Tab(selected = tabIndex == 0, onClick = { tabIndex = 0 }, text = { Text("Custom Words (${words.size})") })
                Tab(selected = tabIndex == 1, onClick = { tabIndex = 1 }, text = { Text("Shortcuts (${shortcuts.size})") })
            }

            if (tabIndex == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(words, key = { it.word }) { item ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(item.word, style = MaterialTheme.typography.bodyLarge)
                                IconButton(onClick = {
                                    scope.launch {
                                        container.dictionaryRepository.deletePersonalWord(item.word)
                                        container.suggestionEngine.reloadFromDb()
                                    }
                                }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete") }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(shortcuts, key = { it.id }) { sc ->
                        Card(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sc.trigger, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    Text(sc.expansion, style = MaterialTheme.typography.bodyMedium)
                                }
                                IconButton(onClick = {
                                    editingShortcut = sc
                                    showShortcutDialog = true
                                }) { Icon(Icons.Rounded.Edit, contentDescription = "Edit") }
                                IconButton(onClick = {
                                    scope.launch {
                                        container.dictionaryRepository.deleteShortcut(sc.id)
                                        container.suggestionEngine.reloadFromDb()
                                    }
                                }) { Icon(Icons.Rounded.Delete, contentDescription = "Delete") }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddWordDialog) {
        var word by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddWordDialog = false },
            title = { Text("Add Custom Word") },
            text = { OutlinedTextField(value = word, onValueChange = { word = it }, label = { Text("Word") }, singleLine = true) },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        container.dictionaryRepository.addPersonalWord(word)
                        container.suggestionEngine.reloadFromDb()
                    }
                    showAddWordDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddWordDialog = false }) { Text("Cancel") } }
        )
    }

    if (showShortcutDialog) {
        var trigger by remember(editingShortcut) { mutableStateOf(editingShortcut?.trigger.orEmpty()) }
        var expansion by remember(editingShortcut) { mutableStateOf(editingShortcut?.expansion.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showShortcutDialog = false },
            title = { Text(if (editingShortcut == null) "Add Text Shortcut" else "Edit Shortcut") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = trigger, onValueChange = { trigger = it }, label = { Text("Shortcut (e.g. brb)") }, singleLine = true)
                    OutlinedTextField(value = expansion, onValueChange = { expansion = it }, label = { Text("Expands to (e.g. be right back)") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        container.dictionaryRepository.addOrUpdateShortcut(editingShortcut?.id ?: 0L, trigger, expansion)
                        container.suggestionEngine.reloadFromDb()
                    }
                    showShortcutDialog = false
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showShortcutDialog = false }) { Text("Cancel") } }
        )
    }
}
