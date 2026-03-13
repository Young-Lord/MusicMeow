package moe.lyniko.musicmeow.compose.model

import android.content.ContentUris
import android.net.Uri
import java.io.File

const val KEEP_VALUE = "<keep>"
val WEB_SEARCH_SOURCES = listOf("NetEase", "MiGu", "QQMusic", "Kugou", "Kuwo", "AcoustID", "SmartTag")
val WEB_SEARCH_PICTURE_SOURCES = listOf("NetEase", "MiGu", "QQMusic", "Kugou", "Kuwo", "SmartTag")
val WEB_SEARCH_LYRIC_SOURCES = listOf("NetEase", "MiGu", "QQMusic", "Kugou", "Kuwo")

enum class HomeTab(val title: String) {
    Folder("Folder"),
    Album("Album"),
    Artist("Artist"),
    Song("Song")
}

enum class SortOption(val title: String) {
    TitleAsc("Title (A -> Z)"),
    TitleDesc("Title (Z -> A)"),
    FileNameAsc("File name (A -> Z)"),
    FileNameDesc("File name (Z -> A)"),
    Artist("Artist"),
    Album("Album"),
    DateModifiedNewest("Date Modified (Newest first)"),
    DateModifiedOldest("Date Modified (Oldest first)")
}

enum class WebSearchTarget {
    Tags,
    Lyrics,
    Picture
}

enum class CoverArtAction {
    Keep,
    Replace,
    Remove
}

enum class DarkThemePreference {
    FollowSystem,
    On,
    Off
}

enum class BatchSaveTarget {
    Tag,
    File
}

enum class LyricCorrectMode {
    None,
    Reformat,
    RemoveTimeTag,
    DeleteBlankLines,
    DeleteHeadTags,
    RemoveAll
}

enum class LyricFileAction {
    None,
    SaveAsLrc,
    ImportFromLrc
}

enum class TextConvertMode {
    None,
    TraditionalToSimplified,
    SimplifiedToTraditional
}

data class BatchAutoMatchConfig(
    val downloadCover: Boolean = true,
    val coverTarget: BatchSaveTarget = BatchSaveTarget.Tag,
    val downloadLyric: Boolean = true,
    val lyricTarget: BatchSaveTarget = BatchSaveTarget.Tag,
    val downloadTitle: Boolean = true,
    val downloadArtist: Boolean = true,
    val downloadAlbum: Boolean = true,
    val downloadYear: Boolean = false,
    val downloadTrack: Boolean = false,
    val downloadDisc: Boolean = false,
    val downloadGenre: Boolean = false,
    val downloadComment: Boolean = false
)

data class BatchCorrectConfig(
    val lyricMode: LyricCorrectMode = LyricCorrectMode.None,
    val lyricFileAction: LyricFileAction = LyricFileAction.None,
    val overwriteLrc: Boolean = false,
    val pictureSaveAs: Boolean = false,
    val tagsConvertMode: TextConvertMode = TextConvertMode.None,
    val clearCommentTag: Boolean = false,
    val clearAllTags: Boolean = false,
    val filenameConvertMode: TextConvertMode = TextConvertMode.None
)

