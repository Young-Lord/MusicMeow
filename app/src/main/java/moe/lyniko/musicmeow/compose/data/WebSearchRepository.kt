package moe.lyniko.musicmeow.compose.data

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import moe.lyniko.musicmeow.compose.model.SettingsState
import moe.lyniko.musicmeow.compose.model.SongItem
import moe.lyniko.musicmeow.compose.model.WebSearchTarget
import moe.lyniko.musicmeow.compose.model.WebTagCandidate
import org.jaudiotagger.audio.AudioFileIO
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.util.Locale

private data class WebSearchSource(
    val key: String,
    val label: String,
    val supportsTags: Boolean,
    val supportsLyrics: Boolean,
    val supportsPicture: Boolean
)

private data class RemoteSongCandidate(
    val source: WebSearchSource,
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val albumImageUrl: String?,
    val durationMs: Long? = null
)

class WebSearchRepository {

    private val sources = listOf(
        WebSearchSource("netease", "NetEase", supportsTags = true, supportsLyrics = true, supportsPicture = true),
        WebSearchSource("migu", "MiGu", supportsTags = true, supportsLyrics = true, supportsPicture = true),
        WebSearchSource("qmusic", "QQMusic", supportsTags = true, supportsLyrics = true, supportsPicture = true),
        WebSearchSource("kugou", "Kugou", supportsTags = true, supportsLyrics = true, supportsPicture = true),
        WebSearchSource("kuwo", "Kuwo", supportsTags = true, supportsLyrics = true, supportsPicture = true),
        WebSearchSource("acoustid", "AcoustID", supportsTags = true, supportsLyrics = false, supportsPicture = false),
        WebSearchSource("smart_tag", "SmartTag", supportsTags = true, supportsLyrics = false, supportsPicture = true)
    )
    private val sourcesByLabel = sources.associateBy { source -> source.label }

    suspend fun searchCandidates(
        song: SongItem,
        target: WebSearchTarget,
        settings: SettingsState
    ): List<WebTagCandidate> = withContext(Dispatchers.IO) {
        val selectedLabels = when (target) {
            WebSearchTarget.Tags -> settings.tagSources
            WebSearchTarget.Lyrics -> settings.tagsSourcesLyric
            WebSearchTarget.Picture -> settings.tagsSourcesPicture
        }

        val selectedSources = selectedLabels.mapNotNull { label -> sourcesByLabel[label] }
        if (selectedSources.isEmpty()) {
            return@withContext emptyList()
        }

        val maxCandidates = settings.webSearchItemsLimitCount.coerceIn(1, 100)
        val query = buildSearchQuery(song, settings.webMatchCriteria)
        val accents = listOf(0xFF295A72, 0xFFC16B3B, 0xFF4D7E5E, 0xFF7C5D9E)

        val results = mutableListOf<WebTagCandidate>()
        selectedSources.forEachIndexed { sourceIndex, source ->
            if (!supportsTarget(source, target)) {
                return@forEachIndexed
            }
            if (results.size >= maxCandidates) {
                return@forEachIndexed
            }
            val accent = accents[sourceIndex % accents.size].toLong()
            val candidates = when (source.key) {
                "netease" -> searchNetEase(query, maxCandidates)
                "migu" -> searchMigu(query, maxCandidates)
                "qmusic" -> searchQqMusic(query, maxCandidates)
                "kugou" -> searchKugou(query, maxCandidates)
                "kuwo" -> searchKuwo(query, maxCandidates)
                "acoustid" -> searchAcoustId(song, maxCandidates)
                "smart_tag" -> searchSmartTag(song, maxCandidates)
                else -> emptyList()
            }

            candidates.forEach { candidate ->
                if (results.size >= maxCandidates) {
                    return@forEach
                }
                when (target) {
                    WebSearchTarget.Tags -> {
                        results += WebTagCandidate(
                            source = source.label,
                            title = candidate.title,
                            artist = candidate.artist,
                            album = candidate.album,
                            lyric = "",
                            accentArgb = accent,
                            durationMs = candidate.durationMs
                        )
                    }

                    WebSearchTarget.Lyrics -> {
                        val lyric = fetchLyricForSource(candidate.source, candidate.id)
                        if (lyric.isNotBlank()) {
                            results += WebTagCandidate(
                                source = source.label,
                                title = candidate.title,
                                artist = candidate.artist,
                                album = candidate.album,
                                lyric = lyric,
                                accentArgb = accent,
                                durationMs = candidate.durationMs
                            )
                        }
                    }

                    WebSearchTarget.Picture -> {
                        val (bytes, mime) = fetchImage(candidate.albumImageUrl)
                        if (bytes != null && bytes.isNotEmpty()) {
                            results += WebTagCandidate(
                                source = source.label,
                                title = candidate.title,
                                artist = candidate.artist,
                                album = candidate.album,
                                lyric = "",
                                accentArgb = accent,
                                durationMs = candidate.durationMs,
                                imageBytes = bytes,
                                imageMimeType = mime
                            )
                        }
                    }
                }
            }
        }

        results
    }

