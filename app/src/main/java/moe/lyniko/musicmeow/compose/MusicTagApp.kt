package moe.lyniko.musicmeow.compose

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import moe.lyniko.musicmeow.BuildConfig
import moe.lyniko.musicmeow.compose.model.HomeTab
import moe.lyniko.musicmeow.compose.theme.MusicTagTheme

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
                if (uiState.selectionMode) {
                    viewModel.clearSelections()
                } else {
                    screen = AppScreen.Home
                }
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
                            androidx.compose.material3.ExtendedFloatingActionButton(
                                text = { Text("Paste") },
                                icon = { Icon(Icons.Default.ContentPaste, contentDescription = null) },
                                onClick = { viewModel.pasteCutSelection(uiState.currentFolder) }
                            )
                        } else if (uiState.selectionMode || uiState.settings.alwaysShowBatchButtons) {
                            BatchActionFab(
                                showCutAction = uiState.activeTab == HomeTab.Folder,
                                showDeleteAction = true,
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
                        onDeleteSong = { songId -> viewModel.deleteSongById(songId) },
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
                val selectedScopedCount = uiState.selectedSongIds.count { songId -> scopedSongIds.contains(songId) }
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
                    selectedCount = selectedScopedCount,
                    listState = scopedSongsListState,
                    selectionMode = uiState.selectionMode,
                    showBatchActions = uiState.selectionMode || uiState.settings.alwaysShowBatchButtons,
                    onBack = {
                        if (uiState.selectionMode) {
                            viewModel.clearSelections()
                        } else {
                            screen = AppScreen.Home
                        }
                    },
                    onClearSelection = viewModel::clearSelections,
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
                    onDeleteSong = { songId -> viewModel.deleteSongById(songId) },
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
                    onAutoMatch = { showAutoMatchDialog = true },
                    onFilenameTools = { showFilenameToolDialog = true },
                    onCorrect = { showCorrectDialog = true },
                    onBatchEdit = { screen = AppScreen.BatchEdit },
                    onBatchDelete = { showBatchDeleteDialog = true }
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
                        val audioFile = java.io.File(song.path)
                        val parent = audioFile.parentFile
                        if (parent != null) {
                            val lrcFile = java.io.File(parent, "${audioFile.nameWithoutExtension}.lrc")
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
