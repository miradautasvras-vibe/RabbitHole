package com.rabbitholelog

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.text.SimpleDateFormat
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
) {
    fun fullQuery(): String = listOf(artist.trim(), release.trim())
        .filter { it.isNotBlank() }
        .joinToString(" ")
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
    var entries by remember { mutableStateOf(DigStore.load(context)) }
    var quickQuery by remember { mutableStateOf("") }
    var filterQuery by remember { mutableStateOf("") }
    var showFilterSearch by remember { mutableStateOf(false) }

    var selectedStatus by remember { mutableStateOf<DigStatus?>(DigStatus.QUEUED) }
    var selectedGenre by remember { mutableStateOf("All") }

    var editingEntry by remember { mutableStateOf<DigEntry?>(null) }
    var draftPrefill by remember { mutableStateOf<ParsedShare?>(null) }
    var showEntryDialog by remember { mutableStateOf(false) }
    var showBackupDialog by remember { mutableStateOf(false) }

    fun persist(updated: List<DigEntry>) {
        entries = updated
        DigStore.save(context, updated)
    }

    LaunchedEffect(incomingSharedText) {
        if (!incomingSharedText.isNullOrBlank()) {
            editingEntry = null
            draftPrefill = parseSharedText(incomingSharedText)
            showEntryDialog = true
            onConsumeSharedText()
        }
    }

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

    Scaffold(
        containerColor = BgPastelCream,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Rabbit Hole", fontWeight = FontWeight.Bold, fontSize = 18.sp, color = TextDarkBrown)
                        Text(
                            "${entries.count { it.status == DigStatus.QUEUED }} queued · ${entries.size} total",
                            fontSize = 11.sp,
                            color = TextWarmTaupe
                        )
                    }
                },
                actions = {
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
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = SurfaceLinen,
                    titleContentColor = TextDarkBrown
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    editingEntry = null
                    draftPrefill = null
                    showEntryDialog = true
                },
                containerColor = Terracotta,
                contentColor = Color.White
            ) {
                Icon(Icons.Default.Add, contentDescription = "Log find")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(BgPastelCream)
        ) {
            QuickLauncherPanel(
                query = quickQuery,
                onQueryChange = { quickQuery = it },
                onLaunch = { target ->
                    val parsed = parseSharedText(quickQuery)
                    launchLookup(context, target, parsed.artist, parsed.release)
                },
                onSaveToLog = {
                    if (quickQuery.isNotBlank()) {
                        editingEntry = null
                        draftPrefill = parseSharedText(quickQuery)
                        quickQuery = ""
                        showEntryDialog = true
                    }
                }
            )

            HorizontalDivider(color = PastelBorder)

            if (showFilterSearch) {
                OutlinedTextField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    placeholder = { Text("Filter saved artists, notes, genres...", fontSize = 13.sp) },
                    singleLine = true,
                    colors = pastelFieldColors(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp)
                )
            }

            // Status filter row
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
                        onClick = { selectedStatus = status },
                        label = { Text("$label ($count)", fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SurfaceLinen,
                            selectedLabelColor = Terracotta,
                            containerColor = CardWhite,
                            labelColor = TextWarmTaupe
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (selectedStatus == status) Terracotta else PastelBorder
                        )
                    )
                }
            }

            // Genre filter row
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
                        onClick = { selectedGenre = genre },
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

            // Digging Log List
            if (filteredEntries.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (entries.isEmpty()) {
                            "Your digging log is empty.\nTap + or Share a band name from any app to drop it here."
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
                            onCycleStatus = {
                                persist(entries.map {
                                    if (it.id == entry.id) it.copy(status = it.status.next()) else it
                                })
                            },
                            onEdit = {
                                editingEntry = entry
                                draftPrefill = null
                                showEntryDialog = true
                            },
                            onDelete = {
                                persist(entries.filterNot { it.id == entry.id })
                            },
                            onLaunch = { target ->
                                launchLookup(context, target, entry.artist, entry.release)
                            }
                        )
                    }
                }
            }
        }
    }

    if (showEntryDialog) {
        EntryEditorDialog(
            existing = editingEntry,
            prefill = draftPrefill,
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
private fun QuickLauncherPanel(
    query: String,
    onQueryChange: (String) -> Unit,
    onLaunch: (LookupTarget) -> Unit,
    onSaveToLog: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(SurfaceLinen)
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                placeholder = { Text("Quick lookup: Artist or Artist - Album", fontSize = 13.sp) },
                singleLine = true,
                colors = pastelFieldColors(),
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
                onClick = onSaveToLog,
                enabled = query.isNotBlank(),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Terracotta,
                    contentColor = Color.White
                ),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Text("+ Log", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            LookupTarget.entries.forEach { target ->
                Surface(
                    onClick = { onLaunch(target) },
                    shape = RoundedCornerShape(6.dp),
                    color = CardWhite,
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
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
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
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Via: ${entry.sourceNote}",
                    color = TextWarmTaupe,
                    fontSize = 12.sp,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.height(10.dp))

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
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EntryEditorDialog(
    existing: DigEntry?,
    prefill: ParsedShare?,
    onDismiss: () -> Unit,
    onSave: (DigEntry) -> Unit
) {
    var artist by remember { mutableStateOf(existing?.artist ?: prefill?.artist ?: "") }
    var release by remember { mutableStateOf(existing?.release ?: prefill?.release ?: "") }
    var genre by remember { mutableStateOf(existing?.genre ?: "Metal") }
    var sourceNote by remember { mutableStateOf(existing?.sourceNote ?: prefill?.sourceNote ?: "") }
    var status by remember { mutableStateOf(existing?.status ?: DigStatus.QUEUED) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = SurfaceLinen,
        titleContentColor = TextDarkBrown,
        title = {
            Text(if (existing == null) "Log Rabbit Hole Find" else "Edit Entry", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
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
