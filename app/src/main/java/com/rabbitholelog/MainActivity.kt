package com.rabbitholelog

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.util.LruCache
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Collections
import java.util.Date
import java.util.Locale
import java.util.UUID

// Warm Pastel Palette
private val BgPastelCream = Color(0xFFFAF6F0)
private val SurfaceLinen = Color(0xFFF2EAE1)
private val CardWhite = Color(0xFFFFFFFF)
private val TextDarkBrown = Color(0xFF3B3332)
private val TextWarmTaupe = Color(0xFF8C827B)
private val Terracotta = Color(0xFFD9827B)
private val PastelBorder = Color(0xFFE5DCD0)

// Accents tuned for readability on warm backgrounds
private val ColorMA = Color(0xFFB85D3B)
private val ColorRYM = Color(0xFF4A7C9D)
private val ColorDiscogs = Color(0xFF8B6B56)
private val ColorBandcamp = Color(0xFF4B7F76)
private val ColorSpotify = Color(0xFF3A855E)
private val ColorYouTube = Color(0xFFC45A56)

private val GenrePresets = listOf("Metal", "Blackgaze", "Shoegaze", "Ambient", "Jazz", "Other")

enum class AppTab { EXPLORE, LOG }
enum class ArtistSection(val label: String) { DISCOGRAPHY("Discography"), MEMBERS("Members & Projects"), LINKS("Links") }

enum class DigStatus(val label: String) {
    QUEUED("Queued"),
    LISTENED("Listened"),
    KEEP("Keep");

    fun next(): DigStatus = when (this) {
        QUEUED -> LISTENED
        LISTENED -> KEEP
        KEEP -> QUEUED
    }

    companion object {
        fun fromName(raw: String): DigStatus =
            entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: QUEUED
    }
}

enum class LookupTarget(val shortLabel: String, val accent: Color) {
    METALLUM("MA", ColorMA),
    RYM("RYM", ColorRYM),
    DISCOGS("DC", ColorDiscogs),
    BANDCAMP("BC", ColorBandcamp),
    SPOTIFY("SP", ColorSpotify),
    YOUTUBE("YT", ColorYouTube)
}

data class DigEntry(
    val id: String = UUID.randomUUID().toString(),
    val artist: String,
    val release: String = "",
    val genre: String = "Metal",
    val sourceNote: String = "",
    val status: DigStatus = DigStatus.QUEUED,
    val createdAt: Long = System.currentTimeMillis()
)

data class ArtistSearchItem(
    val id: String,
    val name: String,
    val type: String,
    val country: String,
    val years: String,
    val disambiguation: String,
    val tags: List<String>
)

data class ReleaseGroupItem(
    val id: String,
    val title: String,
    val primaryType: String,
    val secondaryTypes: List<String>,
    val firstReleaseDate: String
) {
    val year: String get() = firstReleaseDate.take(4)
    val categoryLabel: String
        get() = when {
            secondaryTypes.any { it.equals("Live", true) } -> "Live"
            secondaryTypes.any { it.equals("Compilation", true) } -> "Compilation"
            primaryType.isNotBlank() -> primaryType
            else -> "Other"
        }
}

data class RelatedArtistItem(
    val id: String,
    val name: String,
    val role: String,
    val years: String
)

data class ExternalLinkItem(
    val label: String,
    val url: String
)

data class ArtistFullProfile(
    val id: String,
    val name: String,
    val type: String,
    val origin: String,
    val years: String,
    val disambiguation: String,
    val tags: List<String>,
    val bio: String,
    val photoUrl: String?,
    val releases: List<ReleaseGroupItem>,
    val relatedArtists: List<RelatedArtistItem>,
    val externalLinks: List<ExternalLinkItem>
)

data class TrackItem(
    val number: String,
    val title: String,
    val duration: String
)

data class AlbumTracklist(
    val releaseTitle: String,
    val releaseDate: String,
    val label: String,
    val catalogNumber: String,
    val tracks: List<TrackItem>
)

private fun JSONObject.cleanString(key: String): String {
    if (isNull(key)) return ""
    return optString(key, "").trim()
}

private fun formatLifeSpan(obj: JSONObject?): String {
    if (obj == null) return ""
    val begin = obj.cleanString("begin").take(4)
    val end = obj.cleanString("end").take(4)
    val ended = obj.optBoolean("ended", false)
    return when {
        begin.isBlank() && end.isBlank() -> ""
        end.isNotBlank() -> "$begin – $end"
        ended -> "$begin – ended"
        else -> "$begin – present"
    }
}

private fun formatDuration(ms: Long): String {
    if (ms <= 0L) return ""
    val totalSec = ms / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    return String.format(Locale.US, "%d:%02d", mins, secs)
}

private class HttpStatusException(val code: Int, val retryAfterSec: Long?) :
    RuntimeException("HTTP $code")

// Network layer: MusicBrainz + Cover Art Archive + Wikipedia (no API keys needed)
private object MusicApi {
    private const val USER_AGENT =
        "RabbitHoleDiggingLog/1.2 ( rabbithole-android@users.noreply.github.com )"
    private val mbMutex = Mutex()
    private var lastMbFinishedAt = 0L

    private val profileCache = LruCache<String, ArtistFullProfile>(30)
    private val tracklistCache = LruCache<String, AlbumTracklist>(40)
    private val imageCache = LruCache<String, ImageBitmap>(50)
    private val missingImages = Collections.synchronizedSet(mutableSetOf<String>())

    private suspend fun mbGetJson(urlStr: String): JSONObject = withContext(Dispatchers.IO) {
        var lastError: Exception? = null
        val backoffDelaysMs = longArrayOf(1800L, 3200L, 5000L)

        for (attempt in 0..3) {
            val bodyResult = mbMutex.withLock {
                val now = System.currentTimeMillis()
                val waitMs = 1500L - (now - lastMbFinishedAt)
                if (waitMs > 0) delay(waitMs)
                try {
                    Result.success(httpGetString(urlStr))
                } catch (e: Exception) {
                    Result.failure(e)
                } finally {
                    lastMbFinishedAt = System.currentTimeMillis()
                }
            }

            if (bodyResult.isSuccess) {
                return@withContext JSONObject(bodyResult.getOrThrow())
            }

            val err = bodyResult.exceptionOrNull() as? Exception
                ?: RuntimeException("MusicBrainz request failed")
            lastError = err

            val retryable = when (err) {
                is HttpStatusException -> err.code == 503 || err.code == 429 || err.code >= 500
                else -> true
            }
            if (!retryable || attempt == 3) break

            val retryAfterMs = (err as? HttpStatusException)?.retryAfterSec?.times(1000L)
            val pauseMs = (retryAfterMs ?: backoffDelaysMs[attempt]).coerceIn(1500L, 10000L)
            delay(pauseMs)
        }
        throw lastError ?: RuntimeException("MusicBrainz request failed")
    }

