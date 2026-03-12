package moe.lyniko.musicmeow.compose

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import moe.lyniko.musicmeow.BuildConfig
import moe.lyniko.musicmeow.compose.model.AlbumItem
import moe.lyniko.musicmeow.compose.model.ArtistItem
import moe.lyniko.musicmeow.compose.model.BatchAutoMatchConfig
import moe.lyniko.musicmeow.compose.model.BatchCorrectConfig
import moe.lyniko.musicmeow.compose.model.BatchSaveTarget
import moe.lyniko.musicmeow.compose.model.CoverArtAction
import moe.lyniko.musicmeow.compose.model.DarkThemePreference
import moe.lyniko.musicmeow.compose.model.EditableTag
import moe.lyniko.musicmeow.compose.model.FileItem
import moe.lyniko.musicmeow.compose.model.HomeTab
import moe.lyniko.musicmeow.compose.model.KEEP_VALUE
import moe.lyniko.musicmeow.compose.model.LyricCorrectMode
import moe.lyniko.musicmeow.compose.model.LyricFileAction
import moe.lyniko.musicmeow.compose.model.MusicTagUiState
import moe.lyniko.musicmeow.compose.model.SettingsState
import moe.lyniko.musicmeow.compose.model.SongItem
import moe.lyniko.musicmeow.compose.model.SortOption
import moe.lyniko.musicmeow.compose.model.TextConvertMode
import moe.lyniko.musicmeow.compose.model.WEB_SEARCH_SOURCES
import moe.lyniko.musicmeow.compose.model.WebSearchTarget
import moe.lyniko.musicmeow.compose.model.WebTagCandidate
import moe.lyniko.musicmeow.compose.data.DeviceMusicRepository
import moe.lyniko.musicmeow.compose.theme.MusicTagTheme
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class AppScreen {
    Home,
    ScopedSongs,
    Settings,
    BatchEdit,
    SongDetailLoading,
    SongDetail,
    WebSearch
}

private enum class ScopedSongsType {
    Album,
    Artist
}

private enum class SettingsPage(val title: String) {
    Root("Settings"),
    Display("Display"),
    TagSource("Tag Source"),
    Lyric("Lyric"),
    Storage("Storage"),
    Other("Other")
}

private const val LIST_ARTWORK_VISIBLE_WINDOW = 18
private const val LIST_ARTWORK_ORDER_DELAY_MS = 18L

private fun shouldLoadArtworkAtIndex(index: Int, firstVisibleIndex: Int): Boolean {
    val start = firstVisibleIndex.coerceAtLeast(0)
    val end = start + LIST_ARTWORK_VISIBLE_WINDOW
    return index in start..end
}

private fun artworkLoadOrder(index: Int, firstVisibleIndex: Int): Int {
    return (index - firstVisibleIndex.coerceAtLeast(0)).coerceAtLeast(0)
}

private fun supportsAllFilesAccess(): Boolean {
    return BuildConfig.HAS_ALL_FILES_ACCESS && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
}

private fun isAllFilesAccessGranted(): Boolean {
    return Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()
}

