package com.pianoorchestra.ui

import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.key
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Description
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import com.pianoorchestra.player.TrackActivity
import com.pianoorchestra.player.cleanTrackName
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.rounded.Print
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Check
import com.pianoorchestra.App
import com.pianoorchestra.band.ChordName
import com.pianoorchestra.R
import com.pianoorchestra.library.SongLibrary
import com.pianoorchestra.player.Part
import com.pianoorchestra.player.Song
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun PlayAlongScreen(app: App, lang: String, onBack: () -> Unit, autoOpen: Int = -1, autoPlay: Boolean = false, openId: String? = null, onCatalog: () -> Unit = {}) {
    val state by app.player.state.collectAsState()
    // gardé quand l'écran tourne : l'identifiant du morceau ouvert
    var openedId by rememberSaveable { mutableStateOf<String?>(null) }
    val opened = remember(openedId) { openedId?.let { id -> app.library.all().firstOrNull { it.id == id } } }
    var loading by remember { mutableStateOf(false) }
    var refresh by remember { mutableIntStateOf(0) }
    // revenir au morceau après sa partition
    var scoreBack by rememberSaveable { mutableStateOf<String?>(null) }
    val context = LocalContext.current

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val name = app.library.import(uri)
            Toast.makeText(context,
                if (name != null) context.getString(R.string.import_done, name) else context.getString(R.string.import_failed),
                Toast.LENGTH_LONG).show()
            refresh++
        }
    }

    // ouvrir un morceau : lecture du fichier en arrière-plan, puis « ma partie » choisie automatiquement
    LaunchedEffect(opened) {
        val e = opened ?: return@LaunchedEffect
        app.prefs.lastSong = e.id
        app.currentEntry = e.id to e.title(lang)
        if (e.isScore || e.isPdf || e.isCarnet) return@LaunchedEffect           // la partition se charge dans son propre écran
        val current = app.player.state.value
        if (current.playing && current.song?.name == e.title(lang)) return@LaunchedEffect   // déjà en cours (écran tourné)
        loading = true
        val song = withContext(Dispatchers.IO) { runCatching { app.library.load(e, lang) }.getOrNull() }
        loading = false
        if (song == null) {
            Toast.makeText(context, context.getString(R.string.import_failed), Toast.LENGTH_LONG).show()
            openedId = null
            return@LaunchedEffect
        }
        app.originalSong = song
        // la version facile choisie la dernière fois
        val part = defaultUserPart(song)
        val lv = app.easyLevels[e.id] ?: 0
        app.player.load(if (lv > 0 && part >= 0) com.pianoorchestra.player.Simplify.simplify(song, part, lv) else song)
        app.player.setUserPart(part)
        if (autoPlay) app.player.play()
    }
    LaunchedEffect(autoOpen) {
        if (openedId == null) {
            if (openId != null) openedId = openId
            else if (autoOpen in app.library.builtIn.indices) openedId = app.library.builtIn[autoOpen].id
            else if (autoOpen - 100 in app.library.builtInScores.indices) openedId = app.library.builtInScores[autoOpen - 100].id
        }
    }

    val entry = opened
    if (entry == null) {
        SongList(app, lang, refresh, onBack, onImport = { importLauncher.launch(arrayOf("*/*")) }, onCatalog = onCatalog,
            onOpen = { openedId = it.id }, onDeleted = { refresh++ })
    } else if (entry.isCarnet) {
        BackHandler { openedId = null }
        RehearsalView(app, lang, entry, onBack = { openedId = null }, onOpenScore = { openedId = it.id })
    } else if (entry.isPdf) {
        BackHandler { openedId = null }
        PdfView(app, lang, entry, onBack = { openedId = null })
    } else if (entry.isScore) {
        val back = { app.player.stop(); openedId = scoreBack.takeIf { entry.id.startsWith("score:") }; scoreBack = null }
        BackHandler { back() }
        ScoreView(app, lang, entry, onBack = { back() })
    } else {
        BackHandler { app.player.stop(); openedId = null }
        val song = state.song
        if (loading || song == null || song.name != entry.title(lang)) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Po.Gold) }
        } else {
            // la partition PDF du même morceau (catalogue Mutopia), pour la lire pendant qu'on joue
            val pdf = remember(entry.id) {
                entry.file?.let { f -> java.io.File(f.parentFile, f.nameWithoutExtension + ".pdf").takeIf { it.exists() } }
                    ?.let { f -> app.library.imported().firstOrNull { it.file == f } }
            }
            PlayerView(app, lang, song, entry.id, onBack = { app.player.stop(); openedId = null },
                onPdf = pdf?.let { p -> { app.player.stop(); openedId = p.id } },
                onScore = {
                    // la partition écrite à partir du fichier MIDI (version facile comprise)
                    app.player.stop()
                    val sc = app.library.scoreOf(entry, song, lang, context.cacheDir)
                    scoreBack = entry.id
                    openedId = sc.id
                },
                onOpenEntry = { id -> app.player.stop(); openedId = id })
        }
    }
}