data class EditableTag(
    val title: String = "",
    val artist: String = "",
    val album: String = "",
    val albumArtist: String = "",
    val year: String = "",
    val track: String = "",
    val disc: String = "",
    val genre: String = "",
    val composer: String = "",
    val lyricist: String = "",
    val comment: String = "",
    val lyric: String = "",
    val coverArtAction: CoverArtAction = CoverArtAction.Keep,
    val coverArtBytes: ByteArray? = null,
    val coverArtMimeType: String = ""
) {
    companion object {
        fun fromSong(song: SongItem): EditableTag {
            return EditableTag(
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
                lyric = song.tag.lyric,
                coverArtAction = song.tag.coverArtAction,
                coverArtBytes = song.tag.coverArtBytes,
                coverArtMimeType = song.tag.coverArtMimeType
            )
        }

        fun keepTemplate(): EditableTag {
            return EditableTag(
                title = KEEP_VALUE,
                artist = KEEP_VALUE,
                album = KEEP_VALUE,
                albumArtist = KEEP_VALUE,
                year = KEEP_VALUE,
                track = KEEP_VALUE,
                disc = KEEP_VALUE,
                genre = KEEP_VALUE,
                composer = KEEP_VALUE,
                lyricist = KEEP_VALUE,
                comment = KEEP_VALUE,
                lyric = KEEP_VALUE
            )
        }
    }

    fun mergeWithBase(base: EditableTag): EditableTag {
        fun pick(newValue: String, oldValue: String): String {
            return if (newValue == KEEP_VALUE) oldValue else newValue
        }

        return EditableTag(
            title = pick(title, base.title),
            artist = pick(artist, base.artist),
            album = pick(album, base.album),
            albumArtist = pick(albumArtist, base.albumArtist),
            year = pick(year, base.year),
            track = pick(track, base.track),
            disc = pick(disc, base.disc),
            genre = pick(genre, base.genre),
            composer = pick(composer, base.composer),
            lyricist = pick(lyricist, base.lyricist),
            comment = pick(comment, base.comment),
            lyric = pick(lyric, base.lyric),
            coverArtAction = if (coverArtAction == CoverArtAction.Keep) CoverArtAction.Keep else coverArtAction,
            coverArtBytes = when (coverArtAction) {
                CoverArtAction.Keep -> base.coverArtBytes
                CoverArtAction.Replace -> coverArtBytes
                CoverArtAction.Remove -> null
            },
            coverArtMimeType = when (coverArtAction) {
                CoverArtAction.Keep -> base.coverArtMimeType
                CoverArtAction.Replace -> coverArtMimeType
                CoverArtAction.Remove -> ""
            }
        )
    }
}

data class SongItem(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val path: String,
    val albumId: Long,
    val artistId: Long,
    val durationMs: Long,
    val modifiedSec: Long,
    val mimeType: String?,
    val tag: EditableTag = EditableTag(),
    val isLocal: Boolean = false,
    val tagLoaded: Boolean = false
) {
    fun albumArtUri(): Uri? {
        if (albumId <= 0L) {
            return null
        }
        return ContentUris.withAppendedId(Uri.parse("content://media/external/audio/albumart"), albumId)
    }

    fun fileName(): String {
        return File(path).name
    }
}

data class AlbumItem(
    val id: Long,
    val name: String,
    val artist: String,
    val songCount: Int,
    val coverArtBytes: ByteArray?,
    val albumArtUri: Uri?
)

data class ArtistItem(
    val id: Long,
    val name: String,
    val albumCount: Int,
    val songCount: Int,
    val songIds: Set<Long> = emptySet()
)

data class FileItem(
    val id: Long,
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val size: Long,
    val modifiedMs: Long
)

data class WebTagCandidate(
    val source: String,
    val title: String,
    val artist: String,
    val album: String,
    val lyric: String,
    val accentArgb: Long,
    val durationMs: Long? = null,
    val imageBytes: ByteArray? = null,
    val imageMimeType: String? = null
)