    private fun supportsTarget(source: WebSearchSource, target: WebSearchTarget): Boolean {
        return when (target) {
            WebSearchTarget.Tags -> source.supportsTags
            WebSearchTarget.Lyrics -> source.supportsLyrics
            WebSearchTarget.Picture -> source.supportsPicture
        }
    }

    private fun buildSearchQuery(song: SongItem, criteria: String): String {
        val title = song.tag.title.ifBlank { song.title }.trim()
        val artist = song.tag.artist.ifBlank { song.artist }.trim()
        val album = song.tag.album.ifBlank { song.album }.trim()
        val fileName = File(song.path).nameWithoutExtension.trim()
        return when (criteria) {
            "Title + Artist" -> listOf(title, artist).filter { value -> value.isNotBlank() }.joinToString(" ")
            "Title + Album" -> listOf(title, album).filter { value -> value.isNotBlank() }.joinToString(" ")
            "File Name" -> fileName.ifBlank { title }
            else -> title
        }.ifBlank { title }
    }

    private fun searchNetEase(query: String, limit: Int): List<RemoteSongCandidate> {
        val url = buildUrl(
            "https://music.163.com/api/search/get",
            mapOf(
                "s" to query,
                "type" to "1",
                "limit" to limit.toString(),
                "offset" to "0",
                "csrf_token" to ""
            )
        )
        val json = getJson(url, mapOf("Referer" to "https://music.163.com/")) ?: return emptyList()
        val songs = json.optJSONObject("result")?.optJSONArray("songs") ?: return emptyList()
        return songs.toCandidateList { item ->
            val album = item.optJSONObject("al") ?: item.optJSONObject("album") ?: JSONObject()
            val artists = item.optJSONArray("ar") ?: item.optJSONArray("artists") ?: JSONArray()
            RemoteSongCandidate(
                source = sourcesByLabel.getValue("NetEase"),
                id = item.optLong("id").toString(),
                title = item.optString("name"),
                artist = joinArtists(artists),
                album = album.optString("name"),
                albumImageUrl = album.optString("picUrl").ifBlank { null },
                durationMs = normalizeDurationMs(item.optLong("dt"))
            )
        }
    }

    private fun searchMigu(query: String, limit: Int): List<RemoteSongCandidate> {
        val url = buildUrl(
            "https://m.music.migu.cn/migu/remoting/scr_search_tag",
            mapOf(
                "rows" to limit.toString(),
                "type" to "2",
                "keyword" to query,
                "pgc" to "1"
            )
        )
        val json = getJson(url, mapOf("Referer" to "https://m.music.migu.cn/")) ?: return emptyList()
        val songs = json.optJSONArray("musics") ?: return emptyList()
        return songs.toCandidateList { item ->
            RemoteSongCandidate(
                source = sourcesByLabel.getValue("MiGu"),
                id = item.optString("copyrightId"),
                title = item.optString("songName"),
                artist = item.optString("singerName"),
                album = item.optString("albumName"),
                albumImageUrl = item.optString("cover").ifBlank { null },
                durationMs = normalizeDurationMs(item.optLong("duration"))
            )
        }
    }