/** La mélodie si elle existe, sinon le piano, sinon rien. */
fun defaultUserPart(song: Song): Int {
    val melodic = song.parts.filter { !it.isDrums && it.noteCount > 0 && it.name != com.pianoorchestra.player.Simplify.REST_NAME }
    melodic.firstOrNull { it.name.lowercase().let { n -> "mélodie" in n || "melod" in n || "melody" in n } }?.let { return it.index }
    melodic.filter { it.program in 0..7 }.maxByOrNull { it.noteCount }?.let { return it.index }
    return -1
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SongList(
    app: App, lang: String, refresh: Int, onBack: () -> Unit,
    onImport: () -> Unit, onOpen: (SongLibrary.Entry) -> Unit, onDeleted: () -> Unit, onCatalog: () -> Unit = {},
) {
    val arrived by app.libraryVersion.collectAsState()
    val mine = remember(refresh, arrived) { app.library.imported() }
    val rehearsals = remember(refresh, arrived) { app.library.carnets() }
    val context = LocalContext.current
    var toDelete by remember { mutableStateOf<SongLibrary.Entry?>(null) }
    // favoris et listes : « » = tout, FAV = les favoris, sinon le nom d'une liste
    var listsVer by remember { mutableIntStateOf(0) }
    var filter by rememberSaveable { mutableStateOf("") }
    var addTo by remember { mutableStateOf<SongLibrary.Entry?>(null) }
    var naming by remember { mutableStateOf<String?>(null) }       // nouvelle liste (« ») ou liste à renommer
    var deletingList by remember { mutableStateOf(false) }
    val lists = app.lists
    val names = remember(listsVer, arrived) { lists.names() }
    if (filter != "" && filter != FAV && filter !in names) filter = ""
    fun changed() { listsVer++ }
    val heart: (SongLibrary.Entry) -> Pair<Boolean, () -> Unit> = { e -> lists.isFavorite(e.id) to { lists.toggleFavorite(e.id); changed() } }

    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.songs_title), onBack) {
            GlassPill(stringResource(R.string.catalog_short), Icons.Rounded.CloudDownload, onClick = onCatalog)
            Spacer(Modifier.width(10.dp))
            GlassPill(stringResource(R.string.import_song), Icons.Rounded.Add, onClick = onImport)
            Spacer(Modifier.width(8.dp))
        }
        // les filtres : tout, favoris, ses listes, + nouvelle liste
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically
        ) {
            Chip(stringResource(R.string.lists_all), selected = filter == "") { filter = "" }
            key(listsVer) {
                Chip("♥ " + stringResource(R.string.lists_favorites) + " (${lists.favorites().size})", selected = filter == FAV) { filter = FAV }
                for (n in names) Chip("☰ $n (${lists.ids(n).size})", selected = filter == n) { filter = n }
            }
            Chip("+ " + stringResource(R.string.lists_new), selected = false) { naming = "" }
        }
        val listLayout = filter != ""
        if (listLayout) {
            // une liste : ses morceaux dans l'ordre, qu'on peut changer
            val all = remember(refresh, arrived) { app.library.all().associateBy { it.id } }
            val ids = remember(filter, listsVer, arrived) { if (filter == FAV) lists.favorites() else lists.ids(filter) }
            val entries = ids.mapNotNull { all[it] }
            LazyVerticalGrid(
                columns = GridCells.Adaptive(300.dp),
                modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp)) {
                        SectionTitle(if (filter == FAV) stringResource(R.string.lists_favorites) else filter, Modifier.weight(1f))
                        if (filter != FAV) {
                            GlassPill(stringResource(R.string.lists_rename), Icons.Rounded.Edit) { naming = filter }
                            Spacer(Modifier.width(8.dp))
                            GlassPill(stringResource(R.string.lists_delete), Icons.Rounded.Delete) { deletingList = true }
                        }
                    }
                }
                if (entries.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                    Text(stringResource(if (filter == FAV) R.string.lists_empty_fav else R.string.lists_empty), color = Po.Muted, fontSize = 17.sp,
                        modifier = Modifier.padding(vertical = 24.dp))
                }
                items(entries, key = { it.id }) { e ->
                    SongCard(e, lang, stars = app.progress.stars(e.id), played = app.progress.played(e.id), onClick = { onOpen(e) }, heart = heart(e), onLists = { addTo = e },
                        onUp = if (filter != FAV && entries.first() != e) ({ lists.move(filter, e.id, -1); changed() }) else null,
                        onDown = if (filter != FAV && entries.last() != e) ({ lists.move(filter, e.id, 1); changed() }) else null)
                }
                item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(24.dp)) }
            }
        } else LazyVerticalGrid(
            columns = GridCells.Adaptive(300.dp),
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // les passages à revoir (repris de Flowkey : réviser ce qu'on a déjà travaillé)
            val review = listsVer.let { app.progress.toReview().take(3) }
            if (review.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                ReviewList(app, lang, review,
                    onOpen = { id, pt ->
                        val e = app.library.all().firstOrNull { it.id == id }
                        if (e != null) {
                            app.pendingPractice = com.pianoorchestra.Practice(id, pt.start, pt.end, tempo = 0.7, wait = true)
                            onOpen(e)
                        }
                    },
                    onDismiss = { id, pt -> app.progress.dismiss(id, pt); changed() })
            }
            if (rehearsals.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle(stringResource(R.string.songs_rehearsal), Modifier.padding(top = 8.dp)) }
                items(rehearsals, key = { it.id }) { e -> SongCard(e, lang, stars = app.progress.stars(e.id), played = app.progress.played(e.id), onClick = { onOpen(e) }, onDelete = { toDelete = e }, heart = heart(e), onLists = { addTo = e }) }
            }
            item(span = { GridItemSpan(maxLineSpan) }) { CatalogBanner(onCatalog) }
            if (mine.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle(stringResource(R.string.songs_mine), Modifier.padding(top = 8.dp)) }
                items(mine, key = { it.id }) { e ->
                    SongCard(e, lang, stars = app.progress.stars(e.id), played = app.progress.played(e.id), onClick = { onOpen(e) }, onDelete = { toDelete = e }, onShare = {
                        app.library.shareIntent(e)?.let { context.startActivity(android.content.Intent.createChooser(it, null)) }
                    }, heart = heart(e), onLists = { addTo = e })
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle(stringResource(R.string.songs_builtin), Modifier.padding(top = 8.dp)) }
            items(app.library.builtIn, key = { it.id }) { e -> SongCard(e, lang, stars = app.progress.stars(e.id), played = app.progress.played(e.id), onClick = { onOpen(e) }, heart = heart(e), onLists = { addTo = e }) }
            item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle(stringResource(R.string.songs_scores), Modifier.padding(top = 8.dp)) }
            items(app.library.builtInScores, key = { it.id }) { e -> SongCard(e, lang, stars = app.progress.stars(e.id), played = app.progress.played(e.id), onClick = { onOpen(e) }, heart = heart(e), onLists = { addTo = e }) }
            item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(24.dp)) }
        }
    }
    toDelete?.let { e ->
        AlertDialog(
            onDismissRequest = { toDelete = null },
            title = { Text(stringResource(R.string.delete_confirm, e.title(lang))) },
            confirmButton = { TextButton(onClick = { app.library.delete(e); lists.forget(e.id); changed(); toDelete = null; onDeleted() }) { Text(stringResource(R.string.yes)) } },
            dismissButton = { TextButton(onClick = { toDelete = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    // ajouter un morceau à ses listes
    addTo?.let { e ->
        AlertDialog(
            onDismissRequest = { addTo = null },
            containerColor = Po.Solid,
            title = { Text(stringResource(R.string.lists_add_title, e.title(lang)), color = Po.Text) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    key(listsVer) {
                        if (names.isEmpty()) Text(stringResource(R.string.lists_none_yet), color = Po.Muted, fontSize = 16.sp)
                        for (n in names) {
                            val inIt = lists.contains(n, e.id)
                            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { lists.toggle(n, e.id); changed() }
                                .padding(vertical = 8.dp, horizontal = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                Checkbox(inIt, { lists.toggle(n, e.id); changed() }, colors = CheckboxDefaults.colors(checkedColor = Po.Gold, checkmarkColor = Po.Night))
                                Text(n, color = Po.Text, fontSize = 18.sp)
                            }
                        }
                    }
                    TextButton(onClick = { naming = "" }) { Text("+ " + stringResource(R.string.lists_new), color = Po.Gold, fontSize = 17.sp) }
                }
            },
            confirmButton = { TextButton(onClick = { addTo = null }) { Text(stringResource(R.string.ok), color = Po.Gold) } },
        )
    }
    // nommer une liste (nouvelle ou renommée)
    naming?.let { old ->
        var text by remember(old) { mutableStateOf(old) }
        AlertDialog(
            onDismissRequest = { naming = null },
            containerColor = Po.Solid,
            title = { Text(stringResource(if (old == "") R.string.lists_new else R.string.lists_rename), color = Po.Text) },
            text = {
                OutlinedTextField(text, { text = it }, singleLine = true, placeholder = { Text(stringResource(R.string.lists_name_hint)) },
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Po.Text, unfocusedTextColor = Po.Text,
                        focusedBorderColor = Po.Gold, cursorColor = Po.Gold))
            },
            confirmButton = {
                TextButton(enabled = text.isNotBlank(), onClick = {
                    if (old == "") {
                        val n = lists.create(text)
                        addTo?.let { lists.toggle(n, it.id) }
                        if (addTo == null) filter = n
                    } else filter = lists.rename(old, text)
                    changed(); naming = null
                }) { Text(stringResource(R.string.ok), color = Po.Gold) }
            },
            dismissButton = { TextButton(onClick = { naming = null }) { Text(stringResource(R.string.cancel)) } },
        )
    }
    if (deletingList) AlertDialog(
        onDismissRequest = { deletingList = false },
        containerColor = Po.Solid,
        title = { Text(stringResource(R.string.lists_delete_confirm, filter), color = Po.Text) },
        text = { Text(stringResource(R.string.lists_delete_sub), color = Po.Muted) },
        confirmButton = { TextButton(onClick = { lists.delete(filter); filter = ""; changed(); deletingList = false }) { Text(stringResource(R.string.yes)) } },
        dismissButton = { TextButton(onClick = { deletingList = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

private const val FAV = "\u0000favoris"

/** L'entrée du catalogue gratuit, en haut de la liste. */
@Composable
private fun CatalogBanner(onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().glass(RoundedCornerShape(26.dp), strong = true).clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(58.dp).clip(RoundedCornerShape(18.dp)).background(Po.accentBrush),
            contentAlignment = Alignment.Center
        ) { Icon(Icons.Rounded.CloudDownload, null, tint = Po.Night, modifier = Modifier.size(30.dp)) }
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            Text(stringResource(R.string.catalog_title), color = Po.Text, fontSize = 21.sp, fontWeight = FontWeight.Medium)
            Text(stringResource(R.string.catalog_banner), color = Po.Muted, fontSize = 16.sp)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = Po.Gold, modifier = Modifier.size(30.dp))
    }
}

@Composable
private fun SongCard(
    e: SongLibrary.Entry, lang: String, stars: Int = 0, played: Boolean = false, onClick: () -> Unit, onDelete: (() -> Unit)? = null, onShare: (() -> Unit)? = null,
    heart: Pair<Boolean, () -> Unit>? = null, onLists: (() -> Unit)? = null, onUp: (() -> Unit)? = null, onDown: (() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .glass(RoundedCornerShape(24.dp))
            .clickable(onClick = onClick)
            .padding(20.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // une petite « pochette » colorée, différente pour chaque morceau
        val (c1, c2) = Covers[(e.id.hashCode() and 0x7fffffff) % Covers.size]
        Box(
            Modifier.size(62.dp).clip(RoundedCornerShape(19.dp))
                .background(Brush.linearGradient(listOf(c1, c2)))
                .border(1.dp, Color.White.copy(alpha = 0.25f), RoundedCornerShape(19.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(when {
                e.isCarnet -> Icons.AutoMirrored.Rounded.MenuBook
                e.isPdf -> Icons.Rounded.Description
                e.isScore -> Icons.Rounded.LibraryMusic
                else -> Icons.Rounded.MusicNote
            }, null, tint = Color.White, modifier = Modifier.size(30.dp))
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(e.title(lang), color = Po.Text, fontSize = 20.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(e.style(lang), color = Po.Muted, fontSize = 16.sp)
            if (played) StarsRow(stars, 18.dp, Modifier.padding(top = 2.dp))
        }
        if (onUp != null || onDown != null) Column {
            IconButton(onClick = { onUp?.invoke() }, enabled = onUp != null, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.KeyboardArrowUp, null, tint = if (onUp != null) Po.Text else Po.Stroke) }
            IconButton(onClick = { onDown?.invoke() }, enabled = onDown != null, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.KeyboardArrowDown, null, tint = if (onDown != null) Po.Text else Po.Stroke) }
        }
        if (heart != null) {
            IconButton(onClick = heart.second) {
                Icon(if (heart.first) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, stringResource(R.string.lists_favorite),
                    tint = if (heart.first) Color(0xFFFF7A9C) else Po.Muted)
            }
        }
        if (onLists != null) {
            IconButton(onClick = onLists) { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, stringResource(R.string.lists_add), tint = Po.Muted) }
        }
        if (onShare != null) {
            IconButton(onClick = onShare) { Icon(Icons.Rounded.Share, stringResource(R.string.share), tint = Po.Muted) }
        }
        if (onDelete != null) {
            IconButton(onClick = onDelete) { Icon(Icons.Rounded.Delete, stringResource(R.string.delete_song), tint = Po.Muted) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayerView(app: App, lang: String, song: Song, entryId: String, onBack: () -> Unit, onPdf: (() -> Unit)? = null,
                       onScore: (() -> Unit)? = null, onOpenEntry: (String) -> Unit = {}) {
    val state by app.player.state.collectAsState()
    val sheetScope = rememberCoroutineScope()
    val guide by app.player.guide.collectAsState()
    val keys by app.live.keys.collectAsState()
    val names = stringArrayResource(R.array.note_names)
    val context = LocalContext.current

    val parts = remember(song) { song.parts.filter { it.noteCount > 0 } }
    var userPart by remember(song) { mutableIntStateOf(
        if (app.keepPart >= 0 && app.keepPart in song.parts.indices) app.keepPart.also { app.keepPart = -1 }
        else if (app.demoHand != 0) song.parts.filter { it.program < 8 && !it.isDrums && it.noteCount > 0 }.maxByOrNull { it.noteCount }?.index ?: defaultUserPart(song)
        else defaultUserPart(song)) }
    var hand by remember(song) { mutableIntStateOf(app.demoHand) }
    var transpose by remember(song) { mutableIntStateOf(0) }
    val twoHands = remember(song, userPart) { userPart >= 0 && song.parts.getOrNull(userPart)?.let { it.program < 8 && !it.isDrums } == true }
    val muted = remember(song) { mutableStateListOf(*Array(song.parts.size) { false }) }
    val solo = remember(song) { mutableStateListOf(*Array(song.parts.size) { false }) }
    val volume = remember(song) { mutableStateListOf(*Array(song.parts.size) { 1f }) }
    var countIn by remember { mutableStateOf(app.player.countIn) }
    var waitMode by remember { mutableStateOf(false) }
    var progressive by remember { mutableStateOf(app.player.progressive) }
    var seeking by remember { mutableStateOf<Float?>(null) }
    var tempoDrag by remember { mutableStateOf<Float?>(null) }
    var loopA by remember(song) { mutableStateOf(-1.0) }
    var falling by rememberSaveable { mutableStateOf(app.demoFalling) }
    // apprendre le morceau (repris de Riffmaker) : un plan de travail, chaque étape règle le lecteur en un geste
    var learnOpen by rememberSaveable { mutableStateOf(app.demoLearn) }
    LaunchedEffect(song) { if (app.demoHand != 0 && userPart >= 0) app.player.setHands(userPart, app.demoHand) }
    val learnDone = remember(song) { mutableStateListOf<Int>() }
    val passages = remember(song, userPart) { hardPassages(song, if (userPart >= 0) userPart else defaultUserPart(song)) }
    fun learn(step: Int, passage: Passage? = null) {
        val part = if (userPart >= 0) userPart else defaultUserPart(song)
        val h = when (step) { 2 -> 1; 3 -> 2; else -> 0 }
        val p = if (step == 1) -1 else part
        userPart = p; hand = if (twoHandsOf(song, p)) h else 0
        app.player.setHands(p, hand)
        val tempo = when (step) { 1, 6 -> 1.0; 2, 3 -> 0.7; 4 -> 0.6; else -> 0.8 }
        app.player.setTempo(tempo)
        waitMode = step in 2..5
        app.player.setWaitMode(waitMode)
        app.player.setFollow(step == 6)
        progressive = step == 4 || step == 5
        app.player.progressive = progressive
        loopA = -1.0
        when {
            passage != null -> app.player.setLoop(passage.start, passage.end)
            step == 5 && song.sections.isNotEmpty() -> app.player.setLoop(song.sections[0].start, song.sections[0].end)
            else -> app.player.setLoop(-1.0, -1.0)
        }
        app.player.seek(passage?.start ?: if (step == 5 && song.sections.isNotEmpty()) song.sections[0].start else 0.0)
        app.band.stop()
        app.player.play()
        if (step !in learnDone) learnDone.add(step)
    }

    // une prise vient d'être enregistrée : on l'annonce
    val saved by app.lastSaved.collectAsState()
    LaunchedEffect(saved) {
        saved?.let {
            Toast.makeText(context, context.getString(R.string.recorded, it), Toast.LENGTH_LONG).show()
            app.lastSaved.value = null
        }
    }
    LaunchedEffect(Unit) {
        app.player.setWaitMode(false); app.player.setFollow(false)
        // un exercice tout réglé (passage à revoir, leçon) : on l'applique dès que le morceau est là
        val pr = app.pendingPractice?.takeIf { it.entryId == entryId }
        if (pr != null) {
            app.pendingPractice = null
            if (pr.part >= 0) { userPart = pr.part; hand = 0; app.player.setHands(pr.part, 0) }
            app.player.setTempo(pr.tempo)
            waitMode = pr.wait
            app.player.setWaitMode(pr.wait)
            if (pr.start >= 0 && pr.end > pr.start) app.player.setLoop(pr.start, pr.end) else app.player.setLoop(-1.0, -1.0)
            app.player.seek(maxOf(0.0, pr.start))
            app.band.stop()
            app.player.play()
        }
    }
    // le bilan du dernier passage
    val report by app.player.report.collectAsState()
    LaunchedEffect(Unit) {
        app.player.clearReport()
        if (app.demoReport) app.player.showReport(com.pianoorchestra.player.Report(86, 2, 48, 42, 3, 3, 2,
            listOf(com.pianoorchestra.player.Spot(5, 6, song.barStart(4), song.barStart(6)), com.pianoorchestra.player.Spot(11, 12, song.barStart(10), song.barStart(12))),
            0.0, 30.0, 0.8, true, 0, 60.0))
    }
    // sans aide : le clavier ne montre plus les notes à jouer (pour apprendre à lire)
    var noHints by remember { mutableStateOf(app.noHints) }
    val lesson = remember(entryId) { com.pianoorchestra.learn.Lessons.byId(entryId) }
    // la version facile : calculée sur le morceau d'origine
    val easy = app.easyLevels[entryId] ?: 0
    val chordsInPart = remember(song, userPart) { userPart >= 0 && com.pianoorchestra.player.Simplify.hasChords(app.originalSong ?: song, userPart) }
    fun setEasy(level: Int) {
        val base = app.originalSong ?: song
        if (userPart < 0) return
        app.easyLevels[entryId] = level
        app.keepPart = userPart
        app.player.stop()
        app.player.load(com.pianoorchestra.player.Simplify.simplify(base, userPart, level))
        app.player.setHands(userPart, 0)
    }

    val section = song.sectionAt(state.position)
    val (chordNow, chordNext) = song.chordAt(state.position)

    Column(Modifier.fillMaxSize()) {
        TopBar(song.name, onBack) {
            // la feuille de secours (accords par mesure), pour les morceaux qui ont une grille
            if (song.chords.isNotEmpty()) {
                GlassPill(stringResource(R.string.sheet), Icons.Rounded.Print) {
                    sheetScope.launch {
                        val e = withContext(Dispatchers.IO) {
                            runCatching { com.pianoorchestra.library.Sheet.fromSong(song, lang)?.let { app.makeSheet(song.name, it, lang) } }.getOrNull()
                        }
                        if (e != null) {
                            Toast.makeText(context, context.getString(R.string.sheet_done, e.title(lang)), Toast.LENGTH_LONG).show()
                            app.library.shareIntent(e)?.let { context.startActivity(android.content.Intent.createChooser(it, null)) }
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
            }
            if (onPdf != null) {
                GlassPill(stringResource(R.string.see_pdf), Icons.Rounded.Description, onClick = onPdf)
                Spacer(Modifier.width(8.dp))
            }
            if (onScore != null) {
                GlassPill(stringResource(R.string.see_score), Icons.Rounded.LibraryMusic, onClick = onScore)
                Spacer(Modifier.width(8.dp))
            }
        }
        report?.let { r ->
            ReportCard(r,
                onWork = { sp ->
                    app.player.clearReport()
                    waitMode = true; app.player.setWaitMode(true)
                    app.player.setTempo(0.7)
                    app.player.setLoop(sp.start, sp.end)
                    app.band.stop()
                    if (!state.playing) app.player.play()
                },
                onAgain = { app.player.clearReport(); app.band.stop(); app.player.restart() },
                onClose = { app.player.clearReport() },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp).padding(bottom = 10.dp))
        }
        if (falling) FallingView(app, lang, song, userPart, state, Modifier.weight(1f).fillMaxWidth(), hand, transpose) { falling = false }
        else BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp)) {
            val wide = maxWidth > 760.dp
            // les pistes du fichier : on choisit celle qu'on joue, on en coupe ou on en isole une pour l'écouter
            val mixer: @Composable (Modifier) -> Unit = { m ->
                TracksPanel(app, song, parts, userPart, onUserPart = { np -> userPart = np; hand = 0; app.player.setHands(np, 0) },
                    muted, solo, volume, showVolume = wide, position = state.position, playing = state.playing, modifier = m)
            }
            val controls: @Composable (Modifier) -> Unit = { m ->
                Column(m, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    // le temps, le tempo, l'état et l'accord : des lignes de hauteur fixe, rien ne bouge quand l'accord change
                    val info: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {
                                Column(Modifier.weight(1f)) {
                                    Text("${MusicText.time(state.position)} / ${MusicText.time(song.duration)}", color = Po.Text, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text(stringResource(R.string.song_info, (song.bpm * state.tempo).toInt(), "${song.beatsPerBar}/4"), color = Po.Muted, fontSize = 16.sp, maxLines = 1)
                                    Box(Modifier.height(24.dp)) {
                                        when {
                                            state.recording -> Text(stringResource(R.string.recording), color = Po.Danger, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                            state.waiting -> Text(stringResource(R.string.waiting), color = Po.Gold, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                                            section != null -> Text(MusicText.section(section.name, lang), color = Po.Teal, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        }
                                    }
                                }
                                // l'accord du moment, en grand, et le suivant
                                if (song.chords.isNotEmpty()) {
                                    Column(Modifier.width(if (wide) 130.dp else 96.dp).height(72.dp), horizontalAlignment = Alignment.End) {
                                        if (chordNow != null) Text(MusicText.chord(ChordName.transpose(chordNow.name, transpose), lang), color = Po.Gold,
                                            fontSize = if (wide) 34.sp else 28.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Clip)
                                        if (chordNext != null) Text("→ " + MusicText.chord(ChordName.transpose(chordNext.name, transpose), lang), color = Po.Muted, fontSize = 18.sp, maxLines = 1)
                                    }
                                }
                    }
                    // lecture
                    Panel(Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier.size(84.dp).clip(CircleShape).background(if (state.playing) Po.tealBrush else Po.accentBrush)
                                        .clickable { if (state.playing) app.player.stop() else { app.band.stop(); app.player.play() } },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(if (state.playing) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                        stringResource(if (state.playing) R.string.stop else R.string.play),
                                        tint = Po.Night, modifier = Modifier.size(52.dp))
                                }
                                Spacer(Modifier.width(12.dp))
                                Box(
                                    Modifier.size(60.dp).clip(CircleShape).background(Po.CardHigh)
                                        .clickable { app.player.restart() },
                                    contentAlignment = Alignment.Center
                                ) { Icon(Icons.Rounded.Replay, stringResource(R.string.restart), tint = Po.Text, modifier = Modifier.size(32.dp)) }
                                Spacer(Modifier.width(12.dp))
                                Box(
                                    Modifier.size(60.dp).clip(CircleShape)
                                        .background(if (state.recording) Po.Danger else Po.CardHigh)
                                        .clickable { if (state.recording) app.player.stopRecording() else { app.player.startRecording(); if (!state.playing) app.player.play() } },
                                    contentAlignment = Alignment.Center
                                ) { Icon(Icons.Rounded.FiberManualRecord, stringResource(R.string.record),
                                    tint = if (state.recording) Po.Text else Po.Danger, modifier = Modifier.size(30.dp)) }
                                if (wide) { Spacer(Modifier.width(16.dp)); info() }
                            }
                            // sur téléphone : le temps et l'accord sous les boutons (sinon le temps disparaissait)
                            if (!wide) Row(verticalAlignment = Alignment.CenterVertically) { info() }
                            Slider(
                                value = seeking ?: (state.position / song.duration.coerceAtLeast(0.1)).toFloat().coerceIn(0f, 1f),
                                onValueChange = { seeking = it },
                                onValueChangeFinished = { seeking?.let { app.player.seek(it * song.duration) }; seeking = null },
                                colors = SliderDefaults.colors(thumbColor = Po.Gold, activeTrackColor = Po.Gold, inactiveTrackColor = Po.Stroke)
                            )
                        }
                    }
                    // la leçon : ce qu'il faut faire, et la suivante quand celle-ci est réussie
                    if (lesson != null) Panel(Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                SectionTitle(lesson.title(lang), Modifier.weight(1f))
                                StarsRow(app.progress.stars(entryId), 22.dp)
                            }
                            Text(lesson.text(lang), color = Po.Text, fontSize = 16.sp, lineHeight = 22.sp)
                            val next = com.pianoorchestra.learn.Lessons.all.let { l -> l.getOrNull(l.indexOf(lesson) + 1) }
                            if (next != null && (report?.stars ?: 0) + app.progress.stars(entryId) > 0) {
                                Chip(stringResource(R.string.lesson_next, next.title(lang)), selected = true) {
                                    app.pendingPractice = com.pianoorchestra.Practice(next.entryId, tempo = 1.0, wait = true)
                                    onOpenEntry(next.entryId)
                                }
                            }
                        }
                    }
                    // sur téléphone, les pistes tout de suite sous la lecture
                    if (!wide) mixer(Modifier.fillMaxWidth())
                    // apprendre le morceau
                    Panel(Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(Modifier.fillMaxWidth().clickable { learnOpen = !learnOpen }, verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Rounded.School, null, tint = Po.Gold)
                                Spacer(Modifier.width(10.dp))
                                Column(Modifier.weight(1f)) {
                                    SectionTitle(stringResource(R.string.learn_title))
                                    Text(stringResource(R.string.learn_sub), color = Po.Muted, fontSize = 14.sp)
                                }
                                Icon(if (learnOpen) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown, null, tint = Po.Muted)
                            }
                            if (learnOpen) {
                                val piano = twoHandsOf(song, if (userPart >= 0) userPart else defaultUserPart(song))
                                val steps = buildList {
                                    add(1 to (R.string.learn_1 to R.string.learn_1_sub))
                                    if (piano) { add(2 to (R.string.learn_2 to R.string.learn_2_sub)); add(3 to (R.string.learn_3 to R.string.learn_3_sub)) }
                                    else add(2 to (R.string.learn_2b to R.string.learn_2_sub))
                                    if (passages.isNotEmpty()) add(4 to (R.string.learn_4 to R.string.learn_4_sub))
                                    if (song.sections.isNotEmpty()) add(5 to (R.string.learn_5 to R.string.learn_5_sub))
                                    add(6 to (R.string.learn_6 to R.string.learn_6_sub))
                                }
                                steps.forEachIndexed { i, (step, txt) ->
                                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                                        Box(Modifier.size(34.dp).clip(CircleShape).background(if (step in learnDone) Po.Teal else Po.CardHigh),
                                            contentAlignment = Alignment.Center) {
                                            if (step in learnDone) Icon(Icons.Rounded.Check, null, tint = Po.Night, modifier = Modifier.size(20.dp))
                                            else Text("${i + 1}", color = Po.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        Column(Modifier.weight(1f)) {
                                            Text(stringResource(txt.first), color = Po.Text, fontSize = 17.sp)
                                            Text(stringResource(txt.second), color = Po.Muted, fontSize = 13.sp)
                                            if (step == 4) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.padding(top = 4.dp)) {
                                                for (pa in passages) Chip(stringResource(R.string.learn_bars, pa.firstBar, pa.lastBar), selected = false) { learn(4, pa) }
                                            }
                                        }
                                        if (step != 4) Chip("▶", selected = false) { learn(step) }
                                    }
                                }
                            }
                        }
                    }
                    // parties du morceau (repères)
                    if (song.sections.isNotEmpty()) {
                        Panel(Modifier.fillMaxWidth()) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SectionTitle(stringResource(R.string.sections))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    for (sec in song.sections) {
                                        Chip(MusicText.section(sec.name, lang), selected = sec == section) { app.player.seek(sec.start) }
                                    }
                                }
                            }
                        }
                    }
                    // travailler : tempo, attente, boucle
                    Panel(Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SectionTitle(stringResource(R.string.practice))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.tempo), color = Po.Text, fontSize = 20.sp, modifier = Modifier.weight(1f))
                                Text(stringResource(R.string.tempo_value, ((tempoDrag ?: state.tempo.toFloat()) * 100).toInt()), color = Po.Gold, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            }
                            Slider(
                                value = tempoDrag ?: state.tempo.toFloat(), valueRange = 0.5f..1.2f, steps = 13,
                                onValueChange = { tempoDrag = it; app.player.setTempo(it.toDouble()) },
                                onValueChangeFinished = { tempoDrag = null },
                                colors = SliderDefaults.colors(thumbColor = Po.Gold, activeTrackColor = Po.Gold, inactiveTrackColor = Po.Stroke)
                            )
                            // transposer : plus haut ou plus bas, l'orchestre et le guide suivent
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                                Column(Modifier.weight(1f)) {
                                    Text(stringResource(R.string.transpose), color = Po.Text, fontSize = 18.sp)
                                    Text(if (transpose == 0) stringResource(R.string.transpose_none)
                                        else stringResource(R.string.transpose_value, (if (transpose > 0) "+" else "") + transpose),
                                        color = if (transpose == 0) Po.Muted else Po.Gold, fontSize = 14.sp)
                                }
                                for ((d, icon) in listOf(-1 to Icons.Rounded.Remove, 1 to Icons.Rounded.Add)) {
                                    Box(
                                        Modifier.padding(start = 8.dp).size(46.dp).clip(CircleShape).background(Po.CardHigh)
                                            .clickable(enabled = transpose + d in -6..6) { transpose += d; app.player.setTranspose(transpose) },
                                        contentAlignment = Alignment.Center
                                    ) { Icon(icon, null, tint = if (transpose + d in -6..6) Po.Text else Po.Muted) }
                                }
                            }
                            SwitchRow(stringResource(R.string.countin), null, countIn) { countIn = it; app.player.countIn = it }
                            SwitchRow(stringResource(R.string.wait_mode), stringResource(R.string.wait_mode_sub), waitMode || state.following) { waitMode = it; app.player.setWaitMode(it); if (!it) app.player.setFollow(false) }
                            SwitchRow(stringResource(R.string.follow), stringResource(R.string.follow_sub), state.following) { app.player.setFollow(it); if (it) waitMode = true }
                            SwitchRow(stringResource(R.string.progressive), stringResource(R.string.progressive_sub), progressive) { progressive = it; app.player.progressive = it }
                            if (wide) SwitchRow(stringResource(R.string.falling_notes), stringResource(R.string.falling_notes_sub), falling) { falling = it }
                            SwitchRow(stringResource(R.string.no_hints), stringResource(R.string.no_hints_sub), noHints) { noHints = it; app.noHints = it }
                            Text(stringResource(R.string.loop), color = Po.Text, fontSize = 20.sp, modifier = Modifier.padding(top = 6.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Chip(stringResource(R.string.loop_a), selected = loopA >= 0 && !state.looping) {
                                    loopA = state.position
                                }
                                Chip(stringResource(R.string.loop_b), selected = false) {
                                    if (loopA >= 0 && state.position > loopA + 0.5) { app.player.setLoop(loopA, state.position); loopA = -1.0 }
                                }
                                if (section != null) Chip(stringResource(R.string.loop_section), selected = state.looping &&
                                        kotlin.math.abs(state.loopStart - section.start) < 0.05) {
                                    app.player.setLoop(section.start, section.end)
                                }
                                Chip(stringResource(R.string.loop_off), selected = !state.looping && loopA < 0) {
                                    loopA = -1.0; app.player.setLoop(-1.0, -1.0)
                                }
                            }
                            if (state.looping) Text(
                                stringResource(R.string.loop_info, MusicText.time(state.loopStart), MusicText.time(state.loopEnd), state.loops),
                                color = Po.Teal, fontSize = 16.sp
                            )
                        }
                    }
                    // ma partie
                    Panel(Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionTitle(stringResource(R.string.my_part))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Chip(stringResource(R.string.my_part_none), selected = userPart == -1) {
                                    userPart = -1; hand = 0; app.player.setHands(-1, 0)
                                }
                                for (p in parts.filter { !it.isDrums }) {
                                    Chip(partLabel(p), selected = userPart == p.index) {
                                        userPart = p.index; hand = 0; app.player.setHands(p.index, 0)
                                    }
                                }
                            }
                            // une main ou les deux : la tablette joue l'autre
                            if (twoHands) {
                                Text(stringResource(R.string.hands), color = Po.Text, fontSize = 18.sp, modifier = Modifier.padding(top = 4.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    for ((h, label) in listOf(0 to R.string.hands_both, 1 to R.string.hands_right, 2 to R.string.hands_left)) {
                                        Chip(stringResource(label), selected = hand == h) { hand = h; app.player.setHands(userPart, h) }
                                    }
                                }
                                if (hand != 0) Text(stringResource(R.string.hands_hint), color = Po.Muted, fontSize = 15.sp)
                            }
                            // la version facile (comme les niveaux de Flowkey), pour une partie avec des accords
                            if (chordsInPart || easy > 0) {
                                Text(stringResource(R.string.easy_title), color = Po.Text, fontSize = 18.sp, modifier = Modifier.padding(top = 4.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    for ((lv, label) in listOf(0 to R.string.easy_0, 1 to R.string.easy_1, 2 to R.string.easy_2)) {
                                        Chip(stringResource(label), selected = easy == lv) { if (easy != lv) setEasy(lv) }
                                    }
                                }
                                Text(stringResource(R.string.easy_hint), color = Po.Muted, fontSize = 14.sp)
                            }
                            if (userPart >= 0) Text(stringResource(R.string.my_part_hint), color = Po.Muted, fontSize = 15.sp)
                        }
                    }
                }
            }
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxSize()) {
                    controls(Modifier.weight(1f).verticalScroll(rememberScrollState()))
                    mixer(Modifier.weight(1f).verticalScroll(rememberScrollState()))
                }
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState())) {
                    controls(Modifier.fillMaxWidth())
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Box {
            PianoKeyboard(live = keys, guide = if (noHints) emptySet() else guide, noteNames = names,
                onNoteOn = { app.screenNoteOn(it) }, onNoteOff = { app.screenNoteOff(it) })
            PedalBadge(app, Modifier.align(Alignment.TopEnd).padding(8.dp))
        }
    }
}

