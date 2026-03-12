package moe.lyniko.musicmeow.compose

import android.app.Application
import android.content.Context.MODE_PRIVATE
import android.content.IntentSender
import android.icu.text.Transliterator
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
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
        openFolder(uiState.value.currentFolder)
    }

    fun onPermissionChanged(granted: Boolean) {
        val previous = uiState.value.hasPermission
        _uiState.update { state -> state.copy(hasPermission = granted, permissionChecked = true) }
        if (granted && !previous) {
            refreshLibrary()
        }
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
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        isRefreshing = false,
                        songs = songs,
                        albums = albums,
                        artists = artists,
                        folderItems = folderItems,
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
                _uiState.update { state ->
                    state.copy(
                        currentFolder = path,
                        folderItems = folderItems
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
                _uiState.update { state ->
                    state.copy(
                        isLoading = false,
                        isRefreshing = false,
                        currentFolder = path,
                        folderItems = folderItems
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

            val selectedSongs = state.songs.filter { song -> pendingIds.contains(song.id) }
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
                refreshLibrary()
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

        viewModelScope.launch {
            _uiState.update { state -> state.copy(isLoading = true) }
            val selectedSongs = uiState.value.songs.filter { song -> selectedIds.contains(song.id) }
            val touchedPaths = linkedSetOf<String>()
            var successCount = 0
            var failedCount = 0

            selectedSongs.forEach { song ->
                runCatching {
                    deleteSongFileInternal(song, touchedPaths)
                }.onSuccess {
                    successCount += 1
                }.onFailure {
                    failedCount += 1
                }
            }

            if (touchedPaths.isNotEmpty()) {
                repository.scanSongs(getApplication(), touchedPaths.toList())
                refreshLibrary()
            } else {
                _uiState.update { state -> state.copy(isLoading = false) }
            }

            clearSelections()
            val failedSuffix = if (failedCount == 0) "" else " ($failedCount failed)"
            when {
                successCount > 0 -> showMessage("Deleted $successCount files$failedSuffix")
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
            val selectedSongs = uiState.value.songs.filter { song -> selectedIds.contains(song.id) }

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
                        val savedTag = repository.writeSongTag(getApplication(), song, nextTag, settings)
                        updatesById[song.id] = song.copy(
                            title = savedTag.title,
                            artist = savedTag.artist,
                            album = savedTag.album,
                            tag = savedTag
                        )
                        touchedPaths += song.path
                    }
                }.onSuccess {
                    successCount += 1
                }.onFailure { error ->
                    val permissionError = findWritePermissionError(error)
                    if (permissionError != null) {
                        deniedSongIds += permissionError.songIds.ifEmpty { setOf(song.id) }
                    } else {
                        failedCount += 1
                    }
                }
            }

            if (updatesById.isNotEmpty()) {
                val updatedSongs = uiState.value.songs.map { song -> updatesById[song.id] ?: song }
                updateSongCollections(updatedSongs)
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
            val selectedSongs = uiState.value.songs.filter { song -> selectedIds.contains(song.id) }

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
                        val savedTag = repository.writeSongTag(getApplication(), song, nextTag, settings)
                        updatesById[song.id] = song.copy(
                            title = savedTag.title,
                            artist = savedTag.artist,
                            album = savedTag.album,
                            tag = savedTag
                        )
                        touchedPaths += song.path
                    }
                }.onSuccess {
                    successCount += 1
                }.onFailure { error ->
                    val permissionError = findWritePermissionError(error)
                    if (permissionError != null) {
                        deniedSongIds += permissionError.songIds.ifEmpty { setOf(song.id) }
                    } else {
                        failedCount += 1
                    }
                }
            }

            if (updatesById.isNotEmpty()) {
                val updatedSongs = uiState.value.songs.map { song -> updatesById[song.id] ?: song }
                updateSongCollections(updatedSongs)
                appendTagsHistory(touchedPaths.toList())
            }

            if (touchedPaths.isNotEmpty()) {
                repository.scanSongs(getApplication(), touchedPaths.toList())
                refreshLibrary()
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
            val selectedSongs = uiState.value.songs.filter { song -> selectedIds.contains(song.id) }

            val touchedPaths = linkedSetOf<String>()
            val deniedSongIds = linkedSetOf<Long>()
            var successCount = 0
            var skippedCount = 0
            var failedCount = 0

            selectedSongs.forEach { song ->
                runCatching {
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
                    if (permissionError != null) {
                        deniedSongIds += permissionError.songIds.ifEmpty { setOf(song.id) }
                    } else {
                        failedCount += 1
                    }
                }
            }

            if (touchedPaths.isNotEmpty()) {
                repository.scanSongs(getApplication(), touchedPaths.toList())
                refreshLibrary()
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
        val currentSong = uiState.value.songs.firstOrNull { song -> song.id == songId }
        if (currentSong == null) {
            showMessage("Song not found for update")
            return
        }

        viewModelScope.launch {
            _uiState.update { state -> state.copy(isLoading = true) }
            val currentSettings = uiState.value.settings
            runCatching {
                val savedTag = repository.writeSongTag(getApplication(), currentSong, editedTag, currentSettings)
                val updatedSong = currentSong.copy(
                    title = savedTag.title,
                    artist = savedTag.artist,
                    album = savedTag.album,
                    tag = savedTag
                )
                updateSongCollections(replaceSong(updatedSong))
                repository.scanSongs(getApplication(), listOf(updatedSong.path))
                appendTagsHistory(listOf(updatedSong.path))
            }.onSuccess {
                showMessage(getApplication<Application>().getString(R.string.message_changed))
            }.onFailure { error ->
                val permissionError = findWritePermissionError(error)
                if (permissionError != null) {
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
        val song = uiState.value.songs.firstOrNull { item -> item.id == songId }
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
                if (permissionError != null) {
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
        val song = uiState.value.songs.firstOrNull { it.id == songId }
        if (song == null) {
            showMessage("Song not found")
            return
        }
        viewModelScope.launch {
            _uiState.update { state -> state.copy(isLoading = true) }
            runCatching {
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
                    refreshLibrary()
                    showMessage("Renamed 1 file (0 skipped)")
                }
            }.onFailure { error ->
                val permissionError = findWritePermissionError(error)
                if (permissionError != null) {
                    showMessage("Write access required")
                } else {
                    showMessage("Rename failed: ${error.message ?: "Unknown error"}")
                }
            }
            _uiState.update { state -> state.copy(isLoading = false) }
        }
    }

    fun deleteSongFile(songId: Long) {
        val song = uiState.value.songs.firstOrNull { it.id == songId }
        if (song == null) {
            showMessage("Song not found")
            return
        }
        viewModelScope.launch {
            _uiState.update { state -> state.copy(isLoading = true) }
            runCatching {
                val context: android.content.Context = getApplication()
                val songFile = File(song.path)
                val directFile = repository.resolveDirectFilePublic(song.path)
                val fileToDelete = directFile ?: songFile

                // Find and delete associated LRC file
                val lrcFile = findAssociatedLrcFile(fileToDelete)
                lrcFile?.delete()

                // Delete the audio file
                if (fileToDelete.exists()) {
                    if (!fileToDelete.delete()) {
                        throw java.io.IOException("Unable to delete file")
                    }
                }

                // Remove from MediaStore
                val mediaUri = android.content.ContentUris.withAppendedId(
                    android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, song.id
                )
                context.contentResolver.delete(mediaUri, null, null)

                // Scan to update MediaStore
                repository.scanSongs(context, listOf(song.path))
            }.onSuccess {
                refreshLibrary()
                showMessage("File deleted")
            }.onFailure { error ->
                showMessage("Delete failed: ${error.message ?: "Unknown error"}")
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

    private fun deleteSongFileInternal(song: SongItem, touchedPaths: MutableSet<String>) {
        val context: android.content.Context = getApplication()
        val songFile = File(song.path)
        val directFile = repository.resolveDirectFilePublic(song.path)
        val fileToDelete = directFile ?: songFile

        val lrcFile = findAssociatedLrcFile(fileToDelete)
        lrcFile?.delete()

        if (fileToDelete.exists()) {
            if (!fileToDelete.delete()) {
                throw java.io.IOException("Unable to delete file")
            }
        }

        val mediaUri = android.content.ContentUris.withAppendedId(
            android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, song.id
        )
        context.contentResolver.delete(mediaUri, null, null)
        touchedPaths += song.path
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
        val song = uiState.value.songs.firstOrNull { item -> item.id == songId }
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

    fun songById(songId: Long): SongItem? {
        return uiState.value.songs.firstOrNull { song -> song.id == songId }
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

    suspend fun ensureSongTagReady(songId: Long) {
        readAndCacheSongTag(songId, showError = true)
    }

    fun preloadSongTags(songIds: Collection<Long>) {
        if (songIds.isEmpty()) {
            return
        }

        val songsById = uiState.value.songs.associateBy { song -> song.id }
        val songsToPreload = buildList {
            songIds.distinct().forEach { id ->
                val song = songsById[id] ?: return@forEach
                if (!shouldLoadSongTagFromFile(song)) {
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
                    add(song)
                }
            }
        }

        if (songsToPreload.isEmpty()) {
            return
        }

        viewModelScope.launch {
            val updates = mutableMapOf<Long, SongItem>()
            var requiresCollectionRebuild = false
            songsToPreload.forEach { song ->
                runCatching {
                    repository.readSongTag(getApplication(), song)
                }.onSuccess { tag ->
                    if (
                        song.title != tag.title ||
                        song.artist != tag.artist ||
                        song.album != tag.album
                    ) {
                        requiresCollectionRebuild = true
                    }
                    updates[song.id] = song.copy(
                        title = tag.title,
                        artist = tag.artist,
                        album = tag.album,
                        tag = tag
                    )
                }
                synchronized(preloadingSongIds) {
                    preloadingSongIds.remove(song.id)
                }
            }

            if (updates.isNotEmpty()) {
                val latestSongs = uiState.value.songs.map { song ->
                    updates[song.id] ?: song
                }
                if (requiresCollectionRebuild) {
                    updateSongCollections(latestSongs)
                } else {
                    _uiState.update { state -> state.copy(songs = latestSongs) }
                }
            }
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
            return
        }

        runCatching {
            repository.readSongTag(getApplication(), song)
        }.onSuccess { tag ->
            val updatedSong = song.copy(
                title = tag.title,
                artist = tag.artist,
                album = tag.album,
                tag = tag
            )
            updateSongCollections(replaceSong(updatedSong))
        }.onFailure {
            if (showError) {
                showMessage("Unable to read tags from file")
            }
        }
    }

    private fun shouldLoadSongTagFromFile(song: SongItem): Boolean {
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
            val allSongs = uiState.value.songs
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
                    repository.writeSongTag(getApplication(), song, editedTag, currentSettings)
                }.onSuccess { savedTag ->
                    updatesById[song.id] = song.copy(
                        title = savedTag.title,
                        artist = savedTag.artist,
                        album = savedTag.album,
                        tag = savedTag
                    )
                    updatedPaths += song.path
                }.onFailure { error ->
                    val permissionError = findWritePermissionError(error)
                    if (permissionError != null) {
                        deniedSongIds += permissionError.songIds.ifEmpty { setOf(song.id) }
                    } else {
                        failedCount += 1
                    }
                }
            }

            if (updatesById.isNotEmpty()) {
                val updatedSongs = allSongs.map { song -> updatesById[song.id] ?: song }
                updateSongCollections(updatedSongs)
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