    private fun searchQqMusic(query: String, limit: Int): List<RemoteSongCandidate> {
        val payload = JSONObject()
        val comm = JSONObject()
            .put("wid", "")
            .put("tmeAppID", "qqmusic")
            .put("authst", "")
            .put("uid", "")
            .put("gray", "0")
            .put("OpenUDID", "2d484d3157d4ed482e406e6c5fdcf8c3d3275deb")
            .put("ct", "6")
            .put("patch", "2")
            .put("psrf_qqopenid", "")
            .put("sid", "")
            .put("psrf_access_token_expiresAt", "")
            .put("cv", "80600")
            .put("gzip", "0")
            .put("qq", "")
            .put("nettype", "2")
            .put("psrf_qqunionid", "")
            .put("psrf_qqaccess_token", "")
            .put("tmeLoginType", "2")
        val param = JSONObject()
            .put("num_per_page", limit)
            .put("page_num", 1)
            .put("remoteplace", "txt.mac.search")
            .put("search_type", 0)
            .put("query", query)
            .put("grp", 1)
            .put("searchid", java.util.UUID.randomUUID().toString())
            .put("nqc_flag", 0)
        payload.put("comm", comm)
        payload.put(
            "music.search.SearchCgiService.DoSearchForQQMusicDesktop",
            JSONObject()
                .put("module", "music.search.SearchCgiService")
                .put("method", "DoSearchForQQMusicDesktop")
                .put("param", param)
        )

        val json = postJson(
            "https://u.y.qq.com/cgi-bin/musicu.fcg",
            payload.toString(),
            mapOf(
                "Referer" to "https://y.qq.com/portal/profile.html",
                "Content-Type" to "application/json; charset=utf-8"
            )
        ) ?: return emptyList()

        val data = json.optJSONObject("music.search.SearchCgiService.DoSearchForQQMusicDesktop")
            ?.optJSONObject("data")
            ?.optJSONObject("body")
            ?.optJSONObject("song")
            ?.optJSONArray("list")
            ?: return emptyList()

        return data.toCandidateList { item ->
            val singers = item.optJSONArray("singer") ?: JSONArray()
            val album = item.optJSONObject("album") ?: JSONObject()
            val albumMid = album.optString("mid")
            val coverUrl = if (albumMid.isBlank()) null else "http://y.qq.com/music/photo_new/T002R300x300M000$albumMid.jpg"
            RemoteSongCandidate(
                source = sourcesByLabel.getValue("QQMusic"),
                id = item.optString("mid").ifBlank { item.optString("id") },
                title = item.optString("title"),
                artist = joinArtists(singers),
                album = album.optString("title"),
                albumImageUrl = coverUrl,
                durationMs = normalizeDurationMs(item.optLong("interval"))
            )
        }
    }