@Composable
fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().clickable { onChange(!checked) }.padding(vertical = 4.dp)) {
        Column(Modifier.weight(1f)) {
            Text(title, color = Po.Text, fontSize = 18.sp)
            if (subtitle != null) Text(subtitle, color = Po.Muted, fontSize = 14.sp)
        }
        Switch(checked, onChange, colors = SwitchDefaults.colors(checkedThumbColor = Po.Night, checkedTrackColor = Po.Teal))
    }
}

/** « Mélodie · Flûte », « Basse », « Batterie »… dans la langue choisie. */
@Composable
fun partLabel(p: Part): String {
    val n = p.name.lowercase()
    val role = when {
        "mélodie" in n || "melod" in n -> R.string.role_melody
        "thème" in n || "theme" in n -> R.string.role_theme
        "contrechant" in n || "counter" in n -> R.string.role_counter
        "réponse" in n -> R.string.role_answers
        "solo" in n -> R.string.role_solo
        else -> null
    }
    val fam = when {
        p.isDrums -> R.string.fam_drums
        p.program < 8 -> R.string.fam_piano
        p.program < 16 -> R.string.fam_chromatic
        p.program < 24 -> R.string.fam_organ
        p.program < 32 -> R.string.fam_guitar
        p.program < 40 -> R.string.fam_bass
        p.program < 52 -> R.string.fam_strings
        p.program < 55 -> R.string.fam_choir
        p.program < 56 -> R.string.fam_ensemble
        p.program < 64 -> R.string.fam_brass
        p.program < 72 -> R.string.fam_reed
        p.program < 80 -> R.string.fam_pipe
        p.program < 104 -> R.string.fam_synth
        else -> R.string.fam_other
    }
    return if (role != null) "${stringResource(role)} · ${stringResource(fam)}" else stringResource(fam)
}

