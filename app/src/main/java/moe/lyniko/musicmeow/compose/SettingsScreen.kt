package moe.lyniko.musicmeow.compose

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.lyniko.musicmeow.compose.model.DarkThemePreference
import moe.lyniko.musicmeow.compose.model.HomeTab
import moe.lyniko.musicmeow.compose.model.SettingsState
import moe.lyniko.musicmeow.compose.model.WEB_SEARCH_SOURCES

private enum class SettingsPage(val title: String) {
    Root("Settings"),
    Display("Display"),
    TagSource("Tag Source"),
    Lyric("Lyric"),
    Storage("Storage"),
    Other("Other")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    state: SettingsState,
    onBack: () -> Unit,
    onStateChange: (SettingsState) -> Unit,
    supportsAllFilesAccess: Boolean,
    hasAllFilesAccess: Boolean,
    onAllFilesAccessToggle: (Boolean) -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onToggleTab: (HomeTab, Boolean) -> Unit,
    onRefreshMediaStore: () -> Unit,
    onClearTagHistory: () -> Unit,
    onClearLocalTagCache: () -> Unit
) {
    var currentPageName by rememberSaveable { mutableStateOf(SettingsPage.Root.name) }
    var showWebSearchLimitDialog by rememberSaveable { mutableStateOf(false) }
    val currentPage = remember(currentPageName) {
        SettingsPage.entries.firstOrNull { page -> page.name == currentPageName } ?: SettingsPage.Root
    }

    BackHandler(enabled = currentPage != SettingsPage.Root) {
        currentPageName = SettingsPage.Root.name
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(currentPage.title) },
                navigationIcon = {
                    IconButton(
                        onClick = {
                            if (currentPage == SettingsPage.Root) {
                                onBack()
                            } else {
                                currentPageName = SettingsPage.Root.name
                            }
                        }
                    ) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            )
        }
    ) { paddingValues ->
        if (currentPage == SettingsPage.Root) {
            val sections = listOf(
                SettingsPage.Display,
                SettingsPage.TagSource,
                SettingsPage.Lyric,
                SettingsPage.Storage,
                SettingsPage.Other
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(sections) { page ->
                    OutlinedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { currentPageName = page.name }
                    ) {
                        androidx.compose.material3.ListItem(
                            headlineContent = { Text(page.title) }
                        )
                    }
                }
            }
            return@Scaffold
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when (currentPage) {
                SettingsPage.Root -> Unit

                SettingsPage.Display -> {
                    Text("List Images", style = MaterialTheme.typography.titleMedium)
                    SettingSwitch(
                        label = "Show tag image in file list",
                        checked = state.showFileTagsImage,
                        onCheckedChange = { onStateChange(state.copy(showFileTagsImage = it)) }
                    )
                    SettingSwitch(
                        label = "Show album art image",
                        checked = state.showAlbumArtImage,
                        onCheckedChange = { onStateChange(state.copy(showAlbumArtImage = it)) }
                    )
                    SettingSwitch(
                        label = "Show folder image",
                        checked = state.showFolderImage,
                        onCheckedChange = { onStateChange(state.copy(showFolderImage = it)) }
                    )
                    SettingSwitch(
                        label = "Always show batch buttons",
                        checked = state.alwaysShowBatchButtons,
                        onCheckedChange = { onStateChange(state.copy(alwaysShowBatchButtons = it)) }
                    )

                    HorizontalDivider()
                    Text("Dark Theme", style = MaterialTheme.typography.titleMedium)
                    DarkThemePreference.entries.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .selectable(
                                    selected = state.darkTheme == option,
                                    onClick = { onStateChange(state.copy(darkTheme = option)) }
                                )
                                .padding(vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = state.darkTheme == option,
                                onClick = null
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(option.name)
                        }
                    }
                    SettingSwitch(
                        label = "Allow black theme",
                        checked = state.allowBlackTheme,
                        onCheckedChange = { onStateChange(state.copy(allowBlackTheme = it)) }
                    )
                    SettingTextField(
                        label = "Primary color hex",
                        value = state.primaryColorHex,
                        onValueChange = { onStateChange(state.copy(primaryColorHex = it)) }
                    )
                    SettingTextField(
                        label = "Accent color hex",
                        value = state.accentColorHex,
                        onValueChange = { onStateChange(state.copy(accentColorHex = it)) }
                    )

                    HorizontalDivider()
                    Text("Visible tabs", style = MaterialTheme.typography.titleMedium)
                    HomeTab.entries.forEach { tab ->
                        val enabled = state.enabledTabs.contains(tab)
                        SettingSwitch(
                            label = tab.title,
                            checked = enabled,
                            onCheckedChange = { checked ->
                                onToggleTab(tab, checked)
                            }
                        )
                    }
                }

                SettingsPage.TagSource -> {
                    Text("Tag Sources", style = MaterialTheme.typography.titleMedium)
                    SourceSelector(
                        title = "Tags source combination",
                        selected = state.tagSources,
                        orderedSources = state.tagSourcesOrder,
                        onSelectedChange = { onStateChange(state.copy(tagSources = it)) },
                        onOrderChange = { nextOrder ->
                            val selectedSet = state.tagSources.toSet()
                            onStateChange(
                                state.copy(
                                    tagSourcesOrder = nextOrder,
                                    tagSources = nextOrder.filter { source -> selectedSet.contains(source) }
                                )
                            )
                        }
                    )
                    SourceSelector(
                        title = "Picture source",
                        selected = state.tagsSourcesPicture,
                        orderedSources = state.tagsSourcesPictureOrder,
                        onSelectedChange = { onStateChange(state.copy(tagsSourcesPicture = it)) },
                        onOrderChange = { nextOrder ->
                            val selectedSet = state.tagsSourcesPicture.toSet()
                            onStateChange(
                                state.copy(
                                    tagsSourcesPictureOrder = nextOrder,
                                    tagsSourcesPicture = nextOrder.filter { source -> selectedSet.contains(source) }
                                )
                            )
                        }
                    )
                    SourceSelector(
                        title = "Lyric source",
                        selected = state.tagsSourcesLyric,
                        orderedSources = state.tagsSourcesLyricOrder,
                        onSelectedChange = { onStateChange(state.copy(tagsSourcesLyric = it)) },
                        onOrderChange = { nextOrder ->
                            val selectedSet = state.tagsSourcesLyric.toSet()
                            onStateChange(
                                state.copy(
                                    tagsSourcesLyricOrder = nextOrder,
                                    tagsSourcesLyric = nextOrder.filter { source -> selectedSet.contains(source) }
                                )
                            )
                        }
                    )

                    HorizontalDivider()
                    SettingChoiceRow(
                        label = "Web search criteria",
                        current = state.webMatchCriteria,
                        options = listOf("Title + Artist", "Title + Album", "File Name"),
                        onSelected = { onStateChange(state.copy(webMatchCriteria = it)) }
                    )
                    SettingActionRow(
                        label = "Web search items limit",
                        value = state.webSearchItemsLimitCount.toString(),
                        onClick = { showWebSearchLimitDialog = true }
                    )
                    SettingTextField(
                        label = "Picture tag size limit (KB)",
                        value = state.pictureInFileTagsSizeLimitKb.toString(),
                        numericOnly = true,
                        onValueChange = { next ->
                            val value = next.toIntOrNull() ?: state.pictureInFileTagsSizeLimitKb
                            onStateChange(state.copy(pictureInFileTagsSizeLimitKb = value.coerceAtLeast(1)))
                        }
                    )
                    SettingChoiceRow(
                        label = "Picture format limit",
                        current = state.pictureInFileTagsFormatLimit,
                        options = listOf("JPEG", "PNG", "JPEG+PNG", "Any"),
                        onSelected = { onStateChange(state.copy(pictureInFileTagsFormatLimit = it)) }
                    )
                    SettingChoiceRow(
                        label = "Artists connector",
                        current = state.connectorsArtists,
                        options = listOf("/", ";", " & "),
                        onSelected = { onStateChange(state.copy(connectorsArtists = it)) },
                        allowCustom = true
                    )
                    SettingChoiceRow(
                        label = "ID3v2 mode",
                        current = state.id3v2Mode,
                        options = listOf("AUTO", "ID3v2.3", "ID3v2.4"),
                        onSelected = { onStateChange(state.copy(id3v2Mode = it)) }
                    )
                    SettingSwitch(
                        label = "Force replace album art",
                        checked = state.forceReplaceAlbumArt,
                        onCheckedChange = { onStateChange(state.copy(forceReplaceAlbumArt = it)) }
                    )
                }

                SettingsPage.Lyric -> {
                    Text("Lyric Download", style = MaterialTheme.typography.titleMedium)
                    SettingSwitch(
                        label = "Download lyric translations",
                        checked = state.downloadLyricTranslations,
                        onCheckedChange = { onStateChange(state.copy(downloadLyricTranslations = it)) }
                    )
                    SettingSwitch(
                        label = "Skip original lyric when translating",
                        checked = state.downloadLyricTranslationsDontDownloadOriginalLyric,
                        onCheckedChange = {
                            onStateChange(state.copy(downloadLyricTranslationsDontDownloadOriginalLyric = it))
                        }
                    )
                    SettingChoiceRow(
                        label = "Translation merge format",
                        current = state.downloadLyricTranslationsAfterFormat,
                        options = listOf("Append after lyric", "Replace lyric", "Separate line"),
                        onSelected = { onStateChange(state.copy(downloadLyricTranslationsAfterFormat = it)) }
                    )
                    SettingChoiceRow(
                        label = "Lyric connector",
                        current = state.connectorsLyricAndTlyric,
                        options = listOf("\\n", " / ", " | "),
                        onSelected = { onStateChange(state.copy(connectorsLyricAndTlyric = it)) },
                        allowCustom = true
                    )
                    SettingChoiceRow(
                        label = "T2S conversion mode",
                        current = state.downloadLyricTranslationsT2sMode,
                        options = listOf("Disabled", "Force Simplified", "Force Traditional"),
                        onSelected = { onStateChange(state.copy(downloadLyricTranslationsT2sMode = it)) }
                    )
                    SettingSwitch(
                        label = "Remove lyric time tag",
                        checked = state.removeLyricTimeTag,
                        onCheckedChange = { onStateChange(state.copy(removeLyricTimeTag = it)) }
                    )
                    SettingSwitch(
                        label = "Reformat lyric time tag",
                        checked = state.reformatLyricTimeTag,
                        onCheckedChange = { onStateChange(state.copy(reformatLyricTimeTag = it)) }
                    )
                    SettingSwitch(
                        label = "Delete lyric blank lines",
                        checked = state.deleteLyricBlankTextLines,
                        onCheckedChange = { onStateChange(state.copy(deleteLyricBlankTextLines = it)) }
                    )
                    SettingSwitch(
                        label = "Delete lyric head tags",
                        checked = state.deleteLyricHeadTags,
                        onCheckedChange = { onStateChange(state.copy(deleteLyricHeadTags = it)) }
                    )

                    HorizontalDivider()
                    Text("LRC Files", style = MaterialTheme.typography.titleMedium)
                    SettingChoiceRow(
                        label = "LRC encoding",
                        current = state.lrcFilesEncoding,
                        options = listOf("UTF-8", "UTF-16LE", "GBK"),
                        onSelected = { onStateChange(state.copy(lrcFilesEncoding = it)) },
                        allowCustom = true
                    )
                    SettingChoiceRow(
                        label = "LRC save directory mode",
                        current = state.lrcFilesSaveDirectoryMode,
                        options = listOf("Song directory", "Lyrics folder"),
                        onSelected = { onStateChange(state.copy(lrcFilesSaveDirectoryMode = it)) }
                    )
                    SettingChoiceRow(
                        label = "LRC filename format",
                        current = state.lrcFilesFilenameFormatMode,
                        options = listOf("Artist - Title", "Title only", "Source filename"),
                        onSelected = { onStateChange(state.copy(lrcFilesFilenameFormatMode = it)) }
                    )
                    SettingSwitch(
                        label = "Save LRC while saving tags",
                        checked = state.allowSaveLrcFileWhileSaveFileTags,
                        onCheckedChange = { onStateChange(state.copy(allowSaveLrcFileWhileSaveFileTags = it)) }
                    )
                }

                SettingsPage.Storage -> {
                    Text("Ignore Media", style = MaterialTheme.typography.titleMedium)
                    SettingTextField(
                        label = "Ignore media shorter than (sec)",
                        value = state.durationOfIgnoreMediasSec.toString(),
                        numericOnly = true,
                        onValueChange = { next ->
                            val value = next.toIntOrNull() ?: state.durationOfIgnoreMediasSec
                            onStateChange(state.copy(durationOfIgnoreMediasSec = value.coerceAtLeast(0)))
                        }
                    )
                    SettingTextField(
                        label = "Ignored directories (comma-separated)",
                        value = state.dirpathOfIgnoreMedias,
                        onValueChange = { onStateChange(state.copy(dirpathOfIgnoreMedias = it)) }
                    )
                    SettingSwitch(
                        label = "Ignore video files",
                        checked = state.videoOfIgnoreMedias,
                        onCheckedChange = { onStateChange(state.copy(videoOfIgnoreMedias = it)) }
                    )

                    if (supportsAllFilesAccess) {
                        HorizontalDivider()
                        Text("Storage Access", style = MaterialTheme.typography.titleMedium)
                        SettingSwitch(
                            label = "Prefer all files access",
                            checked = state.preferAllFilesAccess,
                            onCheckedChange = onAllFilesAccessToggle
                        )
                        Text(
                            text = if (hasAllFilesAccess) {
                                "All files access status: granted"
                            } else {
                                "All files access status: not granted"
                            },
                            style = MaterialTheme.typography.bodySmall
                        )
                        if (state.preferAllFilesAccess && !hasAllFilesAccess) {
                            OutlinedButton(
                                onClick = onRequestAllFilesAccess,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Grant all files access")
                            }
                        }
                    }

                    HorizontalDivider()
                    OutlinedButton(onClick = onRefreshMediaStore, modifier = Modifier.fillMaxWidth()) {
                        Text("Refresh MediaStore")
                    }
                }

                SettingsPage.Other -> {
                    SettingSwitch(
                        label = "Write 163 key to comment",
                        checked = state.allowCommentTagWrite163key,
                        onCheckedChange = { onStateChange(state.copy(allowCommentTagWrite163key = it)) }
                    )
                    SettingSwitch(
                        label = "Allow editing DFF tags",
                        checked = state.allowEditDffFileTags,
                        onCheckedChange = { onStateChange(state.copy(allowEditDffFileTags = it)) }
                    )
                    SettingTextField(
                        label = "Batch filename pattern",
                        value = state.batchFilenamePattern,
                        onValueChange = { onStateChange(state.copy(batchFilenamePattern = it)) }
                    )
                    OutlinedButton(onClick = onClearTagHistory, modifier = Modifier.fillMaxWidth()) {
                        Text("Clear all tags history")
                    }
                    OutlinedButton(onClick = onClearLocalTagCache, modifier = Modifier.fillMaxWidth()) {
                        Text("Clear local tag cache")
                    }
                }
            }
        }

        if (showWebSearchLimitDialog) {
            NumberInputDialog(
                title = "Web search items limit",
                initialValue = state.webSearchItemsLimitCount,
                range = 1..100,
                onDismiss = { showWebSearchLimitDialog = false },
                onConfirm = { value ->
                    onStateChange(state.copy(webSearchItemsLimitCount = value))
                    showWebSearchLimitDialog = false
                }
            )
        }
    }
}