private fun createAllFilesAccessIntent(packageName: String): Intent {
    return Intent(
        Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
        Uri.parse("package:$packageName")
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicTagApp(viewModel: MusicTagViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var screen by rememberSaveable { mutableStateOf(AppScreen.Home) }
    var webReturnScreen by rememberSaveable { mutableStateOf(AppScreen.Home) }
    var detailReturnScreen by rememberSaveable { mutableStateOf(AppScreen.Home) }
    var detailSongId by rememberSaveable { mutableLongStateOf(-1L) }
    var scopedSongsType by rememberSaveable { mutableStateOf(ScopedSongsType.Album.name) }
    var scopedSongsId by rememberSaveable { mutableLongStateOf(-1L) }
    var scopedSongsTitle by rememberSaveable { mutableStateOf("") }
    var searchMode by rememberSaveable { mutableStateOf(false) }
    var showSortDialog by rememberSaveable { mutableStateOf(false) }
    var showFilenameToolDialog by rememberSaveable { mutableStateOf(false) }
    var showAutoMatchDialog by rememberSaveable { mutableStateOf(false) }
    var showCorrectDialog by rememberSaveable { mutableStateOf(false) }
    var showBatchDeleteDialog by rememberSaveable { mutableStateOf(false) }
    var showWebTagConfigDialog by rememberSaveable { mutableStateOf(false) }
    var overflowExpanded by rememberSaveable { mutableStateOf(false) }
    var detailLoadToken by rememberSaveable { mutableLongStateOf(0L) }

    val homeSongListState = rememberLazyListState()
    val homeAlbumListState = rememberLazyListState()
    val homeArtistListState = rememberLazyListState()
    val homeFolderListState = rememberSaveable(uiState.currentFolder, saver = LazyListState.Saver) {
        LazyListState()
    }
    val scopedSongsListState = rememberSaveable(scopedSongsType, scopedSongsId, saver = LazyListState.Saver) {
        LazyListState()
    }
    val appScope = rememberCoroutineScope()

    val canHandleBack = remember(
        screen,
        searchMode,
        overflowExpanded,
        showSortDialog,
        showFilenameToolDialog,
        showAutoMatchDialog,
        showCorrectDialog,
        showBatchDeleteDialog,
        uiState.selectionMode,
        uiState.pendingCutSongIds,
        uiState.activeTab,
        uiState.searchQuery,
        uiState.currentFolder,
        uiState.folderItems
    ) {
        showSortDialog ||
            showFilenameToolDialog ||
            showAutoMatchDialog ||
            showCorrectDialog ||
            showBatchDeleteDialog ||
            overflowExpanded ||
            screen != AppScreen.Home ||
            searchMode ||
            uiState.selectionMode ||
            uiState.pendingCutSongIds.isNotEmpty() ||
            (uiState.activeTab == HomeTab.Folder && uiState.currentFolder != "/") ||
            viewModel.canNavigateBackInHome()
    }

    BackHandler(enabled = canHandleBack) {
        when {
            showSortDialog -> showSortDialog = false
            showFilenameToolDialog -> showFilenameToolDialog = false
            showAutoMatchDialog -> showAutoMatchDialog = false
            showCorrectDialog -> showCorrectDialog = false
            showBatchDeleteDialog -> showBatchDeleteDialog = false
            overflowExpanded -> overflowExpanded = false

            screen == AppScreen.WebSearch -> {
                viewModel.clearWebSearch()
                screen = webReturnScreen
            }

            screen == AppScreen.SongDetail -> {
                snackbarHostState.currentSnackbarData?.dismiss()
                viewModel.consumeSnackbar()
                screen = detailReturnScreen
            }

            screen == AppScreen.SongDetailLoading -> {
                detailLoadToken += 1L
                screen = detailReturnScreen
            }

            screen == AppScreen.ScopedSongs -> {
                viewModel.clearSelections()
                screen = AppScreen.Home
            }

            screen != AppScreen.Home -> {
                screen = AppScreen.Home
            }

            searchMode -> {
                searchMode = false
                viewModel.setSearchQuery("")
            }

            uiState.pendingCutSongIds.isNotEmpty() -> {
                viewModel.cancelCutSelection()
            }

            uiState.selectionMode -> {
                viewModel.clearSelections()
            }

            viewModel.navigateBackInHome() -> Unit

            uiState.activeTab == HomeTab.Folder && uiState.currentFolder != "/" -> {
                viewModel.goToParentFolder()
            }
        }
    }

    val supportsAllFilesAccess = remember { supportsAllFilesAccess() }
    var hasAllFilesAccess by remember {
        mutableStateOf(supportsAllFilesAccess && isAllFilesAccessGranted())
    }
    val prefersAllFilesAccess = supportsAllFilesAccess && uiState.settings.preferAllFilesAccess
    val canUseAllFilesAccess = prefersAllFilesAccess && hasAllFilesAccess
    val lifecycleOwner = LocalLifecycleOwner.current

    val requiredPermissions = remember {
        when {
            Build.VERSION.SDK_INT >= 33 -> listOf(Manifest.permission.READ_MEDIA_AUDIO)
            Build.VERSION.SDK_INT >= 29 -> listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
            else -> listOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            )
        }
    }

    fun hasRuntimeReadPermission(): Boolean {
        return requiredPermissions.all { permission ->
            ContextCompat.checkSelfPermission(
                context,
                permission
            ) == android.content.pm.PackageManager.PERMISSION_GRANTED
        }
    }

    fun hasLibraryPermission(): Boolean {
        return canUseAllFilesAccess || hasRuntimeReadPermission()
    }

    val allFilesAccessLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        hasAllFilesAccess = supportsAllFilesAccess && isAllFilesAccessGranted()
    }

    fun requestAllFilesAccessPermission() {
        if (!supportsAllFilesAccess) {
            return
        }

        val appIntent = createAllFilesAccessIntent(context.packageName)
        val fallbackIntent = Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION)
        val launchIntent = when {
            appIntent.resolveActivity(context.packageManager) != null -> appIntent
            fallbackIntent.resolveActivity(context.packageManager) != null -> fallbackIntent
            else -> null
        }

        if (launchIntent == null) {
            viewModel.showMessage("Unable to open All files access settings")
            return
        }

        runCatching {
            allFilesAccessLauncher.launch(launchIntent)
        }.onFailure {
            viewModel.showMessage("Unable to open All files access settings")
        }
    }

    DisposableEffect(lifecycleOwner, supportsAllFilesAccess) {
        if (!supportsAllFilesAccess) {
            onDispose { }
        } else {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    hasAllFilesAccess = isAllFilesAccessGranted()
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose {
                lifecycleOwner.lifecycle.removeObserver(observer)
            }
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.onPermissionChanged(hasLibraryPermission())
    }

    val writeAccessLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        viewModel.onWritePermissionResult(result.resultCode == Activity.RESULT_OK)
    }

    LaunchedEffect(requiredPermissions, canUseAllFilesAccess) {
        viewModel.onPermissionChanged(hasLibraryPermission())
    }

    LaunchedEffect(uiState.snackbarMessage, screen) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        if (screen != AppScreen.Home) {
            viewModel.consumeSnackbar()
            return@LaunchedEffect
        }
        snackbarHostState.showSnackbar(message)
        viewModel.consumeSnackbar()
    }

    LaunchedEffect(uiState.pendingWritePermissionSongIds) {
        val pendingIds = uiState.pendingWritePermissionSongIds
        if (pendingIds.isEmpty()) {
            return@LaunchedEffect
        }

        val intentSender = viewModel.createWritePermissionIntentSender(pendingIds)
        if (intentSender == null) {
            viewModel.onWritePermissionUnavailable()
            return@LaunchedEffect
        }

        runCatching {
            writeAccessLauncher.launch(IntentSenderRequest.Builder(intentSender).build())
        }.onFailure {
            viewModel.onWritePermissionUnavailable()
        }
    }

    val visibleHomeSongs = remember(
        uiState.songs,
        uiState.searchQuery,
        uiState.sortOption
    ) {
        sortSongs(
            filterSongs(uiState.songs, uiState.searchQuery),
            uiState.sortOption
        )
    }
    val visibleHomeSongIds = remember(visibleHomeSongs) {
        visibleHomeSongs.map { song -> song.id }.toSet()
    }

    val visibleHomeAlbums = remember(
        uiState.albums,
        uiState.searchQuery,
        uiState.sortOption
    ) {
        sortAlbums(
            filterAlbums(uiState.albums, uiState.searchQuery),
            uiState.sortOption
        )
    }
    val visibleHomeAlbumIds = remember(visibleHomeAlbums) {
        visibleHomeAlbums.map { album -> album.id }.toSet()
    }

    val visibleHomeArtists = remember(
        uiState.artists,
        uiState.searchQuery,
        uiState.sortOption
    ) {
        sortArtists(
            filterArtists(uiState.artists, uiState.searchQuery),
            uiState.sortOption
        )
    }
    val visibleHomeArtistIds = remember(visibleHomeArtists) {
        visibleHomeArtists.map { artist -> artist.id }.toSet()
    }

    val visibleFolderSongIdsByRow = remember(
        uiState.folderItems,
        uiState.songs,
        uiState.searchQuery,
        uiState.sortOption
    ) {
        val songsByPath = uiState.songs.associateBy { song -> song.path }
        val sortedItems = sortFolders(
            filterFolders(uiState.folderItems, uiState.searchQuery),
            songsByPath,
            uiState.sortOption
        )
        sortedItems.map { item ->
            if (item.isDirectory) {
                null
            } else {
                songsByPath[item.path]?.id
            }
        }
    }
    val visibleFolderSongIds = remember(visibleFolderSongIdsByRow) {
        visibleFolderSongIdsByRow.filterNotNull().toSet()
    }

    LaunchedEffect(screen, uiState.activeTab, homeSongListState.firstVisibleItemIndex, visibleHomeSongs) {
        if (screen != AppScreen.Home || uiState.activeTab != HomeTab.Song) {
            return@LaunchedEffect
        }
        if (homeSongListState.isScrollInProgress) {
            return@LaunchedEffect
        }
        delay(120)
        if (screen != AppScreen.Home || uiState.activeTab != HomeTab.Song || homeSongListState.isScrollInProgress) {
            return@LaunchedEffect
        }
        val start = homeSongListState.firstVisibleItemIndex.coerceAtLeast(0)
        val end = (start + 18).coerceAtMost(visibleHomeSongs.size)
        if (start >= end) {
            return@LaunchedEffect
        }
        val preloadSongIds = visibleHomeSongs
            .subList(start, end)
            .map { song -> song.id }
        viewModel.preloadSongTags(preloadSongIds)
    }

    LaunchedEffect(screen, uiState.activeTab, homeFolderListState.firstVisibleItemIndex, visibleFolderSongIdsByRow) {
        if (screen != AppScreen.Home || uiState.activeTab != HomeTab.Folder) {
            return@LaunchedEffect
        }
        if (homeFolderListState.isScrollInProgress) {
            return@LaunchedEffect
        }
        delay(120)
        if (screen != AppScreen.Home || uiState.activeTab != HomeTab.Folder || homeFolderListState.isScrollInProgress) {
            return@LaunchedEffect
        }
        val start = homeFolderListState.firstVisibleItemIndex.coerceAtLeast(0)
        val end = (start + 24).coerceAtMost(visibleFolderSongIdsByRow.size)
        if (start >= end) {
            return@LaunchedEffect
        }
        val preloadSongIds = visibleFolderSongIdsByRow
            .subList(start, end)
            .mapNotNull { songId -> songId }
            .distinct()
        if (preloadSongIds.isNotEmpty()) {
            viewModel.preloadSongTags(preloadSongIds)
        }
    }

    fun clearPendingSnackbar() {
        snackbarHostState.currentSnackbarData?.dismiss()
        viewModel.consumeSnackbar()
    }

    fun openSongDetail(songId: Long, returnScreen: AppScreen) {
        clearPendingSnackbar()
        detailLoadToken += 1L
        val requestToken = detailLoadToken
        detailSongId = songId
        detailReturnScreen = returnScreen
        screen = AppScreen.SongDetailLoading
        appScope.launch {
            viewModel.ensureSongTagReady(songId)
            if (detailLoadToken == requestToken && screen == AppScreen.SongDetailLoading) {
                screen = AppScreen.SongDetail
            }
        }
    }

    MusicTagTheme(
        darkThemePreference = uiState.settings.darkTheme,
        primaryColorHex = uiState.settings.primaryColorHex,
        accentColorHex = uiState.settings.accentColorHex,
        allowBlackTheme = uiState.settings.allowBlackTheme
    ) {
        if (!uiState.permissionChecked) {
            return@MusicTagTheme
        }

        if (!uiState.hasPermission) {
            val waitingForAllFilesAccess = prefersAllFilesAccess && !hasAllFilesAccess
            PermissionGate(
                message = if (waitingForAllFilesAccess) {
                    "Music Tag is set to use All files access. Please grant it in system settings."
                } else {
                    "Music Tag needs audio permission to scan your songs."
                },
                buttonLabel = if (waitingForAllFilesAccess) {
                    "Grant all files access"
                } else {
                    "Grant permission"
                },
                onRequestPermission = {
                    if (waitingForAllFilesAccess) {
                        requestAllFilesAccessPermission()
                    } else {
                        permissionLauncher.launch(requiredPermissions.toTypedArray())
                    }
                }
            )
            return@MusicTagTheme
        }

        when (screen) {
            AppScreen.Home -> {
                val selectedLabel = remember(
                    uiState.selectionMode,
                    uiState.activeTab,
                    uiState.songs,
                    uiState.selectedSongIds,
                    uiState.selectedAlbumIds,
                    uiState.selectedArtistIds,
                    visibleHomeSongIds,
                    visibleFolderSongIds,
                    visibleHomeAlbums,
                    visibleHomeArtists
                ) {
                    if (uiState.pendingCutSongIds.isNotEmpty()) {
                        "Cut: ${uiState.pendingCutSongIds.size}"
                    } else if (!uiState.selectionMode) {
                        "Music Tag"
                    } else {
                        when (uiState.activeTab) {
                            HomeTab.Song -> {
                                val selected = uiState.selectedSongIds.count { id -> visibleHomeSongIds.contains(id) }
                                "$selected selected"
                            }

                            HomeTab.Folder -> {
                                val selected = uiState.selectedSongIds.count { id -> visibleFolderSongIds.contains(id) }
                                "$selected selected"
                            }

                            HomeTab.Album -> {
                                val selectedGroupCount = uiState.selectedAlbumIds.size
                                val selectedSongIds = linkedSetOf<Long>()
                                uiState.songs.forEach { song ->
                                    if (uiState.selectedAlbumIds.contains(song.albumId)) {
                                        selectedSongIds += song.id
                                    }
                                }
                                "$selectedGroupCount | ${selectedSongIds.size} selected"
                            }

                            HomeTab.Artist -> {
                                val selectedGroupCount = uiState.selectedArtistIds.size
                                val selectedSongIds = linkedSetOf<Long>()
                                uiState.artists
                                    .asSequence()
                                    .filter { artist -> uiState.selectedArtistIds.contains(artist.id) }
                                    .forEach { artist ->
                                        selectedSongIds += artist.songIds
                                    }
                                "$selectedGroupCount | ${selectedSongIds.size} selected"
                            }
                        }
                    }
                }

                Scaffold(
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    topBar = {
                        val searchFocusRequester = remember { FocusRequester() }
                        TopAppBar(
                            title = {
                                if (searchMode) {
                                    LaunchedEffect(Unit) {
                                        searchFocusRequester.requestFocus()
                                    }
                                    OutlinedTextField(
                                        value = uiState.searchQuery,
                                        onValueChange = viewModel::setSearchQuery,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .focusRequester(searchFocusRequester),
                                        singleLine = true,
                                        placeholder = { Text("Search library") },
                                        trailingIcon = {
                                            IconButton(onClick = {
                                                searchMode = false
                                                viewModel.setSearchQuery("")
                                            }) {
                                                Icon(Icons.Default.Close, contentDescription = "Close search")
                                            }
                                        }
                                    )
                                } else {
                                    Text(
                                        text = selectedLabel,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            navigationIcon = {
                                if (uiState.selectionMode) {
                                    IconButton(onClick = viewModel::clearSelections) {
                                        Icon(Icons.Default.Close, contentDescription = "Clear selection")
                                    }
                                } else if (uiState.pendingCutSongIds.isNotEmpty()) {
                                    IconButton(onClick = { viewModel.cancelCutSelection() }) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Cancel cut")
                                    }
                                }
                            },
                            actions = {
                                if (uiState.selectionMode) {
                                    when (uiState.activeTab) {
                                        HomeTab.Song -> {
                                            if (visibleHomeSongIds.isNotEmpty()) {
                                                IconButton(onClick = { viewModel.selectAllSongsInScope(visibleHomeSongIds) }) {
                                                    Icon(Icons.Default.SelectAll, contentDescription = "Select all")
                                                }
                                                IconButton(onClick = { viewModel.invertSongSelectionInScope(visibleHomeSongIds) }) {
                                                    Icon(Icons.Default.SwapHoriz, contentDescription = "Invert selection")
                                                }
                                            }
                                        }

                                        HomeTab.Folder -> {
                                            if (visibleFolderSongIds.isNotEmpty()) {
                                                IconButton(onClick = { viewModel.selectAllSongsInScope(visibleFolderSongIds) }) {
                                                    Icon(Icons.Default.SelectAll, contentDescription = "Select all")
                                                }
                                                IconButton(onClick = { viewModel.invertSongSelectionInScope(visibleFolderSongIds) }) {
                                                    Icon(Icons.Default.SwapHoriz, contentDescription = "Invert selection")
                                                }
                                            }
                                        }

                                        HomeTab.Album -> {
                                            if (visibleHomeAlbumIds.isNotEmpty()) {
                                                IconButton(onClick = { viewModel.selectAllAlbumsInScope(visibleHomeAlbumIds) }) {
                                                    Icon(Icons.Default.SelectAll, contentDescription = "Select all")
                                                }
                                                IconButton(onClick = { viewModel.invertAlbumSelectionInScope(visibleHomeAlbumIds) }) {
                                                    Icon(Icons.Default.SwapHoriz, contentDescription = "Invert selection")
                                                }
                                            }
                                        }

                                        HomeTab.Artist -> {
                                            if (visibleHomeArtistIds.isNotEmpty()) {
                                                IconButton(onClick = { viewModel.selectAllArtistsInScope(visibleHomeArtistIds) }) {
                                                    Icon(Icons.Default.SelectAll, contentDescription = "Select all")
                                                }
                                                IconButton(onClick = { viewModel.invertArtistSelectionInScope(visibleHomeArtistIds) }) {
                                                    Icon(Icons.Default.SwapHoriz, contentDescription = "Invert selection")
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    if (!searchMode) {
                                        IconButton(onClick = { searchMode = true }) {
                                            Icon(Icons.Default.Search, contentDescription = "Search")
                                        }
                                    }
                                    IconButton(onClick = { showSortDialog = true }) {
                                        Icon(Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort")
                                    }
                                    Box {
                                        IconButton(onClick = { overflowExpanded = true }) {
                                            Icon(Icons.Default.MoreVert, contentDescription = "More")
                                        }
                                        DropdownMenu(expanded = overflowExpanded, onDismissRequest = { overflowExpanded = false }) {
                                            DropdownMenuItem(
                                                text = { Text("Settings") },
                                                leadingIcon = { Icon(Icons.Default.Settings, contentDescription = null) },
                                                onClick = {
                                                    screen = AppScreen.Settings
                                                    overflowExpanded = false
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        )
                    },
                    floatingActionButton = {
                        if (uiState.pendingCutSongIds.isNotEmpty() && uiState.activeTab == HomeTab.Folder) {
                            ExtendedFloatingActionButton(
                                text = { Text("Paste") },
                                icon = { Icon(Icons.Default.ContentPaste, contentDescription = null) },
                                onClick = { viewModel.pasteCutSelection(uiState.currentFolder) }
                            )
                        } else if (uiState.selectionMode || uiState.settings.alwaysShowBatchButtons) {
                            BatchActionFab(
                                showFileActions = uiState.activeTab == HomeTab.Folder,
                                onAutoMatch = { showAutoMatchDialog = true },
                                onFilenameTools = { showFilenameToolDialog = true },
                                onCorrect = { showCorrectDialog = true },
                                onBatchEdit = { screen = AppScreen.BatchEdit },
                                onBatchCut = { viewModel.startCutSelection() },
                                onBatchDelete = { showBatchDeleteDialog = true }
                            )
                        }
                    }
                ) { paddingValues ->
                    HomeScreen(
                        uiState = uiState,
                        modifier = Modifier.padding(paddingValues),
                        songListState = homeSongListState,
                        albumListState = homeAlbumListState,
                        artistListState = homeArtistListState,
                        folderListState = homeFolderListState,
                        onTabSelected = viewModel::setActiveTab,
                        onSongClick = { song ->
                            if (uiState.selectionMode) {
                                viewModel.toggleSongSelection(song.id)
                            } else {
                                openSongDetail(song.id, AppScreen.Home)
                            }
                        },
                        onSongLongClick = { song -> viewModel.toggleSongSelection(song.id) },
                        onPlaySong = { song ->
                            val uri = android.content.ContentUris.withAppendedId(
                                android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, song.id
                            )
                            val intent = Intent(Intent.ACTION_VIEW).apply {
                                setDataAndType(uri, "audio/*")
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            runCatching { context.startActivity(intent) }.onFailure {
                                viewModel.showMessage("No music player found")
                            }
                        },
                        onRenameSong = { songId, newName -> viewModel.renameSingleSongFile(songId, newName) },
                        onDeleteSong = { songId -> viewModel.deleteSongFile(songId) },
                        onShareSong = { song ->
                            val uri = android.content.ContentUris.withAppendedId(
                                android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, song.id
                            )
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "*/*"
                                putExtra(Intent.EXTRA_STREAM, uri)
                                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                            }
                            context.startActivity(Intent.createChooser(intent, "Share"))
                        },
                        onAlbumClick = { album ->
                            if (uiState.selectionMode) {
                                viewModel.toggleAlbumSelection(album.id)
                            } else {
                                viewModel.clearSelections()
                                scopedSongsType = ScopedSongsType.Album.name
                                scopedSongsId = album.id
                                scopedSongsTitle = album.name
                                screen = AppScreen.ScopedSongs
                            }
                        },
                        onAlbumLongClick = { album -> viewModel.toggleAlbumSelection(album.id) },
                        onArtistClick = { artist ->
                            if (uiState.selectionMode) {
                                viewModel.toggleArtistSelection(artist.id)
                            } else {
                                viewModel.clearSelections()
                                scopedSongsType = ScopedSongsType.Artist.name
                                scopedSongsId = artist.id
                                scopedSongsTitle = artist.name
                                screen = AppScreen.ScopedSongs
                            }
                        },
                        onArtistLongClick = { artist -> viewModel.toggleArtistSelection(artist.id) },
                        onFolderClick = { item ->
                            if (item.isDirectory) {
                                viewModel.openFolder(item.path)
                            } else {
                                val match = uiState.songs.firstOrNull { song -> song.path == item.path }
                                if (match != null) {
                                    openSongDetail(match.id, AppScreen.Home)
                                }
                            }
                        },
                        onGoUpFolder = viewModel::goToParentFolder,
                        onToggleBookmark = {
                            val path = uiState.currentFolder
                            viewModel.toggleBookmark(path)
                        },
                        onOpenFolderPath = viewModel::openFolder,
                        onPathCopied = { viewModel.showMessage("Path copied") },
                        onRefreshCurrentFolder = viewModel::userRefreshLibrary,
                        onRefreshLibrary = viewModel::userRefreshLibrary
                    )
                }
            }

            AppScreen.ScopedSongs -> {
                val scopedType = if (scopedSongsType == ScopedSongsType.Artist.name) {
                    ScopedSongsType.Artist
                } else {
                    ScopedSongsType.Album
                }
                val scopedSongs = when (scopedType) {
                    ScopedSongsType.Album -> uiState.songs.filter { song -> song.albumId == scopedSongsId }
                    ScopedSongsType.Artist -> {
                        val artistSongIds = uiState.artists
                            .firstOrNull { artist -> artist.id == scopedSongsId }
                            ?.songIds
                            .orEmpty()
                        uiState.songs.filter { song -> artistSongIds.contains(song.id) }
                    }
                }
                val sortedScopedSongs = sortSongs(scopedSongs, uiState.sortOption)
                val scopedSongIds = sortedScopedSongs.map { song -> song.id }.toSet()
                LaunchedEffect(scopedSongsListState.firstVisibleItemIndex, sortedScopedSongs) {
                    if (scopedSongsListState.isScrollInProgress) {
                        return@LaunchedEffect
                    }
                    delay(120)
                    if (scopedSongsListState.isScrollInProgress) {
                        return@LaunchedEffect
                    }
                    val start = scopedSongsListState.firstVisibleItemIndex.coerceAtLeast(0)
                    val end = (start + 18).coerceAtMost(sortedScopedSongs.size)
                    if (start >= end) {
                        return@LaunchedEffect
                    }
                    val preloadSongIds = sortedScopedSongs
                        .subList(start, end)
                        .map { song -> song.id }
                    viewModel.preloadSongTags(preloadSongIds)
                }
                ScopedSongsScreen(
                    title = scopedSongsTitle,
                    songs = sortedScopedSongs,
                    selected = uiState.selectedSongIds,
                    listState = scopedSongsListState,
                    selectionMode = uiState.selectionMode,
                    onBack = {
                        viewModel.clearSelections()
                        screen = AppScreen.Home
                    },
                    onSelectAll = { viewModel.selectAllSongsInScope(scopedSongIds) },
                    onInvertSelection = { viewModel.invertSongSelectionInScope(scopedSongIds) },
                    onSongClick = { song ->
                        if (uiState.selectionMode) {
                            viewModel.toggleSongSelection(song.id)
                        } else {
                            openSongDetail(song.id, AppScreen.ScopedSongs)
                        }
                    },
                    onSongLongClick = { song -> viewModel.toggleSongSelection(song.id) },
                    onPlaySong = { song ->
                        val uri = android.content.ContentUris.withAppendedId(
                            android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, song.id
                        )
                        val intent = Intent(Intent.ACTION_VIEW).apply {
                            setDataAndType(uri, "audio/*")
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        runCatching { context.startActivity(intent) }.onFailure {
                            viewModel.showMessage("No music player found")
                        }
                    },
                    onRenameSong = { songId, newName -> viewModel.renameSingleSongFile(songId, newName) },
                    onDeleteSong = { songId -> viewModel.deleteSongFile(songId) },
                    onShareSong = { song ->
                        val uri = android.content.ContentUris.withAppendedId(
                            android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, song.id
                        )
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "*/*"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share"))
                    }
                )
            }

            AppScreen.Settings -> {
                SettingsScreen(
                    state = uiState.settings,
                    onBack = { screen = AppScreen.Home },
                    onStateChange = { next -> viewModel.updateSettings { next } },
                    supportsAllFilesAccess = supportsAllFilesAccess,
                    hasAllFilesAccess = hasAllFilesAccess,
                    onAllFilesAccessToggle = { enabled ->
                        viewModel.updateSettings { settings ->
                            settings.copy(preferAllFilesAccess = enabled)
                        }
                        if (enabled && !hasAllFilesAccess) {
                            requestAllFilesAccessPermission()
                        }
                    },
                    onRequestAllFilesAccess = ::requestAllFilesAccessPermission,
                    onToggleTab = viewModel::updateTabEnabled,
                    onRefreshMediaStore = {
                        viewModel.userRefreshLibrary()
                        viewModel.showMessage("Refreshing MediaStore")
                    },
                    onClearTagHistory = viewModel::clearAllTagsHistory
                )
            }

            AppScreen.BatchEdit -> {
                val selectedSongIdsForBatch = remember(
                    uiState.selectedSongIds,
                    uiState.selectedAlbumIds,
                    uiState.selectedArtistIds,
                    uiState.songs,
                    uiState.artists
                ) {
                    val resolved = linkedSetOf<Long>()
                    resolved += uiState.selectedSongIds
                    uiState.songs.forEach { song ->
                        if (uiState.selectedAlbumIds.contains(song.albumId)) {
                            resolved += song.id
                        }
                    }
                    uiState.artists
                        .asSequence()
                        .filter { artist -> uiState.selectedArtistIds.contains(artist.id) }
                        .forEach { artist ->
                            resolved += artist.songIds
                        }
                    resolved
                }
                val selectedSongs = uiState.songs.filter { song -> selectedSongIdsForBatch.contains(song.id) }
                BatchEditScreen(
                    selectedCount = selectedSongs.size,
                    selectedSongs = selectedSongs,
                    onBack = { screen = AppScreen.Home },
                    onApply = { template ->
                        viewModel.applyBatchEdit(template)
                        screen = AppScreen.Home
                    }
                )
            }

            AppScreen.SongDetailLoading -> {
                SongDetailLoadingScreen()
            }

            AppScreen.SongDetail -> {
                val song = viewModel.songById(detailSongId)
                SongDetailScreen(
                    song = song,
                    onBack = {
                        clearPendingSnackbar()
                        screen = detailReturnScreen
                    },
                    onSearchTarget = { target ->
                        if (song != null) {
                            viewModel.startWebSearchForSong(song.id, target)
                            webReturnScreen = AppScreen.SongDetail
                            screen = AppScreen.WebSearch
                        }
                    },
                    onSave = { editedTag ->
                        if (song != null) {
                            viewModel.updateSongTag(song.id, editedTag)
                            screen = detailReturnScreen
                        }
                    },
                    onSaveCover = { targetSong, coverBytes, coverMimeType ->
                        viewModel.saveSongCoverAsFile(
                            songId = targetSong.id,
                            preferredCoverBytes = coverBytes,
                            preferredMimeType = coverMimeType
                        )
                    }
                )
            }

            AppScreen.WebSearch -> {
                WebSearchScreen(
                    target = uiState.webSearchTarget,
                    candidates = uiState.webCandidates,
                    isLoading = uiState.isLoading && uiState.webSearchSongId != null,
                    onBack = {
                        viewModel.clearWebSearch()
                        screen = webReturnScreen
                    },
                    onApply = { candidate ->
                        viewModel.applyWebCandidate(candidate)
                        screen = webReturnScreen
                    },
                    onEditTagConfig = { showWebTagConfigDialog = true }
                )
            }
        }

        if (showSortDialog) {
            SortDialog(
                state = uiState,
                onDismiss = { showSortDialog = false },
                onSortSelected = { option ->
                    viewModel.setSortOption(option)
                    showSortDialog = false
                }
            )
        }

        if (showBatchDeleteDialog) {
            val selectedSongIdsForBatch = remember(
                uiState.selectedSongIds,
                uiState.selectedAlbumIds,
                uiState.selectedArtistIds,
                uiState.songs,
                uiState.artists
            ) {
                val resolved = linkedSetOf<Long>()
                resolved += uiState.selectedSongIds
                uiState.songs.forEach { song ->
                    if (uiState.selectedAlbumIds.contains(song.albumId)) {
                        resolved += song.id
                    }
                }
                uiState.artists
                    .asSequence()
                    .filter { artist -> uiState.selectedArtistIds.contains(artist.id) }
                    .forEach { artist ->
                        resolved += artist.songIds
                    }
                resolved
            }
            val selectedSongs = uiState.songs.filter { song -> selectedSongIdsForBatch.contains(song.id) }
            val deleteTargets = remember(selectedSongs) {
                buildList {
                    selectedSongs.forEach { song ->
                        add(song.path)
                        val audioFile = File(song.path)
                        val parent = audioFile.parentFile
                        if (parent != null) {
                            val lrcFile = File(parent, "${audioFile.nameWithoutExtension}.lrc")
                            if (lrcFile.exists() && lrcFile.isFile) {
                                add(lrcFile.absolutePath)
                            }
                        }
                    }
                }
            }
            DeleteFilesDialog(
                targets = deleteTargets,
                onDismiss = { showBatchDeleteDialog = false },
                onConfirm = {
                    showBatchDeleteDialog = false
                    viewModel.deleteSelectedSongs()
                }
            )
        }

        if (showFilenameToolDialog) {
            FilenameToolDialog(
                currentPattern = uiState.settings.batchFilenamePattern,
                onDismiss = { showFilenameToolDialog = false },
                onApply = { action, pattern, renameLinkedFiles ->
                    viewModel.updateBatchFilenamePattern(pattern)
                    when (action) {
                        FilenameToolAction.ParseTags -> viewModel.applyFilenameParsingToSelection()
                        FilenameToolAction.RenameFiles -> viewModel.renameSelectedFiles(renameLinkedFiles)
                        FilenameToolAction.SetPatternOnly -> Unit
                    }
                    showFilenameToolDialog = false
                }
            )
        }

        if (showAutoMatchDialog) {
            BatchAutoMatchDialog(
                initialConfig = uiState.batchAutoMatchConfig,
                onDismiss = { showAutoMatchDialog = false },
                onRun = { config ->
                    viewModel.runBatchAutoMatch(config)
                    showAutoMatchDialog = false
                }
            )
        }

        if (showWebTagConfigDialog) {
            BatchAutoMatchDialog(
                initialConfig = uiState.batchAutoMatchConfig,
                onDismiss = { showWebTagConfigDialog = false },
                onRun = { config ->
                    viewModel.updateBatchAutoMatchConfig(config)
                    showWebTagConfigDialog = false
                }
            )
        }

        if (showCorrectDialog) {
            BatchCorrectDialog(
                initialConfig = uiState.batchCorrectConfig,
                onDismiss = { showCorrectDialog = false },
                onRun = { config ->
                    viewModel.runBatchCorrect(config)
                    showCorrectDialog = false
                }
            )
        }
    }
}

@Composable
private fun PermissionGate(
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
private fun HomeScreen(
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

    Column(modifier = modifier.fillMaxSize()) {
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
                    uiState.songs.associateBy { song -> song.path },
                    uiState.sortOption
                ),
                showFolderImage = uiState.settings.showFolderImage,
                songs = uiState.songs,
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
                            val canLoadArtwork = shouldLoadArtworkAtIndex(index, firstVisibleIndex)
                            val loadOrder = artworkLoadOrder(index, firstVisibleIndex)
                            val isSelected = selectedSongIds.contains(matchedSong.id)
                            val tagBitmap = rememberImageBitmap(
                                bytes = matchedSong.tag.coverArtBytes,
                                maxDimension = 128,
                                allowAsyncDecode = canLoadArtwork,
                                loadOrder = loadOrder
                            )
                            val fileCoverBitmap = if (tagBitmap == null && showSongCover) {
                                rememberFileCoverBitmap(
                                    songPath = matchedSong.path,
                                    allowAsyncLoad = canLoadArtwork,
                                    loadOrder = loadOrder
                                )
                            } else {
                                null
                            }
                            val coverBitmap = tagBitmap ?: fileCoverBitmap
                            SongListItemWithMenu(
                                song = matchedSong,
                                coverBitmap = if (showSongCover) coverBitmap else null,
                                hasImageData = showSongCover && (matchedSong.tag.coverArtBytes != null || coverBitmap != null),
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
                    hasImageData = showTagImage && (song.tag.coverArtBytes != null || coverBitmap != null),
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
private fun ScopedSongsScreen(
    title: String,
    songs: List<SongItem>,
    selected: Set<Long>,
    listState: LazyListState,
    selectionMode: Boolean,
    onBack: () -> Unit,
    onSelectAll: () -> Unit,
    onInvertSelection: () -> Unit,
    onSongClick: (SongItem) -> Unit,
    onSongLongClick: (SongItem) -> Unit,
    onPlaySong: (SongItem) -> Unit,
    onRenameSong: (Long, String) -> Unit,
    onDeleteSong: (Long) -> Unit,
    onShareSong: (SongItem) -> Unit
) {
    val firstVisibleIndex = listState.firstVisibleItemIndex
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(title) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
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
                    hasImageData = song.tag.coverArtBytes != null || coverBitmap != null,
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
                        hasImageData = showAlbumArtImage && (album.coverArtBytes != null || albumBitmap != null),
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
private fun BatchActionFab(
    showFileActions: Boolean,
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
            if (showFileActions) {
                DropdownMenuItem(
                    text = { Text("Cut") },
                    onClick = {
                        expanded = false
                        onBatchCut()
                    }
                )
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
private fun SongDetailLoadingScreen() {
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
private fun SongDetailScreen(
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
            title = { Text("No changes to save") },
            text = { Text("There are no modifications to save.") },
            confirmButton = {
                TextButton(onClick = { showNoChangesDialog = false }) {
                    Text("OK")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WebSearchScreen(
    target: WebSearchTarget,
    candidates: List<WebTagCandidate>,
    isLoading: Boolean,
    onBack: () -> Unit,
    onApply: (WebTagCandidate) -> Unit,
    onEditTagConfig: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Web ${target.name.lowercase()} candidates") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    if (target == WebSearchTarget.Tags) {
                        IconButton(onClick = onEditTagConfig) {
                            Icon(Icons.Default.Menu, contentDescription = "Tag apply options")
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        if (isLoading && candidates.isEmpty()) {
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
                        text = "Searching...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (candidates.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = Alignment.Center
            ) {
                Text("No web candidates yet.")
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues)
            ) {
                items(candidates, key = { candidate -> "${candidate.source}-${candidate.title}-${candidate.artist}" }) { candidate ->
                    val candidateBitmap = rememberImageBitmap(
                        bytes = candidate.imageBytes,
                        maxDimension = 128
                    )
                    val hasImageData = candidate.imageBytes != null && candidate.imageBytes.isNotEmpty()
                    val durationLabel = candidate.durationMs?.takeIf { it > 0L }?.let { duration ->
                        formatDuration(duration)
                    }
                    ListItem(
                        headlineContent = { Text(candidate.title) },
                        supportingContent = {
                            Text(
                                text = when (target) {
                                    WebSearchTarget.Tags -> "${candidate.artist} - ${candidate.album}"
                                    WebSearchTarget.Lyrics -> candidate.lyric
                                    WebSearchTarget.Picture -> "Tap apply to set this cover artwork"
                                },
                                maxLines = if (target == WebSearchTarget.Lyrics) 3 else 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        overlineContent = { Text(candidate.source) },
                        leadingContent = {
                            CoverThumb(
                                bitmap = candidateBitmap,
                                hasImageData = hasImageData,
                                fallbackIcon = Icons.Default.Album,
                                modifier = Modifier.size(52.dp)
                            )
                        },
                        trailingContent = {
                            if (durationLabel != null) {
                                Text(durationLabel)
                            }
                        },
                        modifier = Modifier.clickable { onApply(candidate) }
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BatchEditScreen(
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
                fontWeight = FontWeight.Medium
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreen(
    state: SettingsState,
    onBack: () -> Unit,
    onStateChange: (SettingsState) -> Unit,
    supportsAllFilesAccess: Boolean,
    hasAllFilesAccess: Boolean,
    onAllFilesAccessToggle: (Boolean) -> Unit,
    onRequestAllFilesAccess: () -> Unit,
    onToggleTab: (HomeTab, Boolean) -> Unit,
    onRefreshMediaStore: () -> Unit,
    onClearTagHistory: () -> Unit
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
                        ListItem(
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SongListItemWithMenu(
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
private fun DeleteFilesDialog(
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

@Composable
private fun CoverThumb(
    bitmap: androidx.compose.ui.graphics.ImageBitmap?,
    hasImageData: Boolean,
    fallbackIcon: ImageVector,
    modifier: Modifier = Modifier.size(48.dp)
) {
    var retainedBitmap by remember { mutableStateOf<androidx.compose.ui.graphics.ImageBitmap?>(null) }
    LaunchedEffect(bitmap) {
        if (bitmap != null) {
            retainedBitmap = bitmap
        }
    }
    val displayBitmap = bitmap ?: retainedBitmap
    val imageAlpha by animateFloatAsState(
        targetValue = if (displayBitmap != null) 1f else 0f,
        animationSpec = tween(durationMillis = 160),
        label = "cover-thumb-image-alpha"
    )
    val placeholderAlpha by animateFloatAsState(
        targetValue = if (displayBitmap == null) 1f else 0f,
        animationSpec = tween(durationMillis = 140),
        label = "cover-thumb-placeholder-alpha"
    )

    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = fallbackIcon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.graphicsLayer(alpha = placeholderAlpha * if (hasImageData) 0.42f else 1f)
        )

        if (displayBitmap != null) {
            Image(
                bitmap = displayBitmap,
                contentDescription = null,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(alpha = imageAlpha),
                contentScale = ContentScale.Crop
            )
        }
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
    val actionItemColors = ListItemDefaults.colors(containerColor = Color.Transparent)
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

private object CoverBitmapCache {
    private val maxCacheSizeKb = ((Runtime.getRuntime().maxMemory() / 1024L).toInt() / 6)
        .coerceIn(24 * 1024, 96 * 1024)

    private val cache = object : android.util.LruCache<String, Bitmap>(maxCacheSizeKb) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return (value.byteCount / 1024).coerceAtLeast(1)
        }
    }

    fun get(key: String): Bitmap? = cache.get(key)

    fun put(key: String, bitmap: Bitmap) {
        cache.put(key, bitmap)
    }
}

@Composable
private fun rememberImageBitmap(
    bytes: ByteArray?,
    cacheKeyHint: String? = null,
    maxDimension: Int = 640,
    allowAsyncDecode: Boolean = true,
    loadOrder: Int = 0
): androidx.compose.ui.graphics.ImageBitmap? {
    val key = remember(bytes, cacheKeyHint, maxDimension) {
        buildCoverCacheKey(
            bytes = bytes,
            cacheKeyHint = cacheKeyHint,
            maxDimension = maxDimension
        )
    }

    val cachedBitmap = remember(key) {
        key?.let { cacheKey -> CoverBitmapCache.get(cacheKey) }
    }

    var retainedBitmap by remember { mutableStateOf<Bitmap?>(null) }

    val normalizedLoadOrder = loadOrder.coerceAtLeast(0)
    val bitmap by produceState<Bitmap?>(
        initialValue = cachedBitmap ?: retainedBitmap,
        key1 = key,
        key2 = allowAsyncDecode,
        key3 = normalizedLoadOrder.coerceAtMost(LIST_ARTWORK_VISIBLE_WINDOW)
    ) {
        if (bytes == null) {
            retainedBitmap = null
            value = null
            return@produceState
        }

        if (cachedBitmap != null) {
            retainedBitmap = cachedBitmap
            value = cachedBitmap
            return@produceState
        }

        if (!allowAsyncDecode) {
            value = retainedBitmap
            return@produceState
        }

        if (normalizedLoadOrder > 0) {
            delay((normalizedLoadOrder.coerceAtMost(LIST_ARTWORK_VISIBLE_WINDOW) * LIST_ARTWORK_ORDER_DELAY_MS))
            if (!allowAsyncDecode) {
                value = retainedBitmap
                return@produceState
            }
        }

        val decoded = withContext(Dispatchers.Default) {
            runCatching {
                decodeCoverBitmap(
                    bytes = bytes,
                    maxDimension = maxDimension,
                    preferLowMemory = maxDimension <= 192
                )
            }.getOrNull()
        }

        value = decoded ?: retainedBitmap
        if (decoded != null && key != null) {
            CoverBitmapCache.put(key, decoded)
            retainedBitmap = decoded
        }
    }

    return bitmap?.asImageBitmap()
}

@Composable
private fun rememberAlbumArtBitmap(
    albumId: Long,
    allowAsyncLoad: Boolean = true,
    loadOrder: Int = 0
): androidx.compose.ui.graphics.ImageBitmap? {
    val context = LocalContext.current
    val maxDimension = 128
    val cacheKey = "albumart:$maxDimension:$albumId"

    val cachedBitmap = remember(albumId) {
        if (albumId > 0L) CoverBitmapCache.get(cacheKey) else null
    }

    var retainedBitmap by remember(cacheKey) { mutableStateOf<Bitmap?>(cachedBitmap) }

    val normalizedLoadOrder = loadOrder.coerceAtLeast(0)
    val bitmap by produceState<Bitmap?>(
        initialValue = cachedBitmap ?: retainedBitmap,
        key1 = albumId,
        key2 = allowAsyncLoad,
        key3 = normalizedLoadOrder.coerceAtMost(LIST_ARTWORK_VISIBLE_WINDOW)
    ) {
        if (albumId <= 0L) {
            retainedBitmap = null
            value = null
            return@produceState
        }
        if (cachedBitmap != null) {
            retainedBitmap = cachedBitmap
            value = cachedBitmap
            return@produceState
        }
        if (!allowAsyncLoad) {
            value = retainedBitmap
            return@produceState
        }

        if (normalizedLoadOrder > 0) {
            delay((normalizedLoadOrder.coerceAtMost(LIST_ARTWORK_VISIBLE_WINDOW) * LIST_ARTWORK_ORDER_DELAY_MS))
            if (!allowAsyncLoad) {
                value = retainedBitmap
                return@produceState
            }
        }

        val decoded = withContext(Dispatchers.IO) {
            runCatching {
                val uri = android.content.ContentUris.withAppendedId(
                    Uri.parse("content://media/external/audio/albumart"), albumId
                )
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val bytes = stream.readBytes()
                    decodeCoverBitmap(
                        bytes = bytes,
                        maxDimension = maxDimension,
                        preferLowMemory = true
                    )
                }
            }.getOrNull()
        }
        value = decoded ?: retainedBitmap
        if (decoded != null) {
            CoverBitmapCache.put(cacheKey, decoded)
            retainedBitmap = decoded
        }
    }

    return bitmap?.asImageBitmap()
}

private val fileCoverRepository = DeviceMusicRepository()

@Composable
private fun rememberFileCoverBitmap(
    songPath: String,
    maxDim: Int = 128,
    allowAsyncLoad: Boolean = true,
    loadOrder: Int = 0
): androidx.compose.ui.graphics.ImageBitmap? {
    val safeMaxDimension = maxDim.coerceAtLeast(64)
    val cacheKey = "filecover:$safeMaxDimension:$songPath"

    val cachedBitmap = remember(cacheKey) {
        CoverBitmapCache.get(cacheKey)
    }

    var retainedBitmap by remember(cacheKey) { mutableStateOf<Bitmap?>(cachedBitmap) }

    val normalizedLoadOrder = loadOrder.coerceAtLeast(0)
    val bitmap by produceState<Bitmap?>(
        initialValue = cachedBitmap ?: retainedBitmap,
        key1 = cacheKey,
        key2 = allowAsyncLoad,
        key3 = normalizedLoadOrder.coerceAtMost(LIST_ARTWORK_VISIBLE_WINDOW)
    ) {
        if (songPath.isBlank()) {
            retainedBitmap = null
            value = null
            return@produceState
        }
        if (cachedBitmap != null) {
            retainedBitmap = cachedBitmap
            value = cachedBitmap
            return@produceState
        }
        if (!allowAsyncLoad) {
            value = retainedBitmap
            return@produceState
        }

        if (normalizedLoadOrder > 0) {
            delay((normalizedLoadOrder.coerceAtMost(LIST_ARTWORK_VISIBLE_WINDOW) * LIST_ARTWORK_ORDER_DELAY_MS))
            if (!allowAsyncLoad) {
                value = retainedBitmap
                return@produceState
            }
        }

        val decoded = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = fileCoverRepository.readCoverArtOnly(songPath)
                if (bytes != null && bytes.isNotEmpty()) {
                    decodeCoverBitmap(
                        bytes = bytes,
                        maxDimension = safeMaxDimension,
                        preferLowMemory = safeMaxDimension <= 192
                    )
                } else {
                    null
                }
            }.getOrNull()
        }
        value = decoded ?: retainedBitmap
        if (decoded != null) {
            CoverBitmapCache.put(cacheKey, decoded)
            retainedBitmap = decoded
        }
    }

    return bitmap?.asImageBitmap()
}

private fun buildCoverCacheKey(
    bytes: ByteArray?,
    cacheKeyHint: String?,
    maxDimension: Int
): String? {
    if (bytes == null || bytes.isEmpty()) {
        return null
    }
    val fingerprint = quickByteFingerprint(bytes)
    val hint = cacheKeyHint.orEmpty().ifBlank { "cover" }
    return "$hint:$maxDimension:${bytes.size}:$fingerprint"
}

private fun quickByteFingerprint(bytes: ByteArray): Int {
    if (bytes.isEmpty()) {
        return 0
    }
    val first = bytes.first().toInt() and 0xFF
    val middle = bytes[bytes.size / 2].toInt() and 0xFF
    val last = bytes.last().toInt() and 0xFF
    return bytes.size xor (first shl 16) xor (middle shl 8) xor last
}

private fun decodeCoverBitmap(
    bytes: ByteArray,
    maxDimension: Int = 640,
    preferLowMemory: Boolean = false
): Bitmap? {
    if (bytes.isEmpty()) {
        return null
    }

    val safeMaxDimension = maxDimension.coerceAtLeast(64)
    val preferredConfig = if (preferLowMemory) Bitmap.Config.RGB_565 else Bitmap.Config.ARGB_8888

    val bounds = BitmapFactory.Options().apply {
        inJustDecodeBounds = true
    }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)

    val outWidth = bounds.outWidth
    val outHeight = bounds.outHeight
    if (outWidth <= 0 || outHeight <= 0) {
        val fallbackOptions = BitmapFactory.Options().apply {
            inPreferredConfig = preferredConfig
        }
        return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, fallbackOptions)
    }

    val sampleSize = calculateInSampleSize(outWidth, outHeight, safeMaxDimension)
    val options = BitmapFactory.Options().apply {
        inSampleSize = sampleSize
        inPreferredConfig = preferredConfig
    }
    return BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
}

private fun calculateInSampleSize(width: Int, height: Int, maxDimension: Int): Int {
    var sampleSize = 1
    var scaledWidth = width
    var scaledHeight = height

    while (scaledWidth > maxDimension || scaledHeight > maxDimension) {
        sampleSize *= 2
        scaledWidth /= 2
        scaledHeight /= 2
    }

    return sampleSize.coerceAtLeast(1)
}

@Composable
private fun selectedListItemColors(isSelected: Boolean) = ListItemDefaults.colors(
    containerColor = if (isSelected) {
        MaterialTheme.colorScheme.secondaryContainer
    } else {
        MaterialTheme.colorScheme.surface
    },
    headlineColor = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
    supportingColor = if (isSelected) {
        MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.88f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    },
    overlineColor = if (isSelected) {
        MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.78f)
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    },
    leadingIconColor = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
    trailingIconColor = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
)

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
            LazyColumn(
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
                        HorizontalDivider()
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

private enum class FilenameToolAction {
    ParseTags,
    RenameFiles,
    SetPatternOnly
}

@Composable
private fun FilenameToolDialog(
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
private fun BatchAutoMatchDialog(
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
private fun BatchCorrectDialog(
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
private fun SortDialog(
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
private fun BookmarkListDialog(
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
private fun EditFolderPathDialog(
    currentPath: String,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var value by rememberSaveable(currentPath) { mutableStateOf(currentPath) }
    val clipboardManager = LocalClipboardManager.current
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

private fun filterSongs(list: List<SongItem>, query: String): List<SongItem> {
    if (query.isBlank()) return list
    val q = query.trim().lowercase(Locale.getDefault())
    return list.filter { item ->
        item.title.lowercase(Locale.getDefault()).contains(q) ||
            item.artist.lowercase(Locale.getDefault()).contains(q) ||
            item.album.lowercase(Locale.getDefault()).contains(q) ||
            item.path.lowercase(Locale.getDefault()).contains(q)
    }
}

private fun filterAlbums(list: List<AlbumItem>, query: String): List<AlbumItem> {
    if (query.isBlank()) return list
    val q = query.trim().lowercase(Locale.getDefault())
    return list.filter { item ->
        item.name.lowercase(Locale.getDefault()).contains(q) || item.artist.lowercase(Locale.getDefault()).contains(q)
    }
}

private fun filterArtists(list: List<ArtistItem>, query: String): List<ArtistItem> {
    if (query.isBlank()) return list
    val q = query.trim().lowercase(Locale.getDefault())
    return list.filter { item -> item.name.lowercase(Locale.getDefault()).contains(q) }
}

private fun filterFolders(list: List<FileItem>, query: String): List<FileItem> {
    if (query.isBlank()) return list
    val q = query.trim().lowercase(Locale.getDefault())
    return list.filter { item -> item.name.lowercase(Locale.getDefault()).contains(q) }
}

private fun sortSongs(list: List<SongItem>, option: SortOption): List<SongItem> {
    val locale = Locale.getDefault()
    return when (option) {
        SortOption.TitleAsc -> list.sortedWith(compareBy<SongItem> { it.title.lowercase(locale) }.thenBy { it.id })
        SortOption.TitleDesc -> list.sortedWith(compareByDescending<SongItem> { it.title.lowercase(locale) }.thenByDescending { it.id })
        SortOption.FileNameAsc -> list.sortedWith(compareBy<SongItem> { File(it.path).name.lowercase(locale) }.thenBy { it.id })
        SortOption.FileNameDesc -> list.sortedWith(compareByDescending<SongItem> { File(it.path).name.lowercase(locale) }.thenByDescending { it.id })
        SortOption.Artist -> list.sortedWith(
            compareBy<SongItem> { it.artist.lowercase(locale) }
                .thenBy { it.title.lowercase(locale) }
                .thenBy { it.id }
        )

        SortOption.Album -> list.sortedWith(
            compareBy<SongItem> { it.album.lowercase(locale) }
                .thenBy { it.title.lowercase(locale) }
                .thenBy { it.id }
        )

        SortOption.DateModifiedNewest -> list.sortedWith(compareByDescending<SongItem> { it.modifiedSec }.thenBy { it.id })
        SortOption.DateModifiedOldest -> list.sortedWith(compareBy<SongItem> { it.modifiedSec }.thenBy { it.id })
    }
}

private fun sortAlbums(list: List<AlbumItem>, option: SortOption): List<AlbumItem> {
    val locale = Locale.getDefault()
    return when (option) {
        SortOption.TitleAsc,
        SortOption.FileNameAsc,
        SortOption.Album -> list.sortedWith(compareBy<AlbumItem> { it.name.lowercase(locale) }.thenBy { it.id })

        SortOption.TitleDesc,
        SortOption.FileNameDesc -> list.sortedWith(compareByDescending<AlbumItem> { it.name.lowercase(locale) }.thenByDescending { it.id })

        SortOption.Artist -> list.sortedWith(
            compareBy<AlbumItem> { it.artist.lowercase(locale) }
                .thenBy { it.name.lowercase(locale) }
                .thenBy { it.id }
        )

        SortOption.DateModifiedNewest -> list.sortedWith(compareByDescending<AlbumItem> { it.songCount }.thenBy { it.id })
        SortOption.DateModifiedOldest -> list.sortedWith(compareBy<AlbumItem> { it.songCount }.thenBy { it.id })
    }
}

private fun sortArtists(list: List<ArtistItem>, option: SortOption): List<ArtistItem> {
    val locale = Locale.getDefault()
    return when (option) {
        SortOption.TitleAsc,
        SortOption.FileNameAsc,
        SortOption.Artist,
        SortOption.Album -> list.sortedWith(compareBy<ArtistItem> { it.name.lowercase(locale) }.thenBy { it.id })

        SortOption.TitleDesc,
        SortOption.FileNameDesc -> list.sortedWith(compareByDescending<ArtistItem> { it.name.lowercase(locale) }.thenByDescending { it.id })

        SortOption.DateModifiedNewest -> list.sortedWith(compareByDescending<ArtistItem> { it.songCount }.thenBy { it.id })
        SortOption.DateModifiedOldest -> list.sortedWith(compareBy<ArtistItem> { it.songCount }.thenBy { it.id })
    }
}

private fun sortFolders(
    list: List<FileItem>,
    songsByPath: Map<String, SongItem>,
    option: SortOption
): List<FileItem> {
    val locale = Locale.getDefault()
    val groupIndex: (FileItem) -> Int = { item ->
        when {
            item.isDirectory -> 0
            songsByPath.containsKey(item.path) -> 1
            else -> 2
        }
    }

    val withinGroupComparator = when (option) {
        SortOption.TitleAsc,
        SortOption.FileNameAsc,
        SortOption.Artist,
        SortOption.Album -> compareBy<FileItem> { it.name.lowercase(locale) }

        SortOption.TitleDesc,
        SortOption.FileNameDesc -> compareByDescending<FileItem> { it.name.lowercase(locale) }

        SortOption.DateModifiedNewest -> compareByDescending<FileItem> { it.modifiedMs }
        SortOption.DateModifiedOldest -> compareBy<FileItem> { it.modifiedMs }
    }

    return list.sortedWith(
        compareBy<FileItem> { groupIndex(it) }
            .then(withinGroupComparator)
            .thenBy { it.path.lowercase(locale) }
    )
}

private fun formatDuration(durationMs: Long): String {
    val totalSec = durationMs / 1000
    val min = totalSec / 60
    val sec = totalSec % 60
    return String.format(Locale.getDefault(), "%d:%02d", min, sec)
}

private fun formatDate(modifiedMs: Long): String {
    if (modifiedMs <= 0L) return ""
    return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(modifiedMs))
}

private fun readableSize(size: Long): String {
    if (size <= 0L) return "0 B"
    val units = listOf("B", "KB", "MB", "GB")
    var current = size.toDouble()
    var idx = 0
    while (current >= 1024 && idx < units.lastIndex) {
        current /= 1024
        idx += 1
    }
    return String.format(Locale.getDefault(), "%.1f %s", current, units[idx])
}
