package moe.lyniko.musicmeow.compose

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.SystemClock
import android.util.Log
import android.widget.Toast
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import moe.lyniko.musicmeow.BuildConfig
import moe.lyniko.musicmeow.SongDetailActivity
import moe.lyniko.musicmeow.compose.data.DeviceMusicRepository
import moe.lyniko.musicmeow.compose.model.EditableTag
import moe.lyniko.musicmeow.compose.model.SongItem

object ShareProxyWorker {
    private const val LOG_TAG = "ShareProxy"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val repository = DeviceMusicRepository()

    fun handleIntent(context: Context, intent: Intent) {
        val appContext = context.applicationContext
        val sharedUri = extractSharedAudioUri(intent)
        if (sharedUri == null) {
            Log.w(LOG_TAG, "No shared uri in intent action=${intent.action}")
            return
        }
        Log.d(LOG_TAG, "Handle share intent action=${intent.action} uri=$sharedUri flags=0x${Integer.toHexString(intent.flags)}")
        scope.launch {
            if (!hasLibraryPermission(appContext)) {
                Log.w(LOG_TAG, "Missing library permission, forwarding without seed")
                startDetail(appContext, intent, seedToken = null, songId = null)
                return@launch
            }

            val seedSong = resolveSharedSeed(appContext, sharedUri)
            if (seedSong == null) {
                Log.e(LOG_TAG, "Seed resolve failed for uri=$sharedUri; forwarding with uri")
                withContext(Dispatchers.Main) {
                    Toast.makeText(appContext, "Unable to pre-load cover; opening with shared uri", Toast.LENGTH_SHORT).show()
                }
                startDetail(appContext, intent, seedToken = null, songId = null)
                return@launch
            }

            val seedToken = SystemClock.elapsedRealtimeNanos()
            DetailSeedCache.store(token = seedToken, song = seedSong)
            Log.d(LOG_TAG, "Seed ready id=${seedSong.id} token=$seedToken path=${seedSong.path}")
            startDetail(appContext, intent, seedToken = seedToken, songId = seedSong.id)
        }
    }

    private suspend fun resolveSharedSeed(context: Context, uri: Uri): SongItem? {
        val songId = repository.resolveSongIdFromUri(context, uri)
        Log.d(LOG_TAG, "Resolve shared seed: uri=$uri songId=$songId")
        val baseSong = when {
            songId != null -> repository.loadSongMetadataById(context, songId)
            else -> {
                val path = repository.resolveSongPathFromUri(context, uri) ?: return null
                Log.d(LOG_TAG, "Resolve shared seed path=$path")
                repository.loadSongMetadataByPath(context, path)
            }
        } ?: return null

        Log.d(LOG_TAG, "Base song resolved id=${baseSong.id} path=${baseSong.path} tagLoaded=${baseSong.tagLoaded}")

        val tag = readTagForSeed(context, baseSong) ?: return null
        val enriched = baseSong.copy(
            title = tag.title,
            artist = tag.artist,
            album = tag.album,
            tag = tag,
            tagLoaded = true
        )
        val coverBytes = tag.coverArtBytes
        if (coverBytes != null && coverBytes.isNotEmpty()) {
            preloadCoverBitmap(bytes = coverBytes, maxDimension = 1024)
        }
        return enriched
    }

    private suspend fun readTagForSeed(context: Context, song: SongItem): EditableTag? {
        val directFile = repository.resolveDirectFilePublic(song.path)
        if (directFile != null) {
            val tag = runCatching { repository.readSongTag(context, song) }
                .onFailure { error -> Log.e(LOG_TAG, "Read tag failed (direct): ${song.path}", error) }
                .getOrNull()
            if (tag != null) {
                return tag
            }
        }
        Log.e(LOG_TAG, "Tag read failed: no direct file access for path=${song.path}")
        return null
    }

    private suspend fun DeviceMusicRepository.loadSongMetadataById(context: Context, songId: Long): SongItem? {
        val selection = "${android.provider.MediaStore.Audio.Media._ID}=?"
        return querySongBySelection(context, selection, arrayOf(songId.toString()))
    }

    private suspend fun DeviceMusicRepository.loadSongMetadataByPath(context: Context, path: String): SongItem? {
        val selection = "${android.provider.MediaStore.Audio.Media.DATA}=?"
        return querySongBySelection(context, selection, arrayOf(path))
            ?: buildFallbackSong(path)
    }