    private fun openFollowingRedirects(startUrl: String, timeoutMs: Int = 14000): HttpURLConnection {
        var currentUrl = startUrl
        repeat(6) {
            val conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = timeoutMs
                readTimeout = timeoutMs
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", USER_AGENT)
                setRequestProperty("Accept", "application/json, image/*")
            }
            val code = conn.responseCode
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) throw RuntimeException("Empty redirect location")
                val resolved = URL(URL(currentUrl), loc).toString()
                currentUrl = if (resolved.startsWith("http://") &&
                    (resolved.contains("archive.org") || resolved.contains("coverartarchive.org"))
                ) {
                    resolved.replaceFirst("http://", "https://")
                } else {
                    resolved
                }
            } else {
                return conn
            }
        }
        throw RuntimeException("Too many redirects")
    }

    private fun httpGetString(urlStr: String): String {
        val conn = openFollowingRedirects(urlStr)
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                val retryAfter = conn.getHeaderField("Retry-After")?.trim()?.toLongOrNull()
                throw HttpStatusException(code, retryAfter)
            }
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }

    suspend fun loadBitmap(urlStr: String): ImageBitmap? {
        if (urlStr.isBlank()) return null
        imageCache.get(urlStr)?.let { return it }
        if (urlStr in missingImages) return null

        return withContext(Dispatchers.IO) {
            try {
                val conn = openFollowingRedirects(urlStr, timeoutMs = 10000)
                try {
                    if (conn.responseCode !in 200..299) {
                        missingImages.add(urlStr)
                        return@withContext null
                    }
                    val bmp = conn.inputStream.use { BitmapFactory.decodeStream(it) }
                    if (bmp != null) {
                        val img = bmp.asImageBitmap()
                        imageCache.put(urlStr, img)
                        img
                    } else {
                        missingImages.add(urlStr)
                        null
                    }
                } finally {
                    conn.disconnect()
                }
            } catch (_: Exception) {
                missingImages.add(urlStr)
                null
            }
        }
    }

    suspend fun searchArtists(rawQuery: String): List<ArtistSearchItem> {
        val sanitized = rawQuery
            .replace(Regex("[+\\-&|!(){}\\[\\]^\"~*?:\\\\/]"), " ")
            .trim()
        if (sanitized.isBlank()) return emptyList()

        val encoded = URLEncoder.encode(sanitized, "UTF-8")
        val json = mbGetJson("https://musicbrainz.org/ws/2/artist/?query=$encoded&fmt=json&limit=20")
        val arr = json.optJSONArray("artists") ?: return emptyList()

        val results = mutableListOf<ArtistSearchItem>()
        for (i in 0 until arr.length()) {
            val a = arr.getJSONObject(i)
            val tagsArr = a.optJSONArray("tags")
            val tags = mutableListOf<Pair<String, Int>>()
            if (tagsArr != null) {
                for (t in 0 until tagsArr.length()) {
                    val to = tagsArr.getJSONObject(t)
                    val name = to.cleanString("name")
                    if (name.isNotBlank()) tags.add(name to to.optInt("count", 0))
                }
            }
            val topTags = tags.sortedByDescending { it.second }.take(4).map { it.first }
            val country = a.cleanString("country").ifBlank {
                a.optJSONObject("area")?.cleanString("name").orEmpty()
            }
            results.add(
                ArtistSearchItem(
                    id = a.cleanString("id"),
                    name = a.cleanString("name"),
                    type = a.cleanString("type"),
                    country = country,
                    years = formatLifeSpan(a.optJSONObject("life-span")),
                    disambiguation = a.cleanString("disambiguation"),
                    tags = topTags
                )
            )
        }
        return results
    }

    private fun parseReleaseGroups(rgArr: JSONArray?): List<ReleaseGroupItem> {
        val releases = mutableListOf<ReleaseGroupItem>()
        if (rgArr != null) {
            for (i in 0 until rgArr.length()) {
                val rg = rgArr.getJSONObject(i)
                val secArr = rg.optJSONArray("secondary-types")
                val secTypes = mutableListOf<String>()
                if (secArr != null) {
                    for (s in 0 until secArr.length()) {
                        val st = secArr.optString(s, "").trim()
                        if (st.isNotBlank()) secTypes.add(st)
                    }
                }
                releases.add(
                    ReleaseGroupItem(
                        id = rg.cleanString("id"),
                        title = rg.cleanString("title"),
                        primaryType = rg.cleanString("primary-type"),
                        secondaryTypes = secTypes,
                        firstReleaseDate = rg.cleanString("first-release-date")
                    )
                )
            }
        }
        return releases.sortedWith(
            compareByDescending<ReleaseGroupItem> { it.firstReleaseDate.isNotBlank() }
                .thenByDescending { it.firstReleaseDate }
                .thenBy { it.title }
        )
    }

    suspend fun fetchArtistProfile(mbid: String): ArtistFullProfile {
        profileCache.get(mbid)?.let { return it }

        // Single request includes release-groups, tags, genres, member relations, and URLs
        val artistJson = mbGetJson(
            "https://musicbrainz.org/ws/2/artist/$mbid?inc=release-groups+tags+genres+artist-rels+url-rels&fmt=json"
        )

        val name = artistJson.cleanString("name")
        val type = artistJson.cleanString("type")
        val disambiguation = artistJson.cleanString("disambiguation")
        val years = formatLifeSpan(artistJson.optJSONObject("life-span"))

        val beginArea = artistJson.optJSONObject("begin-area")?.cleanString("name").orEmpty()
        val area = artistJson.optJSONObject("area")?.cleanString("name").orEmpty()
        val country = artistJson.cleanString("country")
        val origin = listOf(beginArea, area.ifBlank { country })
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(", ")

        val tagScores = linkedMapOf<String, Int>()
        listOf("genres", "tags").forEach { field ->
            val arr = artistJson.optJSONArray(field) ?: return@forEach
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val tName = obj.cleanString("name")
                val cnt = obj.optInt("count", 0)
                if (tName.isNotBlank()) {
                    tagScores[tName] = maxOf(tagScores[tName] ?: 0, cnt)
                }
            }
        }
        val tags = tagScores.entries.sortedByDescending { it.value }.take(10).map { it.key }

        val related = mutableListOf<RelatedArtistItem>()
        val links = mutableListOf<ExternalLinkItem>()
        var wikiUrl: String? = null
        var wikidataId: String? = null

        val rels = artistJson.optJSONArray("relations")
        if (rels != null) {
            for (i in 0 until rels.length()) {
                val r = rels.getJSONObject(i)
                val targetType = r.cleanString("target-type")
                val relType = r.cleanString("type")

                if (targetType == "artist") {
                    val targetArtist = r.optJSONObject("artist") ?: continue
                    val targetId = targetArtist.cleanString("id")
                    val targetName = targetArtist.cleanString("name")
                    if (targetId.isBlank() || targetName.isBlank()) continue

                    val attrs = mutableListOf<String>()
                    val attrArr = r.optJSONArray("attributes")
                    if (attrArr != null) {
                        for (k in 0 until attrArr.length()) {
                            val v = attrArr.optString(k, "").trim()
                            if (v.isNotBlank()) attrs.add(v)
                        }
                    }

                    val direction = r.cleanString("direction")
                    val baseRole = when {
                        relType == "member of band" && direction == "forward" -> "Member of"
                        relType == "member of band" -> "Member"
                        else -> relType.replaceFirstChar { it.uppercase() }
                    }
                    val roleLabel = if (attrs.isNotEmpty()) {
                        "$baseRole (${attrs.take(3).joinToString(", ")})"
                    } else {
                        baseRole
                    }

                    val relYears = formatLifeSpan(r)
                    related.add(
                        RelatedArtistItem(
                            id = targetId,
                            name = targetName,
                            role = roleLabel,
                            years = relYears
                        )
                    )
                } else if (targetType == "url") {
                    val resource = r.optJSONObject("url")?.cleanString("resource").orEmpty()
                    if (resource.isBlank()) continue

                    if (resource.contains("en.wikipedia.org/wiki/")) {
                        wikiUrl = resource
                    } else if (resource.contains("wikidata.org/wiki/Q")) {
                        wikidataId = resource.substringAfterLast("/")
                    }

                    val prettyLabel = when {
                        resource.contains("bandcamp.com") -> "Bandcamp"
                        resource.contains("discogs.com") -> "Discogs"
                        resource.contains("metal-archives.com") -> "Metal Archives"
                        resource.contains("rateyourmusic.com") -> "Rate Your Music"
                        resource.contains("allmusic.com") -> "AllMusic"
                        resource.contains("last.fm") -> "Last.fm"
                        resource.contains("en.wikipedia.org") -> "Wikipedia"
                        resource.contains("spotify.com") -> "Spotify"
                        resource.contains("youtube.com") -> "YouTube"
                        relType == "official homepage" -> "Official Site"
                        else -> null
                    }
                    if (prettyLabel != null && links.none { it.url == resource }) {
                        links.add(ExternalLinkItem(prettyLabel, resource))
                    }
                }
            }
        }

        val uniqueRelated = related
            .groupBy { it.id }
            .map { (_, items) ->
                val first = items.first()
                val combinedRoles = items.map { it.role }.distinct().joinToString(" · ")
                first.copy(role = combinedRoles)
            }

        // Parse embedded release-groups; only fetch full 100-item list if capped at 25
        val initialReleases = parseReleaseGroups(artistJson.optJSONArray("release-groups"))
        val finalReleases = if (initialReleases.size >= 25) {
            try {
                val rgJson = mbGetJson(
                    "https://musicbrainz.org/ws/2/release-group?artist=$mbid&limit=100&fmt=json"
                )
                val expanded = parseReleaseGroups(rgJson.optJSONArray("release-groups"))
                if (expanded.isNotEmpty()) expanded else initialReleases
            } catch (_: Exception) {
                initialReleases
            }
        } else {
            initialReleases
        }

        val (bio, photoUrl) = fetchWikipediaSummary(name, wikiUrl, wikidataId)

        val profile = ArtistFullProfile(
            id = mbid,
            name = name,
            type = type,
            origin = origin,
            years = years,
            disambiguation = disambiguation,
            tags = tags,
            bio = bio,
            photoUrl = photoUrl,
            releases = finalReleases,
            relatedArtists = uniqueRelated,
            externalLinks = links.sortedBy { it.label }
        )
        profileCache.put(mbid, profile)
        return profile
    }

    private suspend fun fetchWikipediaSummary(
        artistName: String,
        wikiUrl: String?,
        wikidataId: String?
    ): Pair<String, String?> = withContext(Dispatchers.IO) {
        try {
            var wikiTitle: String? = wikiUrl?.substringAfter("/wiki/")?.substringBefore("#")

            if (wikiTitle.isNullOrBlank() && !wikidataId.isNullOrBlank()) {
                val wdRaw = httpGetString(
                    "https://www.wikidata.org/w/api.php?action=wbgetentities&ids=$wikidataId&props=sitelinks&sitefilter=enwiki&format=json"
                )
                val wdJson = JSONObject(wdRaw)
                val entity = wdJson.optJSONObject("entities")?.optJSONObject(wikidataId)
                val enTitle = entity?.optJSONObject("sitelinks")
                    ?.optJSONObject("enwiki")
                    ?.cleanString("title")
                if (!enTitle.isNullOrBlank()) {
                    wikiTitle = URLEncoder.encode(enTitle.replace(" ", "_"), "UTF-8")
                }
            }

            val usedExactLink = !wikiTitle.isNullOrBlank()
            val titleToQuery = wikiTitle ?: URLEncoder.encode(artistName.replace(" ", "_"), "UTF-8")
            val raw = httpGetString("https://en.wikipedia.org/api/rest_v1/page/summary/$titleToQuery")
            val json = JSONObject(raw)

            if (json.cleanString("type") == "disambiguation") {
                return@withContext "" to null
            }

            val extract = json.cleanString("extract")
            val desc = json.cleanString("description").lowercase()

            if (!usedExactLink) {
                val musicKeywords = listOf(
                    "band", "musician", "singer", "composer", "duo", "trio", "quartet",
                    "album", "metal", "rock", "jazz", "ambient", "shoegaze", "electronic",
                    "guitarist", "drummer", "vocalist", "producer", "record", "music"
                )
                val combined = "$desc ${extract.lowercase()}"
                if (musicKeywords.none { combined.contains(it) }) {
                    return@withContext "" to null
                }
            }

            val thumb = json.optJSONObject("thumbnail")?.cleanString("source")?.ifBlank { null }
            extract to thumb
        } catch (_: Exception) {
            "" to null
        }
    }

    suspend fun fetchTracklist(releaseGroupId: String): AlbumTracklist {
        tracklistCache.get(releaseGroupId)?.let { return it }

        val json = mbGetJson(
            "https://musicbrainz.org/ws/2/release?release-group=$releaseGroupId&inc=recordings+labels&limit=5&fmt=json"
        )
        val arr = json.optJSONArray("releases")
            ?: return AlbumTracklist("", "", "", "", emptyList())

        var chosen: JSONObject? = null
        for (i in 0 until arr.length()) {
            val rel = arr.getJSONObject(i)
            val hasTracks = (rel.optJSONArray("media")?.length() ?: 0) > 0
            val isOfficial = rel.cleanString("status").equals("Official", true)
            if (chosen == null || (hasTracks && isOfficial)) {
                chosen = rel
                if (hasTracks && isOfficial) break
            }
        }
        val rel = chosen ?: return AlbumTracklist("", "", "", "", emptyList())

        val tracks = mutableListOf<TrackItem>()
        val mediaArr = rel.optJSONArray("media")
        if (mediaArr != null) {
            for (m in 0 until mediaArr.length()) {
                val medium = mediaArr.getJSONObject(m)
                val tArr = medium.optJSONArray("tracks") ?: continue
                for (t in 0 until tArr.length()) {
                    val tr = tArr.getJSONObject(t)
                    val num = tr.cleanString("number").ifBlank { "${tracks.size + 1}" }
                    val title = tr.cleanString("title")
                    val len = tr.optLong("length", 0L)
                    tracks.add(TrackItem(num, title, formatDuration(len)))
                }
            }
        }

        var labelName = ""
        var catNo = ""
        val labelArr = rel.optJSONArray("label-info")
        if (labelArr != null && labelArr.length() > 0) {
            val firstLabel = labelArr.getJSONObject(0)
            labelName = firstLabel.optJSONObject("label")?.cleanString("name").orEmpty()
            catNo = firstLabel.cleanString("catalog-number")
        }

        val result = AlbumTracklist(
            releaseTitle = rel.cleanString("title"),
            releaseDate = rel.cleanString("date"),
            label = labelName,
            catalogNumber = catNo,
            tracks = tracks
        )
        if (tracks.isNotEmpty()) {
            tracklistCache.put(releaseGroupId, result)
        }
        return result
    }
}

