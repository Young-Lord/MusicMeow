package moe.lyniko.musicmeow.compose

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import moe.lyniko.musicmeow.compose.model.CoverArtAction
import moe.lyniko.musicmeow.compose.model.EditableTag
import moe.lyniko.musicmeow.compose.model.KEEP_VALUE
import moe.lyniko.musicmeow.compose.model.SongItem

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchEditScreen(
    selectedCount: Int,
    selectedSongs: List<SongItem>,
    onBack: () -> Unit,
    onApply: (EditableTag) -> Unit
) {
    var template by remember(selectedSongs) { mutableStateOf(EditableTag.keepTemplate()) }
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val bytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input -> input.readBytes() }
            }.getOrNull()
            if (bytes != null && bytes.isNotEmpty()) {
                template = template.copy(
                    coverArtAction = CoverArtAction.Replace,
                    coverArtBytes = bytes,
                    coverArtMimeType = context.contentResolver.getType(uri).orEmpty().ifBlank { "image/jpeg" }
                )
            }
        }
    }

    val keepTemplate = EditableTag.keepTemplate()
    val isDirty = template != keepTemplate
    BackHandler(enabled = isDirty) {
        showDiscardDialog = true
    }

    val firstExistingCover = remember(selectedSongs) {
        selectedSongs.firstNotNullOfOrNull { song -> song.tag.coverArtBytes }
    }

    val titleOptions = remember(selectedSongs) { batchOptions(selectedSongs) { it.tag.title } }
    val artistOptions = remember(selectedSongs) { batchOptions(selectedSongs) { it.tag.artist } }
    val albumOptions = remember(selectedSongs) { batchOptions(selectedSongs) { it.tag.album } }
    val albumArtistOptions = remember(selectedSongs) { batchOptions(selectedSongs) { it.tag.albumArtist } }
    val yearOptions = remember(selectedSongs) { batchOptions(selectedSongs) { it.tag.year } }
    val trackOptions = remember(selectedSongs) { batchOptions(selectedSongs) { it.tag.track } }
    val discOptions = remember(selectedSongs) { batchOptions(selectedSongs) { it.tag.disc } }
    val genreOptions = remember(selectedSongs) { batchOptions(selectedSongs) { it.tag.genre } }
    val composerOptions = remember(selectedSongs) { batchOptions(selectedSongs) { it.tag.composer } }
    val lyricistOptions = remember(selectedSongs) { batchOptions(selectedSongs) { it.tag.lyricist } }
    val commentOptions = remember(selectedSongs) { batchOptions(selectedSongs) { it.tag.comment } }
    val lyricOptions = remember(selectedSongs) { batchOptions(selectedSongs) { it.tag.lyric } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Batch Edit ($selectedCount)") },
                navigationIcon = {
                    IconButton(onClick = {
                        if (isDirty) {
                            showDiscardDialog = true
                        } else {
                            onBack()
                        }
                    }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(onClick = { template = keepTemplate }) {
                        Text("Reset")
                    }
                    TextButton(onClick = { onApply(template) }) {
                        Text("Apply")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Text(
                text = "Use $KEEP_VALUE to preserve existing values.",
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Medium
            )
            Spacer(modifier = Modifier.height(8.dp))
            CoverArtSection(
                coverBytes = when (template.coverArtAction) {
                    CoverArtAction.Keep -> null
                    CoverArtAction.Replace -> template.coverArtBytes
                    CoverArtAction.Remove -> null
                },
                onPickCover = { coverPicker.launch("image/*") },
                onRemoveCover = {
                    template = template.copy(
                        coverArtAction = CoverArtAction.Remove,
                        coverArtBytes = null,
                        coverArtMimeType = ""
                    )
                },
                onResetCover = {
                    template = template.copy(
                        coverArtAction = CoverArtAction.Keep,
                        coverArtBytes = null,
                        coverArtMimeType = ""
                    )
                },
                showReset = template.coverArtAction != CoverArtAction.Keep
            )
            if (firstExistingCover != null) {
                TextButton(
                    onClick = {
                        template = template.copy(
                            coverArtAction = CoverArtAction.Replace,
                            coverArtBytes = firstExistingCover,
                            coverArtMimeType = "image/jpeg"
                        )
                    }
                ) {
                    Text("Use existing selected cover")
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            BatchTagEditor(
                value = template,
                onValueChange = { template = it },
                titleOptions = titleOptions,
                artistOptions = artistOptions,
                albumOptions = albumOptions,
                albumArtistOptions = albumArtistOptions,
                yearOptions = yearOptions,
                trackOptions = trackOptions,
                discOptions = discOptions,
                genreOptions = genreOptions,
                composerOptions = composerOptions,
                lyricistOptions = lyricistOptions,
                commentOptions = commentOptions,
                lyricOptions = lyricOptions
            )
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Discard changes?") },
            text = { Text("Batch edits are not saved yet.") },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardDialog = false
                    onBack()
                }) {
                    Text("Discard")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

private fun batchOptions(songs: List<SongItem>, selector: (SongItem) -> String): List<String> {
    val set = linkedSetOf(KEEP_VALUE, "<blank>")
    songs.forEach { song ->
        val value = selector(song).trim()
        if (value.isNotEmpty()) {
            set += value
        }
    }
    return set.take(502)
}

@Composable
private fun BatchTagEditor(
    value: EditableTag,
    onValueChange: (EditableTag) -> Unit,
    titleOptions: List<String>,
    artistOptions: List<String>,
    albumOptions: List<String>,
    albumArtistOptions: List<String>,
    yearOptions: List<String>,
    trackOptions: List<String>,
    discOptions: List<String>,
    genreOptions: List<String>,
    composerOptions: List<String>,
    lyricistOptions: List<String>,
    commentOptions: List<String>,
    lyricOptions: List<String>
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        BatchTagField("Title", value.title, titleOptions) { onValueChange(value.copy(title = it)) }
        BatchTagField("Artist", value.artist, artistOptions) { onValueChange(value.copy(artist = it)) }
        BatchTagField("Album", value.album, albumOptions) { onValueChange(value.copy(album = it)) }
        BatchTagField("Album Artist", value.albumArtist, albumArtistOptions) { onValueChange(value.copy(albumArtist = it)) }
        BatchTagField("Year", value.year, yearOptions) { onValueChange(value.copy(year = it)) }
        BatchTagField("Track", value.track, trackOptions) { onValueChange(value.copy(track = it)) }
        BatchTagField("Disc", value.disc, discOptions) { onValueChange(value.copy(disc = it)) }
        BatchTagField("Genre", value.genre, genreOptions) { onValueChange(value.copy(genre = it)) }
        BatchTagField("Composer", value.composer, composerOptions) { onValueChange(value.copy(composer = it)) }
        BatchTagField("Lyricist", value.lyricist, lyricistOptions) { onValueChange(value.copy(lyricist = it)) }
        BatchTagField("Comment", value.comment, commentOptions) { onValueChange(value.copy(comment = it)) }
        BatchTagField("Lyric", value.lyric, lyricOptions, singleLine = false, minLines = 4) {
            onValueChange(value.copy(lyric = it))
        }
    }
}

@Composable
private fun BatchTagField(
    label: String,
    content: String,
    options: List<String>,
    singleLine: Boolean = true,
    minLines: Int = 1,
    onValueChange: (String) -> Unit
) {
    var expanded by rememberSaveable(label) { mutableStateOf(false) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = content,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            label = { Text(label) },
            singleLine = singleLine,
            minLines = minLines
        )
        IconButton(onClick = { expanded = true }) {
            Icon(Icons.Default.ArrowDropDown, contentDescription = "Show options")
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option) },
                    onClick = {
                        expanded = false
                        onValueChange(if (option == "<blank>") "" else option)
                    }
                )
            }
        }
    }
}

@Composable
private fun CoverArtSection(
    coverBytes: ByteArray?,
    onPickCover: () -> Unit,
    onRemoveCover: () -> Unit,
    onResetCover: () -> Unit,
    showReset: Boolean
) {
    val hasImageData = coverBytes != null && coverBytes.isNotEmpty()
    val bitmap = rememberImageBitmap(
        bytes = coverBytes,
        maxDimension = 256
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(112.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentAlignment = Alignment.Center
        ) {
            when {
                bitmap != null -> {
                    Image(
                        bitmap = bitmap,
                        contentDescription = "Cover art",
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }

                !hasImageData -> {
                    Icon(
                        imageVector = Icons.Default.Album,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                else -> Unit
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            OutlinedButton(onClick = onPickCover) {
                Text(if (hasImageData) "Replace cover" else "Choose cover")
            }
            OutlinedButton(onClick = onRemoveCover) {
                Text("Remove cover")
            }
            if (showReset) {
                TextButton(onClick = onResetCover) {
                    Text("Reset cover change")
                }
            }
        }
    }
}
