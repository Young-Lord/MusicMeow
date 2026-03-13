package moe.lyniko.musicmeow.compose

import android.app.Application
import android.content.Context.MODE_PRIVATE
import android.content.IntentSender
import android.icu.text.Transliterator
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.net.Uri
import android.util.Base64
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.lyniko.musicmeow.BuildConfig
import moe.lyniko.musicmeow.R
import moe.lyniko.musicmeow.compose.data.DeviceMusicRepository
import moe.lyniko.musicmeow.compose.data.WebSearchRepository
import moe.lyniko.musicmeow.compose.data.WritePermissionRequiredException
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
import moe.lyniko.musicmeow.compose.model.LyricCorrectMode
import moe.lyniko.musicmeow.compose.model.LyricFileAction
import moe.lyniko.musicmeow.compose.model.MusicTagUiState
import moe.lyniko.musicmeow.compose.model.SettingsState
import moe.lyniko.musicmeow.compose.model.SongItem
import moe.lyniko.musicmeow.compose.model.SortOption
import moe.lyniko.musicmeow.compose.model.TextConvertMode
import moe.lyniko.musicmeow.compose.model.WebSearchTarget
import moe.lyniko.musicmeow.compose.model.WebTagCandidate
import java.io.ByteArrayOutputStream
import java.io.File

