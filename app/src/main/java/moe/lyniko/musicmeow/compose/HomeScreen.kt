package moe.lyniko.musicmeow.compose

import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import moe.lyniko.musicmeow.compose.model.AlbumItem
import moe.lyniko.musicmeow.compose.model.ArtistItem
import moe.lyniko.musicmeow.compose.model.FileItem
import moe.lyniko.musicmeow.compose.model.HomeTab
import moe.lyniko.musicmeow.compose.model.MusicTagUiState
import moe.lyniko.musicmeow.compose.model.SongItem
import java.io.File

@Composable
fun HomeScreen(
    uiState: MusicTagUiState,
    modifier: Modifier = Modifier,
    songListState: LazyListState,
    albumListState: LazyListState,
    artistListState: LazyListState,
    folderListState: LazyListState,
    onTabSelected: (HomeTab) -> Unit,
    onSongClick: (SongItem) -> Unit,
    onSongLongClick: (SongItem) -> Unit,
    onPlaySong: (SongItem) -> Unit,
    onRenameSong: (Long, String) -> Unit,
    onDeleteSong: (Long) -> Unit,
    onShareSong: (SongItem) -> Unit,
    onAlbumClick: (AlbumItem) -> Unit,
    onAlbumLongClick: (AlbumItem) -> Unit,
    onArtistClick: (ArtistItem) -> Unit,
    onArtistLongClick: (ArtistItem) -> Unit,
    onFolderClick: (FileItem) -> Unit,
    onGoUpFolder: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenFolderPath: (String) -> Unit,
    onPathCopied: () -> Unit,
    onRefreshCurrentFolder: () -> Unit,
    onRefreshLibrary: () -> Unit
) {
    val visibleTabs = uiState.visibleTabs

    if (visibleTabs.isEmpty()) {
        Box(
            modifier = modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("=^..^=", style = MaterialTheme.typography.displayLarge)
                Spacer(modifier = Modifier.height(16.dp))
                Text("Meow~ All tabs are hidden.", style = MaterialTheme.typography.bodyLarge)
                Text(
                    "Go to Settings > Display to bring them back.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        return
    }

    val currentIndex = visibleTabs.indexOf(uiState.activeTab).coerceAtLeast(0)

    Column(
        modifier = modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    change.consume()
                }
            }
    ) {
        TabRow(selectedTabIndex = currentIndex) {
            visibleTabs.forEach { tab ->
                Tab(
                    selected = uiState.activeTab == tab,
                    onClick = { onTabSelected(tab) },
                    text = { Text(tab.title) },
                    selectedContentColor = MaterialTheme.colorScheme.primary,
                    unselectedContentColor = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        when (uiState.activeTab) {
            HomeTab.Folder -> FolderTab(
                currentFolder = uiState.currentFolder,
                folderItems = sortFolders(
                    filterFolders(uiState.folderItems, uiState.searchQuery),
                    uiState.folderSongs.associateBy { song -> song.path },
                    uiState.sortOption
                ),
                showFolderImage = uiState.settings.showFolderImage,
                songs = uiState.folderSongs,
                selectedSongIds = uiState.selectedSongIds,
                selectionMode = uiState.selectionMode,
                showSongCover = uiState.settings.showFileTagsImage,
                onFolderClick = onFolderClick,
                onSongClick = onSongClick,
                onSongLongClick = onSongLongClick,
                onPlaySong = onPlaySong,
                onRenameSong = onRenameSong,
                onDeleteSong = onDeleteSong,
                onShareSong = onShareSong,
                onGoUpFolder = onGoUpFolder,
                onToggleBookmark = onToggleBookmark,
                onOpenFolderPath = onOpenFolderPath,
                onPathCopied = onPathCopied,
                bookmarked = uiState.bookmarks.contains(uiState.currentFolder),
                bookmarks = uiState.bookmarks,
                listState = folderListState,
                isRefreshing = uiState.isRefreshing,
                isCoverPreloading = uiState.isFolderCoverPreloading,
                onRefresh = onRefreshCurrentFolder
            )

            HomeTab.Album -> AlbumTab(
                albums = sortAlbums(filterAlbums(uiState.albums, uiState.searchQuery), uiState.sortOption),
                selected = uiState.selectedAlbumIds,
                showAlbumArtImage = uiState.settings.showAlbumArtImage,
                listState = albumListState,
                onAlbumClick = onAlbumClick,
                onAlbumLongClick = onAlbumLongClick,
                isRefreshing = uiState.isRefreshing,
                onRefresh = onRefreshLibrary
            )

            HomeTab.Artist -> ArtistTab(
                artists = sortArtists(filterArtists(uiState.artists, uiState.searchQuery), uiState.sortOption),
                selected = uiState.selectedArtistIds,
                listState = artistListState,
                onArtistClick = onArtistClick,
                onArtistLongClick = onArtistLongClick,
                isRefreshing = uiState.isRefreshing,
                onRefresh = onRefreshLibrary
            )

            HomeTab.Song -> SongTab(
                songs = sortSongs(filterSongs(uiState.songs, uiState.searchQuery), uiState.sortOption),
                selected = uiState.selectedSongIds,
                showTagImage = uiState.settings.showFileTagsImage,
                listState = songListState,
                onSongClick = onSongClick,
                onSongLongClick = onSongLongClick,
                onPlaySong = onPlaySong,
                onRenameSong = onRenameSong,
                onDeleteSong = onDeleteSong,
                onShareSong = onShareSong,
                isRefreshing = uiState.isRefreshing,
                onRefresh = onRefreshLibrary
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FolderTab(
    currentFolder: String,
    folderItems: List<FileItem>,
    showFolderImage: Boolean,
    songs: List<SongItem>,
    selectedSongIds: Set<Long>,
    selectionMode: Boolean,
    showSongCover: Boolean,
    onFolderClick: (FileItem) -> Unit,
    onSongClick: (SongItem) -> Unit,
    onSongLongClick: (SongItem) -> Unit,
    onPlaySong: (SongItem) -> Unit,
    onRenameSong: (Long, String) -> Unit,
    onDeleteSong: (Long) -> Unit,
    onShareSong: (SongItem) -> Unit,
    onGoUpFolder: () -> Unit,
    onToggleBookmark: () -> Unit,
    onOpenFolderPath: (String) -> Unit,
    onPathCopied: () -> Unit,
    bookmarked: Boolean,
    bookmarks: Set<String>,
    listState: LazyListState,
    isRefreshing: Boolean,
    isCoverPreloading: Boolean,
    onRefresh: () -> Unit
) {
    val songsByPath = remember(songs) { songs.associateBy { song -> song.path } }
    val clipboardManager = LocalClipboardManager.current
    var showBookmarksDialog by rememberSaveable { mutableStateOf(false) }
    var showPathEditDialog by rememberSaveable { mutableStateOf(false) }
    val firstVisibleIndex = listState.firstVisibleItemIndex

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilterChip(
                selected = false,
                onClick = onGoUpFolder,
                label = { Text("Up") },
                leadingIcon = { Icon(Icons.Default.ArrowUpward, contentDescription = null) }
            )
            OutlinedCard(
                modifier = Modifier.combinedClickable(
                    onClick = { showBookmarksDialog = true },
                    onLongClick = onToggleBookmark
                )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (bookmarked) {
                            Icons.Default.Bookmark
                        } else {
                            Icons.Outlined.BookmarkBorder
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(if (bookmarked) "Bookmarked" else "Bookmark")
                }
            }
        }

        OutlinedCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp)
                .combinedClickable(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(currentFolder))
                        onPathCopied()
                    },
                    onLongClick = { showPathEditDialog = true }
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = currentFolder,
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = onRefresh,
            modifier = Modifier.fillMaxSize()
        ) {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(bottom = 96.dp)
            ) {
                itemsIndexed(folderItems, key = { _, item -> item.id }) { index, item ->
                    if (item.isDirectory) {
                        val disabledInSelection = selectionMode
                        ListItem(
                            headlineContent = { Text(item.name) },
                            supportingContent = { Text("Folder") },
                            leadingContent = {
                                if (showFolderImage) {
                                    Icon(
                                        imageVector = Icons.Default.Folder,
                                        contentDescription = null
                                    )
                                }
                            },
                            trailingContent = {
                                Text(formatDate(item.modifiedMs))
                            },
                            colors = if (disabledInSelection) {
                                ListItemDefaults.colors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    headlineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f),
                                    supportingColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                    leadingIconColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                    trailingIconColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                )
                            } else {
                                ListItemDefaults.colors()
                            },
                            modifier = if (disabledInSelection) {
                                Modifier.fillMaxWidth()
                            } else {
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onFolderClick(item) }
                            }
                        )
                    } else {
                        val matchedSong = songsByPath[item.path]
                        if (matchedSong != null) {
                            if (matchedSong.isLocal && !matchedSong.tagLoaded) {
                                ListItem(
                                    headlineContent = { Text(item.name) },
                                    supportingContent = { Text("Loading tags...") },
                                    leadingContent = {
                                        androidx.compose.foundation.layout.Spacer(
                                            modifier = Modifier.size(48.dp)
                                        )
                                    },
                                    trailingContent = {
                                        IconButton(onClick = {}, enabled = false) {
                                            Icon(Icons.Default.MoreVert, contentDescription = null)
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                HorizontalDivider()
                                return@itemsIndexed
                            }
                            val canLoadArtwork = shouldLoadArtworkAtIndex(index, firstVisibleIndex)
                            val loadOrder = artworkLoadOrder(index, firstVisibleIndex)
                            val isSelected = selectedSongIds.contains(matchedSong.id)
                            val tagBitmap = rememberImageBitmap(
                                bytes = matchedSong.tag.coverArtBytes,
                                maxDimension = 128,
                                allowAsyncDecode = canLoadArtwork && !isCoverPreloading,
                                loadOrder = loadOrder
                            )
                            val fileCoverBitmap = if (tagBitmap == null && showSongCover) {
                                rememberFileCoverBitmap(
                                    songPath = matchedSong.path,
                                    allowAsyncLoad = canLoadArtwork && !isCoverPreloading,
                                    loadOrder = loadOrder
                                )
                            } else {
                                null
                            }
                            val coverBitmap = tagBitmap ?: fileCoverBitmap
                            SongListItemWithMenu(
                                song = matchedSong,
                                coverBitmap = if (showSongCover) coverBitmap else null,
                                hasImageData = showSongCover,
                                isSelected = isSelected,
                                onClick = { onSongClick(matchedSong) },
                                onLongClick = { onSongLongClick(matchedSong) },
                                onPlay = { onPlaySong(matchedSong) },
                                onRename = { newName -> onRenameSong(matchedSong.id, newName) },
                                onDelete = { onDeleteSong(matchedSong.id) },
                                onShare = { onShareSong(matchedSong) }
                            )
                        } else {
                            ListItem(
                                headlineContent = { Text(item.name) },
                                supportingContent = { Text(readableSize(item.size)) },
                                leadingContent = {
                                    if (showFolderImage) {
                                        Icon(
                                            imageVector = Icons.Default.LibraryMusic,
                                            contentDescription = null
                                        )
                                    }
                                },
                                trailingContent = {
                                    Text(formatDate(item.modifiedMs))
                                },
                                modifier = Modifier.clickable { onFolderClick(item) }
                            )
                        }
                    }
                    HorizontalDivider()
                }
            }
        }
    }

    if (showBookmarksDialog) {
        BookmarkListDialog(
            bookmarks = bookmarks,
            onDismiss = { showBookmarksDialog = false },
            onOpenBookmark = { path ->
                showBookmarksDialog = false
                onOpenFolderPath(path)
            }
        )
    }

    if (showPathEditDialog) {
        EditFolderPathDialog(
            currentPath = currentFolder,
            onDismiss = { showPathEditDialog = false },
            onConfirm = { path ->
                showPathEditDialog = false
                onOpenFolderPath(path)
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SongTab(
    songs: List<SongItem>,
    selected: Set<Long>,
    showTagImage: Boolean,
    listState: LazyListState,
    onSongClick: (SongItem) -> Unit,
    onSongLongClick: (SongItem) -> Unit,
    onPlaySong: (SongItem) -> Unit,
    onRenameSong: (Long, String) -> Unit,
    onDeleteSong: (Long) -> Unit,
    onShareSong: (SongItem) -> Unit,
    isRefreshing: Boolean,
    onRefresh: () -> Unit
) {
    val firstVisibleIndex = listState.firstVisibleItemIndex
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                val canLoadArtwork = shouldLoadArtworkAtIndex(index, firstVisibleIndex)
                val loadOrder = artworkLoadOrder(index, firstVisibleIndex)
                val isSelected = selected.contains(song.id)
                val tagBitmap = rememberImageBitmap(
                    bytes = song.tag.coverArtBytes,
                    maxDimension = 128,
                    allowAsyncDecode = canLoadArtwork,
                    loadOrder = loadOrder
                )
                val fileCoverBitmap = if (tagBitmap == null && showTagImage) {
                    rememberFileCoverBitmap(
                        songPath = song.path,
                        allowAsyncLoad = canLoadArtwork,
                        loadOrder = loadOrder
                    )
                } else {
                    null
                }
                val coverBitmap = tagBitmap ?: fileCoverBitmap
                SongListItemWithMenu(
                    song = song,
                    coverBitmap = if (showTagImage) coverBitmap else null,
                    hasImageData = showTagImage,
                    isSelected = isSelected,
                    onClick = { onSongClick(song) },
                    onLongClick = { onSongLongClick(song) },
                    onPlay = { onPlaySong(song) },
                    onRename = { newName -> onRenameSong(song.id, newName) },
                    onDelete = { onDeleteSong(song.id) },
                    onShare = { onShareSong(song) }
                )
                HorizontalDivider()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScopedSongsScreen(
    title: String,
    songs: List<SongItem>,
    selected: Set<Long>,
    selectedCount: Int,
    listState: LazyListState,
    selectionMode: Boolean,
    showBatchActions: Boolean,
    onBack: () -> Unit,
    onClearSelection: () -> Unit,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,
    onSongClick: (SongItem) -> Unit,
    onSongLongClick: (SongItem) -> Unit,
    onPlaySong: (SongItem) -> Unit,
    onRenameSong: (Long, String) -> Unit,
    onDeleteSong: (Long) -> Unit,
    onShareSong: (SongItem) -> Unit,
    onAutoMatch: () -> Unit,
    onFilenameTools: () -> Unit,
    onCorrect: () -> Unit,
    onBatchEdit: () -> Unit,
    onBatchDelete: () -> Unit
) {
    val firstVisibleIndex = listState.firstVisibleItemIndex
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = if (selectionMode) {
                            "$selectedCount selected"
                        } else {
                            title
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    if (selectionMode) {
                        IconButton(onClick = onClearSelection) {
                            Icon(Icons.Default.Close, contentDescription = "Clear selection")
                        }
                    } else {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                        }
                    }
                },
                actions = {
                    if (selectionMode) {
                        IconButton(onClick = onSelectAll) {
                            Icon(Icons.Default.SelectAll, contentDescription = "Select all")
                        }
                        IconButton(onClick = onInvertSelection) {
                            Icon(Icons.Default.SwapHoriz, contentDescription = "Invert selection")
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            if (showBatchActions) {
                BatchActionFab(
                    showCutAction = false,
                    showDeleteAction = true,
                    onAutoMatch = onAutoMatch,
                    onFilenameTools = onFilenameTools,
                    onCorrect = onCorrect,
                    onBatchEdit = onBatchEdit,
                    onBatchCut = {},
                    onBatchDelete = onBatchDelete
                )
            }
        }
    ) { paddingValues ->
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            itemsIndexed(songs, key = { _, song -> song.id }) { index, song ->
                val canLoadArtwork = shouldLoadArtworkAtIndex(index, firstVisibleIndex)
                val loadOrder = artworkLoadOrder(index, firstVisibleIndex)
                val isSelected = selected.contains(song.id)
                val tagBitmap = rememberImageBitmap(
                    bytes = song.tag.coverArtBytes,
                    maxDimension = 128,
                    allowAsyncDecode = canLoadArtwork,
                    loadOrder = loadOrder
                )
                val fileCoverBitmap = if (tagBitmap == null) {
                    rememberFileCoverBitmap(
                        songPath = song.path,
                        allowAsyncLoad = canLoadArtwork,
                        loadOrder = loadOrder
                    )
                } else {
                    null
                }
                val coverBitmap = tagBitmap ?: fileCoverBitmap
                SongListItemWithMenu(
                    song = song,
                    coverBitmap = coverBitmap,
                    hasImageData = true,
                    isSelected = isSelected,
                    onClick = { onSongClick(song) },
                    onLongClick = { onSongLongClick(song) },
                    onPlay = { onPlaySong(song) },
                    onRename = { newName -> onRenameSong(song.id, newName) },
                    onDelete = { onDeleteSong(song.id) },
                    onShare = { onShareSong(song) }
                )
                HorizontalDivider()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlbumTab(
    albums: List<AlbumItem>,
    selected: Set<Long>,
    showAlbumArtImage: Boolean,
    listState: LazyListState,
    onAlbumClick: (AlbumItem) -> Unit,
    onAlbumLongClick: (AlbumItem) -> Unit,
    isRefreshing: Boolean,
    onRefresh: () -> Unit
) {
    val firstVisibleIndex = listState.firstVisibleItemIndex
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            itemsIndexed(albums, key = { _, album -> album.id }) { index, album ->
                val canLoadArtwork = shouldLoadArtworkAtIndex(index, firstVisibleIndex)
                val loadOrder = artworkLoadOrder(index, firstVisibleIndex)
                val isSelected = selected.contains(album.id)
                val tagBitmap = if (showAlbumArtImage) {
                    rememberImageBitmap(
                        bytes = album.coverArtBytes,
                        maxDimension = 128,
                        allowAsyncDecode = canLoadArtwork,
                        loadOrder = loadOrder
                    )
                } else {
                    null
                }
                val uriBitmap = if (tagBitmap == null && showAlbumArtImage) {
                    rememberAlbumArtBitmap(
                        albumId = album.id,
                        allowAsyncLoad = canLoadArtwork,
                        loadOrder = loadOrder
                    )
                } else {
                    null
                }
                val albumBitmap = tagBitmap ?: uriBitmap
                ListItem(
                    headlineContent = { Text(album.name) },
                    supportingContent = { Text("${album.artist} - ${album.songCount} songs") },
                    leadingContent = {
                        CoverThumb(
                            bitmap = albumBitmap,
                            hasImageData = showAlbumArtImage,
                            fallbackIcon = Icons.Default.Album
                        )
                    },
                    colors = selectedListItemColors(isSelected),
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = { onAlbumClick(album) },
                            onLongClick = { onAlbumLongClick(album) }
                        )
                )
                HorizontalDivider()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ArtistTab(
    artists: List<ArtistItem>,
    selected: Set<Long>,
    listState: LazyListState,
    onArtistClick: (ArtistItem) -> Unit,
    onArtistLongClick: (ArtistItem) -> Unit,
    isRefreshing: Boolean,
    onRefresh: () -> Unit
) {
    PullToRefreshBox(
        isRefreshing = isRefreshing,
        onRefresh = onRefresh,
        modifier = Modifier.fillMaxSize()
    ) {
        LazyColumn(
            state = listState,
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            items(artists, key = { it.id }) { artist ->
                val isSelected = selected.contains(artist.id)
                ListItem(
                    headlineContent = { Text(artist.name) },
                    supportingContent = { Text("${artist.albumCount} albums - ${artist.songCount} songs") },
                    leadingContent = { Icon(Icons.Default.Person, contentDescription = null) },
                    colors = selectedListItemColors(isSelected),
                    modifier = Modifier
                        .fillMaxWidth()
                        .combinedClickable(
                            onClick = { onArtistClick(artist) },
                            onLongClick = { onArtistLongClick(artist) }
                        )
                )
                HorizontalDivider()
            }
        }
    }
}

@Composable
fun BatchActionFab(
    showCutAction: Boolean,
    showDeleteAction: Boolean,
    onAutoMatch: () -> Unit,
    onFilenameTools: () -> Unit,
    onCorrect: () -> Unit,
    onBatchEdit: () -> Unit,
    onBatchCut: () -> Unit,
    onBatchDelete: () -> Unit
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    Box {
        ExtendedFloatingActionButton(
            text = { Text("Batch") },
            icon = { Icon(Icons.Default.Edit, contentDescription = null) },
            onClick = { expanded = true }
        )

        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text("Auto match") },
                onClick = {
                    expanded = false
                    onAutoMatch()
                }
            )
            DropdownMenuItem(
                text = { Text("Filename tools") },
                onClick = {
                    expanded = false
                    onFilenameTools()
                }
            )
            DropdownMenuItem(
                text = { Text("Correct") },
                onClick = {
                    expanded = false
                    onCorrect()
                }
            )
            DropdownMenuItem(
                text = { Text("Batch edit") },
                onClick = {
                    expanded = false
                    onBatchEdit()
                }
            )
            if (showCutAction) {
                DropdownMenuItem(
                    text = { Text("Cut") },
                    onClick = {
                        expanded = false
                        onBatchCut()
                    }
                )
            }
            if (showDeleteAction) {
                DropdownMenuItem(
                    text = { Text("Delete") },
                    onClick = {
                        expanded = false
                        onBatchDelete()
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongListItemWithMenu(
    song: SongItem,
    coverBitmap: androidx.compose.ui.graphics.ImageBitmap?,
    hasImageData: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onPlay: () -> Unit,
    onRename: (String) -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showPropertiesDialog by remember { mutableStateOf(false) }
    val lrcPath = remember(song.path) {
        val audioFile = File(song.path)
        val parent = audioFile.parentFile ?: return@remember null
        val lrcFile = File(parent, "${audioFile.nameWithoutExtension}.lrc")
        lrcFile.takeIf { file -> file.exists() && file.isFile }?.absolutePath
    }

    ListItem(
        headlineContent = { Text(song.title.ifBlank { File(song.path).nameWithoutExtension }) },
        supportingContent = { Text("${song.artist} - ${song.album}") },
        overlineContent = { Text(formatDuration(song.durationMs)) },
        leadingContent = {
            CoverThumb(
                bitmap = coverBitmap,
                hasImageData = hasImageData,
                fallbackIcon = Icons.Default.LibraryMusic
            )
        },
        trailingContent = {
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "More actions")
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text("Play") },
                        leadingIcon = { Icon(Icons.Default.PlayArrow, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onPlay()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Rename file") },
                        leadingIcon = { Icon(Icons.Default.DriveFileRenameOutline, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            showRenameDialog = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete file") },
                        leadingIcon = { Icon(Icons.Default.Delete, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            showDeleteDialog = true
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Share") },
                        leadingIcon = { Icon(Icons.Default.Share, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            onShare()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Properties") },
                        leadingIcon = { Icon(Icons.Default.Info, contentDescription = null) },
                        onClick = {
                            menuExpanded = false
                            showPropertiesDialog = true
                        }
                    )
                }
            }
        },
        colors = selectedListItemColors(isSelected),
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(
                onClick = onClick,
                onLongClick = onLongClick
            )
    )

    if (showRenameDialog) {
        RenameFileDialog(
            currentFileName = File(song.path).name,
            lrcPath = lrcPath,
            onDismiss = { showRenameDialog = false },
            onConfirm = { newName ->
                showRenameDialog = false
                onRename(newName)
            }
        )
    }

    if (showDeleteDialog) {
        DeleteFileDialog(
            audioPath = song.path,
            lrcPath = lrcPath,
            onDismiss = { showDeleteDialog = false },
            onConfirm = {
                showDeleteDialog = false
                onDelete()
            }
        )
    }

    if (showPropertiesDialog) {
        SongPropertiesDialog(
            song = song,
            onDismiss = { showPropertiesDialog = false }
        )
    }
}

@Composable
private fun RenameFileDialog(
    currentFileName: String,
    lrcPath: String?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var newName by rememberSaveable(currentFileName) { mutableStateOf(currentFileName) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename file") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (lrcPath != null) {
                    Text("LRC file will also be renamed:")
                    Text(lrcPath)
                }
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("File name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(newName) },
                enabled = newName.isNotBlank() && newName != currentFileName
            ) {
                Text("Rename")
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
private fun DeleteFileDialog(
    audioPath: String,
    lrcPath: String?,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete file") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(if (lrcPath == null) "Delete file:" else "Delete files:")
                Text(audioPath)
                if (lrcPath != null) {
                    Text(lrcPath)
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

@Composable
private fun SongPropertiesDialog(
    song: SongItem,
    onDismiss: () -> Unit
) {
    val file = remember(song.path) { File(song.path) }
    val clipboardManager = LocalClipboardManager.current
    val tagProperties = remember(song) {
        buildList {
            add("Title" to song.title)
            add("Artist" to song.artist)
            add("Album" to song.album)
            if (song.tag.albumArtist.isNotBlank()) add("Album Artist" to song.tag.albumArtist)
            if (song.tag.year.isNotBlank()) add("Year" to song.tag.year)
            if (song.tag.track.isNotBlank()) add("Track" to song.tag.track)
            if (song.tag.disc.isNotBlank()) add("Disc" to song.tag.disc)
            if (song.tag.genre.isNotBlank()) add("Genre" to song.tag.genre)
            if (song.tag.composer.isNotBlank()) add("Composer" to song.tag.composer)
        }
    }
    val fileProperties = remember(song.durationMs, song.modifiedSec, song.mimeType, song.path) {
        listOf(
            "Duration" to formatDuration(song.durationMs),
            "File size" to readableSize(file.length()),
            "Modified" to formatDate(song.modifiedSec * 1000L),
            "MIME type" to song.mimeType.orEmpty().ifBlank { "Unknown" }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Properties") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PropertySectionCard(title = "Tag", properties = tagProperties)
                PropertySectionCard(title = "File", properties = fileProperties)

                OutlinedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            clipboardManager.setText(AnnotatedString(song.path))
                        }
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Path",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = song.path,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Tap to copy",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun PropertySectionCard(
    title: String,
    properties: List<Pair<String, String>>
) {
    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            properties.forEachIndexed { index, pair ->
                val (label, value) = pair
                PropertyRow(label = label, value = value)
                if (index != properties.lastIndex) {
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun PropertyRow(label: String, value: String) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value.ifBlank { "-" },
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