/** Le piano de « ma partie » : on peut alors travailler une main à la fois. */
private fun twoHandsOf(song: Song, part: Int): Boolean =
    part >= 0 && song.parts.getOrNull(part)?.let { it.program < 8 && !it.isDrums } == true

/** Un passage à travailler : de la mesure [firstBar] à [lastBar] (comptées depuis 1). */
private class Passage(val start: Double, val end: Double, val firstBar: Int, val lastBar: Int)

/** Les passages les plus chargés de sa partie (deux mesures où il y a le plus de notes), au plus trois. */
private fun hardPassages(song: Song, part: Int): List<Passage> {
    if (part < 0) return emptyList()
    val starts = ArrayList<Double>()
    var t = 0.0
    while (t < song.duration - 0.05 && starts.size < 600) { starts.add(t); t += song.beatSecondsAt(t) * song.beatsPerBar }
    if (starts.size < 6) return emptyList()
    val count = IntArray(starts.size)
    for (e in song.events) if (e.part == part && (e.status and 0xF0) == 0x90 && e.d2 > 0) {
        var lo = 0; var hi = starts.size - 1
        while (lo < hi) { val mid = (lo + hi + 1) / 2; if (starts[mid] <= e.time + 1e-6) lo = mid else hi = mid - 1 }
        count[lo]++
    }
    val avg = count.average()
    val windows = (0 until starts.size - 1).map { it to count[it] + count[it + 1] }.sortedByDescending { it.second }
    val out = ArrayList<Int>()
    for ((b, n) in windows) {
        if (n < avg * 2.4 || out.size >= 3) break
        if (out.none { kotlin.math.abs(it - b) < 3 }) out.add(b)
    }
    return out.sorted().map { b ->
        // une mesure d'élan avant, pour y entrer
        val from = (b - 1).coerceAtLeast(0)
        Passage(starts[from], starts.getOrNull(b + 2) ?: song.duration, from + 1, b + 2)
    }
}