    private fun searchKugou(query: String, limit: Int): List<RemoteSongCandidate> {
        val millis = System.currentTimeMillis()
        val keyCode = "NVPh5oo715z5DIWAeQlhMDsWXXQV4hwtbitrate=0clienttime={time}clientver=2000dfid=-inputtype=0iscorrection=1isfuzzy=0keyword={keyword}mid={time}page=1pagesize={size}platform=WebFilterprivilege_filter=0srcappid=2919tag=emuserid=-1uuid={time}NVPh5oo715z5DIWAeQlhMDsWXXQV4hwt"
        val payload = keyCode
            .replace("{time}", millis.toString())
            .replace("{keyword}", query)
            .replace("{size}", limit.toString())
        val signature = md5Hex(payload)
        val url = buildUrl(
            "https://complexsearch.kugou.com/v2/search/song",
            mapOf(
                "keyword" to query,
                "page" to "1",
                "pagesize" to limit.toString(),
                "bitrate" to "0",
                "isfuzzy" to "0",
                "tag" to "em",
                "inputtype" to "0",
                "platform" to "WebFilter",
                "userid" to "-1",
                "clientver" to "2000",
                "iscorrection" to "1",
                "privilege_filter" to "0",
                "srcappid" to "2919",
                "clienttime" to millis.toString(),
                "mid" to millis.toString(),
                "uuid" to millis.toString(),
                "dfid" to "-",
                "signature" to signature
            )
        )
        val json = getJson(url) ?: return emptyList()
        val songs = json.optJSONObject("data")?.optJSONArray("lists") ?: return emptyList()
        return songs.toCandidateList { item ->
            val artistsRaw = item.optString("SingerName")
                .replace("<em>", "")
                .replace("</em>", "")
            val imageUrl = item.optString("Image").replace("{size}", "300")
            RemoteSongCandidate(
                source = sourcesByLabel.getValue("Kugou"),
                id = item.optString("FileHash"),
                title = item.optString("SongName")
                    .replace("<em>", "")
                    .replace("</em>", ""),
                artist = artistsRaw.replace("、", ","),
                album = item.optString("AlbumName"),
                albumImageUrl = imageUrl.ifBlank { null },
                durationMs = normalizeDurationMs(item.optLong("Duration"))
            )
        }
    }

    private fun searchKuwo(query: String, limit: Int): List<RemoteSongCandidate> {
        val token = generateKuwoToken()
        val cross = md5Hex(sha1Hex(token))
        val url = buildUrl(
            "http://www.kuwo.cn/api/www/search/searchMusicBykeyWord",
            mapOf(
                "key" to query,
                "pn" to "1",
                "rn" to limit.toString(),
                "httpsStatus" to "1"
            )
        )
        val json = getJson(
            url,
            mapOf(
                "Referer" to "http://www.kuwo.cn/",
                "Cross" to cross,
                "Cookie" to "Hm_token=$token"
            )
        ) ?: return emptyList()
        val songs = json.optJSONObject("data")?.optJSONArray("list") ?: return emptyList()
        return songs.toCandidateList { item ->
            RemoteSongCandidate(
                source = sourcesByLabel.getValue("Kuwo"),
                id = item.optString("rid"),
                title = item.optString("name"),
                artist = item.optString("artist"),
                album = item.optString("album"),
                albumImageUrl = item.optString("albumpic").ifBlank { null },
                durationMs = normalizeDurationMs(item.optLong("duration"))
            )
        }
    }

    private fun searchAcoustId(song: SongItem, limit: Int): List<RemoteSongCandidate> {
        val fingerprint = readAcoustIdFingerprint(song.path) ?: return emptyList()
        val duration = (song.durationMs / 1000L).coerceAtLeast(1L)
        val url = buildUrl(
            "https://api.acoustid.org/v2/lookup",
            mapOf(
                "client" to "cSpUJKpD",
                "meta" to "recordings+releasegroups+releases",
                "duration" to duration.toString(),
                "fingerprint" to fingerprint
            )
        )
        val json = getJson(url) ?: return emptyList()
        val results = json.optJSONArray("results") ?: return emptyList()
        return results.toCandidateList { item ->
            val recordings = item.optJSONArray("recordings") ?: JSONArray()
            val recording = recordings.optJSONObject(0) ?: JSONObject()
            val title = recording.optString("title")
            val artists = recording.optJSONArray("artists") ?: JSONArray()
            val releaseGroups = recording.optJSONArray("releasegroups") ?: JSONArray()
            val releaseGroup = releaseGroups.optJSONObject(0) ?: JSONObject()
            RemoteSongCandidate(
                source = sourcesByLabel.getValue("AcoustID"),
                id = recording.optString("id"),
                title = title,
                artist = joinArtists(artists),
                album = releaseGroup.optString("title"),
                albumImageUrl = null,
                durationMs = normalizeDurationMs(recording.optLong("duration"))
            )
        }.take(limit)
    }