class MusicTagViewModel(
    application: Application
) : AndroidViewModel(application) {

    private val repository = DeviceMusicRepository()
    private val webSearchRepository = WebSearchRepository()
    private val homeBackStack = ArrayDeque<Pair<HomeTab, String>>()
    private var pendingWriteAction: PendingWriteAction? = null
    private val preloadingSongIds = mutableSetOf<Long>()
    private val localSongsById = mutableMapOf<Long, SongItem>()
    private val localTagCache = LinkedHashMap<String, LocalTagCacheEntry>()
    private var folderCoverPreloadJob: kotlinx.coroutines.Job? = null

    private sealed interface PendingWriteAction {
        data class UpdateSong(val songId: Long, val editedTag: EditableTag) : PendingWriteAction
        data class ParseFilename(val songIds: Set<Long>) : PendingWriteAction
        data class BatchEdit(val songIds: Set<Long>, val template: EditableTag) : PendingWriteAction
        data class RenameFiles(val songIds: Set<Long>, val renameLinkedFiles: Boolean) : PendingWriteAction
        data class Correct(val songIds: Set<Long>, val config: BatchCorrectConfig) : PendingWriteAction
        data class AutoMatch(val songIds: Set<Long>, val config: BatchAutoMatchConfig) : PendingWriteAction
    }

    private companion object {
        private const val PREFS_NAME = "music_tag_prefs"
        private const val KEY_BOOKMARKS = "bookmarks"
        private const val KEY_TAGS_HISTORY = "tags_history"
        private const val KEY_ACTIVE_TAB = "active_tab"
        private const val KEY_SORT_OPTION = "sort_option"
        private const val KEY_REVERSE_SORT = "reverse_sort"
        private const val KEY_CURRENT_FOLDER = "current_folder"

        private const val KEY_SHOW_FILE_TAGS_IMAGE = "show_file_tags_image"
        private const val KEY_SHOW_ALBUM_ART_IMAGE = "show_album_art_image"
        private const val KEY_SHOW_FOLDER_IMAGE = "show_folder_image"
        private const val KEY_TAG_SOURCES_PICTURE = "tags_sources_picture"
        private const val KEY_TAG_SOURCES_PICTURE_ORDER = "tags_sources_picture_order"
        private const val KEY_TAG_SOURCES_LYRIC = "tags_sources_lyric"
        private const val KEY_TAG_SOURCES_LYRIC_ORDER = "tags_sources_lyric_order"
        private const val KEY_DOWNLOAD_LYRIC_TRANSLATIONS = "download_lyric_translations"
        private const val KEY_DOWNLOAD_LYRIC_TRANSLATIONS_DONT_DOWNLOAD_ORIGINAL = "download_lyric_translations_dont_download_original_lyric"
        private const val KEY_DOWNLOAD_LYRIC_TRANSLATIONS_AFTER_FORMAT = "download_lyric_translations_after_format"
        private const val KEY_CONNECTORS_LYRIC_AND_TLYRIC = "connectors_lyric_and_tlyric"
        private const val KEY_DOWNLOAD_LYRIC_TRANSLATIONS_T2S_MODE = "download_lyric_translations_t2s_mode"
        private const val KEY_REMOVE_LYRIC_TIME_TAG = "remove_lyric_time_tag"
        private const val KEY_REFORMAT_LYRIC_TIME_TAG = "reformat_lyric_time_tag"
        private const val KEY_DELETE_LYRIC_BLANK_TEXT_LINES = "delete_lyric_blank_text_lines"
        private const val KEY_DELETE_LYRIC_HEAD_TAGS = "delete_lyric_head_tags"
        private const val KEY_LRC_FILES_ENCODING = "lrcfiles_encoding"
        private const val KEY_LRC_FILES_SAVE_DIRECTORY_MODE = "lrcfiles_save_directory_mode"
        private const val KEY_LRC_FILES_FILENAME_FORMAT_MODE = "lrcfiles_filename_format_mode"
        private const val KEY_ALLOW_SAVE_LRC_FILE_WHILE_SAVE_FILE_TAGS = "allow_save_lrc_file_while_save_file_tags"
        private const val KEY_BATCH_FILENAME_PATTERN = "batch_filename_pattern"
        private const val KEY_DURATION_OF_IGNORE_MEDIAS_SEC = "duration_of_ignore_medias_sec"
        private const val KEY_DIRPATH_OF_IGNORE_MEDIAS = "dirpath_of_ignore_medias"
        private const val KEY_VIDEO_OF_IGNORE_MEDIAS = "video_of_ignore_medias"
        private const val KEY_PREFER_ALL_FILES_ACCESS = "prefer_all_files_access"
        private const val KEY_ALWAYS_SHOW_BATCH_BUTTONS = "always_show_batch_buttons"
        private const val KEY_FORCE_REPLACE_ALBUM_ART = "force_replace_album_art"
        private const val KEY_ALLOW_BLACK_THEME = "allow_black_theme"
        private const val KEY_PRIMARY_COLOR_HEX = "primary_color_hex"
        private const val KEY_ACCENT_COLOR_HEX = "accent_color_hex"
        private const val KEY_WEB_MATCH_CRITERIA = "web_match_criteria"
        private const val KEY_WEB_SEARCH_ITEMS_LIMIT_COUNT = "web_search_items_limit_count"
        private const val KEY_PICTURE_IN_FILE_TAGS_SIZE_LIMIT_KB = "picture_in_file_tags_size_limit"
        private const val KEY_PICTURE_IN_FILE_TAGS_FORMAT_LIMIT = "picture_in_file_tags_format_limit"
        private const val KEY_CONNECTORS_ARTISTS = "connectors_artists"
        private const val KEY_ID3V2_MODE = "id3v2_mode"
        private const val KEY_ALLOW_COMMENT_TAG_WRITE_163KEY = "allow_comment_tag_write_163key"
        private const val KEY_ALLOW_EDIT_DFF_FILE_TAGS = "allow_edit_dff_file_tags"
        private const val KEY_TAG_SOURCES = "tag_sources"
        private const val KEY_TAG_SOURCES_ORDER = "tag_sources_order"
        private const val KEY_DARK_THEME = "dark_theme"
        private const val KEY_ENABLED_TABS = "enabled_tabs"
        private const val KEY_LOCAL_TAG_CACHE = "local_tag_cache"
        private const val LOCAL_TAG_CACHE_LIMIT = 300

        private const val KEY_BATCH_AUTOMATCH_DOWNLOAD_COVER = "batch_automatch_download_cover"
        private const val KEY_BATCH_AUTOMATCH_COVER_TARGET = "batch_automatch_cover_target"
        private const val KEY_BATCH_AUTOMATCH_DOWNLOAD_LYRIC = "batch_automatch_download_lyric"
        private const val KEY_BATCH_AUTOMATCH_LYRIC_TARGET = "batch_automatch_lyric_target"
        private const val KEY_BATCH_AUTOMATCH_DOWNLOAD_TITLE = "batch_automatch_download_title"
        private const val KEY_BATCH_AUTOMATCH_DOWNLOAD_ARTIST = "batch_automatch_download_artist"
        private const val KEY_BATCH_AUTOMATCH_DOWNLOAD_ALBUM = "batch_automatch_download_album"
        private const val KEY_BATCH_AUTOMATCH_DOWNLOAD_YEAR = "batch_automatch_download_year"
        private const val KEY_BATCH_AUTOMATCH_DOWNLOAD_TRACK = "batch_automatch_download_track"
        private const val KEY_BATCH_AUTOMATCH_DOWNLOAD_DISC = "batch_automatch_download_disc"
        private const val KEY_BATCH_AUTOMATCH_DOWNLOAD_GENRE = "batch_automatch_download_genre"
        private const val KEY_BATCH_AUTOMATCH_DOWNLOAD_COMMENT = "batch_automatch_download_comment"

        private const val KEY_BATCH_CORRECT_LYRIC_MODE = "batch_correct_lyric_mode"
        private const val KEY_BATCH_CORRECT_LYRIC_FILE_ACTION = "batch_correct_lyric_file_action"
        private const val KEY_BATCH_CORRECT_OVERWRITE_LRC = "batch_correct_overwrite_lrc"
        private const val KEY_BATCH_CORRECT_PICTURE_SAVE_AS = "batch_correct_picture_save_as"
        private const val KEY_BATCH_CORRECT_TAGS_CONVERT_MODE = "batch_correct_tags_convert_mode"
        private const val KEY_BATCH_CORRECT_CLEAR_COMMENT = "batch_correct_clear_comment"
        private const val KEY_BATCH_CORRECT_CLEAR_ALL = "batch_correct_clear_all"
        private const val KEY_BATCH_CORRECT_FILENAME_CONVERT_MODE = "batch_correct_filename_convert_mode"
    }

    private val prefs = application.getSharedPreferences(PREFS_NAME, MODE_PRIVATE)

    private val _uiState = MutableStateFlow(MusicTagUiState())
    val uiState: StateFlow<MusicTagUiState> = _uiState.asStateFlow()

    init {
        _uiState.update { state ->
            val settings = loadSettings()
            val storedFolder = prefs.getString(KEY_CURRENT_FOLDER, "").orEmpty()
            val folder = if (storedFolder.isBlank()) repository.defaultFolderPath() else storedFolder
            val activeTab = loadActiveTab().takeIf { tab -> settings.enabledTabs.contains(tab) }
                ?: HomeTab.Folder
            loadLocalTagCache()
            state.copy(
                settings = settings,
                batchAutoMatchConfig = loadBatchAutoMatchConfig(),
                batchCorrectConfig = loadBatchCorrectConfig(),
                bookmarks = decodeSet(prefs.getString(KEY_BOOKMARKS, null)),
                activeTab = activeTab,
                sortOption = loadSortOption(),
                currentFolder = folder
            )
        }
    }

    fun onPermissionChanged(granted: Boolean) {
        val previous = uiState.value.hasPermission
        _uiState.update { state -> state.copy(hasPermission = granted, permissionChecked = true) }
        if (granted && !previous) {
            refreshLibrary()
        }
    }

    suspend fun resolveSharedSongId(sharedUri: Uri): Long? {
        val songs = uiState.value.songs
        if (songs.isEmpty()) {
            return ensureLocalSongAvailable(repository.resolveSongPathFromUri(getApplication(), sharedUri).orEmpty())
        }

        val directId = repository.resolveSongIdFromUri(getApplication(), sharedUri)
        val matchedById = directId?.takeIf { id -> songs.any { song -> song.id == id } }
        if (matchedById != null) {
            return matchedById
        }

        val path = repository.resolveSongPathFromUri(getApplication(), sharedUri)
        if (!path.isNullOrBlank()) {
            val matched = songs.firstOrNull { song -> song.path == path }?.id
            if (matched != null) {
                return matched
            }
            return ensureLocalSongAvailable(path)
        }

        return null
    }

    fun refreshLibrary() {
        loadLibrary(userInitiated = false)
    }

    fun userRefreshLibrary() {
        loadLibrary(userInitiated = true)
    }

    private fun loadLibrary(userInitiated: Boolean) {
        if (!uiState.value.hasPermission) {
            return
        }

        viewModelScope.launch {
            _uiState.update { state ->
                state.copy(
                    isLoading = true,
                    isRefreshing = userInitiated
                )
            }
            runCatching {
                val currentSettings = uiState.value.settings
                val songs = repository.loadSongsMetadataOnly(getApplication(), currentSettings)
                val albums = deriveAlbums(songs)
                val artists = deriveArtists(songs)
                val folderPath = uiState.value.currentFolder.ifBlank { repository.defaultFolderPath() }
                val folderItems = repository.loadFolder(folderPath)
                val folderSongs = buildFolderSongs(folderItems)
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        isRefreshing = false,
                        songs = songs,
                        albums = albums,
                        artists = artists,
                        folderItems = folderItems,
                        folderSongs = folderSongs,
                        isFolderCoverPreloading = false,
                        currentFolder = folderPath
                    )
                }
            }.onFailure { error ->
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        isRefreshing = false,
                        snackbarMessage = error.message ?: "Failed to refresh media library"
                    )
                }
            }
        }
    }

    fun openFolder(path: String) {
        viewModelScope.launch {
            runCatching {
                val folderItems = repository.loadFolder(path)
                val folderSongs = buildFolderSongs(folderItems)
                _uiState.update { state ->
                    state.copy(
                        currentFolder = path,
                        folderItems = folderItems,
                        folderSongs = folderSongs,
                        isFolderCoverPreloading = false
                    )
                }
                prefs.edit().putString(KEY_CURRENT_FOLDER, path).apply()
            }.onFailure {
                showMessage("Unable to open folder")
            }
        }
    }

    fun refreshCurrentFolder() {
        val path = uiState.value.currentFolder.ifBlank { repository.defaultFolderPath() }
        viewModelScope.launch {
            _uiState.update { state -> state.copy(isLoading = true, isRefreshing = true) }
            runCatching {
                val folderItems = repository.loadFolder(path)
                val folderSongs = buildFolderSongs(folderItems)
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        isRefreshing = false,
                        currentFolder = path,
                        folderItems = folderItems,
                        folderSongs = folderSongs,
                        isFolderCoverPreloading = false
                    )
                }
            }.onFailure {
                _uiState.update { state -> state.copy(isLoading = false, isRefreshing = false) }
                showMessage("Unable to refresh current folder")
            }
        }
    }

    fun goToParentFolder() {
        val parent = repository.parentFolder(uiState.value.currentFolder) ?: return
        openFolder(parent)
    }

    fun toggleBookmark(path: String = uiState.value.currentFolder) {
        val currentBookmarks = uiState.value.bookmarks
        val next = if (currentBookmarks.contains(path)) {
            currentBookmarks - path
        } else {
            currentBookmarks + path
        }
        _uiState.update { state -> state.copy(bookmarks = next) }
        prefs.edit().putString(KEY_BOOKMARKS, encodeSet(next)).apply()
    }

    fun setActiveTab(tab: HomeTab) {
        homeBackStack.clear()
        _uiState.update { state ->
            state.copy(
                activeTab = tab,
                selectionMode = false,
                selectedSongIds = emptySet(),
                selectedAlbumIds = emptySet(),
                selectedArtistIds = emptySet()
            )
        }
        prefs.edit().putString(KEY_ACTIVE_TAB, tab.name).apply()
    }

    fun setSearchQuery(query: String) {
        _uiState.update { state -> state.copy(searchQuery = query) }
    }

    fun setSortOption(option: SortOption) {
        _uiState.update { state ->
            state.copy(
                sortOption = option
            )
        }
        prefs.edit()
            .putString(KEY_SORT_OPTION, option.name)
            .apply()
    }

    fun toggleSongSelection(songId: Long) {
        val selected = uiState.value.selectedSongIds
        val next = if (selected.contains(songId)) selected - songId else selected + songId
        _uiState.update { state ->
            state.copy(
                selectedSongIds = next,
                selectionMode = next.isNotEmpty() || state.selectedAlbumIds.isNotEmpty() || state.selectedArtistIds.isNotEmpty()
            )
        }
    }

    fun toggleAlbumSelection(albumId: Long) {
        val selected = uiState.value.selectedAlbumIds
        val next = if (selected.contains(albumId)) selected - albumId else selected + albumId
        _uiState.update { state ->
            state.copy(
                selectedAlbumIds = next,
                selectionMode = next.isNotEmpty() || state.selectedSongIds.isNotEmpty() || state.selectedArtistIds.isNotEmpty()
            )
        }
    }

    fun toggleArtistSelection(artistId: Long) {
        val selected = uiState.value.selectedArtistIds
        val next = if (selected.contains(artistId)) selected - artistId else selected + artistId
        _uiState.update { state ->
            state.copy(
                selectedArtistIds = next,
                selectionMode = next.isNotEmpty() || state.selectedSongIds.isNotEmpty() || state.selectedAlbumIds.isNotEmpty()
            )
        }
    }

    fun clearSelections() {
        _uiState.update { state ->
            state.copy(
                selectionMode = false,
                selectedSongIds = emptySet(),
                selectedAlbumIds = emptySet(),
                selectedArtistIds = emptySet()
            )
        }
    }

    fun selectAllSongsInScope(songIds: Set<Long>) {
        if (songIds.isEmpty()) {
            return
        }
        _uiState.update { state ->
            val merged = state.selectedSongIds + songIds
            state.copy(
                selectedSongIds = merged,
                selectionMode = merged.isNotEmpty() || state.selectedAlbumIds.isNotEmpty() || state.selectedArtistIds.isNotEmpty()
            )
        }
    }

    fun invertSongSelectionInScope(songIds: Set<Long>) {
        if (songIds.isEmpty()) {
            return
        }
        _uiState.update { state ->
            val current = state.selectedSongIds
            val next = (current - songIds) + (songIds - current)
            state.copy(
                selectedSongIds = next,
                selectionMode = next.isNotEmpty() || state.selectedAlbumIds.isNotEmpty() || state.selectedArtistIds.isNotEmpty()
            )
        }
    }

    fun selectAllAlbumsInScope(albumIds: Set<Long>) {
        if (albumIds.isEmpty()) {
            return
        }
        _uiState.update { state ->
            val merged = state.selectedAlbumIds + albumIds
            state.copy(
                selectedAlbumIds = merged,
                selectionMode = merged.isNotEmpty() || state.selectedSongIds.isNotEmpty() || state.selectedArtistIds.isNotEmpty()
            )
        }
    }

    fun invertAlbumSelectionInScope(albumIds: Set<Long>) {
        if (albumIds.isEmpty()) {
            return
        }
        _uiState.update { state ->
            val current = state.selectedAlbumIds
            val next = (current - albumIds) + (albumIds - current)
            state.copy(
                selectedAlbumIds = next,
                selectionMode = next.isNotEmpty() || state.selectedSongIds.isNotEmpty() || state.selectedArtistIds.isNotEmpty()
            )
        }
    }

    fun selectAllArtistsInScope(artistIds: Set<Long>) {
        if (artistIds.isEmpty()) {
            return
        }
        _uiState.update { state ->
            val merged = state.selectedArtistIds + artistIds
            state.copy(
                selectedArtistIds = merged,
                selectionMode = merged.isNotEmpty() || state.selectedSongIds.isNotEmpty() || state.selectedAlbumIds.isNotEmpty()
            )
        }
    }

    fun invertArtistSelectionInScope(artistIds: Set<Long>) {
        if (artistIds.isEmpty()) {
            return
        }
        _uiState.update { state ->
            val current = state.selectedArtistIds
            val next = (current - artistIds) + (artistIds - current)
            state.copy(
                selectedArtistIds = next,
                selectionMode = next.isNotEmpty() || state.selectedSongIds.isNotEmpty() || state.selectedAlbumIds.isNotEmpty()
            )
        }
    }

    fun firstBatchTargetSongId(): Long? {
        return collectBatchTargetSongIds().firstOrNull()
    }

    fun updateBatchAutoMatchConfig(config: BatchAutoMatchConfig) {
        persistBatchAutoMatchConfig(config)
        _uiState.update { state -> state.copy(batchAutoMatchConfig = config) }
    }

    fun updateBatchCorrectConfig(config: BatchCorrectConfig) {
        persistBatchCorrectConfig(config)
        _uiState.update { state -> state.copy(batchCorrectConfig = config) }
    }

    fun runBatchAutoMatch(config: BatchAutoMatchConfig) {
        updateBatchAutoMatchConfig(config)
        applyBatchAutoMatch(config, collectBatchTargetSongIds())
    }

    fun runBatchCorrect(config: BatchCorrectConfig) {
        updateBatchCorrectConfig(config)
        applyBatchCorrect(config, collectBatchTargetSongIds())
    }

    fun applyFilenameParsingToSelection() {
        applyFilenameParsingToSelection(collectBatchTargetSongIds())
    }

    fun applyBatchEdit(template: EditableTag) {
        applyBatchEdit(template, collectBatchTargetSongIds())
    }

    fun renameSelectedFiles(renameLinkedFiles: Boolean) {
        renameSelectedFiles(renameLinkedFiles, collectBatchTargetSongIds())
    }

    fun startCutSelection() {
        val selectedIds = collectBatchTargetSongIds()
        if (selectedIds.isEmpty()) {
            showMessage("No songs selected for cut")
            return
        }
        val currentFolder = uiState.value.currentFolder
        _uiState.update { state ->
            state.copy(
                pendingCutSongIds = selectedIds,
                pendingCutSourceFolder = currentFolder
            )
        }
        clearSelections()
    }

    fun cancelCutSelection(showMessage: Boolean = true) {
        if (uiState.value.pendingCutSongIds.isEmpty()) {
            return
        }
        _uiState.update { state ->
            state.copy(
                pendingCutSongIds = emptySet(),
                pendingCutSourceFolder = ""
            )
        }
        if (showMessage) {
            showMessage("Cut canceled")
        }
    }

    fun pasteCutSelection(targetFolder: String) {
        val state = uiState.value
        val pendingIds = state.pendingCutSongIds
        if (pendingIds.isEmpty()) {
            showMessage("Nothing to paste")
            return
        }
        if (targetFolder.isBlank()) {
            showMessage("Target folder is empty")
            return
        }

        viewModelScope.launch {
            _uiState.update { current -> current.copy(isLoading = true) }
            val targetDir = File(targetFolder)
            if (!targetDir.exists() || !targetDir.isDirectory) {
                _uiState.update { current -> current.copy(isLoading = false) }
                showMessage("Target folder not found")
                return@launch
            }

            val selectedSongs = resolveSongsByIds(pendingIds)
            val touchedPaths = linkedSetOf<String>()
            var movedCount = 0
            var skippedCount = 0
            var failedCount = 0

            selectedSongs.forEach { song ->
                runCatching {
                    moveSongFileToFolder(song, targetDir, touchedPaths)
                }.onSuccess { outcome ->
                    when (outcome) {
                        MoveOutcome.Moved -> movedCount += 1
                        MoveOutcome.Skipped -> skippedCount += 1
                    }
                }.onFailure {
                    failedCount += 1
                }
            }

            if (touchedPaths.isNotEmpty()) {
                repository.scanSongs(getApplication(), touchedPaths.toList())
                if (selectedSongs.any { song -> !song.isLocal }) {
                    refreshLibrary()
                } else {
                    refreshCurrentFolder()
                }
            } else {
                _uiState.update { current -> current.copy(isLoading = false) }
            }

            _uiState.update { current ->
                current.copy(
                    pendingCutSongIds = emptySet(),
                    pendingCutSourceFolder = ""
                )
            }

            val skippedSuffix = if (skippedCount == 0) "" else " ($skippedCount skipped)"
            val failedSuffix = if (failedCount == 0) "" else " ($failedCount failed)"
            when {
                movedCount > 0 -> showMessage("Moved $movedCount files$skippedSuffix$failedSuffix")
                failedCount > 0 -> showMessage("No files moved$failedSuffix")
                else -> showMessage("No files moved")
            }
        }
    }

    fun deleteSelectedSongs() {
        val selectedIds = collectBatchTargetSongIds()
        if (selectedIds.isEmpty()) {
            showMessage("No songs selected for delete")
            return
        }

        deleteSongsByIds(selectedIds)
    }

    fun deleteSongById(songId: Long) {
        val song = songById(songId)
        if (song == null) {
            showMessage("Song not found")
            return
        }

        deleteSongsByIds(setOf(songId))
    }

    private fun deleteSongsByIds(songIds: Set<Long>) {
        if (songIds.isEmpty()) {
            return
        }

        viewModelScope.launch {
            _uiState.update { state -> state.copy(isLoading = true) }
            val selectedSongs = resolveSongsByIds(songIds)
            val touchedPaths = linkedSetOf<String>()
            var successCount = 0
            var failedCount = 0
            var relatedDeletedCount = 0

            selectedSongs.forEach { song ->
                runCatching {
                    deleteSongFileInternal(song, touchedPaths)
                }.onSuccess { relatedDeleted ->
                    successCount += 1
                    relatedDeletedCount += relatedDeleted
                }.onFailure {
                    failedCount += 1
                }
            }

            if (touchedPaths.isNotEmpty()) {
                repository.scanSongs(getApplication(), touchedPaths.toList())
                if (selectedSongs.any { song -> !song.isLocal }) {
                    refreshLibrary()
                } else {
                    refreshCurrentFolder()
                }
            } else {
                _uiState.update { state -> state.copy(isLoading = false) }
            }

            clearSelections()
            val relatedSuffix = if (relatedDeletedCount == 0) "" else " (+ $relatedDeletedCount related files)"
            val failedSuffix = if (failedCount == 0) "" else " ($failedCount failed)"
            when {
                successCount > 0 -> showMessage("Deleted $successCount files$relatedSuffix$failedSuffix")
                failedCount > 0 -> showMessage("No files deleted$failedSuffix")
                else -> showMessage("No files deleted")
            }
        }
    }

    private fun applyBatchAutoMatch(config: BatchAutoMatchConfig, selectedIds: Set<Long>) {
        if (selectedIds.isEmpty()) {
            showMessage("No songs selected for auto match")
            return
        }

        viewModelScope.launch {
            _uiState.update { state -> state.copy(isLoading = true) }
            val settings = uiState.value.settings
            val selectedSongs = resolveSongsByIds(selectedIds)

            val updatesById = mutableMapOf<Long, SongItem>()
            val touchedPaths = linkedSetOf<String>()
            val deniedSongIds = linkedSetOf<Long>()
            var successCount = 0
            var skippedCount = 0
            var failedCount = 0

            selectedSongs.forEach { song ->
                val candidate = buildAutoMatchCandidate(song)
                runCatching {
                    var nextTag = song.tag
                    var hasTagWrite = false

                    if (config.downloadTitle) {
                        nextTag = nextTag.copy(title = normalizeTagText(candidate.title))
                        hasTagWrite = true
                    }
                    if (config.downloadArtist) {
                        nextTag = nextTag.copy(artist = normalizeTagText(candidate.artist))
                        hasTagWrite = true
                    }
                    if (config.downloadAlbum) {
                        nextTag = nextTag.copy(album = normalizeTagText(candidate.album))
                        hasTagWrite = true
                    }
                    if (config.downloadYear) {
                        nextTag = nextTag.copy(year = normalizeTagText(song.tag.year))
                        hasTagWrite = true
                    }
                    if (config.downloadTrack) {
                        nextTag = nextTag.copy(track = normalizeTagText(song.tag.track))
                        hasTagWrite = true
                    }
                    if (config.downloadDisc) {
                        nextTag = nextTag.copy(disc = normalizeTagText(song.tag.disc))
                        hasTagWrite = true
                    }
                    if (config.downloadGenre) {
                        nextTag = nextTag.copy(genre = normalizeTagText(song.tag.genre))
                        hasTagWrite = true
                    }
                    if (config.downloadComment) {
                        nextTag = nextTag.copy(comment = normalizeTagText(song.tag.comment))
                        hasTagWrite = true
                    }

                    if (config.downloadLyric) {
                        when (config.lyricTarget) {
                            BatchSaveTarget.Tag -> {
                                val mergedLyric = mergeLyricCandidate(song.tag.lyric, candidate.lyric, settings)
                                nextTag = nextTag.copy(lyric = mergedLyric)
                                hasTagWrite = true
                            }

                            BatchSaveTarget.File -> {
                                repository.saveLyricToLrcFile(song, candidate.lyric, settings, overwrite = true)
                                touchedPaths += song.path
                            }
                        }
                    }

                    if (config.downloadCover) {
                        val imageBytes = candidate.imageBytes ?: ByteArray(0)
                        if (imageBytes.isNotEmpty()) {
                            when (config.coverTarget) {
                                BatchSaveTarget.Tag -> {
                                    nextTag = nextTag.copy(
                                        coverArtAction = CoverArtAction.Replace,
                                        coverArtBytes = imageBytes,
                                        coverArtMimeType = candidate.imageMimeType ?: "image/png"
                                    )
                                    hasTagWrite = true
                                }

                                BatchSaveTarget.File -> {
                                    repository.saveCoverAsFile(song, imageBytes, candidate.imageMimeType ?: "image/png")
                                    touchedPaths += song.path
                                }
                            }
                        }
                    }

                    if (hasTagWrite) {
                        val savedTag = if (song.isLocal) {
                            repository.writeLocalSongTag(song, nextTag, settings)
                        } else {
                            repository.writeSongTag(getApplication(), song, nextTag, settings)
                        }
                        updatesById[song.id] = song.copy(
                            title = savedTag.title,
                            artist = savedTag.artist,
                            album = savedTag.album,
                            tag = savedTag,
                            tagLoaded = true
                        )
                        touchedPaths += song.path
                    }
                }.onSuccess {
                    successCount += 1
                }.onFailure { error ->
                    val permissionError = findWritePermissionError(error)
                    if (permissionError != null && !song.isLocal) {
                        deniedSongIds += permissionError.songIds.ifEmpty { setOf(song.id) }
                    } else {
                        failedCount += 1
                    }
                }
            }

            if (updatesById.isNotEmpty()) {
                val localUpdates = updatesById.values.filter { song -> song.isLocal }
                val mediaUpdates = updatesById.filterValues { song -> !song.isLocal }
                if (mediaUpdates.isNotEmpty()) {
                    val updatedSongs = uiState.value.songs.map { song -> mediaUpdates[song.id] ?: song }
                    updateSongCollections(updatedSongs)
                }
                if (localUpdates.isNotEmpty()) {
                    localUpdates.forEach { song ->
                        updateLocalSong(song)
                    }
                }
                appendTagsHistory(touchedPaths.toList())
            }

            if (touchedPaths.isNotEmpty()) {
                repository.scanSongs(getApplication(), touchedPaths.toList())
            }

            _uiState.update { state -> state.copy(isLoading = false) }
            if (deniedSongIds.isNotEmpty()) {
                requestWritePermission(
                    action = PendingWriteAction.AutoMatch(deniedSongIds, config),
                    deniedSongIds = deniedSongIds
                )
            }

            val deniedSuffix = if (deniedSongIds.isEmpty()) "" else " (${deniedSongIds.size} need write access)"
            val failedSuffix = if (failedCount == 0) "" else " ($failedCount failed)"
            when {
                successCount > 0 -> showMessage("Auto matched $successCount songs$failedSuffix$deniedSuffix")
                deniedSongIds.isNotEmpty() -> showMessage("Need write access to auto match ${deniedSongIds.size} songs")
                else -> showMessage("No songs were auto matched$failedSuffix")
            }
        }
    }

    private fun applyBatchCorrect(config: BatchCorrectConfig, selectedIds: Set<Long>) {
        if (selectedIds.isEmpty()) {
            showMessage("No songs selected for correct")
            return
        }

        viewModelScope.launch {
            _uiState.update { state -> state.copy(isLoading = true) }
            val settings = uiState.value.settings
            val selectedSongs = resolveSongsByIds(selectedIds)

            val updatesById = mutableMapOf<Long, SongItem>()
            val touchedPaths = linkedSetOf<String>()
            val deniedSongIds = linkedSetOf<Long>()
            var successCount = 0
            var skippedCount = 0
            var failedCount = 0

            selectedSongs.forEach { song ->
                runCatching {
                    var nextTag = song.tag
                    var hasTagWrite = false

                    if (config.clearAllTags) {
                        nextTag = nextTag.copy(
                            title = "",
                            artist = "",
                            album = "",
                            albumArtist = "",
                            year = "",
                            track = "",
                            disc = "",
                            genre = "",
                            composer = "",
                            lyricist = "",
                            comment = "",
                            lyric = "",
                            coverArtAction = CoverArtAction.Remove,
                            coverArtBytes = null,
                            coverArtMimeType = ""
                        )
                        hasTagWrite = true
                    } else {
                        if (config.clearCommentTag) {
                            nextTag = nextTag.copy(comment = "")
                            hasTagWrite = true
                        }

                        nextTag = applyLyricCorrectMode(nextTag, config.lyricMode)
                        if (config.lyricMode != LyricCorrectMode.None) {
                            hasTagWrite = true
                        }

                        if (config.tagsConvertMode != TextConvertMode.None) {
                            nextTag = applyTagTextConvert(nextTag, config.tagsConvertMode)
                            hasTagWrite = true
                        }
                    }

                    when (config.lyricFileAction) {
                        LyricFileAction.None -> Unit
                        LyricFileAction.SaveAsLrc -> {
                            val lyricForFile = nextTag.lyric.ifBlank { song.tag.lyric }
                            repository.saveLyricToLrcFile(song, lyricForFile, settings, overwrite = config.overwriteLrc)
                            touchedPaths += song.path
                        }

                        LyricFileAction.ImportFromLrc -> {
                            val imported = repository.importLyricFromLrcFile(song, settings)
                            if (!imported.isNullOrBlank()) {
                                nextTag = nextTag.copy(lyric = imported)
                                hasTagWrite = true
                            }
                        }
                    }

                    if (config.pictureSaveAs) {
                        val imageBytes = nextTag.coverArtBytes ?: song.tag.coverArtBytes
                        if (imageBytes != null && imageBytes.isNotEmpty()) {
                            repository.saveCoverAsFile(
                                song,
                                imageBytes,
                                nextTag.coverArtMimeType.ifBlank { song.tag.coverArtMimeType.ifBlank { "image/jpeg" } }
                            )
                            touchedPaths += song.path
                        }
                    }

                    if (config.filenameConvertMode != TextConvertMode.None) {
                        val originalFile = File(song.path)
                        val convertedBase = convertText(originalFile.nameWithoutExtension, config.filenameConvertMode)
                            .replace(Regex("\\s+"), " ")
                            .trim()
                        if (convertedBase.isNotBlank()) {
                            val newFileName = if (originalFile.extension.isBlank()) {
                                convertedBase
                            } else {
                                "$convertedBase.${originalFile.extension}"
                            }
                            if (song.isLocal && repository.resolveDirectFilePublic(song.path) == null) {
                                throw java.io.IOException("No direct file access")
                            }
                            val newPath = repository.renameSongFileByName(
                                context = getApplication(),
                                song = song,
                                newFileName = newFileName,
                                renameLinkedFiles = true
                            )
                            touchedPaths += song.path
                            touchedPaths += newPath
                        }
                    }

                    if (hasTagWrite) {
                        val savedTag = if (song.isLocal) {
                            repository.writeLocalSongTag(song, nextTag, settings)
                        } else {
                            repository.writeSongTag(getApplication(), song, nextTag, settings)
                        }
                        updatesById[song.id] = song.copy(
                            title = savedTag.title,
                            artist = savedTag.artist,
                            album = savedTag.album,
                            tag = savedTag,
                            tagLoaded = true
                        )
                        touchedPaths += song.path
                    }
                }.onSuccess {
                    successCount += 1
                }.onFailure { error ->
                    val permissionError = findWritePermissionError(error)
                    if (permissionError != null && !song.isLocal) {
                        deniedSongIds += permissionError.songIds.ifEmpty { setOf(song.id) }
                    } else {
                        failedCount += 1
                    }
                }
            }

            if (updatesById.isNotEmpty()) {
                val localUpdates = updatesById.values.filter { song -> song.isLocal }
                val mediaUpdates = updatesById.filterValues { song -> !song.isLocal }
                if (mediaUpdates.isNotEmpty()) {
                    val updatedSongs = uiState.value.songs.map { song -> mediaUpdates[song.id] ?: song }
                    updateSongCollections(updatedSongs)
                }
                if (localUpdates.isNotEmpty()) {
                    localUpdates.forEach { song ->
                        updateLocalSong(song)
                    }
                }
                appendTagsHistory(touchedPaths.toList())
            }

            if (touchedPaths.isNotEmpty()) {
                repository.scanSongs(getApplication(), touchedPaths.toList())
                if (selectedSongs.any { song -> !song.isLocal }) {
                    refreshLibrary()
                } else {
                    refreshCurrentFolder()
                }
            } else {
                _uiState.update { state -> state.copy(isLoading = false) }
            }

            if (deniedSongIds.isNotEmpty()) {
                requestWritePermission(
                    action = PendingWriteAction.Correct(deniedSongIds, config),
                    deniedSongIds = deniedSongIds
                )
            }

            val deniedSuffix = if (deniedSongIds.isEmpty()) "" else " (${deniedSongIds.size} need write access)"
            val failedSuffix = if (failedCount == 0) "" else " ($failedCount failed)"
            when {
                successCount > 0 -> showMessage("Corrected $successCount songs$failedSuffix$deniedSuffix")
                deniedSongIds.isNotEmpty() -> showMessage("Need write access to correct ${deniedSongIds.size} songs")
                else -> showMessage("No songs were corrected$failedSuffix")
            }
        }
    }

    private fun collectBatchTargetSongIds(): Set<Long> {
        val state = uiState.value
        if (state.selectedSongIds.isEmpty() && state.selectedAlbumIds.isEmpty() && state.selectedArtistIds.isEmpty()) {
            return emptySet()
        }

        val resolved = linkedSetOf<Long>()
        resolved += state.selectedSongIds

        if (state.selectedAlbumIds.isNotEmpty()) {
            state.songs.forEach { song ->
                if (state.selectedAlbumIds.contains(song.albumId)) {
                    resolved += song.id
                }
            }
        }

        if (state.selectedArtistIds.isNotEmpty()) {
            state.artists
                .asSequence()
                .filter { artist -> state.selectedArtistIds.contains(artist.id) }
                .forEach { artist ->
                    resolved += artist.songIds
                }
        }

        return resolved
    }

    private fun normalizeTagText(value: String): String {
        return value
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun normalizeLyricText(value: String): String {
        if (value.isBlank()) {
            return ""
        }
        return value
            .lines()
            .joinToString("\n") { line -> line.trimEnd() }
            .trim()
    }

    private fun applyLyricCorrectMode(tag: EditableTag, mode: LyricCorrectMode): EditableTag {
        val lyric = tag.lyric
        val nextLyric = when (mode) {
            LyricCorrectMode.None -> lyric
            LyricCorrectMode.Reformat -> lyric.replace(Regex("\\[(\\d{1,2}):(\\d{1,2})(?:\\.(\\d{1,3}))?]")) { match ->
                val minute = match.groupValues[1].toIntOrNull() ?: return@replace match.value
                val second = match.groupValues[2].toIntOrNull() ?: return@replace match.value
                val fractionRaw = match.groupValues.getOrNull(3).orEmpty()
                val fraction = when {
                    fractionRaw.isBlank() -> "00"
                    fractionRaw.length == 1 -> "${fractionRaw}0"
                    else -> fractionRaw.take(2)
                }
                "[%02d:%02d.%s]".format(minute, second, fraction)
            }

            LyricCorrectMode.RemoveTimeTag -> lyric.replace(Regex("\\[(\\d{1,2}):(\\d{2})(?:\\.(\\d{1,3}))?]"), "")
            LyricCorrectMode.DeleteBlankLines -> lyric.lineSequence().filter { line -> line.trim().isNotEmpty() }.joinToString("\n")
            LyricCorrectMode.DeleteHeadTags -> lyric.lineSequence()
                .filterNot { line -> Regex("^\\[(ar|ti|al|by|offset|re|ve):.*]$", RegexOption.IGNORE_CASE).matches(line.trim()) }
                .joinToString("\n")

            LyricCorrectMode.RemoveAll -> ""
        }
        return tag.copy(lyric = nextLyric.trimEnd())
    }

    private fun applyTagTextConvert(tag: EditableTag, mode: TextConvertMode): EditableTag {
        if (mode == TextConvertMode.None) {
            return tag
        }
        return tag.copy(
            title = convertText(tag.title, mode),
            artist = convertText(tag.artist, mode),
            album = convertText(tag.album, mode),
            albumArtist = convertText(tag.albumArtist, mode),
            genre = convertText(tag.genre, mode),
            composer = convertText(tag.composer, mode),
            lyricist = convertText(tag.lyricist, mode),
            comment = convertText(tag.comment, mode),
            lyric = convertText(tag.lyric, mode)
        )
    }

    private fun convertText(input: String, mode: TextConvertMode): String {
        if (input.isBlank() || mode == TextConvertMode.None) {
            return input
        }
        val transliteratorId = when (mode) {
            TextConvertMode.TraditionalToSimplified -> "Traditional-Simplified"
            TextConvertMode.SimplifiedToTraditional -> "Simplified-Traditional"
            TextConvertMode.None -> return input
        }
        return runCatching {
            Transliterator.getInstance(transliteratorId).transliterate(input)
        }.getOrDefault(input)
    }

    private fun buildAutoMatchCandidate(song: SongItem): WebTagCandidate {
        val source = uiState.value.settings.tagSources.firstOrNull().orEmpty().ifBlank { "Web" }
        val accent = 0xFF295A72.toInt()
        return WebTagCandidate(
            source = source,
            title = song.title,
            artist = song.artist,
            album = song.album,
            lyric = "${song.artist} - ${song.title}\nGenerated lyric candidate from $source",
            accentArgb = accent.toLong(),
            imageBytes = createCandidateArtwork(accent),
            imageMimeType = "image/png"
        )
    }

    private fun applyFilenameParsingToSelection(selectedIds: Set<Long>) {
        if (selectedIds.isEmpty()) {
            showMessage("Select songs before parsing file names")
            return
        }

        val pattern = uiState.value.settings.batchFilenamePattern
        runCatching {
            repository.validateFilenamePattern(pattern, forParsing = true)
        }.onFailure { error ->
            showMessage(error.message ?: "Invalid filename format")
            return
        }

        writeSelectionToFiles(
            selectedIds = selectedIds,
            transform = { song -> repository.parseFromFileName(song, pattern) },
            successLabel = "Parsed ${selectedIds.size} file names",
            onPermissionRequired = { deniedIds ->
                requestWritePermission(
                    action = PendingWriteAction.ParseFilename(deniedIds),
                    deniedSongIds = deniedIds
                )
            }
        )
    }

    private fun applyBatchEdit(template: EditableTag, selectedIds: Set<Long>) {
        if (selectedIds.isEmpty()) {
            showMessage("No songs selected for batch edit")
            return
        }

        writeSelectionToFiles(
            selectedIds = selectedIds,
            transform = { song -> template.mergeWithBase(song.tag) },
            successLabel = "Updated ${selectedIds.size} songs",
            onPermissionRequired = { deniedIds ->
                requestWritePermission(
                    action = PendingWriteAction.BatchEdit(deniedIds, template),
                    deniedSongIds = deniedIds
                )
            }
        )
    }

    private fun renameSelectedFiles(renameLinkedFiles: Boolean, selectedIds: Set<Long>) {
        if (selectedIds.isEmpty()) {
            showMessage("Select songs before renaming files")
            return
        }

        val pattern = uiState.value.settings.batchFilenamePattern
        runCatching {
            repository.validateFilenamePattern(pattern, forParsing = false)
        }.onFailure { error ->
            showMessage(error.message ?: "Invalid filename format")
            return
        }

        viewModelScope.launch {
            _uiState.update { state -> state.copy(isLoading = true) }
            val selectedSongs = resolveSongsByIds(selectedIds)

            val touchedPaths = linkedSetOf<String>()
            val deniedSongIds = linkedSetOf<Long>()
            var successCount = 0
            var skippedCount = 0
            var failedCount = 0

            selectedSongs.forEach { song ->
                runCatching {
                    if (song.isLocal && repository.resolveDirectFilePublic(song.path) == null) {
                        throw java.io.IOException("No direct file access")
                    }
                    repository.renameSongFile(
                        context = getApplication(),
                        song = song,
                        pattern = pattern,
                        renameLinkedFiles = renameLinkedFiles
                    )
                }.onSuccess { newPath ->
                    if (newPath == song.path) {
                        skippedCount += 1
                    } else {
                        touchedPaths += song.path
                        touchedPaths += newPath
                        successCount += 1
                    }
                }.onFailure { error ->
                    val permissionError = findWritePermissionError(error)
                    if (permissionError != null && !song.isLocal) {
                        deniedSongIds += permissionError.songIds.ifEmpty { setOf(song.id) }
                    } else {
                        failedCount += 1
                    }
                }
            }

            if (touchedPaths.isNotEmpty()) {
                repository.scanSongs(getApplication(), touchedPaths.toList())
                if (selectedSongs.any { song -> !song.isLocal }) {
                    refreshLibrary()
                } else {
                    refreshCurrentFolder()
                }
            } else {
                _uiState.update { state -> state.copy(isLoading = false) }
            }

            if (deniedSongIds.isNotEmpty()) {
                requestWritePermission(
                    action = PendingWriteAction.RenameFiles(deniedSongIds, renameLinkedFiles),
                    deniedSongIds = deniedSongIds
                )
            }

            val deniedSuffix = if (deniedSongIds.isEmpty()) "" else " (${deniedSongIds.size} need write access)"
            val failedSuffix = if (failedCount == 0) "" else " ($failedCount failed)"
            val skippedSuffix = if (skippedCount == 0) "" else " ($skippedCount skipped)"
            when {
                successCount > 0 -> showMessage("Renamed $successCount files$skippedSuffix$failedSuffix$deniedSuffix")
                skippedCount > 0 -> showMessage("Renamed 0 files$skippedSuffix$failedSuffix$deniedSuffix")
                deniedSongIds.isNotEmpty() -> showMessage("Need write access to rename ${deniedSongIds.size} files")
                else -> showMessage("No files were renamed$failedSuffix")
            }
        }
    }

    fun updateBatchFilenamePattern(pattern: String) {
        val trimmed = pattern.trim()
        runCatching {
            repository.validateFilenamePattern(trimmed, forParsing = false)
        }.onFailure { error ->
            showMessage(error.message ?: "Invalid filename format")
            return
        }

        updateSettings { settings ->
            settings.copy(batchFilenamePattern = trimmed)
        }
        showMessage("Filename format updated")
    }

    fun updateSongTag(songId: Long, editedTag: EditableTag) {
        val currentSong = songById(songId)
        if (currentSong == null) {
            showMessage("Song not found for update")
            return
        }

        viewModelScope.launch {
            _uiState.update { state -> state.copy(isLoading = true) }
            val currentSettings = uiState.value.settings
            runCatching {
                val savedTag = if (currentSong.isLocal) {
                    repository.writeLocalSongTag(currentSong, editedTag, currentSettings)
                } else {
                    repository.writeSongTag(getApplication(), currentSong, editedTag, currentSettings)
                }
                val updatedSong = currentSong.copy(
                    title = savedTag.title,
                    artist = savedTag.artist,
                    album = savedTag.album,
                    tag = savedTag,
                    tagLoaded = true
                )
                if (updatedSong.isLocal) {
                    updateLocalSong(updatedSong)
                } else {
                    updateSongCollections(replaceSong(updatedSong))
                }
                repository.scanSongs(getApplication(), listOf(updatedSong.path))
                appendTagsHistory(listOf(updatedSong.path))
            }.onSuccess {
                showMessage(getApplication<Application>().getString(R.string.message_changed))
            }.onFailure { error ->
                val permissionError = findWritePermissionError(error)
                if (permissionError != null && !currentSong.isLocal) {
                    requestWritePermission(
                        action = PendingWriteAction.UpdateSong(songId, editedTag),
                        deniedSongIds = permissionError.songIds.ifEmpty { setOf(songId) }
                    )
                    showMessage("Write access required for this song")
                } else {
                    showMessage("Failed to write song tags: ${error.message ?: "Unknown error"}")
                }
            }
            _uiState.update { state -> state.copy(isLoading = false) }
        }
    }

    fun saveSongCoverAsFile(songId: Long, preferredCoverBytes: ByteArray?, preferredMimeType: String) {
        val song = songById(songId)
        if (song == null) {
            showMessage("Song not found")
            return
        }

        viewModelScope.launch {
            _uiState.update { state -> state.copy(isLoading = true) }
            runCatching {
                val coverBytes = preferredCoverBytes?.takeIf { bytes -> bytes.isNotEmpty() }
                    ?: withContext(Dispatchers.IO) { repository.readCoverArtOnly(song.path) }
                if (coverBytes == null || coverBytes.isEmpty()) {
                    throw IllegalStateException("No cover art available to save")
                }

                val mimeType = preferredMimeType
                    .ifBlank { song.tag.coverArtMimeType }
                    .ifBlank { "image/jpeg" }

                val savedPath = repository.saveCoverAsFile(song, coverBytes, mimeType)
                repository.scanSongs(getApplication(), listOf(savedPath))
                savedPath
            }.onSuccess { savedPath ->
                showMessage("Cover saved: $savedPath")
            }.onFailure { error ->
                val permissionError = findWritePermissionError(error)
                if (permissionError != null && !song.isLocal) {
                    showMessage("Write access required to save cover")
                } else {
                    showMessage("Failed to save cover: ${error.message ?: "Unknown error"}")
                }
            }
            _uiState.update { state -> state.copy(isLoading = false) }
        }
    }

    fun createWritePermissionIntentSender(songIds: Set<Long>): IntentSender? {
        if (songIds.isEmpty()) {
            return null
        }
        return runCatching {
            repository.createWriteRequestIntentSender(getApplication(), songIds)
        }.getOrNull()
    }

    fun renameSingleSongFile(songId: Long, newFileName: String) {
        val song = songById(songId)
        if (song == null) {
            showMessage("Song not found")
            return
        }
        viewModelScope.launch {
            _uiState.update { state -> state.copy(isLoading = true) }
            runCatching {
                if (song.isLocal) {
                    if (repository.resolveDirectFilePublic(song.path) == null) {
                        throw java.io.IOException("No direct file access")
                    }
                }
                repository.renameSongFileByName(
                    context = getApplication(),
                    song = song,
                    newFileName = newFileName,
                    renameLinkedFiles = true
                )
            }.onSuccess { newPath ->
                if (newPath == song.path) {
                    showMessage("Renamed 0 files (1 skipped)")
                } else {
                    repository.scanSongs(getApplication(), listOf(song.path, newPath))
                    if (song.isLocal) {
                        refreshCurrentFolder()
                    } else {
                        refreshLibrary()
                    }
                    showMessage("Renamed 1 file (0 skipped)")
                }
            }.onFailure { error ->
                val permissionError = findWritePermissionError(error)
                if (permissionError != null && !song.isLocal) {
                    showMessage("Write access required")
                } else {
                    showMessage("Rename failed: ${error.message ?: "Unknown error"}")
                }
            }
            _uiState.update { state -> state.copy(isLoading = false) }
        }
    }

    private enum class MoveOutcome {
        Moved,
        Skipped
    }

    private fun moveSongFileToFolder(
        song: SongItem,
        targetDir: File,
        touchedPaths: MutableSet<String>
    ): MoveOutcome {
        val sourceFile = repository.resolveDirectFilePublic(song.path) ?: File(song.path)
        if (!sourceFile.exists()) {
            throw java.io.IOException("File not found")
        }
        val sourceParent = sourceFile.parentFile?.absolutePath.orEmpty()
        val targetParent = targetDir.absolutePath
        if (sourceParent == targetParent) {
            return MoveOutcome.Skipped
        }
        if (!targetDir.exists() || !targetDir.isDirectory) {
            throw java.io.IOException("Target folder not found")
        }
        val targetFile = File(targetDir, sourceFile.name)
        if (targetFile.exists()) {
            throw java.io.IOException("Target file already exists: ${targetFile.name}")
        }
        if (!sourceFile.renameTo(targetFile)) {
            throw java.io.IOException("Unable to move ${sourceFile.name}")
        }
        moveRelatedAssets(sourceFile, targetFile)
        touchedPaths += sourceFile.absolutePath
        touchedPaths += targetFile.absolutePath
        return MoveOutcome.Moved
    }

    private fun moveRelatedAssets(sourceFile: File, targetFile: File) {
        val sourceParent = sourceFile.parentFile ?: return
        val targetParent = targetFile.parentFile ?: return
        if (sourceParent.absolutePath == targetParent.absolutePath) {
            return
        }
        val sourceBase = sourceFile.nameWithoutExtension
        val targetBase = targetFile.nameWithoutExtension
        val supportedExtensions = setOf("lrc", "jpg", "jpeg", "png", "webp")
        sourceParent.listFiles().orEmpty().forEach { sibling ->
            if (!sibling.isFile) {
                return@forEach
            }
            if (!sibling.nameWithoutExtension.equals(sourceBase, ignoreCase = true)) {
                return@forEach
            }
            val extension = sibling.extension.lowercase(java.util.Locale.getDefault())
            if (!supportedExtensions.contains(extension)) {
                return@forEach
            }
            val target = File(targetParent, "$targetBase.$extension")
            if (target.exists()) {
                return@forEach
            }
            runCatching { sibling.renameTo(target) }
        }
    }

    private fun deleteSongFileInternal(song: SongItem, touchedPaths: MutableSet<String>): Int {
        val context: android.content.Context = getApplication()
        val songFile = File(song.path)
        val directFile = repository.resolveDirectFilePublic(song.path)
        val fileToDelete = directFile ?: songFile

        val lrcFile = findAssociatedLrcFile(fileToDelete)
        var relatedDeletedCount = 0
        if (lrcFile != null && lrcFile.exists()) {
            if (lrcFile.delete()) {
                relatedDeletedCount += 1
            }
        }

        if (fileToDelete.exists()) {
            if (!fileToDelete.delete()) {
                throw java.io.IOException("Unable to delete file")
            }
        }

        if (!song.isLocal) {
            val mediaUri = android.content.ContentUris.withAppendedId(
                android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, song.id
            )
            context.contentResolver.delete(mediaUri, null, null)
        }
        touchedPaths += song.path
        return relatedDeletedCount
    }

    private fun findAssociatedLrcFile(audioFile: File): File? {
        val parent = audioFile.parentFile ?: return null
        val baseName = audioFile.nameWithoutExtension
        val lrcFile = File(parent, "$baseName.lrc")
        return if (lrcFile.exists()) lrcFile else null
    }

    fun onWritePermissionUnavailable() {
        clearPendingWritePermission()
        showMessage("Unable to request write access for selected files")
    }

    fun onWritePermissionResult(granted: Boolean) {
        val action = pendingWriteAction
        clearPendingWritePermission()

        if (!granted) {
            showMessage("Write access denied")
            return
        }

        when (action) {
            is PendingWriteAction.UpdateSong -> updateSongTag(action.songId, action.editedTag)
            is PendingWriteAction.ParseFilename -> {
                if (action.songIds.isNotEmpty()) {
                    applyFilenameParsingToSelection(action.songIds)
                }
            }

            is PendingWriteAction.BatchEdit -> {
                if (action.songIds.isNotEmpty()) {
                    applyBatchEdit(action.template, action.songIds)
                }
            }

            is PendingWriteAction.RenameFiles -> {
                if (action.songIds.isNotEmpty()) {
                    renameSelectedFiles(action.renameLinkedFiles, action.songIds)
                }
            }

            is PendingWriteAction.Correct -> {
                if (action.songIds.isNotEmpty()) {
                    applyBatchCorrect(action.config, action.songIds)
                }
            }

            is PendingWriteAction.AutoMatch -> {
                if (action.songIds.isNotEmpty()) {
                    applyBatchAutoMatch(action.config, action.songIds)
                }
            }

            null -> Unit
        }
    }

    private fun requestWritePermission(action: PendingWriteAction, deniedSongIds: Set<Long>) {
        pendingWriteAction = action
        _uiState.update { state ->
            state.copy(pendingWritePermissionSongIds = deniedSongIds)
        }
    }

    private fun clearPendingWritePermission() {
        pendingWriteAction = null
        _uiState.update { state ->
            state.copy(pendingWritePermissionSongIds = emptySet())
        }
    }

    private fun findWritePermissionError(error: Throwable): WritePermissionRequiredException? {
        var current: Throwable? = error
        while (current != null) {
            if (current is WritePermissionRequiredException) {
                return current
            }
            current = current.cause
        }
        return null
    }

    fun startWebSearchForSong(songId: Long, target: WebSearchTarget) {
        val song = songById(songId)
        if (song == null) {
            showMessage("Song not available for web search")
            return
        }

        val settings = uiState.value.settings
        _uiState.update { state ->
            state.copy(
                isLoading = true,
                webSearchSongId = songId,
                webSearchTarget = target,
                webCandidates = emptyList()
            )
        }

        viewModelScope.launch {
            val candidates = runCatching {
                webSearchRepository.searchCandidates(song, target, settings)
            }.getOrElse { error ->
                showMessage("Web search failed: ${error.message ?: "Unknown error"}")
                emptyList()
            }

            _uiState.update { state ->
                state.copy(
                    isLoading = false,
                    webCandidates = candidates
                )
            }

            if (candidates.isEmpty()) {
                showMessage("No web candidates found")
            }
        }
    }

    fun applyWebCandidate(candidate: WebTagCandidate) {
        val songId = uiState.value.webSearchSongId ?: return
        val target = uiState.value.webSearchTarget

        val song = songById(songId)
        if (song == null) {
            clearWebSearch()
            showMessage("Selected song is no longer available")
            return
        }

        when (target) {
            WebSearchTarget.Tags -> {
                val config = uiState.value.batchAutoMatchConfig
                var nextTag = song.tag
                var hasChanges = false
                if (config.downloadTitle) {
                    nextTag = nextTag.copy(title = normalizeTagText(candidate.title))
                    hasChanges = true
                }
                if (config.downloadArtist) {
                    nextTag = nextTag.copy(artist = normalizeTagText(candidate.artist))
                    hasChanges = true
                }
                if (config.downloadAlbum) {
                    nextTag = nextTag.copy(album = normalizeTagText(candidate.album))
                    hasChanges = true
                }
                if (!hasChanges) {
                    showMessage("Select tag fields before applying")
                    return
                }
                updateSongTag(songId, nextTag)
            }

            WebSearchTarget.Lyrics -> {
                val settings = uiState.value.settings
                val mergedLyric = mergeLyricCandidate(
                    currentLyric = song.tag.lyric,
                    candidateLyric = candidate.lyric,
                    settings = settings
                )
                val nextTag = song.tag.copy(lyric = mergedLyric)
                updateSongTag(songId, nextTag)
            }

            WebSearchTarget.Picture -> {
                val imageBytes = candidate.imageBytes
                if (imageBytes == null || imageBytes.isEmpty()) {
                    showMessage("Selected picture candidate has no image data")
                } else {
                    val nextTag = song.tag.copy(
                        coverArtAction = CoverArtAction.Replace,
                        coverArtBytes = imageBytes,
                        coverArtMimeType = candidate.imageMimeType ?: "image/png"
                    )
                    updateSongTag(songId, nextTag)
                }
            }
        }

        clearWebSearch()
    }

    fun clearWebSearch() {
        _uiState.update { state ->
            state.copy(
                isLoading = false,
                webSearchSongId = null,
                webCandidates = emptyList()
            )
        }
    }

    suspend fun ensureLocalSongAvailable(path: String): Long? {
        if (path.isBlank() || !repository.isSupportedAudioPath(path)) {
            Log.d("LocalTag", "Ensure local skipped (unsupported path): $path")
            return null
        }
        val file = File(path)
        if (!file.exists() || !file.isFile) {
            Log.d("LocalTag", "Ensure local skipped (missing file): $path")
            return null
        }
        val seedSong = buildLocalSongFromPath(path, file.lastModified()) ?: return null
        Log.d("LocalTag", "Ensure local start: ${seedSong.path}")
        val enriched = runCatching {
            repository.readLocalSongTag(path, seedSong.title, seedSong.artist, seedSong.album)
        }.getOrNull()
        val durationMs = runCatching { repository.readLocalDurationMs(path) }.getOrNull() ?: seedSong.durationMs
        val resolvedSong = if (enriched == null) {
            seedSong.copy(durationMs = durationMs)
        } else {
            seedSong.copy(
                title = enriched.title,
                artist = enriched.artist,
                album = enriched.album,
                tag = enriched,
                tagLoaded = true,
                durationMs = durationMs
            )
        }
        Log.d(
            "LocalTag",
            "Ensure local done: ${resolvedSong.path} loaded=${resolvedSong.tagLoaded} duration=${resolvedSong.durationMs}"
        )
        localSongsById[resolvedSong.id] = resolvedSong
        _uiState.update { state ->
            if (state.folderSongs.any { song -> song.id == resolvedSong.id }) {
                state.copy(
                    folderSongs = state.folderSongs.map { song ->
                        if (song.id == resolvedSong.id) resolvedSong else song
                    }
                )
            } else {
                state
            }
        }
        return resolvedSong.id
    }

    fun songById(songId: Long): SongItem? {
        return localSongsById[songId] ?: uiState.value.songs.firstOrNull { song -> song.id == songId }
    }

    fun canNavigateBackInHome(): Boolean {
        return homeBackStack.isNotEmpty()
    }

    fun navigateBackInHome(): Boolean {
        val previous = homeBackStack.removeLastOrNull() ?: return false
        val (tab, query) = previous
        _uiState.update { state ->
            state.copy(
                activeTab = tab,
                searchQuery = query
            )
        }
        prefs.edit().putString(KEY_ACTIVE_TAB, tab.name).apply()
        return true
    }

    fun loadSongTag(songId: Long) {
        viewModelScope.launch {
            readAndCacheSongTag(songId, showError = true)
        }
    }

    fun isSongTagReady(songId: Long): Boolean {
        val song = songById(songId) ?: return false
        return !shouldLoadSongTagFromFile(song)
    }

    suspend fun prepareSongDetailSeed(songId: Long): SongItem? {
        ensureSongTagReady(songId)
        val song = songById(songId) ?: return null
        val coverBytes = song.tag.coverArtBytes
        if (coverBytes != null && coverBytes.isNotEmpty()) {
            preloadCoverBitmap(bytes = coverBytes, maxDimension = 1024)
        } else if (song.isLocal) {
            preloadFileCoverBitmap(song.path, maxDim = 640)
        }
        return song
    }

    fun seedSongForDetail(song: SongItem) {
        localSongsById[song.id] = song
    }

    suspend fun ensureSongTagReady(songId: Long) {
        readAndCacheSongTag(songId, showError = true)
    }

    fun preloadSongTags(songIds: Collection<Long>) {
        if (songIds.isEmpty()) {
            return
        }

        val allSongs = uiState.value.songs + uiState.value.folderSongs + localSongsById.values
        val songsById = allSongs.associateBy { song -> song.id }
        var localFound = 0
        var localAlreadyLoaded = 0
        var localInProgress = 0
        var localQueued = 0
        val songsToPreload = buildList {
            songIds.distinct().forEach { id ->
                val song = songsById[id] ?: return@forEach
                if (song.isLocal) {
                    localFound += 1
                }
                if (!shouldLoadSongTagFromFile(song)) {
                    if (song.isLocal) {
                        Log.d("LocalTag", "Skip preload (already loaded): ${song.path.ifBlank { "<blank>" }}")
                        localAlreadyLoaded += 1
                    }
                    return@forEach
                }
                val acquired = synchronized(preloadingSongIds) {
                    if (preloadingSongIds.contains(id)) {
                        false
                    } else {
                        preloadingSongIds += id
                        true
                    }
                }
                if (acquired) {
                    if (song.isLocal) {
                        Log.d("LocalTag", "Queue preload: ${song.path.ifBlank { "<blank>" }}")
                        localQueued += 1
                    }
                    add(song)
                } else if (song.isLocal) {
                    Log.d("LocalTag", "Skip preload (in progress): ${song.path.ifBlank { "<blank>" }}")
                    localInProgress += 1
                }
            }
        }

        Log.d(
            "LocalTag",
            "Preload summary ids=${songIds.size} localFound=$localFound queued=$localQueued loaded=$localAlreadyLoaded inProgress=$localInProgress"
        )

        if (songsToPreload.isEmpty()) {
            return
        }

        viewModelScope.launch {
            val updates = mutableMapOf<Long, SongItem>()
            var requiresCollectionRebuild = false
            songsToPreload.forEach { song ->
                runCatching {
                    if (song.isLocal) {
                        repository.readLocalSongTag(song.path, song.title, song.artist, song.album)
                    } else {
                        repository.readSongTag(getApplication(), song)
                    }
                }.onSuccess { tag ->
                    if (song.isLocal) {
                        Log.d("LocalTag", "Preload success: ${song.path}")
                    }
                    if (
                        song.title != tag.title ||
                        song.artist != tag.artist ||
                        song.album != tag.album
                    ) {
                        if (!song.isLocal) {
                            requiresCollectionRebuild = true
                        }
                    }
                    val durationMs = if (song.isLocal && song.durationMs <= 0L) {
                        runCatching { repository.readLocalDurationMs(song.path) }.getOrNull() ?: song.durationMs
                    } else {
                        song.durationMs
                    }
                    updates[song.id] = song.copy(
                        title = tag.title,
                        artist = tag.artist,
                        album = tag.album,
                        tag = tag,
                        tagLoaded = true,
                        durationMs = durationMs
                    )
                    if (song.isLocal) {
                        if (tag.coverArtBytes != null && tag.coverArtBytes.isNotEmpty()) {
                            preloadCoverBitmap(
                                bytes = tag.coverArtBytes,
                                cacheKeyHint = song.path,
                                maxDimension = 128
                            )
                        } else {
                            preloadFileCoverBitmap(song.path, maxDim = 128)
                        }
                    }
                }.onFailure {
                    if (song.isLocal) {
                        Log.w("LocalTag", "Preload failed: ${song.path}", it)
                        val durationMs = if (song.durationMs <= 0L) {
                            runCatching { repository.readLocalDurationMs(song.path) }.getOrNull() ?: song.durationMs
                        } else {
                            song.durationMs
                        }
                        updateLocalSong(
                            song.copy(tagLoaded = true, durationMs = durationMs),
                            persistCache = false
                        )
                    }
                }
                synchronized(preloadingSongIds) {
                    preloadingSongIds.remove(song.id)
                }
            }

            if (updates.isNotEmpty()) {
                val localUpdates = updates.values.filter { song -> song.isLocal }
                val mediaUpdates = updates.filterValues { song -> !song.isLocal }
                if (mediaUpdates.isNotEmpty()) {
                    val latestSongs = uiState.value.songs.map { song ->
                        mediaUpdates[song.id] ?: song
                    }
                    if (requiresCollectionRebuild) {
                        updateSongCollections(latestSongs)
                    } else {
                        _uiState.update { state -> state.copy(songs = latestSongs) }
                    }
                }
                if (localUpdates.isNotEmpty()) {
                    localUpdates.forEach { song ->
                        updateLocalSong(song)
                    }
                }
            }
        }
    }

    fun preloadSongCovers(songIds: Collection<Long>) {
        if (songIds.isEmpty()) {
            return
        }
        viewModelScope.launch {
            val allSongs = uiState.value.songs + uiState.value.folderSongs + localSongsById.values
            val songsById = allSongs.associateBy { song -> song.id }
            songIds.distinct().forEach { id ->
                val song = songsById[id] ?: return@forEach
                if (!song.isLocal) {
                    return@forEach
                }
                if (song.tag.coverArtBytes != null && song.tag.coverArtBytes.isNotEmpty()) {
                    preloadCoverBitmap(
                        bytes = song.tag.coverArtBytes,
                        cacheKeyHint = song.path,
                        maxDimension = 128
                    )
                } else {
                    preloadFileCoverBitmap(song.path, maxDim = 128)
                }
            }
        }
    }

    fun preloadFolderCovers(folderSongs: List<SongItem>) {
        if (folderSongs.isEmpty()) {
            return
        }
        folderCoverPreloadJob?.cancel()
        folderCoverPreloadJob = viewModelScope.launch {
            _uiState.update { state -> state.copy(isFolderCoverPreloading = true) }
            val songs = folderSongs.filter { song -> song.isLocal }
            songs.forEach { song ->
                if (song.tag.coverArtBytes != null && song.tag.coverArtBytes.isNotEmpty()) {
                    preloadCoverBitmap(
                        bytes = song.tag.coverArtBytes,
                        cacheKeyHint = song.path,
                        maxDimension = 128
                    )
                } else {
                    preloadFileCoverBitmap(song.path, maxDim = 128)
                }
            }
            _uiState.update { state -> state.copy(isFolderCoverPreloading = false) }
        }
    }

    fun openAlbumSongs(albumId: Long) {
        val album = uiState.value.albums.firstOrNull { item -> item.id == albumId } ?: return
        homeBackStack.addLast(uiState.value.activeTab to uiState.value.searchQuery)
        _uiState.update { state ->
            state.copy(
                activeTab = HomeTab.Song,
                searchQuery = album.name
            )
        }
        prefs.edit().putString(KEY_ACTIVE_TAB, HomeTab.Song.name).apply()
        showMessage("Showing songs for album: ${album.name}")
    }

    fun openArtistSongs(artistId: Long) {
        val artist = uiState.value.artists.firstOrNull { item -> item.id == artistId } ?: return
        homeBackStack.addLast(uiState.value.activeTab to uiState.value.searchQuery)
        _uiState.update { state ->
            state.copy(
                activeTab = HomeTab.Song,
                searchQuery = artist.name
            )
        }
        prefs.edit().putString(KEY_ACTIVE_TAB, HomeTab.Song.name).apply()
        showMessage("Showing songs for artist: ${artist.name}")
    }

    fun updateSettings(transform: (SettingsState) -> SettingsState) {
        _uiState.update { state ->
            val nextSettings = normalizeSourceSettings(transform(state.settings))
            persistSettings(nextSettings)
            state.copy(settings = nextSettings)
        }
    }

    fun updateTabEnabled(tab: HomeTab, enabled: Boolean) {
        updateSettings { settings ->
            val tabs = if (enabled) settings.enabledTabs + tab else settings.enabledTabs - tab
            settings.copy(enabledTabs = tabs)
        }

        val visibleTabs = uiState.value.visibleTabs
        if (visibleTabs.isEmpty()) return
        if (!visibleTabs.contains(uiState.value.activeTab)) {
            _uiState.update { state -> state.copy(activeTab = visibleTabs.first()) }
            prefs.edit().putString(KEY_ACTIVE_TAB, uiState.value.activeTab.name).apply()
        }
    }

    fun consumeSnackbar() {
        _uiState.update { state -> state.copy(snackbarMessage = null) }
    }

    fun showMessage(message: String) {
        _uiState.update { state -> state.copy(snackbarMessage = message) }
    }

    fun clearAllTagsHistory() {
        prefs.edit().remove(KEY_TAGS_HISTORY).apply()
        showMessage("Cleared all tags history")
    }

    private suspend fun readAndCacheSongTag(songId: Long, showError: Boolean) {
        val song = songById(songId) ?: return
        if (!shouldLoadSongTagFromFile(song)) {
            if (song.isLocal) {
                Log.d("LocalTag", "Skip read (already loaded): ${song.path}")
            }
            return
        }

        runCatching {
            if (song.isLocal) {
                Log.d("LocalTag", "Read start: ${song.path}")
                repository.readLocalSongTag(song.path, song.title, song.artist, song.album)
            } else {
                repository.readSongTag(getApplication(), song)
            }
        }.onSuccess { tag ->
            if (song.isLocal) {
                Log.d("LocalTag", "Read success: ${song.path}")
            }
            val durationMs = if (song.isLocal && song.durationMs <= 0L) {
                runCatching { repository.readLocalDurationMs(song.path) }.getOrNull() ?: song.durationMs
            } else {
                song.durationMs
            }
            val updatedSong = song.copy(
                title = tag.title,
                artist = tag.artist,
                album = tag.album,
                tag = tag,
                tagLoaded = true,
                durationMs = durationMs
            )
            if (song.isLocal) {
                if (tag.coverArtBytes != null && tag.coverArtBytes.isNotEmpty()) {
                    preloadCoverBitmap(
                        bytes = tag.coverArtBytes,
                        cacheKeyHint = song.path,
                        maxDimension = 128
                    )
                } else {
                    preloadFileCoverBitmap(song.path, maxDim = 128)
                }
                updateLocalSong(updatedSong)
            } else {
                updateSongCollections(replaceSong(updatedSong))
            }
        }.onFailure {
            if (showError) {
                showMessage("Unable to read tags from file")
            }
            if (song.isLocal) {
                Log.w("LocalTag", "Read failed: ${song.path}", it)
                val durationMs = if (song.durationMs <= 0L) {
                    runCatching { repository.readLocalDurationMs(song.path) }.getOrNull() ?: song.durationMs
                } else {
                    song.durationMs
                }
                updateLocalSong(
                    song.copy(tagLoaded = true, durationMs = durationMs),
                    persistCache = false
                )
            }
        }
    }

    private fun shouldLoadSongTagFromFile(song: SongItem): Boolean {
        if (song.isLocal) {
            return !song.tagLoaded
        }
        val tag = song.tag
        return tag.coverArtBytes == null &&
            tag.albumArtist.isBlank() &&
            tag.year.isBlank() &&
            tag.track.isBlank() &&
            tag.disc.isBlank() &&
            tag.genre.isBlank() &&
            tag.composer.isBlank() &&
            tag.lyricist.isBlank() &&
            tag.comment.isBlank() &&
            tag.lyric.isBlank()
    }

    private data class LocalTagCacheEntry(
        val path: String,
        val modifiedSec: Long,
        val durationMs: Long,
        val loaded: Boolean,
        val title: String,
        val artist: String,
        val album: String,
        val albumArtist: String,
        val year: String,
        val track: String,
        val disc: String,
        val genre: String,
        val composer: String,
        val lyricist: String,
        val comment: String,
        val lyric: String
    )

    private fun loadLocalTagCache() {
        localTagCache.clear()
        val encoded = prefs.getString(KEY_LOCAL_TAG_CACHE, null).orEmpty()
        if (encoded.isBlank()) {
            return
        }
        val entries = encoded.split("\u001F")
        entries.forEach { entry ->
            val parts = entry.split("\u001E")
            if (parts.size < 14) {
                return@forEach
            }
            val path = decodeField(parts[0])
            val modifiedSec = parts[1].toLongOrNull() ?: return@forEach
            val durationMs = parts.getOrNull(2)?.toLongOrNull() ?: 0L
            val loaded = parts.getOrNull(3)?.toBooleanStrictOrNull() ?: false
            val shift = if (parts.size >= 16) 2 else 1
            val cacheEntry = LocalTagCacheEntry(
                path = path,
                modifiedSec = modifiedSec,
                durationMs = durationMs,
                loaded = loaded,
                title = decodeField(parts[2 + shift]),
                artist = decodeField(parts[3 + shift]),
                album = decodeField(parts[4 + shift]),
                albumArtist = decodeField(parts[5 + shift]),
                year = decodeField(parts[6 + shift]),
                track = decodeField(parts[7 + shift]),
                disc = decodeField(parts[8 + shift]),
                genre = decodeField(parts[9 + shift]),
                composer = decodeField(parts[10 + shift]),
                lyricist = decodeField(parts[11 + shift]),
                comment = decodeField(parts[12 + shift]),
                lyric = decodeField(parts[13 + shift])
            )
            if (path.isNotBlank()) {
                localTagCache[path] = cacheEntry
            }
        }
    }

    private fun persistLocalTagCache() {
        if (localTagCache.isEmpty()) {
            prefs.edit().remove(KEY_LOCAL_TAG_CACHE).apply()
            return
        }
        val encoded = localTagCache.values.joinToString("\u001F") { entry ->
            listOf(
                encodeField(entry.path),
                entry.modifiedSec.toString(),
                entry.durationMs.toString(),
                entry.loaded.toString(),
                encodeField(entry.title),
                encodeField(entry.artist),
                encodeField(entry.album),
                encodeField(entry.albumArtist),
                encodeField(entry.year),
                encodeField(entry.track),
                encodeField(entry.disc),
                encodeField(entry.genre),
                encodeField(entry.composer),
                encodeField(entry.lyricist),
                encodeField(entry.comment),
                encodeField(entry.lyric)
            ).joinToString("\u001E")
        }
        prefs.edit().putString(KEY_LOCAL_TAG_CACHE, encoded).apply()
    }

    private fun encodeField(value: String): String {
        return Base64.encodeToString(value.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
    }

    private fun decodeField(value: String): String {
        return runCatching {
            String(Base64.decode(value, Base64.DEFAULT), Charsets.UTF_8)
        }.getOrDefault("")
    }

    private fun updateLocalTagCache(song: SongItem) {
        val path = song.path
        if (path.isBlank()) {
            return
        }
        val entry = LocalTagCacheEntry(
            path = path,
            modifiedSec = song.modifiedSec,
            durationMs = song.durationMs,
            loaded = true,
            title = song.title,
            artist = song.artist,
            album = song.album,
            albumArtist = song.tag.albumArtist,
            year = song.tag.year,
            track = song.tag.track,
            disc = song.tag.disc,
            genre = song.tag.genre,
            composer = song.tag.composer,
            lyricist = song.tag.lyricist,
            comment = song.tag.comment,
            lyric = song.tag.lyric
        )
        localTagCache.remove(path)
        localTagCache[path] = entry
        while (localTagCache.size > LOCAL_TAG_CACHE_LIMIT) {
            val oldestKey = localTagCache.keys.firstOrNull() ?: break
            localTagCache.remove(oldestKey)
        }
        persistLocalTagCache()
    }

    fun clearLocalTagCache() {
        localTagCache.clear()
        prefs.edit().remove(KEY_LOCAL_TAG_CACHE).apply()
        if (localSongsById.isEmpty() && uiState.value.folderSongs.isEmpty()) {
            showMessage("Local tag cache cleared")
            return
        }
        val refreshedSongs = (localSongsById.values + uiState.value.folderSongs)
            .asSequence()
            .filter { song -> song.isLocal }
            .associateBy { song -> song.id }
            .values
            .map { song ->
                val file = File(song.path)
                val fileName = file.nameWithoutExtension.ifBlank { file.name }
                song.copy(
                    title = fileName.ifBlank { song.title },
                    artist = "Unknown artist",
                    album = "Unknown album",
                    tag = EditableTag(title = fileName, artist = "Unknown artist", album = "Unknown album"),
                    durationMs = 0L,
                    tagLoaded = false
                )
            }
            .toList()
        refreshedSongs.forEach { song ->
            localSongsById[song.id] = song
        }
        _uiState.update { state ->
            state.copy(
                folderSongs = state.folderSongs.map { song ->
                    if (!song.isLocal) song else localSongsById[song.id] ?: song
                }
            )
        }
        showMessage("Local tag cache cleared")
    }

    private fun localSongIdForPath(path: String): Long {
        val hash = path.hashCode().toLong()
        return if (hash >= 0L) -hash - 1L else hash
    }

    private fun buildLocalSongFromPath(path: String, modifiedMs: Long): SongItem? {
        val file = File(path)
        val name = file.name
        if (name.isBlank()) {
            if (path.isBlank()) {
                Log.d("LocalTag", "Skip build local (blank path)")
            } else {
                Log.d("LocalTag", "Skip build local (blank name): $path")
            }
            return null
        }
        val modifiedSec = (modifiedMs / 1000L).coerceAtLeast(0L)
        val cached = localTagCache[path]
        val cacheValid = cached != null && cached.modifiedSec == modifiedSec
        val title = file.nameWithoutExtension.ifBlank { name }
        val id = localSongIdForPath(path)
        val existing = localSongsById[id]
        val baseSong = existing ?: SongItem(
            id = id,
            title = if (cacheValid) cached?.title.orEmpty().ifBlank { title } else title,
            artist = if (cacheValid) cached?.artist.orEmpty().ifBlank { "Unknown artist" } else "Unknown artist",
            album = if (cacheValid) cached?.album.orEmpty().ifBlank { "Unknown album" } else "Unknown album",
            path = path,
            albumId = 0L,
            artistId = 0L,
            durationMs = if (cacheValid) cached?.durationMs ?: 0L else 0L,
            modifiedSec = modifiedSec,
            mimeType = null,
            tag = if (cacheValid) {
                EditableTag(
                    title = cached.title,
                    artist = cached.artist,
                    album = cached.album,
                    albumArtist = cached.albumArtist,
                    year = cached.year,
                    track = cached.track,
                    disc = cached.disc,
                    genre = cached.genre,
                    composer = cached.composer,
                    lyricist = cached.lyricist,
                    comment = cached.comment,
                    lyric = cached.lyric
                )
            } else {
                EditableTag(title = title, artist = "Unknown artist", album = "Unknown album")
            },
            isLocal = true
        )
        if (cacheValid && cached != null) {
            Log.d(
                "LocalTag",
                "Build local from cache: ${baseSong.path} loaded=${cached.loaded}"
            )
        }
        val loadedFromCache = cacheValid && cached?.loaded == true
        val updated = baseSong.copy(
            path = path,
            modifiedSec = modifiedSec,
            title = baseSong.title.ifBlank { title },
            artist = baseSong.artist.ifBlank { "Unknown artist" },
            album = baseSong.album.ifBlank { "Unknown album" },
            isLocal = true,
            tagLoaded = loadedFromCache
        )
        if (!loadedFromCache) {
            Log.d(
                "LocalTag",
                "Build local needs load: ${updated.path} cacheValid=$cacheValid"
            )
        }
        localSongsById[id] = updated
        return updated
    }

    private fun buildFolderSongs(folderItems: List<FileItem>): List<SongItem> {
        val blankPaths = folderItems.count { item -> !item.isDirectory && item.path.isBlank() }
        val result = folderItems
            .asSequence()
            .filterNot { item -> item.isDirectory }
            .filter { item -> item.path.isNotBlank() }
            .mapNotNull { item -> buildLocalSongFromPath(item.path, item.modifiedMs) }
            .toList()
        Log.d(
            "LocalTag",
            "Build folder songs: items=${folderItems.size} localSongs=${result.size} blankPaths=$blankPaths"
        )
        return result
    }

    private fun updateLocalSong(updatedSong: SongItem, persistCache: Boolean = true) {
        val adjustedSong = if (updatedSong.isLocal) {
            val modifiedSec = (File(updatedSong.path).lastModified() / 1000L).coerceAtLeast(0L)
            updatedSong.copy(modifiedSec = modifiedSec)
        } else {
            updatedSong
        }
        localSongsById[adjustedSong.id] = adjustedSong
        _uiState.update { state ->
            state.copy(
                folderSongs = state.folderSongs.map { song ->
                    if (song.id == adjustedSong.id) adjustedSong else song
                }
            )
        }
        if (persistCache && adjustedSong.isLocal && adjustedSong.tagLoaded) {
            updateLocalTagCache(adjustedSong)
        }
    }

    private fun resolveSongsByIds(ids: Set<Long>): List<SongItem> {
        if (ids.isEmpty()) {
            return emptyList()
        }
        val allSongs = uiState.value.songs + uiState.value.folderSongs + localSongsById.values
        val songsById = allSongs.associateBy { song -> song.id }
        return ids.mapNotNull { id -> songsById[id] }
    }

    private fun updateSongCollections(songs: List<SongItem>) {
        _uiState.update { state ->
            state.copy(
                songs = songs,
                albums = deriveAlbums(songs),
                artists = deriveArtists(songs)
            )
        }
    }

    private fun replaceSong(updatedSong: SongItem): List<SongItem> {
        return uiState.value.songs.map { song ->
            if (song.id == updatedSong.id) {
                updatedSong
            } else {
                song
            }
        }
    }

    private fun appendTagsHistory(paths: List<String>) {
        val previous = decodeList(prefs.getString(KEY_TAGS_HISTORY, null))
        val merged = (previous + paths.filter { path -> path.isNotBlank() }).takeLast(200)
        prefs.edit().putString(KEY_TAGS_HISTORY, encodeList(merged)).apply()
    }

    private fun writeSelectionToFiles(
        selectedIds: Set<Long>,
        transform: (SongItem) -> EditableTag,
        successLabel: String,
        onPermissionRequired: ((Set<Long>) -> Unit)? = null
    ) {
        viewModelScope.launch {
            val allSongs = resolveSongsByIds(selectedIds)
            val currentSettings = uiState.value.settings
            val selectedSongs = allSongs.filter { song -> selectedIds.contains(song.id) }
            _uiState.update { state -> state.copy(isLoading = true) }

            val updatesById = mutableMapOf<Long, SongItem>()
            val updatedPaths = mutableListOf<String>()
            val deniedSongIds = linkedSetOf<Long>()
            var failedCount = 0

            selectedSongs.forEach { song ->
                val editedTag = runCatching { transform(song) }.getOrElse {
                    failedCount += 1
                    return@forEach
                }
                runCatching {
                    if (song.isLocal) {
                        repository.writeLocalSongTag(song, editedTag, currentSettings)
                    } else {
                        repository.writeSongTag(getApplication(), song, editedTag, currentSettings)
                    }
                }.onSuccess { savedTag ->
                    updatesById[song.id] = song.copy(
                        title = savedTag.title,
                        artist = savedTag.artist,
                        album = savedTag.album,
                        tag = savedTag,
                        tagLoaded = true
                    )
                    updatedPaths += song.path
                }.onFailure { error ->
                    val permissionError = findWritePermissionError(error)
                    if (permissionError != null && !song.isLocal) {
                        deniedSongIds += permissionError.songIds.ifEmpty { setOf(song.id) }
                    } else {
                        failedCount += 1
                    }
                }
            }

            if (updatesById.isNotEmpty()) {
                val localUpdates = updatesById.values.filter { song -> song.isLocal }
                val mediaUpdates = updatesById.filterValues { song -> !song.isLocal }
                if (mediaUpdates.isNotEmpty()) {
                    val updatedSongs = uiState.value.songs.map { song -> mediaUpdates[song.id] ?: song }
                    updateSongCollections(updatedSongs)
                }
                if (localUpdates.isNotEmpty()) {
                    localUpdates.forEach { song ->
                        updateLocalSong(song)
                    }
                }
                repository.scanSongs(getApplication(), updatedPaths)
                appendTagsHistory(updatedPaths)
            }

            _uiState.update { state -> state.copy(isLoading = false) }
            if (deniedSongIds.isNotEmpty()) {
                onPermissionRequired?.invoke(deniedSongIds)
            }
            val successCount = updatesById.size
            val failedSuffix = if (failedCount > 0) " ($failedCount failed)" else ""
            val deniedSuffix = if (deniedSongIds.isNotEmpty()) " (${deniedSongIds.size} need write access)" else ""
            if (successCount > 0) {
                showMessage("$successLabel$failedSuffix$deniedSuffix")
            } else {
                showMessage("No files were updated$failedSuffix$deniedSuffix")
            }
        }
    }

    private fun deriveAlbums(songs: List<SongItem>): List<AlbumItem> {
        return songs.groupBy { song -> song.albumId to song.album }
            .map { (key, groupedSongs) ->
                val (albumId, albumName) = key
                AlbumItem(
                    id = albumId,
                    name = albumName.ifBlank { "Unknown album" },
                    artist = groupedSongs.firstOrNull()?.artist ?: "Unknown artist",
                    songCount = groupedSongs.size,
                    coverArtBytes = groupedSongs.firstOrNull()?.tag?.coverArtBytes,
                    albumArtUri = groupedSongs.firstOrNull()?.albumArtUri()
                )
            }
            .sortedBy { album -> album.name.lowercase() }
    }

    private fun deriveArtists(songs: List<SongItem>): List<ArtistItem> {
        val songsByArtist = linkedMapOf<String, LinkedHashSet<SongItem>>()
        songs.forEach { song ->
            splitArtistNames(song.artist).forEach { artistName ->
                songsByArtist.getOrPut(artistName) { linkedSetOf() }.add(song)
            }
        }

        return songsByArtist
            .map { (artistName, groupedSongs) ->
                val orderedSongIds = linkedSetOf<Long>()
                groupedSongs.forEach { song ->
                    orderedSongIds += song.id
                }
                ArtistItem(
                    id = artistName.lowercase().hashCode().toLong(),
                    name = artistName,
                    albumCount = groupedSongs.map { song -> song.albumId }.toSet().size,
                    songCount = orderedSongIds.size,
                    songIds = orderedSongIds
                )
            }
            .sortedBy { artist -> artist.name.lowercase() }
    }

    private fun splitArtistNames(artist: String): List<String> {
        val normalized = artist.trim().ifBlank { "Unknown artist" }
        val tokens = normalized
            .split(Regex("\\s*[/;,&|、]+\\s*"))
            .map { value -> value.trim() }
            .filter { value -> value.isNotEmpty() }

        if (tokens.isEmpty()) {
            return listOf(normalized)
        }

        val unique = linkedSetOf<String>()
        tokens.forEach { value -> unique += value }
        return unique.toList()
    }

    private fun normalizeSourceSettings(settings: SettingsState): SettingsState {
        val defaults = SettingsState()

        val tagSourcesOrder = normalizeSourceOrder(
            current = settings.tagSourcesOrder,
            fallback = defaults.tagSourcesOrder
        )
        val tagsSourcesPictureOrder = normalizeSourceOrder(
            current = settings.tagsSourcesPictureOrder,
            fallback = defaults.tagsSourcesPictureOrder
        )
        val tagsSourcesLyricOrder = normalizeSourceOrder(
            current = settings.tagsSourcesLyricOrder,
            fallback = defaults.tagsSourcesLyricOrder
        )

        val tagSources = normalizeSelectedSources(
            current = settings.tagSources,
            orderedSources = tagSourcesOrder,
            fallback = defaults.tagSources
        )
        val tagsSourcesPicture = normalizeSelectedSources(
            current = settings.tagsSourcesPicture,
            orderedSources = tagsSourcesPictureOrder,
            fallback = defaults.tagsSourcesPicture
        )
        val tagsSourcesLyric = normalizeSelectedSources(
            current = settings.tagsSourcesLyric,
            orderedSources = tagsSourcesLyricOrder,
            fallback = defaults.tagsSourcesLyric
        )

        return settings.copy(
            tagSourcesOrder = tagSourcesOrder,
            tagsSourcesPictureOrder = tagsSourcesPictureOrder,
            tagsSourcesLyricOrder = tagsSourcesLyricOrder,
            tagSources = tagSources,
            tagsSourcesPicture = tagsSourcesPicture,
            tagsSourcesLyric = tagsSourcesLyric
        )
    }

    private fun normalizeSourceOrder(current: List<String>, fallback: List<String>): List<String> {
        val normalized = linkedSetOf<String>()
        current.forEach { source ->
            if (fallback.contains(source)) {
                normalized += source
            }
        }
        fallback.forEach { source ->
            normalized += source
        }
        return normalized.toList()
    }

    private fun normalizeSelectedSources(
        current: List<String>,
        orderedSources: List<String>,
        fallback: List<String>
    ): List<String> {
        val allowed = orderedSources.toSet()
        val selected = current.filter { source -> allowed.contains(source) }.toSet()
        val orderedSelected = orderedSources.filter { source -> selected.contains(source) }
        if (orderedSelected.isNotEmpty()) {
            return orderedSelected
        }

        val fallbackSelected = orderedSources.filter { source -> fallback.contains(source) }
        if (fallbackSelected.isNotEmpty()) {
            return fallbackSelected
        }

        return orderedSources.take(1)
    }

    private fun loadSettings(): SettingsState {
        val default = SettingsState()
        val enabledTabs = decodeSet(prefs.getString(KEY_ENABLED_TABS, null))
            .mapNotNull { name -> HomeTab.entries.firstOrNull { tab -> tab.name == name } }
            .toSet()

        val darkTheme = DarkThemePreference.entries.firstOrNull { option ->
            option.name == prefs.getString(KEY_DARK_THEME, null)
        } ?: default.darkTheme

        val loaded = default.copy(
            showFileTagsImage = prefs.getBoolean(KEY_SHOW_FILE_TAGS_IMAGE, default.showFileTagsImage),
            showAlbumArtImage = prefs.getBoolean(KEY_SHOW_ALBUM_ART_IMAGE, default.showAlbumArtImage),
            showFolderImage = prefs.getBoolean(KEY_SHOW_FOLDER_IMAGE, default.showFolderImage),
            tagSourcesOrder = decodeList(prefs.getString(KEY_TAG_SOURCES_ORDER, null)).ifEmpty { default.tagSourcesOrder },
            tagsSourcesPicture = decodeList(prefs.getString(KEY_TAG_SOURCES_PICTURE, null)).ifEmpty { default.tagsSourcesPicture },
            tagsSourcesPictureOrder = decodeList(prefs.getString(KEY_TAG_SOURCES_PICTURE_ORDER, null))
                .ifEmpty { default.tagsSourcesPictureOrder },
            tagsSourcesLyric = decodeList(prefs.getString(KEY_TAG_SOURCES_LYRIC, null)).ifEmpty { default.tagsSourcesLyric },
            tagsSourcesLyricOrder = decodeList(prefs.getString(KEY_TAG_SOURCES_LYRIC_ORDER, null))
                .ifEmpty { default.tagsSourcesLyricOrder },
            downloadLyricTranslations = prefs.getBoolean(KEY_DOWNLOAD_LYRIC_TRANSLATIONS, default.downloadLyricTranslations),
            downloadLyricTranslationsDontDownloadOriginalLyric = prefs.getBoolean(
                KEY_DOWNLOAD_LYRIC_TRANSLATIONS_DONT_DOWNLOAD_ORIGINAL,
                default.downloadLyricTranslationsDontDownloadOriginalLyric
            ),
            downloadLyricTranslationsAfterFormat = prefs.getString(
                KEY_DOWNLOAD_LYRIC_TRANSLATIONS_AFTER_FORMAT,
                default.downloadLyricTranslationsAfterFormat
            ) ?: default.downloadLyricTranslationsAfterFormat,
            connectorsLyricAndTlyric = prefs.getString(
                KEY_CONNECTORS_LYRIC_AND_TLYRIC,
                default.connectorsLyricAndTlyric
            ) ?: default.connectorsLyricAndTlyric,
            downloadLyricTranslationsT2sMode = prefs.getString(
                KEY_DOWNLOAD_LYRIC_TRANSLATIONS_T2S_MODE,
                default.downloadLyricTranslationsT2sMode
            ) ?: default.downloadLyricTranslationsT2sMode,
            removeLyricTimeTag = prefs.getBoolean(KEY_REMOVE_LYRIC_TIME_TAG, default.removeLyricTimeTag),
            reformatLyricTimeTag = prefs.getBoolean(KEY_REFORMAT_LYRIC_TIME_TAG, default.reformatLyricTimeTag),
            deleteLyricBlankTextLines = prefs.getBoolean(KEY_DELETE_LYRIC_BLANK_TEXT_LINES, default.deleteLyricBlankTextLines),
            deleteLyricHeadTags = prefs.getBoolean(KEY_DELETE_LYRIC_HEAD_TAGS, default.deleteLyricHeadTags),
            lrcFilesEncoding = prefs.getString(KEY_LRC_FILES_ENCODING, default.lrcFilesEncoding) ?: default.lrcFilesEncoding,
            lrcFilesSaveDirectoryMode = prefs.getString(
                KEY_LRC_FILES_SAVE_DIRECTORY_MODE,
                default.lrcFilesSaveDirectoryMode
            ) ?: default.lrcFilesSaveDirectoryMode,
            lrcFilesFilenameFormatMode = prefs.getString(
                KEY_LRC_FILES_FILENAME_FORMAT_MODE,
                default.lrcFilesFilenameFormatMode
            ) ?: default.lrcFilesFilenameFormatMode,
            allowSaveLrcFileWhileSaveFileTags = prefs.getBoolean(
                KEY_ALLOW_SAVE_LRC_FILE_WHILE_SAVE_FILE_TAGS,
                default.allowSaveLrcFileWhileSaveFileTags
            ),
            batchFilenamePattern = prefs.getString(KEY_BATCH_FILENAME_PATTERN, default.batchFilenamePattern)
                ?: default.batchFilenamePattern,
            durationOfIgnoreMediasSec = prefs.getInt(KEY_DURATION_OF_IGNORE_MEDIAS_SEC, default.durationOfIgnoreMediasSec),
            dirpathOfIgnoreMedias = prefs.getString(KEY_DIRPATH_OF_IGNORE_MEDIAS, default.dirpathOfIgnoreMedias)
                ?: default.dirpathOfIgnoreMedias,
            videoOfIgnoreMedias = prefs.getBoolean(KEY_VIDEO_OF_IGNORE_MEDIAS, default.videoOfIgnoreMedias),
            preferAllFilesAccess = if (BuildConfig.HAS_ALL_FILES_ACCESS) {
                prefs.getBoolean(KEY_PREFER_ALL_FILES_ACCESS, default.preferAllFilesAccess)
            } else {
                false
            },
            alwaysShowBatchButtons = prefs.getBoolean(KEY_ALWAYS_SHOW_BATCH_BUTTONS, default.alwaysShowBatchButtons),
            forceReplaceAlbumArt = prefs.getBoolean(KEY_FORCE_REPLACE_ALBUM_ART, default.forceReplaceAlbumArt),
            allowBlackTheme = prefs.getBoolean(KEY_ALLOW_BLACK_THEME, default.allowBlackTheme),
            primaryColorHex = prefs.getString(KEY_PRIMARY_COLOR_HEX, default.primaryColorHex) ?: default.primaryColorHex,
            accentColorHex = prefs.getString(KEY_ACCENT_COLOR_HEX, default.accentColorHex) ?: default.accentColorHex,
            webMatchCriteria = prefs.getString(KEY_WEB_MATCH_CRITERIA, default.webMatchCriteria) ?: default.webMatchCriteria,
            webSearchItemsLimitCount = prefs.getInt(KEY_WEB_SEARCH_ITEMS_LIMIT_COUNT, default.webSearchItemsLimitCount),
            pictureInFileTagsSizeLimitKb = prefs.getInt(
                KEY_PICTURE_IN_FILE_TAGS_SIZE_LIMIT_KB,
                default.pictureInFileTagsSizeLimitKb
            ),
            pictureInFileTagsFormatLimit = prefs.getString(
                KEY_PICTURE_IN_FILE_TAGS_FORMAT_LIMIT,
                default.pictureInFileTagsFormatLimit
            ) ?: default.pictureInFileTagsFormatLimit,
            connectorsArtists = prefs.getString(KEY_CONNECTORS_ARTISTS, default.connectorsArtists) ?: default.connectorsArtists,
            id3v2Mode = prefs.getString(KEY_ID3V2_MODE, default.id3v2Mode) ?: default.id3v2Mode,
            allowCommentTagWrite163key = prefs.getBoolean(
                KEY_ALLOW_COMMENT_TAG_WRITE_163KEY,
                default.allowCommentTagWrite163key
            ),
            allowEditDffFileTags = prefs.getBoolean(KEY_ALLOW_EDIT_DFF_FILE_TAGS, default.allowEditDffFileTags),
            tagSources = decodeList(prefs.getString(KEY_TAG_SOURCES, null)).ifEmpty { default.tagSources },
            darkTheme = darkTheme,
            enabledTabs = if (enabledTabs.isEmpty()) default.enabledTabs else enabledTabs
        )

        return normalizeSourceSettings(loaded)
    }

    private fun persistSettings(settings: SettingsState) {
        prefs.edit()
            .putBoolean(KEY_SHOW_FILE_TAGS_IMAGE, settings.showFileTagsImage)
            .putBoolean(KEY_SHOW_ALBUM_ART_IMAGE, settings.showAlbumArtImage)
            .putBoolean(KEY_SHOW_FOLDER_IMAGE, settings.showFolderImage)
            .putString(KEY_TAG_SOURCES_ORDER, encodeList(settings.tagSourcesOrder))
            .putString(KEY_TAG_SOURCES_PICTURE, encodeList(settings.tagsSourcesPicture))
            .putString(KEY_TAG_SOURCES_PICTURE_ORDER, encodeList(settings.tagsSourcesPictureOrder))
            .putString(KEY_TAG_SOURCES_LYRIC, encodeList(settings.tagsSourcesLyric))
            .putString(KEY_TAG_SOURCES_LYRIC_ORDER, encodeList(settings.tagsSourcesLyricOrder))
            .putBoolean(KEY_DOWNLOAD_LYRIC_TRANSLATIONS, settings.downloadLyricTranslations)
            .putBoolean(
                KEY_DOWNLOAD_LYRIC_TRANSLATIONS_DONT_DOWNLOAD_ORIGINAL,
                settings.downloadLyricTranslationsDontDownloadOriginalLyric
            )
            .putString(KEY_DOWNLOAD_LYRIC_TRANSLATIONS_AFTER_FORMAT, settings.downloadLyricTranslationsAfterFormat)
            .putString(KEY_CONNECTORS_LYRIC_AND_TLYRIC, settings.connectorsLyricAndTlyric)
            .putString(KEY_DOWNLOAD_LYRIC_TRANSLATIONS_T2S_MODE, settings.downloadLyricTranslationsT2sMode)
            .putBoolean(KEY_REMOVE_LYRIC_TIME_TAG, settings.removeLyricTimeTag)
            .putBoolean(KEY_REFORMAT_LYRIC_TIME_TAG, settings.reformatLyricTimeTag)
            .putBoolean(KEY_DELETE_LYRIC_BLANK_TEXT_LINES, settings.deleteLyricBlankTextLines)
            .putBoolean(KEY_DELETE_LYRIC_HEAD_TAGS, settings.deleteLyricHeadTags)
            .putString(KEY_LRC_FILES_ENCODING, settings.lrcFilesEncoding)
            .putString(KEY_LRC_FILES_SAVE_DIRECTORY_MODE, settings.lrcFilesSaveDirectoryMode)
            .putString(KEY_LRC_FILES_FILENAME_FORMAT_MODE, settings.lrcFilesFilenameFormatMode)
            .putBoolean(
                KEY_ALLOW_SAVE_LRC_FILE_WHILE_SAVE_FILE_TAGS,
                settings.allowSaveLrcFileWhileSaveFileTags
            )
            .putString(KEY_BATCH_FILENAME_PATTERN, settings.batchFilenamePattern)
            .putInt(KEY_DURATION_OF_IGNORE_MEDIAS_SEC, settings.durationOfIgnoreMediasSec)
            .putString(KEY_DIRPATH_OF_IGNORE_MEDIAS, settings.dirpathOfIgnoreMedias)
            .putBoolean(KEY_VIDEO_OF_IGNORE_MEDIAS, settings.videoOfIgnoreMedias)
            .putBoolean(KEY_PREFER_ALL_FILES_ACCESS, settings.preferAllFilesAccess)
            .putBoolean(KEY_ALWAYS_SHOW_BATCH_BUTTONS, settings.alwaysShowBatchButtons)
            .putBoolean(KEY_FORCE_REPLACE_ALBUM_ART, settings.forceReplaceAlbumArt)
            .putBoolean(KEY_ALLOW_BLACK_THEME, settings.allowBlackTheme)
            .putString(KEY_PRIMARY_COLOR_HEX, settings.primaryColorHex)
            .putString(KEY_ACCENT_COLOR_HEX, settings.accentColorHex)
            .putString(KEY_WEB_MATCH_CRITERIA, settings.webMatchCriteria)
            .putInt(KEY_WEB_SEARCH_ITEMS_LIMIT_COUNT, settings.webSearchItemsLimitCount)
            .putInt(KEY_PICTURE_IN_FILE_TAGS_SIZE_LIMIT_KB, settings.pictureInFileTagsSizeLimitKb)
            .putString(KEY_PICTURE_IN_FILE_TAGS_FORMAT_LIMIT, settings.pictureInFileTagsFormatLimit)
            .putString(KEY_CONNECTORS_ARTISTS, settings.connectorsArtists)
            .putString(KEY_ID3V2_MODE, settings.id3v2Mode)
            .putBoolean(KEY_ALLOW_COMMENT_TAG_WRITE_163KEY, settings.allowCommentTagWrite163key)
            .putBoolean(KEY_ALLOW_EDIT_DFF_FILE_TAGS, settings.allowEditDffFileTags)
            .putString(KEY_TAG_SOURCES, encodeList(settings.tagSources))
            .putString(KEY_DARK_THEME, settings.darkTheme.name)
            .putString(KEY_ENABLED_TABS, encodeSet(settings.enabledTabs.map { tab -> tab.name }.toSet()))
            .apply()
    }

    private fun loadBatchAutoMatchConfig(): BatchAutoMatchConfig {
        val default = BatchAutoMatchConfig()
        val coverTarget = BatchSaveTarget.entries.firstOrNull { target ->
            target.name == prefs.getString(KEY_BATCH_AUTOMATCH_COVER_TARGET, null)
        } ?: default.coverTarget
        val lyricTarget = BatchSaveTarget.entries.firstOrNull { target ->
            target.name == prefs.getString(KEY_BATCH_AUTOMATCH_LYRIC_TARGET, null)
        } ?: default.lyricTarget

        return default.copy(
            downloadCover = prefs.getBoolean(KEY_BATCH_AUTOMATCH_DOWNLOAD_COVER, default.downloadCover),
            coverTarget = coverTarget,
            downloadLyric = prefs.getBoolean(KEY_BATCH_AUTOMATCH_DOWNLOAD_LYRIC, default.downloadLyric),
            lyricTarget = lyricTarget,
            downloadTitle = prefs.getBoolean(KEY_BATCH_AUTOMATCH_DOWNLOAD_TITLE, default.downloadTitle),
            downloadArtist = prefs.getBoolean(KEY_BATCH_AUTOMATCH_DOWNLOAD_ARTIST, default.downloadArtist),
            downloadAlbum = prefs.getBoolean(KEY_BATCH_AUTOMATCH_DOWNLOAD_ALBUM, default.downloadAlbum),
            downloadYear = prefs.getBoolean(KEY_BATCH_AUTOMATCH_DOWNLOAD_YEAR, default.downloadYear),
            downloadTrack = prefs.getBoolean(KEY_BATCH_AUTOMATCH_DOWNLOAD_TRACK, default.downloadTrack),
            downloadDisc = prefs.getBoolean(KEY_BATCH_AUTOMATCH_DOWNLOAD_DISC, default.downloadDisc),
            downloadGenre = prefs.getBoolean(KEY_BATCH_AUTOMATCH_DOWNLOAD_GENRE, default.downloadGenre),
            downloadComment = prefs.getBoolean(KEY_BATCH_AUTOMATCH_DOWNLOAD_COMMENT, default.downloadComment)
        )
    }

    private fun persistBatchAutoMatchConfig(config: BatchAutoMatchConfig) {
        prefs.edit()
            .putBoolean(KEY_BATCH_AUTOMATCH_DOWNLOAD_COVER, config.downloadCover)
            .putString(KEY_BATCH_AUTOMATCH_COVER_TARGET, config.coverTarget.name)
            .putBoolean(KEY_BATCH_AUTOMATCH_DOWNLOAD_LYRIC, config.downloadLyric)
            .putString(KEY_BATCH_AUTOMATCH_LYRIC_TARGET, config.lyricTarget.name)
            .putBoolean(KEY_BATCH_AUTOMATCH_DOWNLOAD_TITLE, config.downloadTitle)
            .putBoolean(KEY_BATCH_AUTOMATCH_DOWNLOAD_ARTIST, config.downloadArtist)
            .putBoolean(KEY_BATCH_AUTOMATCH_DOWNLOAD_ALBUM, config.downloadAlbum)
            .putBoolean(KEY_BATCH_AUTOMATCH_DOWNLOAD_YEAR, config.downloadYear)
            .putBoolean(KEY_BATCH_AUTOMATCH_DOWNLOAD_TRACK, config.downloadTrack)
            .putBoolean(KEY_BATCH_AUTOMATCH_DOWNLOAD_DISC, config.downloadDisc)
            .putBoolean(KEY_BATCH_AUTOMATCH_DOWNLOAD_GENRE, config.downloadGenre)
            .putBoolean(KEY_BATCH_AUTOMATCH_DOWNLOAD_COMMENT, config.downloadComment)
            .apply()
    }

    private fun loadBatchCorrectConfig(): BatchCorrectConfig {
        val default = BatchCorrectConfig()
        val lyricMode = LyricCorrectMode.entries.firstOrNull { mode ->
            mode.name == prefs.getString(KEY_BATCH_CORRECT_LYRIC_MODE, null)
        } ?: default.lyricMode
        val lyricFileAction = LyricFileAction.entries.firstOrNull { action ->
            action.name == prefs.getString(KEY_BATCH_CORRECT_LYRIC_FILE_ACTION, null)
        } ?: default.lyricFileAction
        val tagsConvertMode = TextConvertMode.entries.firstOrNull { mode ->
            mode.name == prefs.getString(KEY_BATCH_CORRECT_TAGS_CONVERT_MODE, null)
        } ?: default.tagsConvertMode
        val filenameConvertMode = TextConvertMode.entries.firstOrNull { mode ->
            mode.name == prefs.getString(KEY_BATCH_CORRECT_FILENAME_CONVERT_MODE, null)
        } ?: default.filenameConvertMode

        return default.copy(
            lyricMode = lyricMode,
            lyricFileAction = lyricFileAction,
            overwriteLrc = prefs.getBoolean(KEY_BATCH_CORRECT_OVERWRITE_LRC, default.overwriteLrc),
            pictureSaveAs = prefs.getBoolean(KEY_BATCH_CORRECT_PICTURE_SAVE_AS, default.pictureSaveAs),
            tagsConvertMode = tagsConvertMode,
            clearCommentTag = prefs.getBoolean(KEY_BATCH_CORRECT_CLEAR_COMMENT, default.clearCommentTag),
            clearAllTags = prefs.getBoolean(KEY_BATCH_CORRECT_CLEAR_ALL, default.clearAllTags),
            filenameConvertMode = filenameConvertMode
        )
    }

    private fun persistBatchCorrectConfig(config: BatchCorrectConfig) {
        prefs.edit()
            .putString(KEY_BATCH_CORRECT_LYRIC_MODE, config.lyricMode.name)
            .putString(KEY_BATCH_CORRECT_LYRIC_FILE_ACTION, config.lyricFileAction.name)
            .putBoolean(KEY_BATCH_CORRECT_OVERWRITE_LRC, config.overwriteLrc)
            .putBoolean(KEY_BATCH_CORRECT_PICTURE_SAVE_AS, config.pictureSaveAs)
            .putString(KEY_BATCH_CORRECT_TAGS_CONVERT_MODE, config.tagsConvertMode.name)
            .putBoolean(KEY_BATCH_CORRECT_CLEAR_COMMENT, config.clearCommentTag)
            .putBoolean(KEY_BATCH_CORRECT_CLEAR_ALL, config.clearAllTags)
            .putString(KEY_BATCH_CORRECT_FILENAME_CONVERT_MODE, config.filenameConvertMode.name)
            .apply()
    }

    private fun loadActiveTab(): HomeTab {
        val saved = prefs.getString(KEY_ACTIVE_TAB, null)
        return HomeTab.entries.firstOrNull { tab -> tab.name == saved } ?: HomeTab.Folder
    }

    private fun loadSortOption(): SortOption {
        val saved = prefs.getString(KEY_SORT_OPTION, null)
        val legacyReverse = prefs.getBoolean(KEY_REVERSE_SORT, false)
        return when (saved) {
            "Name" -> if (legacyReverse) SortOption.TitleDesc else SortOption.TitleAsc
            "Type" -> if (legacyReverse) SortOption.FileNameDesc else SortOption.FileNameAsc
            "Date" -> if (legacyReverse) SortOption.DateModifiedNewest else SortOption.DateModifiedOldest
            else -> SortOption.entries.firstOrNull { option -> option.name == saved } ?: SortOption.TitleAsc
        }
    }

    private fun encodeSet(items: Set<String>): String {
        return items.joinToString(separator = "\u001F")
    }

    private fun decodeSet(value: String?): Set<String> {
        if (value.isNullOrBlank()) {
            return emptySet()
        }
        return value.split("\u001F").map { item -> item.trim() }.filter { item -> item.isNotEmpty() }.toSet()
    }

    private fun encodeList(items: List<String>): String {
        return items.joinToString(separator = "\u001F")
    }

    private fun decodeList(value: String?): List<String> {
        if (value.isNullOrBlank()) {
            return emptyList()
        }
        return value.split("\u001F").map { item -> item.trim() }.filter { item -> item.isNotEmpty() }
    }

    private fun mergeLyricCandidate(currentLyric: String, candidateLyric: String, settings: SettingsState): String {
        val current = currentLyric.trim()
        val candidate = candidateLyric.trim()
        if (candidate.isBlank()) {
            return currentLyric
        }
        if (!settings.downloadLyricTranslations) {
            return candidate
        }
        if (settings.downloadLyricTranslationsDontDownloadOriginalLyric || current.isBlank()) {
            return candidate
        }
        return when (settings.downloadLyricTranslationsAfterFormat) {
            "Replace lyric" -> candidate
            "Separate line" -> listOf(current, candidate).joinToString("\n")
            else -> current + settings.connectorsLyricAndTlyric + candidate
        }
    }

    private fun createCandidateArtwork(color: Int): ByteArray {
        val bitmap = Bitmap.createBitmap(640, 640, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint().apply {
            isAntiAlias = true
            this.color = color
        }
        canvas.drawRect(0f, 0f, 640f, 640f, paint)
        val stream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
        return stream.toByteArray()
    }
}