    private suspend fun DeviceMusicRepository.querySongBySelection(
        context: Context,
        selection: String,
        args: Array<String>
    ): SongItem? = withContext(Dispatchers.IO) {
        val projection = arrayOf(
            android.provider.MediaStore.Audio.Media._ID,
            android.provider.MediaStore.Audio.Media.TITLE,
            android.provider.MediaStore.Audio.Media.ARTIST,
            android.provider.MediaStore.Audio.Media.ALBUM,
            android.provider.MediaStore.Audio.Media.DATA,
            android.provider.MediaStore.Audio.Media.ALBUM_ID,
            android.provider.MediaStore.Audio.Media.ARTIST_ID,
            android.provider.MediaStore.Audio.Media.DURATION,
            android.provider.MediaStore.Audio.Media.DATE_MODIFIED,
            android.provider.MediaStore.Audio.Media.MIME_TYPE,
            android.provider.MediaStore.Audio.Media.DISPLAY_NAME,
            android.provider.MediaStore.Audio.Media.RELATIVE_PATH
        )

        context.contentResolver.query(
            android.provider.MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
            projection,
            selection,
            args,
            null
        )?.use { cursor ->
            if (!cursor.moveToFirst()) {
                return@use null
            }
            val idCol = cursor.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Media._ID)
            val titleCol = cursor.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Media.TITLE)
            val artistCol = cursor.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Media.ARTIST)
            val albumCol = cursor.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Media.ALBUM)
            val pathCol = cursor.getColumnIndex(android.provider.MediaStore.Audio.Media.DATA)
            val albumIdCol = cursor.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Media.ALBUM_ID)
            val artistIdCol = cursor.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Media.ARTIST_ID)
            val durationCol = cursor.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Media.DURATION)
            val modifiedCol = cursor.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Media.DATE_MODIFIED)
            val mimeTypeCol = cursor.getColumnIndex(android.provider.MediaStore.Audio.Media.MIME_TYPE)
            val displayNameCol = cursor.getColumnIndexOrThrow(android.provider.MediaStore.Audio.Media.DISPLAY_NAME)
            val relativePathCol = cursor.getColumnIndex(android.provider.MediaStore.Audio.Media.RELATIVE_PATH)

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

            return@use SongItem(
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

    private fun buildFallbackSong(path: String): SongItem? {
        if (path.isBlank()) {
            return null
        }
        val name = java.io.File(path).nameWithoutExtension.ifBlank { "Unknown title" }
        return SongItem(
            id = path.hashCode().toLong(),
            title = name,
            artist = "Unknown artist",
            album = "Unknown album",
            path = path,
            albumId = 0L,
            artistId = 0L,
            durationMs = 0L,
            modifiedSec = 0L,
            mimeType = null,
            tag = EditableTag(title = name, artist = "Unknown artist", album = "Unknown album"),
            tagLoaded = false,
            isLocal = true
        )
    }

    private fun startDetail(context: Context, source: Intent, seedToken: Long?, songId: Long?) {
        val target = Intent(context, SongDetailActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (seedToken != null && songId != null) {
                putExtra(SongDetailActivity.EXTRA_SEED_TOKEN, seedToken)
                putExtra(SongDetailActivity.EXTRA_SONG_ID, songId)
            } else {
                action = source.action
                data = source.data
                type = source.type
                clipData = source.clipData
                putExtras(source)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        Log.d(LOG_TAG, "Start detail activity seedToken=$seedToken songId=$songId forwardData=${seedToken == null}")
        scope.launch(Dispatchers.Main) {
            context.startActivity(target)
        }
    }

    private fun hasLibraryPermission(context: Context): Boolean {
        if (BuildConfig.HAS_ALL_FILES_ACCESS && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val prefs = context.getSharedPreferences("music_tag_prefs", Context.MODE_PRIVATE)
            val prefersAllFilesAccess = prefs.getBoolean("prefer_all_files_access", false)
            if (prefersAllFilesAccess && Environment.isExternalStorageManager()) {
                Log.d(LOG_TAG, "Permission: all files access granted")
                return true
            }
        }
        val requiredPermissions = when {
            Build.VERSION.SDK_INT >= 33 -> listOf(Manifest.permission.READ_MEDIA_AUDIO)
            Build.VERSION.SDK_INT >= 29 -> listOf(Manifest.permission.READ_EXTERNAL_STORAGE)
            else -> listOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            )
        }
        val granted = requiredPermissions.all { permission ->
            ContextCompat.checkSelfPermission(context, permission) == android.content.pm.PackageManager.PERMISSION_GRANTED
        }
        Log.d(LOG_TAG, "Permission: runtime granted=$granted")
        return granted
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
}