@Composable
private fun SettingSwitch(
    label: String,
    checked: Boolean,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(text = label)
            SettingValueText(if (checked) "On" else "Off")
        }
        Spacer(modifier = Modifier.width(8.dp))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = if (enabled) onCheckedChange else null
        )
    }
}

@Composable
private fun SettingValueText(value: String) {
    Text(
        text = value,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun SettingTextField(label: String, value: String, onValueChange: (String) -> Unit) {
    var showInputDialog by rememberSaveable(label) { mutableStateOf(false) }
    val displayValue = value.ifBlank { "Not set" }
    SettingActionRow(
        label = label,
        value = displayValue,
        onClick = { showInputDialog = true }
    )

    if (showInputDialog) {
        TextInputDialog(
            title = label,
            initialValue = value,
            onDismiss = { showInputDialog = false },
            onConfirm = { next ->
                onValueChange(next)
                showInputDialog = false
            }
        )
    }
}

@Composable
private fun SettingTextField(
    label: String,
    value: String,
    numericOnly: Boolean,
    onValueChange: (String) -> Unit
) {
    var showInputDialog by rememberSaveable(label) { mutableStateOf(false) }
    val displayValue = value.ifBlank { "Not set" }
    SettingActionRow(
        label = label,
        value = displayValue,
        onClick = { showInputDialog = true }
    )

    if (showInputDialog) {
        TextInputDialog(
            title = label,
            initialValue = value,
            numericOnly = numericOnly,
            onDismiss = { showInputDialog = false },
            onConfirm = { next ->
                onValueChange(next)
                showInputDialog = false
            }
        )
    }
}

@Composable
private fun SettingChoiceRow(
    label: String,
    current: String,
    options: List<String>,
    onSelected: (String) -> Unit,
    allowCustom: Boolean = false
) {
    var expanded by rememberSaveable(label) { mutableStateOf(false) }
    var showCustomDialog by rememberSaveable(label) { mutableStateOf(false) }
    Box(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 56.dp)
                .clickable { expanded = true },
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(label)
                SettingValueText(current)
            }
        }

        Box(modifier = Modifier.fillMaxWidth()) {
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(option) },
                        onClick = {
                            expanded = false
                            onSelected(option)
                        }
                    )
                }
                if (allowCustom) {
                    DropdownMenuItem(
                        text = { Text("Custom...") },
                        onClick = {
                            expanded = false
                            showCustomDialog = true
                        }
                    )
                }
            }
        }
    }

    if (showCustomDialog) {
        TextInputDialog(
            title = label,
            initialValue = if (current in options) "" else current,
            onDismiss = { showCustomDialog = false },
            onConfirm = { value ->
                if (value.isNotBlank()) {
                    onSelected(value)
                }
                showCustomDialog = false
            }
        )
    }
}

