package moe.lyniko.musicmeow.compose

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import moe.lyniko.musicmeow.compose.data.DeviceMusicRepository
import moe.lyniko.musicmeow.compose.model.AlbumItem
import moe.lyniko.musicmeow.compose.model.ArtistItem
import moe.lyniko.musicmeow.compose.model.FileItem
import moe.lyniko.musicmeow.compose.model.SongItem
import moe.lyniko.musicmeow.compose.model.SortOption
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val LIST_ARTWORK_VISIBLE_WINDOW = 18
private const val LIST_ARTWORK_ORDER_DELAY_MS = 18L

fun shouldLoadArtworkAtIndex(index: Int, firstVisibleIndex: Int): Boolean {
    val start = firstVisibleIndex.coerceAtLeast(0)
    val end = start + LIST_ARTWORK_VISIBLE_WINDOW
    return index in start..end
}

fun artworkLoadOrder(index: Int, firstVisibleIndex: Int): Int {
    return (index - firstVisibleIndex.coerceAtLeast(0)).coerceAtLeast(0)
}

@Composable
fun CoverThumb(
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
    val showFallbackIcon = !hasImageData && displayBitmap == null
    val backgroundColor = if (displayBitmap != null || !hasImageData) {
        MaterialTheme.colorScheme.surfaceVariant
    } else {
        androidx.compose.ui.graphics.Color.Transparent
    }

    Box(
        modifier = modifier.background(backgroundColor),
        contentAlignment = Alignment.Center
    ) {
        if (showFallbackIcon) {
            androidx.compose.material3.Icon(
                imageVector = fallbackIcon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.graphicsLayer(alpha = placeholderAlpha)
            )
        }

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

suspend fun preloadCoverBitmap(
    bytes: ByteArray?,
    cacheKeyHint: String? = null,
    maxDimension: Int = 128
) {
    if (bytes == null || bytes.isEmpty()) {
        return
    }
    val key = buildCoverCacheKey(bytes = bytes, cacheKeyHint = cacheKeyHint, maxDimension = maxDimension) ?: return
    if (CoverBitmapCache.get(key) != null) {
        return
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
    if (decoded != null) {
        CoverBitmapCache.put(key, decoded)
    }
}


suspend fun preloadFileCoverBitmap(songPath: String, maxDim: Int = 128) {
    val safeMaxDimension = maxDim.coerceAtLeast(64)
    if (songPath.isBlank()) {
        return
    }
    val cacheKey = "filecover:$safeMaxDimension:$songPath"
    if (CoverBitmapCache.get(cacheKey) != null) {
        return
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
    if (decoded != null) {
        CoverBitmapCache.put(cacheKey, decoded)
    }
}

@Composable
fun selectedListItemColors(isSelected: Boolean) = ListItemDefaults.colors(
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
fun rememberImageBitmap(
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
fun rememberAlbumArtBitmap(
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
fun rememberFileCoverBitmap(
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

fun filterSongs(list: List<SongItem>, query: String): List<SongItem> {
    if (query.isBlank()) return list
    val q = query.trim().lowercase(Locale.getDefault())
    return list.filter { item ->
        item.title.lowercase(Locale.getDefault()).contains(q) ||
            item.artist.lowercase(Locale.getDefault()).contains(q) ||
            item.album.lowercase(Locale.getDefault()).contains(q) ||
            item.path.lowercase(Locale.getDefault()).contains(q)
    }
}

fun filterAlbums(list: List<AlbumItem>, query: String): List<AlbumItem> {
    if (query.isBlank()) return list
    val q = query.trim().lowercase(Locale.getDefault())
    return list.filter { item ->
        item.name.lowercase(Locale.getDefault()).contains(q) || item.artist.lowercase(Locale.getDefault()).contains(q)
    }
}

fun filterArtists(list: List<ArtistItem>, query: String): List<ArtistItem> {
    if (query.isBlank()) return list
    val q = query.trim().lowercase(Locale.getDefault())
    return list.filter { item -> item.name.lowercase(Locale.getDefault()).contains(q) }
}

fun filterFolders(list: List<FileItem>, query: String): List<FileItem> {
    if (query.isBlank()) return list
    val q = query.trim().lowercase(Locale.getDefault())
    return list.filter { item -> item.name.lowercase(Locale.getDefault()).contains(q) }
}

fun sortSongs(list: List<SongItem>, option: SortOption): List<SongItem> {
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

fun sortAlbums(list: List<AlbumItem>, option: SortOption): List<AlbumItem> {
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

fun sortArtists(list: List<ArtistItem>, option: SortOption): List<ArtistItem> {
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

fun sortFolders(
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

fun formatDuration(durationMs: Long): String {
    val totalSec = durationMs / 1000
    val min = totalSec / 60
    val sec = totalSec % 60
    return String.format(Locale.getDefault(), "%d:%02d", min, sec)
}

fun formatDate(modifiedMs: Long): String {
    if (modifiedMs <= 0L) return ""
    return SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(modifiedMs))
}

fun readableSize(size: Long): String {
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