data class SettingsState(
    val showFileTagsImage: Boolean = true,
    val showAlbumArtImage: Boolean = true,
    val showFolderImage: Boolean = true,
    val tagSourcesOrder: List<String> = WEB_SEARCH_SOURCES,
    val tagsSourcesPicture: List<String> = WEB_SEARCH_PICTURE_SOURCES,
    val tagsSourcesPictureOrder: List<String> = WEB_SEARCH_SOURCES,
    val tagsSourcesLyric: List<String> = WEB_SEARCH_LYRIC_SOURCES,
    val tagsSourcesLyricOrder: List<String> = WEB_SEARCH_SOURCES,
    val downloadLyricTranslations: Boolean = true,
    val downloadLyricTranslationsDontDownloadOriginalLyric: Boolean = false,
    val downloadLyricTranslationsAfterFormat: String = "Append after lyric",
    val connectorsLyricAndTlyric: String = "\\n",
    val downloadLyricTranslationsT2sMode: String = "Disabled",
    val removeLyricTimeTag: Boolean = false,
    val reformatLyricTimeTag: Boolean = true,
    val deleteLyricBlankTextLines: Boolean = false,
    val deleteLyricHeadTags: Boolean = false,
    val lrcFilesEncoding: String = "UTF-8",
    val lrcFilesSaveDirectoryMode: String = "Song directory",
    val lrcFilesFilenameFormatMode: String = "Artist - Title",
    val allowSaveLrcFileWhileSaveFileTags: Boolean = false,
    val batchFilenamePattern: String = "@2 - @1",
    val durationOfIgnoreMediasSec: Int = 15,
    val dirpathOfIgnoreMedias: String = "",
    val videoOfIgnoreMedias: Boolean = false,
    val preferAllFilesAccess: Boolean = false,
    val alwaysShowBatchButtons: Boolean = false,
    val forceReplaceAlbumArt: Boolean = false,
    val allowBlackTheme: Boolean = false,
    val primaryColorHex: String = "#245A73",
    val accentColorHex: String = "#C16B3B",
    val webMatchCriteria: String = "Title + Artist",
    val webSearchItemsLimitCount: Int = 20,
    val pictureInFileTagsSizeLimitKb: Int = 1024,
    val pictureInFileTagsFormatLimit: String = "JPEG+PNG",
    val connectorsArtists: String = "/",
    val id3v2Mode: String = "AUTO",
    val allowCommentTagWrite163key: Boolean = false,
    val allowEditDffFileTags: Boolean = false,
    val tagSources: List<String> = WEB_SEARCH_SOURCES,
    val darkTheme: DarkThemePreference = DarkThemePreference.FollowSystem,
    val enabledTabs: Set<HomeTab> = setOf(HomeTab.Folder, HomeTab.Album, HomeTab.Artist, HomeTab.Song)
)

data class MusicTagUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val hasPermission: Boolean = false,
    val permissionChecked: Boolean = false,
    val songs: List<SongItem> = emptyList(),
    val albums: List<AlbumItem> = emptyList(),
    val artists: List<ArtistItem> = emptyList(),
    val folderItems: List<FileItem> = emptyList(),
    val folderSongs: List<SongItem> = emptyList(),
    val currentFolder: String = "",
    val isFolderCoverPreloading: Boolean = false,
    val bookmarks: Set<String> = emptySet(),
    val activeTab: HomeTab = HomeTab.Folder,
    val searchQuery: String = "",
    val sortOption: SortOption = SortOption.TitleAsc,
    val selectionMode: Boolean = false,
    val selectedSongIds: Set<Long> = emptySet(),
    val selectedAlbumIds: Set<Long> = emptySet(),
    val selectedArtistIds: Set<Long> = emptySet(),
    val pendingCutSongIds: Set<Long> = emptySet(),
    val pendingCutSourceFolder: String = "",
    val webSearchSongId: Long? = null,
    val webSearchTarget: WebSearchTarget = WebSearchTarget.Tags,
    val webCandidates: List<WebTagCandidate> = emptyList(),
    val batchAutoMatchConfig: BatchAutoMatchConfig = BatchAutoMatchConfig(),
    val batchCorrectConfig: BatchCorrectConfig = BatchCorrectConfig(),
    val pendingWritePermissionSongIds: Set<Long> = emptySet(),
    val settings: SettingsState = SettingsState(),
    val snackbarMessage: String? = null
) {
    val visibleTabs: List<HomeTab>
        get() = HomeTab.entries.filter { tab -> settings.enabledTabs.contains(tab) }
}
