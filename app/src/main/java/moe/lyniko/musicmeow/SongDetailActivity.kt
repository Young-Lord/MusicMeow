package moe.lyniko.musicmeow

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.launch
import moe.lyniko.musicmeow.compose.BatchAutoMatchDialog
import moe.lyniko.musicmeow.compose.DetailSeedCache
import moe.lyniko.musicmeow.compose.MusicTagViewModel
import moe.lyniko.musicmeow.compose.PermissionGate
import moe.lyniko.musicmeow.compose.SongDetailLoadingScreen
import moe.lyniko.musicmeow.compose.SongDetailScreen
import moe.lyniko.musicmeow.compose.WebSearchScreen
import moe.lyniko.musicmeow.compose.theme.MusicTagTheme

private enum class DetailScreen {
    Loading,
    Detail,
    WebSearch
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

class SongDetailActivity : ComponentActivity() {
    private val targetSongId = mutableStateOf<Long?>(null)
    private val targetSongPath = mutableStateOf<String?>(null)
    private val targetUri = mutableStateOf<Uri?>(null)
    private val startedFromShare = mutableStateOf(false)
    private val seedToken = mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleIntent(intent)
        setContent {
            SongDetailHost(
                initialSongId = targetSongId.value,
                initialSongPath = targetSongPath.value,
                sharedUri = targetUri.value,
                startedFromShare = startedFromShare.value,
                seedToken = seedToken.value,
                onFinish = { updated ->
                    val data = if (updated) {
                        Intent().putExtra(EXTRA_TAG_UPDATED, true)
                    } else {
                        null
                    }
                    setResult(if (updated) Activity.RESULT_OK else Activity.RESULT_CANCELED, data)
                    finish()
                }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: Intent?) {
        if (intent == null) {
            return
        }

        seedToken.value = intent.getLongExtra(EXTRA_SEED_TOKEN, -1L).takeIf { token -> token >= 0L }

        val songPath = intent.getStringExtra(EXTRA_SONG_PATH).orEmpty().trim()
        if (songPath.isNotBlank()) {
            targetSongPath.value = songPath
            targetSongId.value = null
            targetUri.value = null
            startedFromShare.value = false
            return
        }

        val songId = intent.getLongExtra(EXTRA_SONG_ID, -1L).takeIf { id -> id != -1L }
        if (songId != null) {
            targetSongId.value = songId
            targetSongPath.value = null
            targetUri.value = null
            startedFromShare.value = false
            return
        }

        val shared = extractSharedAudioUri(intent)
        if (shared != null) {
            targetUri.value = shared
            targetSongId.value = null
            startedFromShare.value = true
        }
    }

    @Suppress("DEPRECATION")
    private fun extractSharedAudioUri(intent: Intent): Uri? {
        return when (intent.action) {
            Intent.ACTION_SEND -> intent.getParcelableExtra(Intent.EXTRA_STREAM) as? Uri
            Intent.ACTION_SEND_MULTIPLE -> {
                intent.getParcelableArrayListExtra<Uri>(Intent.EXTRA_STREAM)?.firstOrNull()
            }
            Intent.ACTION_VIEW -> intent.data
            else -> null
        }
    }

    companion object {
        const val EXTRA_SONG_ID = "extra_song_id"
        const val EXTRA_SONG_PATH = "extra_song_path"
        const val EXTRA_TAG_UPDATED = "extra_tag_updated"
        const val EXTRA_SEED_TOKEN = "extra_seed_token"
    }
}

@Composable
private fun SongDetailHost(
    initialSongId: Long?,
    initialSongPath: String?,
    sharedUri: Uri?,
    startedFromShare: Boolean,
    seedToken: Long?,
    onFinish: (Boolean) -> Unit,
    viewModel: MusicTagViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val seed = remember(seedToken) {
        seedToken?.let { token -> DetailSeedCache.consume(token) }
    }
    val initialDetailId = seed?.song?.id ?: -1L
    var screen by rememberSaveable(seed?.song?.id) {
        mutableStateOf(if (seed != null) DetailScreen.Detail else DetailScreen.Loading)
    }
    var detailSongId by rememberSaveable { mutableLongStateOf(initialDetailId) }
    var detailLoadToken by rememberSaveable { mutableLongStateOf(0L) }
    var finishAfterSave by rememberSaveable { mutableStateOf(false) }
    var showWebTagConfigDialog by rememberSaveable { mutableStateOf(false) }
    val successMessage = remember { context.getString(R.string.message_changed) }
    val appScope = rememberCoroutineScope()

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

    LaunchedEffect(seed) {
        if (seed != null) {
            viewModel.seedSongForDetail(seed.song)
            detailSongId = seed.song.id
            screen = DetailScreen.Detail
        }
    }

    LaunchedEffect(requiredPermissions, canUseAllFilesAccess) {
        viewModel.onPermissionChanged(hasLibraryPermission())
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

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        if (finishAfterSave && message == successMessage) {
            viewModel.consumeSnackbar()
            finishAfterSave = false
            onFinish(true)
            return@LaunchedEffect
        }
        snackbarHostState.showSnackbar(message)
        viewModel.consumeSnackbar()
        if (finishAfterSave && !uiState.isLoading && uiState.pendingWritePermissionSongIds.isEmpty()) {
            finishAfterSave = false
        }
    }

    LaunchedEffect(uiState.hasPermission, uiState.songs, uiState.isLoading) {
        if (uiState.hasPermission && uiState.songs.isEmpty() && !uiState.isLoading) {
            viewModel.refreshLibrary()
        }
    }

    fun openSongDetail(songId: Long) {
        detailLoadToken += 1L
        val requestToken = detailLoadToken
        detailSongId = songId
        screen = DetailScreen.Loading
        appScope.launch {
            viewModel.prepareSongDetailSeed(songId)
            if (detailLoadToken == requestToken && screen == DetailScreen.Loading) {
                screen = DetailScreen.Detail
            }
        }
    }

    fun openSongDetailWhenReady(songId: Long) {
        if (viewModel.isSongTagReady(songId)) {
            detailSongId = songId
            screen = DetailScreen.Detail
        } else {
            openSongDetail(songId)
        }
    }

    fun openSongDetailBlocking(songId: Long) {
        detailLoadToken += 1L
        val requestToken = detailLoadToken
        detailSongId = songId
        screen = DetailScreen.Loading
        appScope.launch {
            val song = viewModel.prepareSongDetailSeed(songId)
            if (detailLoadToken != requestToken || screen != DetailScreen.Loading) {
                return@launch
            }
            if (song != null) {
                viewModel.seedSongForDetail(song)
            }
            detailSongId = songId
            screen = DetailScreen.Detail
        }
    }

    LaunchedEffect(seed, initialSongId, uiState.permissionChecked, uiState.hasPermission, uiState.isLoading, uiState.songs) {
        if (seed != null) {
            return@LaunchedEffect
        }
        val songId = initialSongId ?: return@LaunchedEffect
        if (!uiState.permissionChecked || !uiState.hasPermission || uiState.isLoading) {
            return@LaunchedEffect
        }
        if (viewModel.songById(songId) != null) {
            if (detailSongId != songId || screen == DetailScreen.Loading) {
                openSongDetailWhenReady(songId)
            }
        } else if (uiState.songs.isNotEmpty()) {
            viewModel.showMessage("Song not found")
            onFinish(false)
        }
    }

    LaunchedEffect(seed, initialSongPath, uiState.permissionChecked, uiState.hasPermission, uiState.isLoading) {
        if (seed != null) {
            return@LaunchedEffect
        }
        val path = initialSongPath ?: return@LaunchedEffect
        if (!uiState.permissionChecked || !uiState.hasPermission || uiState.isLoading) {
            return@LaunchedEffect
        }
        val resolvedSongId = viewModel.ensureLocalSongAvailable(path)
        if (resolvedSongId == null) {
            viewModel.showMessage("Unable to open local audio")
            onFinish(false)
            return@LaunchedEffect
        }
        if (detailSongId != resolvedSongId || screen == DetailScreen.Loading) {
            openSongDetailBlocking(resolvedSongId)
        }
    }

    LaunchedEffect(seed, sharedUri, uiState.permissionChecked, uiState.hasPermission, uiState.isLoading, uiState.songs) {
        if (seed != null) {
            return@LaunchedEffect
        }
        val uri = sharedUri ?: return@LaunchedEffect
        if (!uiState.permissionChecked || !uiState.hasPermission || uiState.isLoading) {
            return@LaunchedEffect
        }

        val resolvedSongId = viewModel.resolveSharedSongId(uri)
        if (resolvedSongId == null) {
            if (uiState.songs.isEmpty()) {
                return@LaunchedEffect
            }
            viewModel.showMessage("Unable to open shared audio")
            if (startedFromShare) {
                onFinish(false)
            }
            return@LaunchedEffect
        }

        if (detailSongId != resolvedSongId || screen == DetailScreen.Loading) {
            openSongDetailWhenReady(resolvedSongId)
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

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { _ ->
            when (screen) {
                DetailScreen.Loading -> SongDetailLoadingScreen()

                DetailScreen.Detail -> {
                    val song = viewModel.songById(detailSongId)
                    SongDetailScreen(
                        song = song,
                        onBack = { onFinish(false) },
                        onSearchTarget = { target ->
                            if (song != null) {
                                viewModel.startWebSearchForSong(song.id, target)
                                screen = DetailScreen.WebSearch
                            }
                        },
                        onSave = { editedTag ->
                            if (song != null) {
                                finishAfterSave = true
                                viewModel.updateSongTag(song.id, editedTag)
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

                DetailScreen.WebSearch -> {
                    WebSearchScreen(
                        target = uiState.webSearchTarget,
                        candidates = uiState.webCandidates,
                        isLoading = uiState.isLoading && uiState.webSearchSongId != null,
                        onBack = {
                            viewModel.clearWebSearch()
                            screen = DetailScreen.Detail
                        },
                        onApply = { candidate ->
                            viewModel.applyWebCandidate(candidate)
                            screen = DetailScreen.Detail
                        },
                        onEditTagConfig = { showWebTagConfigDialog = true }
                    )
                }
            }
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
    }
}