@Composable
private fun SettingActionRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(label)
            SettingValueText(value)
        }
    }
}

@Composable
private fun NumberInputDialog(
    title: String,
    initialValue: Int,
    range: IntRange,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var input by rememberSaveable(title, initialValue) { mutableStateOf(initialValue.toString()) }
    val parsed = input.toIntOrNull()
    val normalized = parsed?.coerceIn(range.first, range.last)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { next -> input = next.filter { it.isDigit() } },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(normalized ?: initialValue) },
                enabled = normalized != null
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun TextInputDialog(
    title: String,
    initialValue: String,
    numericOnly: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var input by rememberSaveable(title, initialValue) { mutableStateOf(initialValue) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { next ->
                    input = if (numericOnly) {
                        next.filter { it.isDigit() }
                    } else {
                        next
                    }
                },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(input) }) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun SourceSelector(
    title: String,
    selected: List<String>,
    orderedSources: List<String>,
    onSelectedChange: (List<String>) -> Unit,
    onOrderChange: (List<String>) -> Unit
) {
    val allSources = WEB_SEARCH_SOURCES
    val normalizedOrder = remember(orderedSources) {
        val normalized = linkedSetOf<String>()
        orderedSources.forEach { source ->
            if (allSources.contains(source)) {
                normalized += source
            }
        }
        allSources.forEach { source ->
            normalized += source
        }
        normalized.toList()
    }
    val selectedSet = remember(selected) { selected.toSet() }
    val selectedLabel = remember(selected, normalizedOrder) {
        normalizedOrder
            .filter { source -> selectedSet.contains(source) }
            .joinToString(separator = ", ")
            .ifBlank { "None" }
    }

    fun updateSelection(nextSet: Set<String>) {
        val normalizedSelection = normalizedOrder.filter { source -> nextSet.contains(source) }
        onSelectedChange(normalizedSelection)
    }

    fun toggleSource(source: String) {
        if (selectedSet.contains(source) && selectedSet.size == 1) {
            return
        }
        val nextSet = if (selectedSet.contains(source)) {
            selectedSet - source
        } else {
            selectedSet + source
        }
        updateSelection(nextSet)
    }

    fun moveSource(index: Int, delta: Int) {
        val targetIndex = index + delta
        if (targetIndex !in normalizedOrder.indices) {
            return
        }
        val nextOrder = normalizedOrder.toMutableList().apply {
            add(targetIndex, removeAt(index))
        }
        onOrderChange(nextOrder)
    }

    Column(
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title)
                SettingValueText(selectedLabel)
            }
        }
        normalizedOrder.forEachIndexed { index, source ->
            val checked = selectedSet.contains(source)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 44.dp)
                    .padding(start = 16.dp)
                    .clickable { toggleSource(source) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = checked,
                    onCheckedChange = { toggleSource(source) }
                )
                Text(source, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                IconButton(
                    onClick = { moveSource(index, -1) },
                    enabled = index > 0
                ) {
                    Icon(Icons.Default.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                }
                IconButton(
                    onClick = { moveSource(index, 1) },
                    enabled = index < normalizedOrder.lastIndex
                ) {
                    Icon(Icons.Default.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}