    private fun searchSmartTag(song: SongItem, limit: Int): List<RemoteSongCandidate> {
        val title = song.tag.title.ifBlank { song.title }
        val artist = song.tag.artist.ifBlank { song.artist }
        val album = song.tag.album.ifBlank { song.album }
        val baseSources = listOf("qmusic", "netease", "migu", "kugou")
        val candidates = mutableListOf<Pair<Int, RemoteSongCandidate>>()
        baseSources.forEach { key ->
            val source = sources.firstOrNull { s -> s.key == key } ?: return@forEach
            val songs = when (key) {
                "qmusic" -> searchQqMusic(title, limit)
                "netease" -> searchNetEase(title, limit)
                "migu" -> searchMigu(title, limit)
                "kugou" -> searchKugou(title, limit)
                else -> emptyList()
            }
            songs.forEach { candidate ->
                var titleScore = matchScore(title, candidate.title)
                var artistScore = matchArtist(if (artist.isBlank()) title else artist, candidate.artist)
                val albumScore = matchScore(if (album.isBlank()) title else album, candidate.album)
                if (artist.isNotBlank() && artistScore == 0) {
                    artistScore = -2
                }
                if (artist.isBlank() && artistScore >= 1) {
                    if (titleScore >= 1) {
                        titleScore = 2
                    }
                }
                val score = titleScore + artistScore + albumScore
                if (titleScore > 0) {
                    candidates += score to candidate.copy(source = source)
                }
            }
        }
        return candidates
            .sortedByDescending { it.first }
            .map { it.second }
            .take(limit)
    }

    private fun fetchLyricForSource(source: WebSearchSource, songId: String): String {
        return when (source.key) {
            "netease" -> fetchNetEaseLyric(songId)
            "migu" -> fetchMiguLyric(songId)
            "qmusic" -> fetchQqMusicLyric(songId)
            "kugou" -> fetchKugouLyric(songId)
            "kuwo" -> fetchKuwoLyric(songId)
            else -> ""
        }
    }

    private fun normalizeDurationMs(rawValue: Long): Long? {
        if (rawValue <= 0L) return null
        return if (rawValue < 1000L) {
            rawValue * 1000L
        } else {
            rawValue
        }
    }

    private fun fetchNetEaseLyric(songId: String): String {
        val url = buildUrl(
            "https://music.163.com/api/song/lyric",
            mapOf("lv" to "-1", "kv" to "-1", "tv" to "-1", "id" to songId)
        )
        val json = getJson(url, mapOf("Referer" to "https://music.163.com/")) ?: return ""
        return json.optJSONObject("lrc")?.optString("lyric").orEmpty()
    }

    private fun fetchMiguLyric(songId: String): String {
        val url = buildUrl(
            "https://music.migu.cn/v3/api/music/audioPlayer/getLyric",
            mapOf("copyrightId" to songId)
        )
        val json = getJson(url, mapOf("Referer" to "https://m.music.migu.cn/")) ?: return ""
        return json.optString("lyric")
    }

    private fun fetchQqMusicLyric(songId: String): String {
        val url = buildUrl(
            "https://c.y.qq.com/lyric/fcgi-bin/fcg_query_lyric_new.fcg",
            mapOf(
                "g_tk" to "5381",
                "format" to "json",
                "inCharset" to "utf-8",
                "outCharset" to "utf-8",
                "notice" to "0",
                "platform" to "h5",
                "needNewCode" to "1",
                "ct" to "121",
                "cv" to "0",
                "songmid" to songId
            )
        )
        val json = getJson(url) ?: return ""
        val encoded = json.optString("lyric")
        if (encoded.isBlank()) {
            return ""
        }
        return runCatching {
            String(Base64.decode(encoded, Base64.DEFAULT), Charsets.UTF_8)
        }.getOrDefault("")
    }