private object DigStore {
    private const val FILE_NAME = "digging_log.json"

    fun load(context: Context): List<DigEntry> {
        val file = File(context.filesDir, FILE_NAME)
        if (!file.exists()) return emptyList()
        return try {
            parseJson(file.readText())
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun save(context: Context, entries: List<DigEntry>) {
        val file = File(context.filesDir, FILE_NAME)
        file.writeText(toJson(entries))
    }

    fun toJson(entries: List<DigEntry>): String {
        val arr = JSONArray()
        entries.forEach { e ->
            arr.put(
                JSONObject()
                    .put("id", e.id)
                    .put("artist", e.artist)
                    .put("release", e.release)
                    .put("genre", e.genre)
                    .put("sourceNote", e.sourceNote)
                    .put("status", e.status.name)
                    .put("createdAt", e.createdAt)
            )
        }
        return arr.toString(2)
    }

    fun parseJson(raw: String): List<DigEntry> {
        val arr = JSONArray(raw)
        val out = mutableListOf<DigEntry>()
        for (i in 0 until arr.length()) {
            val obj = arr.getJSONObject(i)
            out.add(
                DigEntry(
                    id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                    artist = obj.optString("artist", ""),
                    release = obj.optString("release", ""),
                    genre = obj.optString("genre", "Other").ifBlank { "Other" },
                    sourceNote = obj.optString("sourceNote", ""),
                    status = DigStatus.fromName(obj.optString("status", "QUEUED")),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                )
            )
        }
        return out.sortedByDescending { it.createdAt }
    }
}

private data class ParsedShare(
    val artist: String,
    val release: String,
    val sourceNote: String
)

private fun parseSharedText(raw: String): ParsedShare {
    val cleaned = raw.trim()
    val urlRegex = Regex("https?://\\S+")
    val foundUrl = urlRegex.find(cleaned)?.value.orEmpty()
    val withoutUrl = cleaned.replace(urlRegex, "").trim()

    val separators = listOf(" - ", " – ", " — ")
    for (sep in separators) {
        if (withoutUrl.contains(sep)) {
            val parts = withoutUrl.split(sep, limit = 2)
            return ParsedShare(
                artist = parts[0].trim(),
                release = parts[1].trim(),
                sourceNote = foundUrl
            )
        }
    }
    return ParsedShare(
        artist = withoutUrl.ifBlank { cleaned },
        release = "",
        sourceNote = foundUrl
    )
}

private fun guessGenreFromTags(tags: List<String>): String {
    val joined = tags.joinToString(" ").lowercase()
    return when {
        joined.contains("blackgaze") -> "Blackgaze"
        joined.contains("shoegaze") || joined.contains("dream pop") -> "Shoegaze"
        joined.contains("jazz") -> "Jazz"
        joined.contains("ambient") || joined.contains("drone") -> "Ambient"
        joined.contains("metal") || joined.contains("doom") || joined.contains("grind") -> "Metal"
        else -> "Other"
    }
}

private fun launchLookup(
    context: Context,
    target: LookupTarget,
    artist: String,
    release: String = ""
) {
    val cleanArtist = artist.trim()
    val cleanRelease = release.trim()
    val fullQuery = listOf(cleanArtist, cleanRelease).filter { it.isNotBlank() }.joinToString(" ")
    if (fullQuery.isBlank()) {
        Toast.makeText(context, "Enter an artist or release first", Toast.LENGTH_SHORT).show()
        return
    }

    if (target == LookupTarget.METALLUM) {
        val maQuery = cleanArtist.ifBlank { cleanRelease }
        val directIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, maQuery)
            setPackage("com.metallummobile")
        }
        try {
            context.startActivity(directIntent)
            return
        } catch (_: ActivityNotFoundException) {
            val encoded = URLEncoder.encode(maQuery, "UTF-8")
            val fallback = "https://www.metal-archives.com/search?searchString=$encoded&type=band_name"
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(fallback)))
            return
        }
    }

    val url = when (target) {
        LookupTarget.RYM -> {
            if (cleanArtist.isNotBlank()) {
                val encoded = URLEncoder.encode(cleanArtist, "UTF-8")
                "https://rateyourmusic.com/search?searchterm=$encoded&searchtype=a"
            } else {
                val encoded = URLEncoder.encode(cleanRelease, "UTF-8")
                "https://rateyourmusic.com/search?searchterm=$encoded&searchtype=l"
            }
        }
        LookupTarget.DISCOGS -> {
            val encoded = URLEncoder.encode(fullQuery, "UTF-8")
            "https://www.discogs.com/search/?q=$encoded&type=all"
        }
        LookupTarget.BANDCAMP -> {
            val encoded = URLEncoder.encode(fullQuery, "UTF-8")
            "https://bandcamp.com/search?q=$encoded"
        }
        LookupTarget.SPOTIFY -> {
            "https://open.spotify.com/search/${Uri.encode(fullQuery)}"
        }
        LookupTarget.YOUTUBE -> {
            val encoded = URLEncoder.encode(fullQuery, "UTF-8")
            "https://www.youtube.com/results?search_query=$encoded"
        }
        LookupTarget.METALLUM -> return
    }

    openExternalUrl(context, url)
}

