package moe.lyniko.musicmeow.compose

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import moe.lyniko.musicmeow.compose.model.BatchAutoMatchConfig
import moe.lyniko.musicmeow.compose.model.BatchCorrectConfig
import moe.lyniko.musicmeow.compose.model.BatchSaveTarget
import moe.lyniko.musicmeow.compose.model.LyricCorrectMode
import moe.lyniko.musicmeow.compose.model.LyricFileAction
import moe.lyniko.musicmeow.compose.model.MusicTagUiState
import moe.lyniko.musicmeow.compose.model.SortOption
import moe.lyniko.musicmeow.compose.model.TextConvertMode
import java.util.Locale

enum class FilenameToolAction {
    ParseTags,
    RenameFiles,
    SetPatternOnly
}

@Composable
fun PermissionGate(
    message: String,
    buttonLabel: String,
    onRequestPermission: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(message)
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(onClick = onRequestPermission) {
                Text(buttonLabel)
            }
        }
    }
}

@Composable
fun SortDialog(
    state: MusicTagUiState,
    onDismiss: () -> Unit,
    onSortSelected: (SortOption) -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Sort") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SortOption.entries.forEach { option ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .selectable(
                                selected = state.sortOption == option,
                                onClick = { onSortSelected(option) }
                            )
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = state.sortOption == option, onClick = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(option.title)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}

