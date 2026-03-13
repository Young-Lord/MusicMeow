package moe.lyniko.musicmeow.compose.data

import android.content.ContentResolver
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import moe.lyniko.musicmeow.compose.model.CoverArtAction
import moe.lyniko.musicmeow.compose.model.EditableTag
import moe.lyniko.musicmeow.compose.model.FileItem
import moe.lyniko.musicmeow.compose.model.SettingsState
import moe.lyniko.musicmeow.compose.model.SongItem
import org.jaudiotagger.tag.TagOptionSingleton
import org.jaudiotagger.tag.reference.ID3V2Version
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStreamWriter
import java.nio.charset.Charset
import java.util.Locale
import kotlin.coroutines.resume
import org.jaudiotagger.audio.AudioFile
import org.jaudiotagger.audio.AudioFileIO
import org.jaudiotagger.tag.FieldKey
import org.jaudiotagger.tag.Tag
import org.jaudiotagger.tag.images.ArtworkFactory

class WritePermissionRequiredException(
    val songIds: Set<Long>,
    cause: Throwable? = null
) : IOException(cause?.message ?: "Write access to selected media is required", cause)

class DeviceMusicRepository {
    private val supportedAudioExtensions = setOf(
        "mp3", "flac", "ape", "wav", "m4a", "aac", "ogg", "opus", "wv", "tta", "mpc", "wma", "dsf", "dff"
    )

    suspend fun loadSongsMetadataOnly(context: Context, settings: SettingsState): List<SongItem> = withContext(Dispatchers.IO) {
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.ARTIST_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.RELATIVE_PATH
        )

        val items = mutableListOf<SongItem>()
        val resolver = context.contentResolver
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
        val ignoreDurationMs = settings.durationOfIgnoreMediasSec.coerceAtLeast(0) * 1000L
        val ignoredPaths = settings.dirpathOfIgnoreMedias
            .split(',', ';', '\n')
            .map { token -> token.trim() }
            .filter { token -> token.isNotEmpty() }

        resolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            "${MediaStore.Audio.Media.IS_MUSIC} != 0",
            null,
            sortOrder
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val pathCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val artistIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST_ID)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val modifiedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
            val mimeTypeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
            val displayNameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val relativePathCol = cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val title = cursor.getString(titleCol) ?: "Unknown title"
                val artist = cursor.getString(artistCol) ?: "Unknown artist"
                val album = cursor.getString(albumCol) ?: "Unknown album"
                val albumId = cursor.getLong(albumIdCol)
                val artistId = cursor.getLong(artistIdCol)
                val durationMs = cursor.getLong(durationCol)
                val modifiedSec = cursor.getLong(modifiedCol)
                val mimeType = if (mimeTypeCol >= 0) cursor.getString(mimeTypeCol) else null

                val dataPath = if (pathCol >= 0) cursor.getString(pathCol) else null
                val displayName = cursor.getString(displayNameCol) ?: title
                val relativePath = if (relativePathCol >= 0) cursor.getString(relativePathCol) else null
                val resolvedPath = when {
                    !dataPath.isNullOrBlank() -> dataPath
                    !relativePath.isNullOrBlank() -> "/storage/emulated/0/$relativePath$displayName"
                    else -> displayName
                }

                if (durationMs in 1 until ignoreDurationMs) continue
                if (settings.videoOfIgnoreMedias && mimeType?.startsWith("video/") == true) continue
                if (ignoredPaths.any { token -> resolvedPath.contains(token, ignoreCase = true) }) continue

                items += SongItem(
                    id = id,
                    title = title,
                    artist = artist,
                    album = album,
                    path = resolvedPath,
                    albumId = albumId,
                    artistId = artistId,
                    durationMs = durationMs,
                    modifiedSec = modifiedSec,
                    mimeType = mimeType,
                    tag = EditableTag(title = title, artist = artist, album = album),
                    tagLoaded = true
                )
            }
        }

        items
    }

    fun resolveSongIdFromUri(context: Context, uri: Uri): Long? {
        if (uri.scheme == ContentResolver.SCHEME_CONTENT) {
            val directId = runCatching { ContentUris.parseId(uri) }.getOrNull()
            if (directId != null && directId >= 0L) {
                return directId
            }

            if (DocumentsContract.isDocumentUri(context, uri)) {
                val documentId = runCatching { DocumentsContract.getDocumentId(uri) }.getOrNull()
                val parsedId = documentId
                    ?.split(':', limit = 2)
                    ?.getOrNull(1)
                    ?.toLongOrNull()
                    ?: documentId?.toLongOrNull()
                if (parsedId != null && parsedId >= 0L) {
                    return parsedId
                }
            }

            val queryId = runCatching {
                context.contentResolver.query(
                    uri,
                    arrayOf(MediaStore.Audio.Media._ID),
                    null,
                    null,
                    null
                )?.use { cursor ->
                    val idCol = cursor.getColumnIndex(MediaStore.Audio.Media._ID)
                    if (idCol >= 0 && cursor.moveToFirst()) {
                        cursor.getLong(idCol)
                    } else {
                        null
                    }
                }
            }.getOrNull()
            if (queryId != null) {
                return queryId
            }
        }

        return null
    }

    fun resolveSongPathFromUri(context: Context, uri: Uri): String? {
        if (uri.scheme == ContentResolver.SCHEME_FILE) {
            return uri.path
        }

        if (uri.scheme != ContentResolver.SCHEME_CONTENT) {
            return null
        }

        return runCatching {
            context.contentResolver.query(
                uri,
                arrayOf(
                    MediaStore.Audio.Media.DATA,
                    MediaStore.Audio.Media.RELATIVE_PATH,
                    MediaStore.Audio.Media.DISPLAY_NAME
                ),
                null,
                null,
                null
            )?.use { cursor ->
                val pathCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val relativePathCol = cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)
                val displayNameCol = cursor.getColumnIndex(MediaStore.Audio.Media.DISPLAY_NAME)
                if (!cursor.moveToFirst()) {
                    return@use null
                }

                val dataPath = if (pathCol >= 0) cursor.getString(pathCol) else null
                if (!dataPath.isNullOrBlank()) {
                    return@use dataPath
                }

                val relativePath = if (relativePathCol >= 0) cursor.getString(relativePathCol) else null
                val displayName = if (displayNameCol >= 0) cursor.getString(displayNameCol) else null
                if (!relativePath.isNullOrBlank() && !displayName.isNullOrBlank()) {
                    return@use "/storage/emulated/0/$relativePath$displayName"
                }

                null
            }
        }.getOrNull()
    }

    fun enrichSongTag(song: SongItem): SongItem {
        val file = resolveDirectFile(song.path) ?: return song
        val enriched = runCatching { readEditableTagFromFile(song, file) }.getOrNull() ?: return song
        return song.copy(
            title = enriched.title,
            artist = enriched.artist,
            album = enriched.album,
            tag = enriched
        )
    }

    suspend fun loadSongs(context: Context, settings: SettingsState): List<SongItem> = withContext(Dispatchers.IO) {
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DATA,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.ARTIST_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.DATE_MODIFIED,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.RELATIVE_PATH
        )

        val items = mutableListOf<SongItem>()
        val resolver = context.contentResolver
        val sortOrder = "${MediaStore.Audio.Media.TITLE} COLLATE NOCASE ASC"
        val ignoreDurationMs = settings.durationOfIgnoreMediasSec.coerceAtLeast(0) * 1000L
        val ignoredPaths = settings.dirpathOfIgnoreMedias
            .split(',', ';', '\n')
            .map { token -> token.trim() }
            .filter { token -> token.isNotEmpty() }

        resolver.query(
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            "${MediaStore.Audio.Media.IS_MUSIC} != 0",
            null,
            sortOrder
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
            val pathCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
            val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
            val artistIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST_ID)
            val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
            val modifiedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_MODIFIED)
            val mimeTypeCol = cursor.getColumnIndex(MediaStore.Audio.Media.MIME_TYPE)
            val displayNameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
            val relativePathCol = cursor.getColumnIndex(MediaStore.Audio.Media.RELATIVE_PATH)

            while (cursor.moveToNext()) {
                val id = cursor.getLong(idCol)
                val title = cursor.getString(titleCol) ?: "Unknown title"
                val artist = cursor.getString(artistCol) ?: "Unknown artist"
                val album = cursor.getString(albumCol) ?: "Unknown album"
                val albumId = cursor.getLong(albumIdCol)
                val artistId = cursor.getLong(artistIdCol)
                val durationMs = cursor.getLong(durationCol)
                val modifiedSec = cursor.getLong(modifiedCol)
                val mimeType = if (mimeTypeCol >= 0) cursor.getString(mimeTypeCol) else null

                val dataPath = if (pathCol >= 0) cursor.getString(pathCol) else null
                val displayName = cursor.getString(displayNameCol) ?: title
                val relativePath = if (relativePathCol >= 0) cursor.getString(relativePathCol) else null
                val resolvedPath = when {
                    !dataPath.isNullOrBlank() -> dataPath
                    !relativePath.isNullOrBlank() -> "/storage/emulated/0/$relativePath$displayName"
                    else -> displayName
                }

                if (durationMs in 1 until ignoreDurationMs) {
                    continue
                }
                if (settings.videoOfIgnoreMedias && mimeType?.startsWith("video/") == true) {
                    continue
                }
                if (ignoredPaths.any { token -> resolvedPath.contains(token, ignoreCase = true) }) {
                    continue
                }

                val seedSong = SongItem(
                    id = id,
                    title = title,
                    artist = artist,
                    album = album,
                    path = resolvedPath,
                    albumId = albumId,
                    artistId = artistId,
                    durationMs = durationMs,
                    modifiedSec = modifiedSec,
                    mimeType = mimeType,
                    tag = EditableTag(
                        title = title,
                        artist = artist,
                        album = album
                    ),
                    tagLoaded = true
                )

                val enriched = resolveDirectFile(resolvedPath)
                    ?.let { file -> runCatching { readEditableTagFromFile(seedSong, file) }.getOrNull() }

                items += if (enriched == null) {
                    seedSong
                } else {
                    seedSong.copy(
                        title = enriched.title,
                        artist = enriched.artist,
                        album = enriched.album,
                        tag = enriched,
                        tagLoaded = true
                    )
                }
            }
        }

        items
    }

    suspend fun loadFolder(path: String): List<FileItem> = withContext(Dispatchers.IO) {
        val targetPath = when {
            path.isBlank() -> defaultFolderPath()
            else -> path
        }

        if (targetPath == "/") {
            rootCandidates().map { file ->
                FileItem(
                    id = file.absolutePath.hashCode().toLong(),
                    name = file.absolutePath,
                    path = file.absolutePath,
                    isDirectory = true,
                    size = 0L,
                    modifiedMs = file.lastModified()
                )
            }
        } else {
            val folder = File(targetPath)
            val children = folder.listFiles().orEmpty()
                .asSequence()
                .filter { file ->
                    file.canRead() && !file.isHidden && (file.isDirectory || isSupportedAudioFile(file))
                }
                .sortedWith(compareBy<File> { !it.isDirectory }.thenBy { it.name.lowercase(Locale.getDefault()) })
                .toList()

            children.map { file ->
                FileItem(
                    id = file.absolutePath.hashCode().toLong(),
                    name = file.name,
                    path = file.absolutePath,
                    isDirectory = file.isDirectory,
                    size = file.length(),
                    modifiedMs = file.lastModified()
                )
            }
        }
    }

    fun defaultFolderPath(): String {
        return rootCandidates().firstOrNull()?.absolutePath ?: "/"
    }

    fun parentFolder(path: String): String? {
        if (path.isBlank() || path == "/") {
            return null
        }
        return File(path).parentFile?.absolutePath ?: "/"
    }

    fun parseFromFileName(song: SongItem, pattern: String): EditableTag {
        val segments = parseFilenamePattern(pattern, forParsing = true)
        val baseName = File(song.path).nameWithoutExtension.trim()
        val regexPattern = buildString {
            append("^")
            val tokenSegments = segments.filterIsInstance<FilenamePatternSegment.Token>()
            var tokenIndex = 0
            segments.forEach { segment ->
                when (segment) {
                    is FilenamePatternSegment.Literal -> append(Regex.escape(segment.value))
                    is FilenamePatternSegment.Token -> {
                        tokenIndex += 1
                        val isLastToken = tokenIndex == tokenSegments.size
                        append(if (isLastToken) "(.+)" else "(.+?)")
                    }
                }
            }
            append("$")
        }

        val match = Regex(regexPattern).matchEntire(baseName)
            ?: throw IOException("Filename does not match the configured format")

        var groupIndex = 1
        var title = song.tag.title
        var artist = song.tag.artist
        var album = song.tag.album
        var disc = song.tag.disc
        var track = song.tag.track
        var year = song.tag.year
        var comment = song.tag.comment
        var albumArtist = song.tag.albumArtist

        segments.forEach { segment ->
            if (segment is FilenamePatternSegment.Token) {
                val value = match.groupValues.getOrNull(groupIndex).orEmpty().trim()
                groupIndex += 1
                when (segment.id) {
                    1 -> title = value
                    2 -> artist = value
                    3 -> album = value
                    4 -> disc = value
                    5 -> track = value
                    6 -> year = value
                    7 -> comment = value
                    8 -> albumArtist = value
                    else -> Unit
                }
            }
        }

        return song.tag.copy(
            title = title,
            artist = artist,
            album = album,
            disc = disc,
            track = track,
            year = year,
            comment = comment,
            albumArtist = albumArtist
        )
    }

    suspend fun readSongTag(context: Context, song: SongItem): EditableTag = withContext(Dispatchers.IO) {
        val directFile = resolveDirectFile(song.path)
        if (directFile != null) {
            return@withContext readEditableTagFromFile(song, directFile)
        }

        val tempFile = copyToTempFile(context, song.mediaStoreUri(), song.path)
        try {
            readEditableTagFromFile(song, tempFile)
        } finally {
            tempFile.delete()
        }
    }

    suspend fun readLocalSongTag(path: String, seedTitle: String, seedArtist: String, seedAlbum: String): EditableTag =
        withContext(Dispatchers.IO) {
            val file = resolveDirectFile(path) ?: throw IOException("Unable to access file")
            val seedSong = SongItem(
                id = -1L,
                title = seedTitle,
                artist = seedArtist,
                album = seedAlbum,
                path = path,
                albumId = 0L,
                artistId = 0L,
                durationMs = 0L,
                modifiedSec = (file.lastModified() / 1000L).coerceAtLeast(0L),
                mimeType = null,
                tag = EditableTag(title = seedTitle, artist = seedArtist, album = seedAlbum),
                isLocal = true
            )
            runCatching {
                readEditableTagFromFile(seedSong, file)
            }.onFailure { error ->
                Log.e("DeviceMusicRepository", "Failed to read local tag: ${file.absolutePath}", error)
            }.getOrThrow()
        }

    suspend fun readLocalDurationMs(path: String): Long? = withContext(Dispatchers.IO) {
        val file = resolveDirectFile(path) ?: return@withContext null
        val durationFromHeader = runCatching {
            val audioFile = org.jaudiotagger.audio.AudioFileIO.read(file)
            val seconds = audioFile.audioHeader?.trackLength ?: 0
            if (seconds > 0) seconds * 1000L else null
        }.onFailure { error ->
            Log.w("DeviceMusicRepository", "Header duration failed: ${file.absolutePath}", error)
        }.getOrNull()

        if (durationFromHeader == null || durationFromHeader <= 0L) {
            Log.w("DeviceMusicRepository", "Duration still unknown: ${file.absolutePath}")
        }
        return@withContext durationFromHeader
    }

    fun writeLocalSongTag(song: SongItem, editedTag: EditableTag, settings: SettingsState): EditableTag {
        val file = resolveDirectFile(song.path) ?: throw IOException("Unable to access file")
        val preparedTag = prepareTagForWrite(song, editedTag, settings)
        writeTagToFile(file, preparedTag, settings)
        return readEditableTagFromFile(song.copy(tag = preparedTag), file)
    }

    suspend fun writeSongTag(
        context: Context,
        song: SongItem,
        editedTag: EditableTag,
        settings: SettingsState
    ): EditableTag =
        withContext(Dispatchers.IO) {
            val preparedTag = prepareTagForWrite(song, editedTag, settings)
            val directFile = resolveDirectFile(song.path)
            if (directFile != null && directFile.canWrite()) {
                writeTagToFile(directFile, preparedTag, settings)
                saveLrcIfNeeded(directFile, song, preparedTag, settings)
                return@withContext readEditableTagFromFile(song.copy(tag = preparedTag), directFile)
            }

            val tempFile = copyToTempFile(context, song.mediaStoreUri(), song.path)
            try {
                writeTagToFile(tempFile, preparedTag, settings)
                copyTempFileBackToMediaUri(context, tempFile, song)

                resolveDirectFile(song.path)?.let { direct ->
                    saveLrcIfNeeded(direct, song, preparedTag, settings)
                }

                readEditableTagFromFile(song.copy(tag = preparedTag), tempFile)
            } finally {
                tempFile.delete()
            }
        }

    suspend fun scanSongs(context: Context, paths: List<String>) {
        val validPaths = paths.filter { path -> path.isNotBlank() && File(path).exists() }
        if (validPaths.isEmpty()) {
            return
        }

        withContext(Dispatchers.IO) {
            suspendCancellableCoroutine { continuation ->
                MediaScannerConnection.scanFile(
                    context,
                    validPaths.toTypedArray(),
                    null
                ) { _, _ ->
                    if (continuation.isActive) {
                        continuation.resume(Unit)
                    }
                }
            }
        }
    }

    suspend fun renameSongFile(
        context: Context,
        song: SongItem,
        pattern: String,
        renameLinkedFiles: Boolean
    ): String = withContext(Dispatchers.IO) {
        val segments = parseFilenamePattern(pattern, forParsing = false)
        val oldFile = File(song.path)
        val extension = oldFile.extension
        val newBaseName = formatFilenameByPattern(song, segments)
        if (newBaseName.isBlank()) {
            throw IOException("Filename pattern generated an empty file name")
        }
        val newFileName = if (extension.isBlank()) newBaseName else "$newBaseName.$extension"

        renameSongFileToName(context, song, newFileName, renameLinkedFiles)
    }

    suspend fun renameSongFileByName(
        context: Context,
        song: SongItem,
        newFileName: String,
        renameLinkedFiles: Boolean
    ): String = withContext(Dispatchers.IO) {
        renameSongFileToName(context, song, newFileName, renameLinkedFiles)
    }

    suspend fun saveLyricToLrcFile(
        song: SongItem,
        lyric: String,
        settings: SettingsState,
        overwrite: Boolean = true
    ): String? = withContext(Dispatchers.IO) {
        val normalized = lyric.trim()
        if (normalized.isEmpty()) {
            return@withContext null
        }

        val audioFile = resolveDirectFile(song.path) ?: File(song.path)
        val outputDir = when (settings.lrcFilesSaveDirectoryMode) {
            "Lyrics folder" -> File(audioFile.parentFile ?: return@withContext null, "Lyrics")
            else -> audioFile.parentFile ?: return@withContext null
        }
        if (!outputDir.exists()) {
            outputDir.mkdirs()
        }

        val fileBaseName = when (settings.lrcFilesFilenameFormatMode) {
            "Title only" -> sanitizeFileName(song.tag.title.ifBlank { song.title })
            "Source filename" -> sanitizeFileName(audioFile.nameWithoutExtension)
            else -> sanitizeFileName("${song.tag.artist.ifBlank { song.artist }} - ${song.tag.title.ifBlank { song.title }}")
        }

        val lrcFile = File(outputDir, "$fileBaseName.lrc")
        if (lrcFile.exists() && !overwrite) {
            return@withContext lrcFile.absolutePath
        }

        val charset = when (settings.lrcFilesEncoding) {
            "UTF-16LE" -> Charset.forName("UTF-16LE")
            "GBK" -> Charset.forName("GBK")
            else -> Charsets.UTF_8
        }

        try {
            OutputStreamWriter(lrcFile.outputStream(), charset).use { writer ->
                writer.write(normalized)
            }
            lrcFile.absolutePath
        } catch (error: Throwable) {
            if (isWriteAccessError(error)) {
                throw WritePermissionRequiredException(setOf(song.id), error)
            }
            throw error
        }
    }

    suspend fun importLyricFromLrcFile(song: SongItem, settings: SettingsState): String? = withContext(Dispatchers.IO) {
        val audioFile = resolveDirectFile(song.path) ?: File(song.path)
        val fileBaseName = when (settings.lrcFilesFilenameFormatMode) {
            "Title only" -> sanitizeFileName(song.tag.title.ifBlank { song.title })
            "Source filename" -> sanitizeFileName(audioFile.nameWithoutExtension)
            else -> sanitizeFileName("${song.tag.artist.ifBlank { song.artist }} - ${song.tag.title.ifBlank { song.title }}")
        }

        val candidates = buildList {
            val sameDir = File(audioFile.parentFile ?: return@buildList, "$fileBaseName.lrc")
            val lyricsDir = File(audioFile.parentFile ?: return@buildList, "Lyrics/$fileBaseName.lrc")
            if (settings.lrcFilesSaveDirectoryMode == "Lyrics folder") {
                add(lyricsDir)
                add(sameDir)
            } else {
                add(sameDir)
                add(lyricsDir)
            }
        }

        val charset = when (settings.lrcFilesEncoding) {
            "UTF-16LE" -> Charset.forName("UTF-16LE")
            "GBK" -> Charset.forName("GBK")
            else -> Charsets.UTF_8
        }

        candidates.firstOrNull { file -> file.exists() && file.isFile }?.let { lrcFile ->
            return@withContext runCatching {
                lrcFile.inputStream().bufferedReader(charset).use { reader -> reader.readText() }
            }.getOrNull()?.trimEnd()
        }
        null
    }

    suspend fun saveCoverAsFile(
        song: SongItem,
        bytes: ByteArray,
        mimeType: String
    ): String = withContext(Dispatchers.IO) {
        if (bytes.isEmpty()) {
            throw IOException("Cover image data is empty")
        }

        val audioFile = resolveDirectFile(song.path) ?: File(song.path)
        val parent = audioFile.parentFile ?: throw IOException("Song folder is unavailable")
        val extension = when {
            mimeType.contains("png", ignoreCase = true) -> "png"
            mimeType.contains("webp", ignoreCase = true) -> "webp"
            else -> "jpg"
        }
        val coverFile = File(parent, "${audioFile.nameWithoutExtension}.$extension")

        try {
            coverFile.outputStream().use { output ->
                output.write(bytes)
            }
            coverFile.absolutePath
        } catch (error: Throwable) {
            if (isWriteAccessError(error)) {
                throw WritePermissionRequiredException(setOf(song.id), error)
            }
            throw error
        }
    }

    fun createWriteRequestIntentSender(context: Context, songIds: Collection<Long>): IntentSender? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) {
            return null
        }
        val uris = songIds
            .distinct()
            .map { id -> ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id) }
        if (uris.isEmpty()) {
            return null
        }
        return MediaStore.createWriteRequest(context.contentResolver, uris).intentSender
    }

    fun validateFilenamePattern(pattern: String, forParsing: Boolean) {
        parseFilenamePattern(pattern, forParsing)
    }

    private fun readEditableTagFromFile(song: SongItem, file: File): EditableTag {
        val audioFile = AudioFileIO.read(file)
        val tag = audioFile.ensureWritableTag()
        val artwork = runCatching { tag.firstArtwork }.getOrNull()
        return song.tag.copy(
            title = readField(tag, FieldKey.TITLE, song.title),
            artist = readField(tag, FieldKey.ARTIST, song.artist),
            album = readField(tag, FieldKey.ALBUM, song.album),
            albumArtist = readField(tag, FieldKey.ALBUM_ARTIST),
            year = readField(tag, FieldKey.YEAR),
            track = readField(tag, FieldKey.TRACK),
            disc = readField(tag, FieldKey.DISC_NO),
            genre = readField(tag, FieldKey.GENRE),
            composer = readField(tag, FieldKey.COMPOSER),
            lyricist = readField(tag, FieldKey.LYRICIST),
            comment = readField(tag, FieldKey.COMMENT),
            lyric = readField(tag, FieldKey.LYRICS),
            coverArtAction = CoverArtAction.Keep,
            coverArtBytes = artwork?.binaryData,
            coverArtMimeType = artwork?.mimeType.orEmpty()
        )
    }

    fun readCoverArtOnly(path: String): ByteArray? {
        val file = resolveDirectFile(path) ?: return null
        return runCatching {
            val audioFile = AudioFileIO.read(file)
            val tag = audioFile.tagOrCreateDefault
            tag.firstArtwork?.binaryData
        }.getOrNull()
    }

    private fun writeTagToFile(file: File, editedTag: EditableTag, settings: SettingsState) {
        configureWriteOptions(settings)
        val audioFile = AudioFileIO.read(file)
        val tag = audioFile.ensureWritableTag()

        setOrDelete(tag, FieldKey.TITLE, editedTag.title)
        setOrDelete(tag, FieldKey.ARTIST, editedTag.artist)
        setOrDelete(tag, FieldKey.ALBUM, editedTag.album)
        setOrDelete(tag, FieldKey.ALBUM_ARTIST, editedTag.albumArtist)
        setOrDelete(tag, FieldKey.YEAR, editedTag.year)
        setOrDelete(tag, FieldKey.TRACK, editedTag.track)
        setOrDelete(tag, FieldKey.DISC_NO, editedTag.disc)
        setOrDelete(tag, FieldKey.GENRE, editedTag.genre)
        setOrDelete(tag, FieldKey.COMPOSER, editedTag.composer)
        setOrDelete(tag, FieldKey.LYRICIST, editedTag.lyricist)
        setOrDelete(tag, FieldKey.COMMENT, editedTag.comment)
        setOrDelete(tag, FieldKey.LYRICS, editedTag.lyric)

        when (editedTag.coverArtAction) {
            CoverArtAction.Keep -> Unit
            CoverArtAction.Remove -> runCatching { tag.deleteArtworkField() }
            CoverArtAction.Replace -> {
                runCatching { tag.deleteArtworkField() }
                val bytes = editedTag.coverArtBytes
                if (bytes != null && bytes.isNotEmpty()) {
                    val artwork = ArtworkFactory.getNew()
                    artwork.binaryData = bytes
                    artwork.mimeType = editedTag.coverArtMimeType.ifBlank { "image/jpeg" }
                    tag.setField(artwork)
                }
            }
        }

        audioFile.commit()
    }

    private fun configureWriteOptions(settings: SettingsState) {
        val options = TagOptionSingleton.getInstance()
        options.setAndroid(true)
        options.setId3v2PaddingWillShorten(true)
        when (settings.id3v2Mode) {
            "ID3v2.3" -> options.setID3V2Version(ID3V2Version.ID3_V23)
            "ID3v2.4" -> options.setID3V2Version(ID3V2Version.ID3_V24)
            else -> Unit
        }
    }

    private fun prepareTagForWrite(song: SongItem, editedTag: EditableTag, settings: SettingsState): EditableTag {
        val extension = File(song.path).extension.lowercase(Locale.getDefault())
        if (!settings.allowEditDffFileTags && extension == "dff") {
            throw IOException("DFF tag editing is disabled in settings")
        }

        val normalizedArtist = normalizeArtists(editedTag.artist, settings.connectorsArtists)
        val normalizedComment = normalizeComment(editedTag.comment, settings.allowCommentTagWrite163key)
        val normalizedLyric = normalizeLyric(editedTag.lyric, settings)

        var normalizedTag = editedTag.copy(
            artist = normalizedArtist,
            comment = normalizedComment,
            lyric = normalizedLyric
        )

        if (
            normalizedTag.coverArtAction == CoverArtAction.Replace &&
            !settings.forceReplaceAlbumArt &&
            song.tag.coverArtBytes != null
        ) {
            normalizedTag = normalizedTag.copy(
                coverArtAction = CoverArtAction.Keep,
                coverArtBytes = song.tag.coverArtBytes,
                coverArtMimeType = song.tag.coverArtMimeType
            )
        }

        if (normalizedTag.coverArtAction == CoverArtAction.Replace) {
            normalizedTag = normalizeCoverArtForSettings(normalizedTag, settings)
        }

        return normalizedTag
    }

    private fun normalizeArtists(artist: String, connector: String): String {
        val cleaned = artist.trim()
        if (cleaned.isBlank()) {
            return ""
        }
        val connectorSafe = connector.ifBlank { "/" }
        val parts = cleaned.split(Regex("\\s*[,;/|&]+\\s*"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        return if (parts.isEmpty()) cleaned else parts.joinToString(connectorSafe)
    }

    private fun normalizeComment(comment: String, allowCommentTagWrite163key: Boolean): String {
        if (allowCommentTagWrite163key) {
            return comment
        }
        return comment.replace(Regex("(?i)\\b163\\s*key[:：]?"), "").trim()
    }

    private fun normalizeLyric(lyric: String, settings: SettingsState): String {
        var output = lyric

        if (settings.deleteLyricHeadTags) {
            output = output.lineSequence()
                .filterNot { line -> Regex("^\\[(ar|ti|al|by|offset|re|ve):.*]$", RegexOption.IGNORE_CASE).matches(line.trim()) }
                .joinToString("\n")
        }

        if (settings.removeLyricTimeTag) {
            output = output.replace(Regex("\\[(\\d{1,2}):(\\d{2})(?:\\.(\\d{1,3}))?]"), "")
        } else if (settings.reformatLyricTimeTag) {
            output = output.replace(Regex("\\[(\\d{1,2}):(\\d{1,2})(?:\\.(\\d{1,3}))?]")) { match ->
                val minute = match.groupValues[1].toIntOrNull() ?: return@replace match.value
                val second = match.groupValues[2].toIntOrNull() ?: return@replace match.value
                if (second !in 0..59) {
                    return@replace match.value
                }
                val fractionRaw = match.groupValues.getOrNull(3).orEmpty()
                val fraction = when {
                    fractionRaw.isBlank() -> "00"
                    fractionRaw.length == 1 -> "${fractionRaw}0"
                    else -> fractionRaw.take(2)
                }
                "[%02d:%02d.%s]".format(Locale.getDefault(), minute, second, fraction)
            }
        }

        if (settings.deleteLyricBlankTextLines) {
            output = output.lineSequence()
                .filter { line -> line.trim().isNotEmpty() }
                .joinToString("\n")
        }

        return output.trimEnd()
    }

    private fun normalizeCoverArtForSettings(tag: EditableTag, settings: SettingsState): EditableTag {
        val sourceBytes = tag.coverArtBytes ?: return tag
        if (sourceBytes.isEmpty()) {
            return tag
        }

        val normalizedMime = normalizeMimeForLimit(tag.coverArtMimeType, settings.pictureInFileTagsFormatLimit)
        val maxBytes = settings.pictureInFileTagsSizeLimitKb.coerceAtLeast(1) * 1024
        val resized = enforceImageLimit(sourceBytes, normalizedMime, maxBytes)

        return tag.copy(
            coverArtBytes = resized,
            coverArtMimeType = normalizedMime
        )
    }

    private fun normalizeMimeForLimit(inputMime: String, formatLimit: String): String {
        val normalizedInput = inputMime.lowercase(Locale.getDefault())
        return when (formatLimit) {
            "JPEG" -> "image/jpeg"
            "PNG" -> "image/png"
            "JPEG+PNG" -> {
                when {
                    normalizedInput.contains("png") -> "image/png"
                    normalizedInput.contains("jpeg") || normalizedInput.contains("jpg") -> "image/jpeg"
                    else -> "image/jpeg"
                }
            }

            else -> {
                when {
                    normalizedInput.contains("png") -> "image/png"
                    normalizedInput.contains("jpeg") || normalizedInput.contains("jpg") -> "image/jpeg"
                    else -> "image/jpeg"
                }
            }
        }
    }

    private fun enforceImageLimit(bytes: ByteArray, mimeType: String, maxBytes: Int): ByteArray {
        if (bytes.size <= maxBytes) {
            return bytes
        }

        val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return bytes
        var bitmap = decoded
        var best = bytes
        var quality = 95
        repeat(8) {
            val stream = java.io.ByteArrayOutputStream()
            if (mimeType == "image/png") {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, stream)
            } else {
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality, stream)
            }
            val candidate = stream.toByteArray()
            if (candidate.size < best.size) {
                best = candidate
            }
            if (candidate.size <= maxBytes) {
                return candidate
            }

            if (mimeType != "image/png" && quality > 45) {
                quality -= 10
            } else {
                val width = (bitmap.width * 0.82f).toInt().coerceAtLeast(64)
                val height = (bitmap.height * 0.82f).toInt().coerceAtLeast(64)
                bitmap = Bitmap.createScaledBitmap(bitmap, width, height, true)
            }
        }
        return best
    }

    private fun saveLrcIfNeeded(file: File, song: SongItem, tag: EditableTag, settings: SettingsState) {
        if (!settings.allowSaveLrcFileWhileSaveFileTags) {
            return
        }
        val lyric = tag.lyric.trim()
        if (lyric.isEmpty()) {
            return
        }

        val outputDir = when (settings.lrcFilesSaveDirectoryMode) {
            "Lyrics folder" -> File(file.parentFile ?: return, "Lyrics")
            else -> file.parentFile ?: return
        }
        if (!outputDir.exists()) {
            outputDir.mkdirs()
        }

        val fileBaseName = when (settings.lrcFilesFilenameFormatMode) {
            "Title only" -> sanitizeFileName(tag.title.ifBlank { song.title })
            "Source filename" -> sanitizeFileName(file.nameWithoutExtension)
            else -> sanitizeFileName("${tag.artist.ifBlank { song.artist }} - ${tag.title.ifBlank { song.title }}")
        }
        val lrcFile = File(outputDir, "$fileBaseName.lrc")
        val charset = when (settings.lrcFilesEncoding) {
            "UTF-16LE" -> Charset.forName("UTF-16LE")
            "GBK" -> Charset.forName("GBK")
            else -> Charsets.UTF_8
        }

        OutputStreamWriter(lrcFile.outputStream(), charset).use { writer ->
            writer.write(lyric)
        }
    }

    private fun sanitizeFileName(input: String): String {
        val sanitized = input.replace(Regex("[\\\\/:*?\"<>|]"), "_").trim()
        return sanitized.ifEmpty { "lyrics" }
    }

    private sealed interface FilenamePatternSegment {
        data class Literal(val value: String) : FilenamePatternSegment
        data class Token(val id: Int) : FilenamePatternSegment
    }

    private fun parseFilenamePattern(pattern: String, forParsing: Boolean): List<FilenamePatternSegment> {
        val trimmed = pattern.trim()
        if (trimmed.isEmpty()) {
            throw IOException("Filename format cannot be empty")
        }
        if (Regex("@\\d{2,}").containsMatchIn(trimmed)) {
            throw IOException("Filename format has invalid parameter")
        }
        if (Regex("@[^0-8]").containsMatchIn(trimmed)) {
            throw IOException("Filename format has unsupported parameter")
        }

        val tokenRegex = Regex("@([0-8])")
        val segments = mutableListOf<FilenamePatternSegment>()
        var index = 0
        tokenRegex.findAll(trimmed).forEach { match ->
            if (match.range.first > index) {
                segments += FilenamePatternSegment.Literal(trimmed.substring(index, match.range.first))
            }
            segments += FilenamePatternSegment.Token(match.groupValues[1].toInt())
            index = match.range.last + 1
        }
        if (index < trimmed.length) {
            segments += FilenamePatternSegment.Literal(trimmed.substring(index))
        }

        val tokens = segments.filterIsInstance<FilenamePatternSegment.Token>().map { token -> token.id }
        if (tokens.isEmpty()) {
            throw IOException("Filename format must contain at least one parameter")
        }
        if (forParsing && tokens.contains(0)) {
            throw IOException("@0 cannot be used when parsing from filename")
        }

        val nonZeroTokens = tokens.filter { token -> token != 0 }
        if (nonZeroTokens.isEmpty()) {
            throw IOException("Filename format has no usable fields")
        }
        if (nonZeroTokens.size != nonZeroTokens.toSet().size) {
            throw IOException("Filename format parameters cannot be duplicated")
        }

        val tokenPositions = segments.indices.filter { indexAt -> segments[indexAt] is FilenamePatternSegment.Token }
        if (tokenPositions.zipWithNext().any { (left, right) -> right == left + 1 }) {
            throw IOException("Filename format parameters cannot be adjacent")
        }

        return segments
    }

    private fun formatFilenameByPattern(song: SongItem, segments: List<FilenamePatternSegment>): String {
        val tag = song.tag
        val generated = buildString {
            segments.forEach { segment ->
                when (segment) {
                    is FilenamePatternSegment.Literal -> append(segment.value)
                    is FilenamePatternSegment.Token -> {
                        val value = when (segment.id) {
                            1 -> tag.title.ifBlank { song.title }
                            2 -> tag.artist.ifBlank { song.artist }
                            3 -> tag.album.ifBlank { song.album }
                            4 -> tag.disc
                            5 -> tag.track
                            6 -> tag.year
                            7 -> tag.comment
                            8 -> tag.albumArtist
                            else -> ""
                        }
                        append(value)
                    }
                }
            }
        }

        return sanitizeFileName(
            generated
                .replace(Regex("\\s+"), " ")
                .trim()
        )
    }

    private fun renameRelatedAssets(oldFile: File, newFile: File) {
        val parent = oldFile.parentFile ?: return
        val oldBase = oldFile.nameWithoutExtension
        val newBase = newFile.nameWithoutExtension
        if (oldBase.equals(newBase, ignoreCase = true)) {
            return
        }

        val supportedExtensions = setOf("lrc", "jpg", "jpeg", "png", "webp")
        parent.listFiles().orEmpty().forEach { sibling ->
            if (!sibling.isFile) {
                return@forEach
            }
            if (!sibling.nameWithoutExtension.equals(oldBase, ignoreCase = true)) {
                return@forEach
            }
            val extension = sibling.extension
            if (!supportedExtensions.contains(extension.lowercase(Locale.getDefault()))) {
                return@forEach
            }
            val target = File(parent, "$newBase.$extension")
            if (target.exists()) {
                return@forEach
            }
            runCatching { sibling.renameTo(target) }
        }
    }

    private fun renameSongFileToName(
        context: Context,
        song: SongItem,
        rawNewFileName: String,
        renameLinkedFiles: Boolean
    ): String {
        val newFileName = sanitizeFileName(rawNewFileName)
        if (newFileName.isBlank()) {
            throw IOException("Target filename is empty")
        }

        val oldFile = File(song.path)
        if (oldFile.name == newFileName) {
            return song.path
        }

        val directFile = resolveDirectFile(song.path)
        if (directFile != null && directFile.parentFile != null) {
            val target = File(directFile.parentFile, newFileName)
            if (target.exists()) {
                throw IOException("Target file already exists: ${target.name}")
            }
            if (!directFile.renameTo(target)) {
                throw IOException("Unable to rename ${directFile.name}")
            }
            if (renameLinkedFiles) {
                renameRelatedAssets(directFile, target)
            }
            return target.absolutePath
        }

        return try {
            val values = ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, newFileName)
            }
            val updatedRows = context.contentResolver.update(song.mediaStoreUri(), values, null, null)
            if (updatedRows <= 0) {
                throw IOException("Unable to rename file through MediaStore")
            }
            song.path
        } catch (error: Throwable) {
            if (isWriteAccessError(error)) {
                throw WritePermissionRequiredException(setOf(song.id), error)
            }
            throw error
        }
    }

    private fun copyTempFileBackToMediaUri(context: Context, tempFile: File, song: SongItem) {
        val mediaUri = song.mediaStoreUri()
        try {
            val resolver = context.contentResolver
            val writeWithFd = runCatching {
                resolver.openFileDescriptor(mediaUri, "rw")?.use { pfd ->
                    FileOutputStream(pfd.fileDescriptor).use { output ->
                        tempFile.inputStream().use { input ->
                            input.copyTo(output)
                        }
                    }
                    true
                }
            }.getOrDefault(false)

            if (writeWithFd == true) {
                return
            }

            resolver.openOutputStream(mediaUri, "w")?.use { output ->
                tempFile.inputStream().use { input ->
                    input.copyTo(output)
                }
            } ?: throw IOException("Unable to open output stream for ${song.path}")
        } catch (error: Throwable) {
            if (isWriteAccessError(error)) {
                throw WritePermissionRequiredException(setOf(song.id), error)
            }
            throw error
        }
    }

    private fun isWriteAccessError(error: Throwable): Boolean {
        if (error is SecurityException) {
            return true
        }
        if (error is FileNotFoundException) {
            return true
        }
        val message = error.message.orEmpty().lowercase(Locale.getDefault())
        if (message.contains("permission denied") || message.contains("no access to content://media")) {
            return true
        }
        val cause = error.cause
        return if (cause != null && cause !== error) isWriteAccessError(cause) else false
    }

    private fun setOrDelete(tag: Tag, key: FieldKey, value: String) {
        val normalized = value.trim()
        runCatching {
            if (normalized.isBlank()) {
                tag.deleteField(key)
            } else {
                tag.setField(key, normalized)
            }
        }
    }

    private fun readField(tag: Tag, key: FieldKey, fallback: String = ""): String {
        val value = runCatching { tag.getFirst(key).trim() }.getOrDefault("")
        return if (value.isBlank()) fallback else value
    }

    private fun resolveDirectFile(path: String): File? {
        val file = File(path)
        return if (file.exists() && file.canRead()) file else null
    }

    fun resolveDirectFilePublic(path: String): File? {
        return resolveDirectFile(path)
    }

    fun isSupportedAudioPath(path: String): Boolean {
        return isSupportedAudioFile(File(path))
    }

    private fun copyToTempFile(context: Context, mediaUri: Uri, sourcePath: String): File {
        val extension = File(sourcePath).extension.ifBlank { "tmp" }
        val tempFile = File.createTempFile("tag_rw_", ".$extension", context.cacheDir)
        context.contentResolver.openInputStream(mediaUri)?.use { input ->
            tempFile.outputStream().use { output ->
                input.copyTo(output)
            }
        } ?: throw IOException("Unable to open input stream for $sourcePath")
        return tempFile
    }

    private fun SongItem.mediaStoreUri(): Uri {
        return ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)
    }

    private fun AudioFile.ensureWritableTag(): Tag {
        val existing = this.tag
        if (existing != null) {
            return existing
        }
        val created = this.createDefaultTag()
        this.tag = created
        return created
    }

    private fun rootCandidates(): List<File> {
        val candidates = linkedSetOf<File>()
        candidates += File("/storage/emulated/0")
        candidates += Environment.getExternalStorageDirectory()
        candidates += File("/sdcard")
        candidates += File("/storage")
        return candidates.filter { file -> file.exists() && file.canRead() }
    }

    private fun isSupportedAudioFile(file: File): Boolean {
        val extension = file.extension.lowercase(Locale.getDefault())
        return supportedAudioExtensions.contains(extension)
    }
}
