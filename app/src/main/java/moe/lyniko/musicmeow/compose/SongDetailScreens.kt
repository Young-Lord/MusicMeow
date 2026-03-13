package moe.lyniko.musicmeow.compose

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.lyniko.musicmeow.compose.model.CoverArtAction
import moe.lyniko.musicmeow.compose.model.EditableTag
import moe.lyniko.musicmeow.compose.model.SongItem
import moe.lyniko.musicmeow.compose.model.WebSearchTarget

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongDetailLoadingScreen() {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Loading song details") }
            )
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                CircularProgressIndicator()
                Text(
                    text = "Reading tags and cover art...",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongDetailScreen(
    song: SongItem?,
    onBack: () -> Unit,
    onSearchTarget: (WebSearchTarget) -> Unit,
    onSave: (EditableTag) -> Unit,
    onSaveCover: (SongItem, ByteArray?, String) -> Unit
) {
    var edited by remember(song?.id, song?.tag) { mutableStateOf(song?.tag ?: EditableTag()) }
    var webMenuExpanded by rememberSaveable { mutableStateOf(false) }
    var showCoverActionDialog by rememberSaveable { mutableStateOf(false) }
    var showDiscardDialog by rememberSaveable { mutableStateOf(false) }
    var showNoChangesDialog by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current
    val isDirty = song != null && isTagModified(edited, song.tag)
    val coverPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val bytes = runCatching {
                context.contentResolver.openInputStream(uri)?.use { input -> input.readBytes() }
            }.getOrNull()
            if (bytes != null && bytes.isNotEmpty()) {
                edited = edited.copy(
                    coverArtAction = CoverArtAction.Replace,
                    coverArtBytes = bytes,
                    coverArtMimeType = context.contentResolver.getType(uri).orEmpty().ifBlank { "image/jpeg" }
                )
            }
        }
    }

    BackHandler(enabled = isDirty) {
        showDiscardDialog = true
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(song?.title ?: "Song not found") },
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
                    Box {
                        IconButton(
                            onClick = { webMenuExpanded = true },
                            enabled = song != null
                        ) {
                            Icon(Icons.Default.Search, contentDescription = "Web search")
                        }
                        DropdownMenu(
                            expanded = webMenuExpanded,
                            onDismissRequest = { webMenuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Search tags") },
                                onClick = {
                                    webMenuExpanded = false
                                    onSearchTarget(WebSearchTarget.Tags)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Search lyrics") },
                                onClick = {
                                    webMenuExpanded = false
                                    onSearchTarget(WebSearchTarget.Lyrics)
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Search picture") },
                                onClick = {
                                    webMenuExpanded = false
                                    onSearchTarget(WebSearchTarget.Picture)
                                }
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            if (song == null) {
                                return@IconButton
                            }
                            if (!isDirty) {
                                showNoChangesDialog = true
                            } else {
                                onSave(edited)
                            }
                        },
                        enabled = song != null
                    ) {
                        Icon(Icons.Default.Check, contentDescription = "Save")
                    }
                }
            )
        }
    ) { paddingValues ->
        if (song == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Text("The selected song is no longer available.")
            }
        } else {
            val coverBytes = if (edited.coverArtAction == CoverArtAction.Remove) null else edited.coverArtBytes
            val fileCoverFallback = if (edited.coverArtAction == CoverArtAction.Keep) {
                rememberFileCoverBitmap(song.path, maxDim = 640)
            } else {
                null
            }
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
                    .verticalScroll(rememberScrollState())
            ) {
                FullWidthCoverArt(
                    coverBytes = coverBytes,
                    fallbackBitmap = fileCoverFallback,
                    onClick = { showCoverActionDialog = true }
                )
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                ) {
                    TagEditor(
                        value = edited,
                        original = song.tag,
                        onValueChange = { edited = it }
                    )
                }
            }
        }
    }

    if (showCoverActionDialog && song != null) {
        val effectiveCoverBytes = when (edited.coverArtAction) {
            CoverArtAction.Remove -> null
            CoverArtAction.Keep -> edited.coverArtBytes ?: song.tag.coverArtBytes
            CoverArtAction.Replace -> edited.coverArtBytes
        }
        val effectiveCoverMimeType = edited.coverArtMimeType
            .ifBlank { song.tag.coverArtMimeType }
            .ifBlank { "image/jpeg" }
        CoverActionDialog(
            hasCover = effectiveCoverBytes != null && effectiveCoverBytes.isNotEmpty(),
            hasOriginalCover = song.tag.coverArtBytes != null && song.tag.coverArtBytes.isNotEmpty(),
            coverModified = edited.coverArtAction != CoverArtAction.Keep,
            onDismiss = { showCoverActionDialog = false },
            onPickFromGallery = {
                showCoverActionDialog = false
                coverPicker.launch("image/*")
            },
            onSearchWebPicture = {
                showCoverActionDialog = false
                onSearchTarget(WebSearchTarget.Picture)
            },
            onSaveCover = {
                showCoverActionDialog = false
                onSaveCover(song, effectiveCoverBytes, effectiveCoverMimeType)
            },
            onRemoveCover = {
                showCoverActionDialog = false
                edited = edited.copy(
                    coverArtAction = CoverArtAction.Remove,
                    coverArtBytes = null,
                    coverArtMimeType = ""
                )
            },
            onResetCover = {
                showCoverActionDialog = false
                edited = edited.copy(
                    coverArtAction = CoverArtAction.Keep,
                    coverArtBytes = song.tag.coverArtBytes,
                    coverArtMimeType = song.tag.coverArtMimeType
                )
            }
        )
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Discard changes?") },
            text = { Text("Your edits have not been saved yet.") },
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

    if (showNoChangesDialog) {
        AlertDialog(
            onDismissRequest = { showNoChangesDialog = false },
            title = { Text("No changes detected") },
            text = { Text("There are no modifications to save. Save anyway?") },
            confirmButton = {
                TextButton(onClick = {
                    showNoChangesDialog = false
                    if (song != null) {
                        onSave(edited)
                    }
                }) {
                    Text("Save")
                }
            },
            dismissButton = {
                TextButton(onClick = { showNoChangesDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun FullWidthCoverArt(
    coverBytes: ByteArray?,
    fallbackBitmap: androidx.compose.ui.graphics.ImageBitmap?,
    onClick: () -> Unit
) {
    val hasImageData = coverBytes != null && coverBytes.isNotEmpty()
    val tagBitmap = rememberImageBitmap(
        bytes = coverBytes,
        maxDimension = 1024
    )
    var retainedBitmap by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    val displayBitmap = tagBitmap ?: fallbackBitmap
    LaunchedEffect(displayBitmap) {
        if (displayBitmap != null) {
            retainedBitmap = displayBitmap
        }
    }
    val stableBitmap = displayBitmap ?: retainedBitmap
    val imageAlpha by animateFloatAsState(
        targetValue = if (stableBitmap != null) 1f else 0f,
        animationSpec = tween(durationMillis = 180),
        label = "cover-full-image-alpha"
    )
    val placeholderAlpha by animateFloatAsState(
        targetValue = if (stableBitmap == null) 1f else 0f,
        animationSpec = tween(durationMillis = 150),
        label = "cover-full-placeholder-alpha"
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .clickable { onClick() },
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Album,
            contentDescription = null,
            modifier = Modifier
                .size(96.dp)
                .graphicsLayer(alpha = placeholderAlpha * if (hasImageData) 0.42f else 1f),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (stableBitmap != null) {
            Image(
                bitmap = stableBitmap,
                contentDescription = "Cover art",
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(alpha = imageAlpha),
                contentScale = ContentScale.Crop
            )
        }
    }
}

@Composable
private fun CoverActionDialog(
    hasCover: Boolean,
    hasOriginalCover: Boolean,
    coverModified: Boolean,
    onDismiss: () -> Unit,
    onPickFromGallery: () -> Unit,
    onSearchWebPicture: () -> Unit,
    onSaveCover: () -> Unit,
    onRemoveCover: () -> Unit,
    onResetCover: () -> Unit
) {
    val actionItemColors = ListItemDefaults.colors(containerColor = androidx.compose.ui.graphics.Color.Transparent)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Cover art") },
        text = {
            Column {
                ListItem(
                    headlineContent = { Text(if (hasCover) "Replace from gallery" else "Choose from gallery") },
                    leadingContent = { Icon(Icons.Default.Edit, contentDescription = null) },
                    colors = actionItemColors,
                    modifier = Modifier.clickable { onPickFromGallery() }
                )
                ListItem(
                    headlineContent = { Text("Search web picture") },
                    leadingContent = { Icon(Icons.Default.Search, contentDescription = null) },
                    colors = actionItemColors,
                    modifier = Modifier.clickable { onSearchWebPicture() }
                )
                if (hasCover || hasOriginalCover) {
                    ListItem(
                        headlineContent = { Text("Save cover") },
                        leadingContent = { Icon(Icons.Default.Folder, contentDescription = null) },
                        colors = actionItemColors,
                        modifier = Modifier.clickable { onSaveCover() }
                    )
                }
                if (hasCover) {
                    ListItem(
                        headlineContent = { Text("Remove cover") },
                        leadingContent = { Icon(Icons.Default.Close, contentDescription = null) },
                        colors = actionItemColors,
                        modifier = Modifier.clickable { onRemoveCover() }
                    )
                }
                if (coverModified) {
                    ListItem(
                        headlineContent = { Text("Reset cover change") },
                        leadingContent = { Icon(Icons.Default.Album, contentDescription = null) },
                        colors = actionItemColors,
                        modifier = Modifier.clickable { onResetCover() }
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
private fun TagEditor(
    value: EditableTag,
    original: EditableTag,
    onValueChange: (EditableTag) -> Unit,
    modifier: Modifier = Modifier
) {
    var charsetDialogField by rememberSaveable { mutableStateOf<String?>(null) }
    var charsetDialogCurrentValue by rememberSaveable { mutableStateOf("") }

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(10.dp)) {
        TagFieldWithCharset(modifiedLabel("Title", value.title != original.title), value.title, {
            onValueChange(value.copy(title = it))
        }) {
            charsetDialogField = "Title"
            charsetDialogCurrentValue = value.title
        }
        TagFieldWithCharset(modifiedLabel("Artist", value.artist != original.artist), value.artist, {
            onValueChange(value.copy(artist = it))
        }) {
            charsetDialogField = "Artist"
            charsetDialogCurrentValue = value.artist
        }
        TagFieldWithCharset(modifiedLabel("Album", value.album != original.album), value.album, {
            onValueChange(value.copy(album = it))
        }) {
            charsetDialogField = "Album"
            charsetDialogCurrentValue = value.album
        }
        TagFieldWithCharset(modifiedLabel("Album Artist", value.albumArtist != original.albumArtist), value.albumArtist, {
            onValueChange(value.copy(albumArtist = it))
        }) {
            charsetDialogField = "Album Artist"
            charsetDialogCurrentValue = value.albumArtist
        }
        TagField(modifiedLabel("Year", value.year != original.year), value.year) {
            onValueChange(value.copy(year = it))
        }
        TagField(modifiedLabel("Track", value.track != original.track), value.track) {
            onValueChange(value.copy(track = it))
        }
        TagField(modifiedLabel("Disc", value.disc != original.disc), value.disc) {
            onValueChange(value.copy(disc = it))
        }
        TagFieldWithCharset(modifiedLabel("Genre", value.genre != original.genre), value.genre, {
            onValueChange(value.copy(genre = it))
        }) {
            charsetDialogField = "Genre"
            charsetDialogCurrentValue = value.genre
        }
        TagFieldWithCharset(modifiedLabel("Composer", value.composer != original.composer), value.composer, {
            onValueChange(value.copy(composer = it))
        }) {
            charsetDialogField = "Composer"
            charsetDialogCurrentValue = value.composer
        }
        TagFieldWithCharset(modifiedLabel("Lyricist", value.lyricist != original.lyricist), value.lyricist, {
            onValueChange(value.copy(lyricist = it))
        }) {
            charsetDialogField = "Lyricist"
            charsetDialogCurrentValue = value.lyricist
        }
        TagFieldWithCharset(modifiedLabel("Comment", value.comment != original.comment), value.comment, {
            onValueChange(value.copy(comment = it))
        }) {
            charsetDialogField = "Comment"
            charsetDialogCurrentValue = value.comment
        }
        TagField(modifiedLabel("Lyric", value.lyric != original.lyric), value.lyric, singleLine = false, minLines = 4) {
            onValueChange(value.copy(lyric = it))
        }
    }

    if (charsetDialogField != null) {
        CharsetConvertDialog(
            fieldName = charsetDialogField!!,
            currentValue = charsetDialogCurrentValue,
            onDismiss = { charsetDialogField = null },
            onApply = { converted ->
                when (charsetDialogField) {
                    "Title" -> onValueChange(value.copy(title = converted))
                    "Artist" -> onValueChange(value.copy(artist = converted))
                    "Album" -> onValueChange(value.copy(album = converted))
                    "Album Artist" -> onValueChange(value.copy(albumArtist = converted))
                    "Genre" -> onValueChange(value.copy(genre = converted))
                    "Composer" -> onValueChange(value.copy(composer = converted))
                    "Lyricist" -> onValueChange(value.copy(lyricist = converted))
                    "Comment" -> onValueChange(value.copy(comment = converted))
                }
                charsetDialogField = null
            }
        )
    }
}

@Composable
private fun TagField(
    label: String,
    content: String,
    singleLine: Boolean = true,
    minLines: Int = 1,
    onValueChange: (String) -> Unit
) {
    OutlinedTextField(
        value = content,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label) },
        singleLine = singleLine,
        minLines = minLines
    )
}

@Composable
private fun TagFieldWithCharset(
    label: String,
    content: String,
    onValueChange: (String) -> Unit,
    onCharsetClick: () -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(
            value = content,
            onValueChange = onValueChange,
            modifier = Modifier.weight(1f),
            label = { Text(label) },
            singleLine = true
        )
        IconButton(onClick = onCharsetClick) {
            Icon(
                imageVector = Icons.Default.Build,
                contentDescription = "Convert charset",
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

private fun modifiedLabel(label: String, isModified: Boolean): String {
    return if (isModified) "$label (modified)" else label
}

private fun isTagModified(edited: EditableTag, original: EditableTag): Boolean {
    if (edited.title != original.title) return true
    if (edited.artist != original.artist) return true
    if (edited.album != original.album) return true
    if (edited.albumArtist != original.albumArtist) return true
    if (edited.year != original.year) return true
    if (edited.track != original.track) return true
    if (edited.disc != original.disc) return true
    if (edited.genre != original.genre) return true
    if (edited.composer != original.composer) return true
    if (edited.lyricist != original.lyricist) return true
    if (edited.comment != original.comment) return true
    if (edited.lyric != original.lyric) return true
    if (edited.coverArtAction != CoverArtAction.Keep) return true
    return false
}

private data class CharsetEntry(
    val name: String,
    val displayName: String,
    val sourceCharset: String? = null,
    val targetCharset: String? = null
)

private val CHARSET_ENTRIES = listOf(
    CharsetEntry("UTF-8", "UTF-8 (Unicode)"),
    CharsetEntry("GB18030", "GB18030 (Simplified Chinese)", sourceCharset = "ISO-8859-1", targetCharset = "GB18030"),
    CharsetEntry("GBK", "GBK (Simplified Chinese)", sourceCharset = "ISO-8859-1", targetCharset = "GBK"),
    CharsetEntry("BIG5", "BIG5 (Traditional Chinese)", sourceCharset = "ISO-8859-1", targetCharset = "BIG5"),
    CharsetEntry("Shift_JIS", "Shift_JIS (Japanese)", sourceCharset = "ISO-8859-1", targetCharset = "Shift_JIS"),
    CharsetEntry("EUC-KR", "EUC-KR (Korean)", sourceCharset = "ISO-8859-1", targetCharset = "EUC-KR"),
    CharsetEntry("ISO-8859-1=>GB", "ISO-8859-1 => GB18030", sourceCharset = "ISO-8859-1", targetCharset = "GB18030"),
    CharsetEntry("ISO-8859-1=>BIG5", "ISO-8859-1 => BIG5", sourceCharset = "ISO-8859-1", targetCharset = "BIG5"),
    CharsetEntry("ISO-8859-1=>Shift_JIS", "ISO-8859-1 => Shift_JIS", sourceCharset = "ISO-8859-1", targetCharset = "Shift_JIS"),
    CharsetEntry("GB=>BIG5", "GB => BIG5", sourceCharset = "GB18030", targetCharset = "BIG5"),
    CharsetEntry("BIG5=>GB", "BIG5 => GB18030", sourceCharset = "BIG5", targetCharset = "GB18030"),
    CharsetEntry("WINDOWS-1251", "WINDOWS-1251 (Cyrillic)", sourceCharset = "ISO-8859-1", targetCharset = "WINDOWS-1251"),
    CharsetEntry("WINDOWS-1252", "WINDOWS-1252 (West Europe)", sourceCharset = "ISO-8859-1", targetCharset = "WINDOWS-1252"),
    CharsetEntry("WINDOWS-1256", "WINDOWS-1256 (Arabic)", sourceCharset = "ISO-8859-1", targetCharset = "WINDOWS-1256")
)

private fun tryConvertCharset(text: String, entry: CharsetEntry): String {
    if (text.isBlank()) return text
    val src = entry.sourceCharset ?: return text
    val tgt = entry.targetCharset ?: return text
    return runCatching {
        val srcCharset = java.nio.charset.Charset.forName(src)
        val tgtCharset = java.nio.charset.Charset.forName(tgt)
        String(text.toByteArray(srcCharset), tgtCharset)
    }.getOrDefault(text)
}

@Composable
private fun CharsetConvertDialog(
    fieldName: String,
    currentValue: String,
    onDismiss: () -> Unit,
    onApply: (String) -> Unit
) {
    val previews = remember(currentValue) {
        CHARSET_ENTRIES.map { entry ->
            entry to tryConvertCharset(currentValue, entry)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Convert charset: $fieldName") },
        text = {
            androidx.compose.foundation.lazy.LazyColumn(
                modifier = Modifier.heightIn(max = 400.dp)
            ) {
                items(previews.size) { index ->
                    val (entry, preview) = previews[index]
                    val previewText = if (preview.length > 80) preview.take(80) + "..." else preview
                    ListItem(
                        headlineContent = {
                            Text(
                                text = previewText,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        },
                        supportingContent = {
                            Text(
                                text = entry.displayName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        modifier = Modifier.clickable { onApply(preview) }
                    )
                    if (index < previews.lastIndex) {
                        androidx.compose.material3.HorizontalDivider()
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