@Composable
fun FilenameToolDialog(
    currentPattern: String,
    onDismiss: () -> Unit,
    onApply: (FilenameToolAction, String, Boolean) -> Unit
) {
    val presets = listOf(
        "@2 - @1",
        "@1 - @2",
        "@5. @1",
        "@5. @2 - @1",
        "@4@5. @1",
        "@4@5. @2 - @1"
    )
    var action by rememberSaveable { mutableStateOf(FilenameToolAction.ParseTags) }
    var pattern by rememberSaveable(currentPattern) { mutableStateOf(currentPattern) }
    var renameLinkedFiles by rememberSaveable { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Filename tools") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(
                            selected = action == FilenameToolAction.ParseTags,
                            onClick = { action = FilenameToolAction.ParseTags }
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = action == FilenameToolAction.ParseTags, onClick = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Parse tags from filename")
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(
                            selected = action == FilenameToolAction.RenameFiles,
                            onClick = { action = FilenameToolAction.RenameFiles }
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = action == FilenameToolAction.RenameFiles, onClick = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Rename files by pattern")
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(
                            selected = action == FilenameToolAction.SetPatternOnly,
                            onClick = { action = FilenameToolAction.SetPatternOnly }
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RadioButton(selected = action == FilenameToolAction.SetPatternOnly, onClick = null)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Set filename format only")
                }

                presets.forEach { preset ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { pattern = preset }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(selected = pattern == preset, onClick = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(preset)
                    }
                }

                OutlinedTextField(
                    value = pattern,
                    onValueChange = { pattern = it },
                    label = { Text("Filename pattern") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("@1 Title  @2 Artist  @3 Album  @4 Disc  @5 Track  @6 Year  @7 Comment  @8 AlbumArtist")

                if (action == FilenameToolAction.RenameFiles) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { renameLinkedFiles = !renameLinkedFiles }
                            .padding(vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = renameLinkedFiles,
                            onCheckedChange = { checked -> renameLinkedFiles = checked }
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Rename related LRC and picture files")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onApply(action, pattern, renameLinkedFiles) }) {
                Text("Run")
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
fun BatchAutoMatchDialog(
    initialConfig: BatchAutoMatchConfig,
    onDismiss: () -> Unit,
    onRun: (BatchAutoMatchConfig) -> Unit
) {
    var downloadCover by rememberSaveable { mutableStateOf(initialConfig.downloadCover) }
    var coverTarget by rememberSaveable { mutableStateOf(initialConfig.coverTarget.name) }
    var downloadLyric by rememberSaveable { mutableStateOf(initialConfig.downloadLyric) }
    var lyricTarget by rememberSaveable { mutableStateOf(initialConfig.lyricTarget.name) }
    var downloadTitle by rememberSaveable { mutableStateOf(initialConfig.downloadTitle) }
    var downloadArtist by rememberSaveable { mutableStateOf(initialConfig.downloadArtist) }
    var downloadAlbum by rememberSaveable { mutableStateOf(initialConfig.downloadAlbum) }
    var downloadYear by rememberSaveable { mutableStateOf(initialConfig.downloadYear) }
    var downloadTrack by rememberSaveable { mutableStateOf(initialConfig.downloadTrack) }
    var downloadDisc by rememberSaveable { mutableStateOf(initialConfig.downloadDisc) }
    var downloadGenre by rememberSaveable { mutableStateOf(initialConfig.downloadGenre) }
    var downloadComment by rememberSaveable { mutableStateOf(initialConfig.downloadComment) }

    val coverTargetValue = BatchSaveTarget.entries.firstOrNull { it.name == coverTarget } ?: BatchSaveTarget.Tag
    val lyricTargetValue = BatchSaveTarget.entries.firstOrNull { it.name == lyricTarget } ?: BatchSaveTarget.Tag

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Auto match tags") },
        text = {
            Column {
                BatchAutoMatchCheckRow(
                    label = "Cover",
                    checked = downloadCover,
                    target = coverTargetValue,
                    onCheckedChange = { downloadCover = it },
                    onTargetChange = { coverTarget = it.name }
                )
                HorizontalDivider()
                BatchAutoMatchCheckRow("Title", downloadTitle) { downloadTitle = it }
                HorizontalDivider()
                BatchAutoMatchCheckRow("Artist", downloadArtist) { downloadArtist = it }
                HorizontalDivider()
                BatchAutoMatchCheckRow("Album", downloadAlbum) { downloadAlbum = it }
                HorizontalDivider()
                BatchAutoMatchCheckRow("Year", downloadYear) { downloadYear = it }
                HorizontalDivider()
                BatchAutoMatchCheckRow("Track", downloadTrack) { downloadTrack = it }
                HorizontalDivider()
                BatchAutoMatchCheckRow("Disc", downloadDisc) { downloadDisc = it }
                HorizontalDivider()
                BatchAutoMatchCheckRow("Genre", downloadGenre) { downloadGenre = it }
                HorizontalDivider()
                BatchAutoMatchCheckRow("Comment", downloadComment) { downloadComment = it }
                HorizontalDivider()
                BatchAutoMatchCheckRow(
                    label = "Lyric",
                    checked = downloadLyric,
                    target = lyricTargetValue,
                    onCheckedChange = { downloadLyric = it },
                    onTargetChange = { lyricTarget = it.name }
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onRun(
                        BatchAutoMatchConfig(
                            downloadCover = downloadCover,
                            coverTarget = coverTargetValue,
                            downloadLyric = downloadLyric,
                            lyricTarget = lyricTargetValue,
                            downloadTitle = downloadTitle,
                            downloadArtist = downloadArtist,
                            downloadAlbum = downloadAlbum,
                            downloadYear = downloadYear,
                            downloadTrack = downloadTrack,
                            downloadDisc = downloadDisc,
                            downloadGenre = downloadGenre,
                            downloadComment = downloadComment
                        )
                    )
                }
            ) {
                Text("Run")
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
private fun BatchAutoMatchCheckRow(
    label: String,
    checked: Boolean,
    enabled: Boolean = true,
    target: BatchSaveTarget? = null,
    onTargetChange: ((BatchSaveTarget) -> Unit)? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    var expanded by rememberSaveable(label) { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp)
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f)
        )

        if (target != null && onTargetChange != null) {
            Box {
                OutlinedButton(
                    onClick = { expanded = true },
                    enabled = enabled,
                    modifier = Modifier
                        .width(132.dp)
                        .height(40.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = if (target == BatchSaveTarget.Tag) "Save to tag" else "Save to file",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }

                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Save to tag") },
                        onClick = {
                            expanded = false
                            onTargetChange(BatchSaveTarget.Tag)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Save to file") },
                        onClick = {
                            expanded = false
                            onTargetChange(BatchSaveTarget.File)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun BatchCorrectDialog(
    initialConfig: BatchCorrectConfig,
    onDismiss: () -> Unit,
    onRun: (BatchCorrectConfig) -> Unit
) {
    var lyricMode by rememberSaveable { mutableStateOf(initialConfig.lyricMode.name) }
    var lyricFileAction by rememberSaveable { mutableStateOf(initialConfig.lyricFileAction.name) }
    var overwriteLrc by rememberSaveable { mutableStateOf(initialConfig.overwriteLrc) }
    var pictureSaveAs by rememberSaveable { mutableStateOf(initialConfig.pictureSaveAs) }
    var tagsConvertMode by rememberSaveable { mutableStateOf(initialConfig.tagsConvertMode.name) }
    var clearCommentTag by rememberSaveable { mutableStateOf(initialConfig.clearCommentTag) }
    var clearAllTags by rememberSaveable { mutableStateOf(initialConfig.clearAllTags) }
    var filenameConvertMode by rememberSaveable { mutableStateOf(initialConfig.filenameConvertMode.name) }

    val lyricModeValue = LyricCorrectMode.entries.firstOrNull { it.name == lyricMode } ?: LyricCorrectMode.None
    val lyricFileActionValue = LyricFileAction.entries.firstOrNull { it.name == lyricFileAction } ?: LyricFileAction.None

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Correct tags") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                EnumChoiceRow(
                    label = "Lyric option",
                    options = LyricCorrectMode.entries,
                    current = lyricModeValue,
                    labelOf = { mode ->
                        when (mode) {
                            LyricCorrectMode.None -> "Disabled"
                            LyricCorrectMode.Reformat -> "Reformat"
                            LyricCorrectMode.RemoveTimeTag -> "Remove time tag"
                            LyricCorrectMode.DeleteBlankLines -> "Delete blank lines"
                            LyricCorrectMode.DeleteHeadTags -> "Delete head tags"
                            LyricCorrectMode.RemoveAll -> "Remove lyric"
                        }
                    },
                    onSelected = { lyricMode = it.name }
                )

                EnumChoiceRow(
                    label = "Lyric save/import",
                    options = LyricFileAction.entries,
                    current = lyricFileActionValue,
                    labelOf = { action ->
                        when (action) {
                            LyricFileAction.None -> "Disabled"
                            LyricFileAction.SaveAsLrc -> "Save as LRC"
                            LyricFileAction.ImportFromLrc -> "Import from LRC"
                        }
                    },
                    onSelected = { lyricFileAction = it.name }
                )

                AutoMatchCheckRow(
                    label = "Overwrite LRC when saving",
                    checked = overwriteLrc,
                    enabled = lyricFileActionValue == LyricFileAction.SaveAsLrc
                ) { overwriteLrc = it }

                AutoMatchCheckRow("Picture save as file", pictureSaveAs) { pictureSaveAs = it }
                EnumChoiceRow(
                    label = "Tags convert mode",
                    options = TextConvertMode.entries,
                    current = TextConvertMode.entries.firstOrNull { it.name == tagsConvertMode } ?: TextConvertMode.None,
                    labelOf = { mode ->
                        when (mode) {
                            TextConvertMode.None -> "Disabled"
                            TextConvertMode.TraditionalToSimplified -> "Traditional -> Simplified"
                            TextConvertMode.SimplifiedToTraditional -> "Simplified -> Traditional"
                        }
                    },
                    onSelected = { tagsConvertMode = it.name }
                )
                AutoMatchCheckRow("Clear comment tag", clearCommentTag) { clearCommentTag = it }
                AutoMatchCheckRow("Clear all tags", clearAllTags) { clearAllTags = it }
                EnumChoiceRow(
                    label = "Filename convert mode",
                    options = TextConvertMode.entries,
                    current = TextConvertMode.entries.firstOrNull { it.name == filenameConvertMode } ?: TextConvertMode.None,
                    labelOf = { mode ->
                        when (mode) {
                            TextConvertMode.None -> "Disabled"
                            TextConvertMode.TraditionalToSimplified -> "Traditional -> Simplified"
                            TextConvertMode.SimplifiedToTraditional -> "Simplified -> Traditional"
                        }
                    },
                    onSelected = { filenameConvertMode = it.name }
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onRun(
                        BatchCorrectConfig(
                            lyricMode = lyricModeValue,
                            lyricFileAction = lyricFileActionValue,
                            overwriteLrc = overwriteLrc,
                            pictureSaveAs = pictureSaveAs,
                            tagsConvertMode = TextConvertMode.entries.firstOrNull { it.name == tagsConvertMode }
                                ?: TextConvertMode.None,
                            clearCommentTag = clearCommentTag,
                            clearAllTags = clearAllTags,
                            filenameConvertMode = TextConvertMode.entries.firstOrNull { it.name == filenameConvertMode }
                                ?: TextConvertMode.None
                        )
                    )
                }
            ) {
                Text("Run")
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
private fun AutoMatchCheckRow(
    label: String,
    checked: Boolean,
    enabled: Boolean = true,
    target: BatchSaveTarget? = null,
    onTargetChange: ((BatchSaveTarget) -> Unit)? = null,
    onCheckedChange: (Boolean) -> Unit
) {
    var expanded by rememberSaveable(label) { mutableStateOf(false) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(vertical = 1.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Checkbox(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(label, modifier = Modifier.weight(1f))

        if (target != null && onTargetChange != null) {
            Box {
                OutlinedButton(
                    onClick = { expanded = true },
                    modifier = Modifier
                        .width(78.dp)
                        .height(30.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                ) {
                    Text(
                        text = if (target == BatchSaveTarget.Tag) "to tag" else "to file",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.Default.ArrowDropDown,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp)
                    )
                }

                DropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("to tag") },
                        onClick = {
                            expanded = false
                            onTargetChange(BatchSaveTarget.Tag)
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("to file") },
                        onClick = {
                            expanded = false
                            onTargetChange(BatchSaveTarget.File)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun <T> EnumChoiceRow(
    label: String,
    options: List<T>,
    current: T,
    labelOf: (T) -> String,
    onSelected: (T) -> Unit
) {
    var expanded by rememberSaveable(label) { mutableStateOf(false) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.bodySmall)
        Box(modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(
                onClick = { expanded = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(labelOf(current), modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
            }
            DropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false }
            ) {
                options.forEach { option ->
                    DropdownMenuItem(
                        text = { Text(labelOf(option)) },
                        onClick = {
                            expanded = false
                            onSelected(option)
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun BookmarkListDialog(
    bookmarks: Set<String>,
    onDismiss: () -> Unit,
    onOpenBookmark: (String) -> Unit
) {
    val sortedBookmarks = remember(bookmarks) {
        bookmarks.toList().sortedBy { path -> path.lowercase(Locale.getDefault()) }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Bookmarks") },
        text = {
            if (sortedBookmarks.isEmpty()) {
                Text("No bookmarks yet. Long press Bookmark to add the current folder.")
            } else {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    sortedBookmarks.forEach { path ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenBookmark(path) }
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Bookmark, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(path, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(if (sortedBookmarks.isEmpty()) "Got it" else "Close")
            }
        }
    )
}

@Composable
fun EditFolderPathDialog(
    currentPath: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var value by rememberSaveable(currentPath) { mutableStateOf(currentPath) }
    val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
    val normalized = value.trim()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit path") },
        text = {
            OutlinedTextField(
                value = value,
                onValueChange = { value = it },
                label = { Text("Folder path") },
                singleLine = true,
                trailingIcon = {
                    IconButton(
                        onClick = {
                            val clipboardText = clipboardManager.getText()?.text
                            if (!clipboardText.isNullOrBlank()) {
                                value = clipboardText
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Default.ContentPaste,
                            contentDescription = "Paste path"
                        )
                    }
                },
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(normalized) },
                enabled = normalized.isNotEmpty()
            ) {
                Text("Open")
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
fun DeleteFilesDialog(
    targets: List<String>,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val scrollState = rememberScrollState()
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete files") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Delete files:")
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 240.dp)
                        .verticalScroll(scrollState),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    targets.forEach { path ->
                        Text(path, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Delete", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