private fun openExternalUrl(context: Context, url: String) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
    } catch (_: Exception) {
        Toast.makeText(context, "No app available to open link", Toast.LENGTH_SHORT).show()
    }
}

class MainActivity : ComponentActivity() {

    private var pendingSharedText by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.light(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )

        extractSharedText(intent)?.let { pendingSharedText = it }

        setContent {
            RabbitHoleTheme {
                RabbitHoleApp(
                    incomingSharedText = pendingSharedText,
                    onConsumeSharedText = { pendingSharedText = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        extractSharedText(intent)?.let { pendingSharedText = it }
    }

    private fun extractSharedText(intent: Intent?): String? {
        if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            return intent.getStringExtra(Intent.EXTRA_TEXT)?.trim()?.ifBlank { null }
        }
        return null
    }
}

@Composable
private fun RabbitHoleTheme(content: @Composable () -> Unit) {
    val scheme = lightColorScheme(
        primary = Terracotta,
        onPrimary = Color.White,
        background = BgPastelCream,
        onBackground = TextDarkBrown,
        surface = SurfaceLinen,
        onSurface = TextDarkBrown,
        surfaceVariant = CardWhite,
        onSurfaceVariant = TextWarmTaupe,
        outline = PastelBorder
    )
    MaterialTheme(colorScheme = scheme, content = content)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun RabbitHoleApp(
    incomingSharedText: String?,
    onConsumeSharedText: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentTab by remember { mutableStateOf(AppTab.EXPLORE) }
    var entries by remember { mutableStateOf(DigStore.load(context)) }

    // Explore state
    var searchQuery by remember { mutableStateOf("") }
    var searchResults by remember { mutableStateOf<List<ArtistSearchItem>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var searchError by remember { mutableStateOf<String?>(null) }
    var hasSearched by remember { mutableStateOf(false) }

    // Artist rabbit-hole stack: list of (mbid, name)
    var artistStack by remember { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var loadedProfile by remember { mutableStateOf<ArtistFullProfile?>(null) }
    var isLoadingProfile by remember { mutableStateOf(false) }
    var profileError by remember { mutableStateOf<String?>(null) }
    var reloadNonce by remember { mutableStateOf(0) }

    // Album tracklist modal state
    var selectedAlbumForTracks by remember { mutableStateOf<Pair<String, ReleaseGroupItem>?>(null) }

    // Digging Log state
    var filterQuery by remember { mutableStateOf("") }
    var showFilterSearch by remember { mutableStateOf(false) }
    var selectedStatus by remember { mutableStateOf<DigStatus?>(DigStatus.QUEUED) }
    var selectedGenre by remember { mutableStateOf("All") }

    var editingEntry by remember { mutableStateOf<DigEntry?>(null) }
    var draftPrefill by remember { mutableStateOf<ParsedShare?>(null) }
    var draftGenre by remember { mutableStateOf("Metal") }
    var showEntryDialog by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }

    fun persist(updated: List<DigEntry>) {
        entries = updated
        DigStore.save(context, updated)
    }

    fun runArtistSearch(query: String) {
        val clean = query.trim()
        if (clean.isBlank()) return
        currentTab = AppTab.EXPLORE
        artistStack = emptyList()
        loadedProfile = null
        searchQuery = clean
        hasSearched = true
        searchError = null
        isSearching = true

        scope.launch {
            try {
                searchResults = MusicApi.searchArtists(clean)
            } catch (e: Exception) {
                searchError = "Couldn't reach MusicBrainz (${e.message ?: "network error"}). Try again."
                searchResults = emptyList()
            } finally {
                isSearching = false
            }
        }
    }

    fun openArtist(mbid: String, name: String) {
        currentTab = AppTab.EXPLORE
        val existingIdx = artistStack.indexOfFirst { it.first == mbid }
        artistStack = if (existingIdx >= 0) {
            artistStack.take(existingIdx + 1)
        } else {
            artistStack + (mbid to name)
        }
    }

    val activeArtistId = artistStack.lastOrNull()?.first
    LaunchedEffect(activeArtistId, reloadNonce) {
        if (activeArtistId == null) {
            loadedProfile = null
            profileError = null
            isLoadingProfile = false
            return@LaunchedEffect
        }
        isLoadingProfile = true
        profileError = null
        loadedProfile = null
        try {
            loadedProfile = MusicApi.fetchArtistProfile(activeArtistId)
        } catch (e: Exception) {
            profileError = "Could not load artist details (${e.message ?: "network error"})."
        } finally {
            isLoadingProfile = false
        }
    }

    BackHandler(enabled = currentTab == AppTab.EXPLORE && artistStack.isNotEmpty()) {
        artistStack = artistStack.dropLast(1)
    }

    LaunchedEffect(incomingSharedText) {
        if (!incomingSharedText.isNullOrBlank()) {
            editingEntry = null
            draftPrefill = parseSharedText(incomingSharedText)
            draftGenre = "Metal"
            showEntryDialog = true
            onConsumeSharedText()
        }
    }

    Scaffold(
        containerColor = BgPastelCream,
        topBar = {
            TopAppBar(
                navigationIcon = {
                    if (currentTab == AppTab.EXPLORE && artistStack.isNotEmpty()) {
                        IconButton(onClick = { artistStack = artistStack.dropLast(1) }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = TextDarkBrown
                            )
                        }
                    }
                },
                title = {
                    if (currentTab == AppTab.EXPLORE && artistStack.isNotEmpty()) {
                        Column {
                            Text(
                                text = artistStack.last().second,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = TextDarkBrown
                            )
                            Text(
                                text = if (artistStack.size > 1) {
                                    "Depth ${artistStack.size} · MusicBrainz + Wiki"
                                } else {
                                    "MusicBrainz + Cover Art + Wiki"
                                },
                                fontSize = 11.sp,
                                color = TextWarmTaupe
                            )
                        }
                    } else {
                        Column {
                            Text("Rabbit Hole", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TextDarkBrown)
                            Text(
                                text = if (currentTab == AppTab.EXPLORE) {
                                    "In-app cross-genre encyclopedia"
                                } else {
                                    "${entries.count { it.status == DigStatus.QUEUED }} queued · ${entries.size} saved"
                                },
                                fontSize = 11.sp,
                                color = TextWarmTaupe
                            )
                        }
                    }
                },
                actions = {
                    if (currentTab == AppTab.LOG) {
                        IconButton(onClick = {
                            showFilterSearch = !showFilterSearch
                            if (!showFilterSearch) filterQuery = ""
                        }) {
                            Icon(
                                imageVector = if (showFilterSearch) Icons.Default.Close else Icons.Default.Search,
                                contentDescription = "Filter log",
                                tint = if (showFilterSearch) Terracotta else TextDarkBrown
                            )
                        }
                        TextButton(onClick = { showBackupDialog = true }) {
                            Text("Backup", color = Terracotta, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = SurfaceLinen,
                    titleContentColor = TextDarkBrown
                )
            )
        },
        bottomBar = {
            Surface(
                color = SurfaceLinen,
                border = BorderStroke(1.dp, PastelBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    val exploreSelected = currentTab == AppTab.EXPLORE
                    Surface(
                        onClick = { currentTab = AppTab.EXPLORE },
                        shape = RoundedCornerShape(10.dp),
                        color = if (exploreSelected) Terracotta else CardWhite,
                        border = BorderStroke(1.dp, if (exploreSelected) Terracotta else PastelBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Explore",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = if (exploreSelected) Color.White else TextDarkBrown
                            )
                        }
                    }

                    val logSelected = currentTab == AppTab.LOG
                    val queuedCount = entries.count { it.status == DigStatus.QUEUED }
                    Surface(
                        onClick = { currentTab = AppTab.LOG },
                        shape = RoundedCornerShape(10.dp),
                        color = if (logSelected) Terracotta else CardWhite,
                        border = BorderStroke(1.dp, if (logSelected) Terracotta else PastelBorder),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (queuedCount > 0) "Saved Log ($queuedCount)" else "Saved Log",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = if (logSelected) Color.White else TextDarkBrown
                            )
                        }
                    }
                }
            }
        },
        floatingActionButton = {
            if (currentTab == AppTab.LOG) {
                FloatingActionButton(
                    onClick = {
                        editingEntry = null
                        draftPrefill = null
                        draftGenre = "Metal"
                        showEntryDialog = true
                    },
                    containerColor = Terracotta,
                    contentColor = Color.White
                ) {
                    Icon(Icons.Default.Add, contentDescription = "Log find")
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(BgPastelCream)
        ) {
            if (currentTab == AppTab.EXPLORE) {
                if (artistStack.isEmpty()) {
                    ExploreSearchScreen(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        onSearch = { runArtistSearch(searchQuery) },
                        isSearching = isSearching,
                        hasSearched = hasSearched,
                        error = searchError,
                        results = searchResults,
                        onSelectArtist = { openArtist(it.id, it.name) },
                        onQuickExternal = { target ->
                            val parsed = parseSharedText(searchQuery)
                            launchLookup(context, target, parsed.artist, parsed.release)
                        }
                    )
                } else {
                    ArtistDetailScreen(
                        stack = artistStack,
                        profile = loadedProfile,
                        isLoading = isLoadingProfile,
                        error = profileError,
                        onJumpToStackIndex = { idx -> artistStack = artistStack.take(idx + 1) },
                        onRetry = { reloadNonce++ },
                        onSelectRelatedArtist = { rel -> openArtist(rel.id, rel.name) },
                        onSelectAlbum = { artistName, rg ->
                            selectedAlbumForTracks = artistName to rg
                        },
                        onSaveToLog = { prof ->
                            editingEntry = null
                            draftPrefill = ParsedShare(
                                artist = prof.name,
                                release = "",
                                sourceNote = if (artistStack.size > 1) {
                                    "Via ${artistStack[artistStack.lastIndex - 1].second}"
                                } else {
                                    "Explored in Rabbit Hole"
                                }
                            )
                            draftGenre = guessGenreFromTags(prof.tags)
                            showEntryDialog = true
                        },
                        onLaunchExternal = { target, artist, release ->
                            launchLookup(context, target, artist, release)
                        },
                        onOpenUrl = { url -> openExternalUrl(context, url) }
                    )
                }
            } else {
                SavedLogScreen(
                    entries = entries,
                    filterQuery = filterQuery,
                    showFilterSearch = showFilterSearch,
                    onFilterQueryChange = { filterQuery = it },
                    selectedStatus = selectedStatus,
                    onStatusChange = { selectedStatus = it },
                    selectedGenre = selectedGenre,
                    onGenreChange = { selectedGenre = it },
                    onCycleStatus = { entry ->
                        persist(entries.map {
                            if (it.id == entry.id) it.copy(status = it.status.next()) else it
                        })
                    },
                    onEdit = { entry ->
                        editingEntry = entry
                        draftPrefill = null
                        draftGenre = entry.genre
                        showEntryDialog = true
                    },
                    onDelete = { entry ->
                        persist(entries.filterNot { it.id == entry.id })
                    },
                    onExploreArtist = { artistName ->
                        runArtistSearch(artistName)
                    },
                    onLaunch = { target, entry ->
                        launchLookup(context, target, entry.artist, entry.release)
                    }
                )
            }
        }
    }

    selectedAlbumForTracks?.let { (artistName, rg) ->
        TracklistDialog(
            artistName = artistName,
            releaseGroup = rg,
            onDismiss = { selectedAlbumForTracks = null },
            onSaveAlbumToLog = {
                selectedAlbumForTracks = null
                editingEntry = null
                draftPrefill = ParsedShare(
                    artist = artistName,
                    release = rg.title,
                    sourceNote = "Discography (${rg.year})"
                )
                draftGenre = loadedProfile?.let { guessGenreFromTags(it.tags) } ?: "Other"
                showEntryDialog = true
            },
            onLaunch = { target -> launchLookup(context, target, artistName, rg.title) }
        )
    }

    if (showEntryDialog) {
        EntryEditorDialog(
            existing = editingEntry,
            prefill = draftPrefill,
            initialGenre = draftGenre,
            onDismiss = {
                showEntryDialog = false
                editingEntry = null
                draftPrefill = null
            },
            onSave = { saved ->
                val updated = if (editingEntry != null) {
                    entries.map { if (it.id == saved.id) saved else it }
                } else {
                    listOf(saved) + entries
                }
                persist(updated)
                showEntryDialog = false
                editingEntry = null
                draftPrefill = null
                Toast.makeText(context, "Saved to log", Toast.LENGTH_SHORT).show()
            }
        )
    }

    if (showBackupDialog) {
        BackupDialog(
            entries = entries,
            onImportMerged = { imported ->
                val existingIds = entries.map { it.id }.toSet()
                val newOnes = imported.filterNot { it.id in existingIds }
                persist((newOnes + entries).sortedByDescending { it.createdAt })
                Toast.makeText(context, "Imported ${newOnes.size} new entries", Toast.LENGTH_SHORT).show()
                showBackupDialog = false
            },
            onDismiss = { showBackupDialog = false }
        )
    }
}

@Composable
private fun ExploreSearchScreen(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
    isSearching: Boolean,
    hasSearched: Boolean,
    error: String?,
    results: List<ArtistSearchItem>,
    onSelectArtist: (ArtistSearchItem) -> Unit,
    onQuickExternal: (LookupTarget) -> Unit
) {
    val keyboard = LocalSoftwareKeyboardController.current

    Column(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(SurfaceLinen)
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Search any artist (Alcest, Grouper, Ahab...)", fontSize = 13.sp) },
                    singleLine = true,
                    colors = pastelFieldColors(),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        keyboard?.hide()
                        onSearch()
                    }),
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(Icons.Default.Close, contentDescription = "Clear", tint = TextWarmTaupe)
                            }
                        }
                    },
                    modifier = Modifier.weight(1f)
                )
                Button(
                    onClick = {
                        keyboard?.hide()
                        onSearch()
                    },
                    enabled = query.isNotBlank() && !isSearching,
                    colors = ButtonDefaults.buttonColors(containerColor = Terracotta, contentColor = Color.White),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Search", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
            }
        }

        HorizontalDivider(color = PastelBorder)

        when {
            isSearching -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = Terracotta)
                        Spacer(Modifier.height(10.dp))
                        Text("Searching MusicBrainz...", color = TextWarmTaupe, fontSize = 13.sp)
                    }
                }
            }
            error != null -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(error, color = ColorYouTube, fontSize = 14.sp)
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = onSearch,
                            colors = ButtonDefaults.buttonColors(containerColor = Terracotta, contentColor = Color.White)
                        ) {
                            Text("Retry")
                        }
                    }
                }
            }
            !hasSearched -> {
                Box(
                    modifier = Modifier.fillMaxSize().padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "Explore Any Artist In-App",
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = TextDarkBrown
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Search shoegaze, blackgaze, ambient, jazz, or metal to fetch bio, discography, album art, tracklists, and band members right here.",
                            color = TextWarmTaupe,
                            fontSize = 13.sp
                        )
                    }
                }
            }
            results.isEmpty() -> {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text("No artists found on MusicBrainz for \"$query\".", color = TextWarmTaupe, fontSize = 14.sp)
                    Spacer(Modifier.height(12.dp))
                    Text("Try external lookup:", color = TextWarmTaupe, fontSize = 12.sp)
                    Spacer(Modifier.height(8.dp))
                    ExternalLauncherRow(onLaunch = onQuickExternal)
                }
            }
            else -> {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(results, key = { it.id }) { item ->
                        Card(
                            onClick = { onSelectArtist(item) },
                            colors = CardDefaults.cardColors(containerColor = CardWhite),
                            border = BorderStroke(1.dp, PastelBorder),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = item.name,
                                        color = TextDarkBrown,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        modifier = Modifier.weight(1f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (item.type.isNotBlank()) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = SurfaceLinen
                                        ) {
                                            Text(
                                                text = item.type,
                                                fontSize = 11.sp,
                                                color = TextWarmTaupe,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }

                                val subtitleParts = listOf(item.country, item.years, item.disambiguation)
                                    .filter { it.isNotBlank() }
                                if (subtitleParts.isNotEmpty()) {
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = subtitleParts.joinToString(" · "),
                                        color = TextWarmTaupe,
                                        fontSize = 12.sp,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                if (item.tags.isNotEmpty()) {
                                    Spacer(Modifier.height(6.dp))
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        modifier = Modifier.horizontalScroll(rememberScrollState())
                                    ) {
                                        item.tags.forEach { tag ->
                                            Surface(
                                                shape = RoundedCornerShape(10.dp),
                                                color = BgPastelCream,
                                                border = BorderStroke(1.dp, PastelBorder)
                                            ) {
                                                Text(
                                                    text = tag,
                                                    fontSize = 11.sp,
                                                    color = Terracotta,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ArtistDetailScreen(
    stack: List<Pair<String, String>>,
    profile: ArtistFullProfile?,
    isLoading: Boolean,
    error: String?,
    onJumpToStackIndex: (Int) -> Unit,
    onRetry: () -> Unit,
    onSelectRelatedArtist: (RelatedArtistItem) -> Unit,
    onSelectAlbum: (String, ReleaseGroupItem) -> Unit,
    onSaveToLog: (ArtistFullProfile) -> Unit,
    onLaunchExternal: (LookupTarget, String, String) -> Unit,
    onOpenUrl: (String) -> Unit
) {
    var activeSection by remember(profile?.id) { mutableStateOf(ArtistSection.DISCOGRAPHY) }
    var discogFilter by remember(profile?.id) { mutableStateOf("All") }
    var bioExpanded by remember(profile?.id) { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        if (stack.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(SurfaceLinen)
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                stack.forEachIndexed { idx, (_, name) ->
                    if (idx > 0) {
                        Text(" › ", color = TextWarmTaupe, fontSize = 12.sp)
                    }
                    val isCurrent = idx == stack.lastIndex
                    Surface(
                        onClick = { if (!isCurrent) onJumpToStackIndex(idx) },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isCurrent) Terracotta else CardWhite,
                        border = BorderStroke(1.dp, if (isCurrent) Terracotta else PastelBorder)
                    ) {
                        Text(
                            text = name,
                            fontSize = 11.sp,
                            fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                            color = if (isCurrent) Color.White else TextDarkBrown,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                        )
                    }
                }
            }
            HorizontalDivider(color = PastelBorder)
        }

        when {
            isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = Terracotta)
                        Spacer(Modifier.height(10.dp))
                        Text("Fetching bio & discography...", color = TextWarmTaupe, fontSize = 13.sp)
                    }
                }
            }
            error != null || profile == null -> {
                val currentArtistName = stack.lastOrNull()?.second.orEmpty()
                Box(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(error ?: "Unable to load profile", color = ColorYouTube, fontSize = 14.sp)
                        Spacer(Modifier.height(12.dp))
                        Button(
                            onClick = onRetry,
                            colors = ButtonDefaults.buttonColors(containerColor = Terracotta, contentColor = Color.White)
                        ) {
                            Text("Retry")
                        }
                        if (currentArtistName.isNotBlank()) {
                            Spacer(Modifier.height(20.dp))
                            Text(
                                "Or open $currentArtistName directly on:",
                                color = TextWarmTaupe,
                                fontSize = 12.sp
                            )
                            Spacer(Modifier.height(8.dp))
                            ExternalLauncherRow(
                                onLaunch = { target -> onLaunchExternal(target, currentArtistName, "") }
                            )
                        }
                    }
                }
            }
            else -> {
                val filteredReleases = remember(profile.releases, discogFilter) {
                    if (discogFilter == "All") {
                        profile.releases
                    } else {
                        profile.releases.filter { it.categoryLabel.equals(discogFilter, ignoreCase = true) }
                    }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = CardWhite),
                            border = BorderStroke(1.dp, PastelBorder),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(verticalAlignment = Alignment.Top) {
                                    if (!profile.photoUrl.isNullOrBlank()) {
                                        AsyncArtBox(
                                            url = profile.photoUrl,
                                            fallbackText = profile.name.take(2).uppercase(),
                                            modifier = Modifier
                                                .size(72.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                        )
                                        Spacer(Modifier.width(12.dp))
                                    }

                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = profile.name,
                                            color = TextDarkBrown,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 20.sp
                                        )
                                        val meta = listOf(profile.type, profile.origin, profile.years)
                                            .filter { it.isNotBlank() }
                                            .joinToString(" · ")
                                        if (meta.isNotBlank()) {
                                            Spacer(Modifier.height(3.dp))
                                            Text(meta, color = TextWarmTaupe, fontSize = 12.sp)
                                        }
                                        if (profile.disambiguation.isNotBlank()) {
                                            Spacer(Modifier.height(2.dp))
                                            Text(
                                                profile.disambiguation,
                                                color = Terracotta,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }

                                    Spacer(Modifier.width(6.dp))
                                    Button(
                                        onClick = { onSaveToLog(profile) },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Terracotta,
                                            contentColor = Color.White
                                        ),
                                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text("+ Log", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                    }
                                }

                                if (profile.tags.isNotEmpty()) {
                                    Spacer(Modifier.height(10.dp))
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                                        verticalArrangement = Arrangement.spacedBy(5.dp)
                                    ) {
                                        profile.tags.forEach { tag ->
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = SurfaceLinen
                                            ) {
                                                Text(
                                                    text = tag,
                                                    fontSize = 11.sp,
                                                    color = TextDarkBrown,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (profile.bio.isNotBlank()) {
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = profile.bio,
                                        color = TextDarkBrown,
                                        fontSize = 13.sp,
                                        lineHeight = 19.sp,
                                        maxLines = if (bioExpanded) Int.MAX_VALUE else 4,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.clickable { bioExpanded = !bioExpanded }
                                    )
                                    Text(
                                        text = if (bioExpanded) "Show less" else "Read more",
                                        color = Terracotta,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier
                                            .padding(top = 3.dp)
                                            .clickable { bioExpanded = !bioExpanded }
                                    )
                                }

                                Spacer(Modifier.height(12.dp))
                                ExternalLauncherRow(
                                    onLaunch = { target -> onLaunchExternal(target, profile.name, "") }
                                )
                            }
                        }
                    }

                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ArtistSection.entries.forEach { sec ->
                                val selected = activeSection == sec
                                val count = when (sec) {
                                    ArtistSection.DISCOGRAPHY -> profile.releases.size
                                    ArtistSection.MEMBERS -> profile.relatedArtists.size
                                    ArtistSection.LINKS -> profile.externalLinks.size
                                }
                                Surface(
                                    onClick = { activeSection = sec },
                                    shape = RoundedCornerShape(8.dp),
                                    color = if (selected) SurfaceLinen else CardWhite,
                                    border = BorderStroke(1.dp, if (selected) Terracotta else PastelBorder),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${sec.label.substringBefore(" ")} ($count)",
                                            fontSize = 12.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            color = if (selected) Terracotta else TextWarmTaupe,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }

                    when (activeSection) {
                        ArtistSection.DISCOGRAPHY -> {
                            item {
                                val categories = listOf("All", "Album", "EP", "Single", "Live", "Compilation")
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    categories.forEach { cat ->
                                        val selected = discogFilter == cat
                                        Surface(
                                            onClick = { discogFilter = cat },
                                            shape = RoundedCornerShape(14.dp),
                                            color = if (selected) Terracotta else CardWhite,
                                            border = BorderStroke(1.dp, if (selected) Terracotta else PastelBorder)
                                        ) {
                                            Text(
                                                text = cat,
                                                fontSize = 11.sp,
                                                color = if (selected) Color.White else TextWarmTaupe,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                            )
                                        }
                                    }
                                }
                            }

                            if (filteredReleases.isEmpty()) {
                                item {
                                    Text(
                                        "No releases in this category.",
                                        color = TextWarmTaupe,
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            } else {
                                items(filteredReleases, key = { it.id }) { rg ->
                                    ReleaseRowCard(
                                        releaseGroup = rg,
                                        onClick = { onSelectAlbum(profile.name, rg) }
                                    )
                                }
                            }
                        }

                        ArtistSection.MEMBERS -> {
                            if (profile.relatedArtists.isEmpty()) {
                                item {
                                    Text(
                                        "No member or side-project links listed on MusicBrainz for this artist.",
                                        color = TextWarmTaupe,
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            } else {
                                items(profile.relatedArtists, key = { it.id }) { rel ->
                                    Card(
                                        onClick = { onSelectRelatedArtist(rel) },
                                        colors = CardDefaults.cardColors(containerColor = CardWhite),
                                        border = BorderStroke(1.dp, PastelBorder),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = rel.name,
                                                    color = TextDarkBrown,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 15.sp
                                                )
                                                val sub = listOf(rel.role, rel.years)
                                                    .filter { it.isNotBlank() }
                                                    .joinToString(" · ")
                                                if (sub.isNotBlank()) {
                                                    Text(sub, color = TextWarmTaupe, fontSize = 12.sp)
                                                }
                                            }
                                            Text("Explore ›", color = Terracotta, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }

                        ArtistSection.LINKS -> {
                            if (profile.externalLinks.isEmpty()) {
                                item {
                                    Text(
                                        "No direct links listed on MusicBrainz. Use the MA/RYM/DC/BC/SP/YT buttons above.",
                                        color = TextWarmTaupe,
                                        fontSize = 13.sp,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            } else {
                                items(profile.externalLinks, key = { it.url }) { link ->
                                    Card(
                                        onClick = { onOpenUrl(link.url) },
                                        colors = CardDefaults.cardColors(containerColor = CardWhite),
                                        border = BorderStroke(1.dp, PastelBorder),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = link.label,
                                                    color = TextDarkBrown,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp
                                                )
                                                Text(
                                                    text = link.url,
                                                    color = TextWarmTaupe,
                                                    fontSize = 11.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text("Open ›", color = Terracotta, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReleaseRowCard(
    releaseGroup: ReleaseGroupItem,
    onClick: () -> Unit
) {
    val coverUrl = "https://coverartarchive.org/release-group/${releaseGroup.id}/front-250"

    Card(
        onClick = onClick,
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        border = BorderStroke(1.dp, PastelBorder),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncArtBox(
                url = coverUrl,
                fallbackText = releaseGroup.year.ifBlank { "♪" },
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(8.dp))
            )
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = releaseGroup.title,
                    color = TextDarkBrown,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (releaseGroup.year.isNotBlank()) {
                        Text(releaseGroup.year, color = Terracotta, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = SurfaceLinen
                    ) {
                        Text(
                            text = releaseGroup.categoryLabel,
                            fontSize = 10.sp,
                            color = TextWarmTaupe,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Text("Tracks ›", color = TextWarmTaupe, fontSize = 11.sp)
        }
    }
}

@Composable
private fun AsyncArtBox(
    url: String,
    fallbackText: String,
    modifier: Modifier = Modifier
) {
    var bitmap by remember(url) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(url) {
        bitmap = MusicApi.loadBitmap(url)
    }

    Box(
        modifier = modifier.background(SurfaceLinen),
        contentAlignment = Alignment.Center
    ) {
        val loaded = bitmap
        if (loaded != null) {
            Image(
                bitmap = loaded,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = fallbackText,
                color = TextWarmTaupe,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
private fun TracklistDialog(
    artistName: String,
    releaseGroup: ReleaseGroupItem,
    onDismiss: () -> Unit,
    onSaveAlbumToLog: () -> Unit,
    onLaunch: (LookupTarget) -> Unit
) {
    var tracklist by remember(releaseGroup.id) { mutableStateOf<AlbumTracklist?>(null) }
    var isLoading by remember(releaseGroup.id) { mutableStateOf(true) }
    var error by remember(releaseGroup.id) { mutableStateOf<String?>(null) }

    LaunchedEffect(releaseGroup.id) {
        isLoading = true
        error = null
        try {
            tracklist = MusicApi.fetchTracklist(releaseGroup.id)
        } catch (e: Exception) {
            error = "Could not load tracklist (${e.message ?: "error"})."
        } finally {
            isLoading = false
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceLinen,
        titleContentColor = TextDarkBrown,
        title = {
            Column {
                Text(releaseGroup.title, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                Text(
                    "$artistName · ${releaseGroup.year.ifBlank { releaseGroup.categoryLabel }}",
                    fontSize = 12.sp,
                    color = TextWarmTaupe
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                when {
                    isLoading -> {
                        Box(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 20.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = Terracotta, modifier = Modifier.size(28.dp))
                        }
                    }
                    error != null -> {
                        Text(error ?: "", color = ColorYouTube, fontSize = 13.sp)
                    }
                    tracklist != null -> {
                        val tl = tracklist!!
                        val labelInfo = listOf(tl.label, tl.catalogNumber, tl.releaseDate)
                            .filter { it.isNotBlank() }
                            .joinToString(" · ")
                        if (labelInfo.isNotBlank()) {
                            Text(labelInfo, color = TextWarmTaupe, fontSize = 12.sp)
                        }

                        if (tl.tracks.isEmpty()) {
                            Text("No tracklist found in MusicBrainz for this release.", color = TextWarmTaupe, fontSize = 13.sp)
                        } else {
                            Surface(
                                color = CardWhite,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, PastelBorder)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    tl.tracks.forEachIndexed { idx, track ->
                                        if (idx > 0) {
                                            HorizontalDivider(
                                                color = PastelBorder,
                                                modifier = Modifier.padding(vertical = 5.dp)
                                            )
                                        }
                                        Row(modifier = Modifier.fillMaxWidth()) {
                                            Text(
                                                text = "${track.number}.",
                                                color = TextWarmTaupe,
                                                fontSize = 12.sp,
                                                modifier = Modifier.width(26.dp)
                                            )
                                            Text(
                                                text = track.title,
                                                color = TextDarkBrown,
                                                fontSize = 13.sp,
                                                modifier = Modifier.weight(1f)
                                            )
                                            if (track.duration.isNotBlank()) {
                                                Spacer(Modifier.width(8.dp))
                                                Text(track.duration, color = TextWarmTaupe, fontSize = 12.sp)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                Text("Listen / Open on:", fontSize = 11.sp, color = TextWarmTaupe)
                ExternalLauncherRow(onLaunch = onLaunch)
            }
        },
        confirmButton = {
            Button(
                onClick = onSaveAlbumToLog,
                colors = ButtonDefaults.buttonColors(containerColor = Terracotta, contentColor = Color.White)
            ) {
                Text("+ Save Album")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = TextWarmTaupe)
            }
        }
    )
}

@Composable
private fun ExternalLauncherRow(
    onLaunch: (LookupTarget) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        LookupTarget.entries.forEach { target ->
            Surface(
                onClick = { onLaunch(target) },
                shape = RoundedCornerShape(6.dp),
                color = BgPastelCream,
                border = BorderStroke(1.dp, PastelBorder),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier.padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = target.shortLabel,
                        color = target.accent,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedLogScreen(
    entries: List<DigEntry>,
    filterQuery: String,
    showFilterSearch: Boolean,
    onFilterQueryChange: (String) -> Unit,
    selectedStatus: DigStatus?,
    onStatusChange: (DigStatus?) -> Unit,
    selectedGenre: String,
    onGenreChange: (String) -> Unit,
    onCycleStatus: (DigEntry) -> Unit,
    onEdit: (DigEntry) -> Unit,
    onDelete: (DigEntry) -> Unit,
    onExploreArtist: (String) -> Unit,
    onLaunch: (LookupTarget, DigEntry) -> Unit
) {
    val filteredEntries = remember(entries, selectedStatus, selectedGenre, filterQuery) {
        val q = filterQuery.trim().lowercase()
        entries.filter { e ->
            val statusOk = selectedStatus == null || e.status == selectedStatus
            val genreOk = selectedGenre == "All" || e.genre.equals(selectedGenre, ignoreCase = true)
            val queryOk = q.isBlank() ||
                e.artist.lowercase().contains(q) ||
                e.release.lowercase().contains(q) ||
                e.sourceNote.lowercase().contains(q) ||
                e.genre.lowercase().contains(q)
            statusOk && genreOk && queryOk
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (showFilterSearch) {
            OutlinedTextField(
                value = filterQuery,
                onValueChange = onFilterQueryChange,
                placeholder = { Text("Filter saved artists, notes, genres...", fontSize = 13.sp) },
                singleLine = true,
                colors = pastelFieldColors(),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            val statusOptions = listOf<Pair<String, DigStatus?>>(
                "Queued" to DigStatus.QUEUED,
                "Listened" to DigStatus.LISTENED,
                "Keep" to DigStatus.KEEP,
                "All" to null
            )
            statusOptions.forEach { (label, status) ->
                val count = if (status == null) entries.size else entries.count { it.status == status }
                FilterChip(
                    selected = selectedStatus == status,
                    onClick = { onStatusChange(status) },
                    label = { Text("$label ($count)", fontSize = 12.sp) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = SurfaceLinen,
                        selectedLabelColor = Terracotta,
                        containerColor = CardWhite,
                        labelColor = TextWarmTaupe
                    ),
                    border = BorderStroke(1.dp, if (selectedStatus == status) Terracotta else PastelBorder)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(start = 12.dp, end = 12.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            (listOf("All") + GenrePresets).forEach { genre ->
                val selected = selectedGenre == genre
                Surface(
                    onClick = { onGenreChange(genre) },
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected) SurfaceLinen else CardWhite,
                    border = BorderStroke(1.dp, if (selected) Terracotta else PastelBorder)
                ) {
                    Text(
                        text = genre,
                        fontSize = 11.sp,
                        color = if (selected) Terracotta else TextWarmTaupe,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }

        if (filteredEntries.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (entries.isEmpty()) {
                        "Your digging log is empty.\nExplore an artist and tap + Log, or Share a band name from any app."
                    } else {
                        "No entries match this filter."
                    },
                    color = TextWarmTaupe,
                    fontSize = 14.sp
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredEntries, key = { it.id }) { entry ->
                    DigEntryCard(
                        entry = entry,
                        onCycleStatus = { onCycleStatus(entry) },
                        onEdit = { onEdit(entry) },
                        onDelete = { onDelete(entry) },
                        onExplore = { onExploreArtist(entry.artist) },
                        onLaunch = { target -> onLaunch(target, entry) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DigEntryCard(
    entry: DigEntry,
    onCycleStatus: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onExplore: () -> Unit,
    onLaunch: (LookupTarget) -> Unit
) {
    val dateStr = remember(entry.createdAt) {
        SimpleDateFormat("dd MMM", Locale.getDefault()).format(Date(entry.createdAt))
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = CardWhite),
        border = BorderStroke(1.dp, PastelBorder),
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.artist,
                        color = TextDarkBrown,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (entry.release.isNotBlank()) {
                        Text(
                            text = entry.release,
                            color = Terracotta,
                            fontSize = 13.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.width(8.dp))

                Surface(
                    onClick = onCycleStatus,
                    shape = RoundedCornerShape(12.dp),
                    color = when (entry.status) {
                        DigStatus.QUEUED -> Color(0xFFFAF2ED)
                        DigStatus.LISTENED -> Color(0xFFEDF4F5)
                        DigStatus.KEEP -> Color(0xFFEEF7F2)
                    },
                    border = BorderStroke(
                        1.dp,
                        when (entry.status) {
                            DigStatus.QUEUED -> Terracotta
                            DigStatus.LISTENED -> ColorBandcamp
                            DigStatus.KEEP -> ColorSpotify
                        }
                    )
                ) {
                    Text(
                        text = entry.status.label,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = TextDarkBrown,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(Modifier.height(6.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = SurfaceLinen
                ) {
                    Text(
                        text = entry.genre,
                        fontSize = 11.sp,
                        color = TextWarmTaupe,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Spacer(Modifier.width(8.dp))
                Text(dateStr, fontSize = 11.sp, color = TextWarmTaupe)
                Spacer(Modifier.weight(1f))
                TextButton(
                    onClick = onExplore,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                ) {
                    Text("Explore In-App", color = Terracotta, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
                IconButton(onClick = onEdit, modifier = Modifier.size(30.dp)) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = "Edit",
                        tint = TextWarmTaupe,
                        modifier = Modifier.size(16.dp)
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = "Delete",
                        tint = TextWarmTaupe,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            if (entry.sourceNote.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Via: ${entry.sourceNote}",
                    color = TextWarmTaupe,
                    fontSize = 12.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(10.dp))
            ExternalLauncherRow(onLaunch = onLaunch)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntryEditorDialog(
    existing: DigEntry?,
    prefill: ParsedShare?,
    initialGenre: String,
    onDismiss: () -> Unit,
    onSave: (DigEntry) -> Unit
) {
    var artist by remember { mutableStateOf(existing?.artist ?: prefill?.artist ?: "") }
    var release by remember { mutableStateOf(existing?.release ?: prefill?.release ?: "") }
    var genre by remember { mutableStateOf(existing?.genre ?: initialGenre) }
    var sourceNote by remember { mutableStateOf(existing?.sourceNote ?: prefill?.sourceNote ?: "") }
    var status by remember { mutableStateOf(existing?.status ?: DigStatus.QUEUED) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceLinen,
        titleContentColor = TextDarkBrown,
        title = {
            Text(
                if (existing == null) "Log Rabbit Hole Find" else "Edit Entry",
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = artist,
                    onValueChange = { artist = it },
                    label = { Text("Artist / Band") },
                    singleLine = true,
                    colors = pastelFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = release,
                    onValueChange = { release = it },
                    label = { Text("Album / EP (optional)") },
                    singleLine = true,
                    colors = pastelFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = sourceNote,
                    onValueChange = { sourceNote = it },
                    label = { Text("Found via / Breadcrumb note") },
                    placeholder = { Text("e.g. FB post, Bandcamp fan, drummer from X") },
                    maxLines = 3,
                    colors = pastelFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Genre / Vibe", fontSize = 12.sp, color = TextWarmTaupe)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    GenrePresets.forEach { preset ->
                        val selected = genre == preset
                        Surface(
                            onClick = { genre = preset },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) SurfaceLinen else BgPastelCream,
                            border = BorderStroke(1.dp, if (selected) Terracotta else PastelBorder)
                        ) {
                            Text(
                                text = preset,
                                fontSize = 12.sp,
                                color = if (selected) Terracotta else TextWarmTaupe,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                Text("Status", fontSize = 12.sp, color = TextWarmTaupe)
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    DigStatus.entries.forEach { st ->
                        val selected = status == st
                        Surface(
                            onClick = { status = st },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) SurfaceLinen else BgPastelCream,
                            border = BorderStroke(1.dp, if (selected) ColorBandcamp else PastelBorder)
                        ) {
                            Text(
                                text = st.label,
                                fontSize = 12.sp,
                                color = if (selected) TextDarkBrown else TextWarmTaupe,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanArtist = artist.trim()
                    if (cleanArtist.isNotEmpty()) {
                        onSave(
                            DigEntry(
                                id = existing?.id ?: UUID.randomUUID().toString(),
                                artist = cleanArtist,
                                release = release.trim(),
                                genre = genre,
                                sourceNote = sourceNote.trim(),
                                status = status,
                                createdAt = existing?.createdAt ?: System.currentTimeMillis()
                            )
                        )
                    }
                },
                enabled = artist.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = Terracotta, contentColor = Color.White)
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextWarmTaupe)
            }
        }
    )
}

@Composable
private fun BackupDialog(
    entries: List<DigEntry>,
    onImportMerged: (List<DigEntry>) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceLinen,
        titleContentColor = TextDarkBrown,
        title = { Text("JSON Backup", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    "Copy your digging log as JSON to save in notes/Drive, or import previously copied JSON from your clipboard.",
                    color = TextWarmTaupe,
                    fontSize = 13.sp
                )
                Button(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("RabbitHoleBackup", DigStore.toJson(entries)))
                        Toast.makeText(context, "Copied ${entries.size} entries to clipboard", Toast.LENGTH_SHORT).show()
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Terracotta, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Copy JSON Backup (${entries.size})")
                }
                OutlinedButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val text = cm.primaryClip?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                        try {
                            val parsed = DigStore.parseJson(text)
                            onImportMerged(parsed)
                        } catch (_: Exception) {
                            Toast.makeText(context, "Clipboard doesn't contain valid Rabbit Hole JSON", Toast.LENGTH_SHORT).show()
                        }
                    },
                    border = BorderStroke(1.dp, PastelBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Import JSON from Clipboard", color = TextDarkBrown)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = TextWarmTaupe)
            }
        }
    )
}

@Composable
private fun pastelFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Terracotta,
    unfocusedBorderColor = PastelBorder,
    focusedTextColor = TextDarkBrown,
    unfocusedTextColor = TextDarkBrown,
    cursorColor = Terracotta,
    focusedContainerColor = CardWhite,
    unfocusedContainerColor = CardWhite,
    focusedLabelColor = Terracotta,
    unfocusedLabelColor = TextWarmTaupe,
    focusedPlaceholderColor = TextWarmTaupe,
    unfocusedPlaceholderColor = TextWarmTaupe
)