    private fun fetchKugouLyric(songId: String): String {
        val url = buildUrl(
            "http://m.kugou.com/app/i/krc.php",
            mapOf("cmd" to "100", "timelength" to "999999", "hash" to songId)
        )
        return getText(url)
    }

    private fun fetchKuwoLyric(songId: String): String {
        val token = generateKuwoToken()
        val cross = md5Hex(sha1Hex(token))
        val url = buildUrl(
            "http://kuwo.cn/newh5/singles/songinfoandlrc",
            mapOf(
                "musicId" to songId,
                "mid" to songId,
                "type" to "music",
                "httpsStatus" to "1",
                "plat" to "web_www"
            )
        )
        val json = getJson(
            url,
            mapOf(
                "Referer" to "http://www.kuwo.cn/",
                "Cross" to cross,
                "Cookie" to "Hm_token=$token"
            )
        ) ?: return ""
        val lrclist = json.optJSONObject("data")?.optJSONArray("lrclist") ?: return ""
        val builder = StringBuilder()
        for (index in 0 until lrclist.length()) {
            val line = lrclist.optJSONObject(index) ?: continue
            val seconds = line.optString("time").toFloatOrNull() ?: continue
            val minute = (seconds / 60).toInt()
            val second = (seconds % 60).toInt()
            val timeTag = "%02d:%02d".format(Locale.getDefault(), minute, second)
            val content = line.optString("lineLyric")
            builder.append('[').append(timeTag).append(']').append(content).append('\n')
        }
        return builder.toString().trimEnd()
    }

    private fun fetchImage(url: String?): Pair<ByteArray?, String?> {
        if (url.isNullOrBlank()) {
            return null to null
        }
        val connection = openConnection(url, emptyMap()) ?: return null to null
        return try {
            val response = readBytes(connection)
            val mime = connection.contentType?.substringBefore(';')?.trim().orEmpty().ifBlank { guessMime(url) }
            if (response.isEmpty()) {
                null to null
            } else {
                response to mime
            }
        } catch (_: Throwable) {
            null to null
        } finally {
            connection.disconnect()
        }
    }

    private fun guessMime(url: String): String {
        val lowered = url.lowercase(Locale.getDefault())
        return when {
            lowered.endsWith(".png") -> "image/png"
            lowered.endsWith(".webp") -> "image/webp"
            else -> "image/jpeg"
        }
    }

    private fun joinArtists(artists: JSONArray): String {
        val names = buildList {
            for (index in 0 until artists.length()) {
                val name = artists.optJSONObject(index)?.optString("name")
                    ?: artists.optString(index)
                if (!name.isNullOrBlank()) {
                    add(name)
                }
            }
        }
        return names.joinToString(",")
    }

    private fun readAcoustIdFingerprint(path: String): String? {
        val file = File(path)
        if (!file.exists() || !file.canRead()) {
            return null
        }
        return runCatching {
            val tag = AudioFileIO.read(file).tagOrCreateDefault
            val keys = listOf(
                "ACOUSTID_FINGERPRINT",
                "Acoustid Fingerprint",
                "TXXX:Acoustid Fingerprint"
            )
            keys.asSequence()
                .map { key -> tag.getFirst(key) }
                .firstOrNull { value -> value.isNotBlank() }
        }.getOrNull()
    }

    private fun matchScore(base: String, target: String): Int {
        val normalizedBase = base.lowercase(Locale.getDefault()).replace(" ", "")
        val normalizedTarget = target.lowercase(Locale.getDefault()).replace(" ", "")
        if (normalizedBase.isBlank() || normalizedTarget.isBlank()) {
            return 0
        }
        return when {
            normalizedBase == normalizedTarget -> 2
            normalizedBase.contains(normalizedTarget) || normalizedTarget.contains(normalizedBase) -> 1
            else -> 0
        }
    }

    private fun matchArtist(base: String, target: String): Int {
        val segments = target.split(",")
        return if (segments.size >= 2) {
            matchScore(base, segments[0].trim()) + matchScore(base, segments[1].trim())
        } else {
            matchScore(base, target)
        }
    }

    private fun generateKuwoToken(): String {
        val chars = "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ"
        return buildString(32) {
            repeat(32) {
                append(chars.random())
            }
        }
    }

    private fun buildUrl(base: String, params: Map<String, String>): String {
        val query = params.entries.joinToString("&") { (key, value) ->
            "${URLEncoder.encode(key, "UTF-8")}=${URLEncoder.encode(value, "UTF-8")}"
        }
        return if (query.isBlank()) base else "$base?$query"
    }

    private fun getJson(url: String, headers: Map<String, String> = emptyMap()): JSONObject? {
        val text = getText(url, headers)
        if (text.isBlank()) {
            return null
        }
        return runCatching { JSONObject(text) }.getOrNull()
    }

    private fun postJson(url: String, body: String, headers: Map<String, String> = emptyMap()): JSONObject? {
        val connection = openConnection(url, headers, method = "POST") ?: return null
        return try {
            connection.doOutput = true
            connection.outputStream.use { output ->
                output.write(body.toByteArray(Charsets.UTF_8))
            }
            val response = readText(connection)
            if (response.isBlank()) {
                null
            } else {
                JSONObject(response)
            }
        } catch (_: Throwable) {
            null
        } finally {
            connection.disconnect()
        }
    }

    private fun getText(url: String, headers: Map<String, String> = emptyMap()): String {
        val connection = openConnection(url, headers) ?: return ""
        return try {
            readText(connection)
        } catch (_: Throwable) {
            ""
        } finally {
            connection.disconnect()
        }
    }

    private fun openConnection(url: String, headers: Map<String, String>, method: String = "GET"): HttpURLConnection? {
        return runCatching {
            val connection = URL(url).openConnection() as HttpURLConnection
            connection.requestMethod = method
            connection.instanceFollowRedirects = true
            connection.connectTimeout = 8000
            connection.readTimeout = 10000
            connection.setRequestProperty("User-Agent", "Mozilla/5.0 (Android)")
            headers.forEach { (key, value) -> connection.setRequestProperty(key, value) }
            connection
        }.getOrNull()
    }

    private fun readText(connection: HttpURLConnection): String {
        val bytes = readBytes(connection)
        return if (bytes.isEmpty()) "" else String(bytes, Charsets.UTF_8)
    }

    private fun readBytes(connection: HttpURLConnection): ByteArray {
        val stream = if (connection.responseCode in 200..299) {
            connection.inputStream
        } else {
            connection.errorStream
        }
        return stream?.use { input -> input.readBytes() } ?: ByteArray(0)
    }

    private fun md5Hex(input: String): String {
        return digestHex("MD5", input)
    }

    private fun sha1Hex(input: String): String {
        return digestHex("SHA-1", input)
    }

    private fun digestHex(algorithm: String, input: String): String {
        val bytes = MessageDigest.getInstance(algorithm).digest(input.toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { byte -> "%02x".format(byte) }
    }

    private inline fun JSONArray.toCandidateList(
        mapper: (JSONObject) -> RemoteSongCandidate
    ): List<RemoteSongCandidate> {
        if (length() == 0) {
            return emptyList()
        }
        val results = ArrayList<RemoteSongCandidate>(length())
        for (index in 0 until length()) {
            val item = optJSONObject(index) ?: continue
            val candidate = runCatching { mapper(item) }.getOrNull() ?: continue
            if (candidate.id.isNotBlank() && candidate.title.isNotBlank()) {
                results += candidate
            }
        }
        return results
    }
}
