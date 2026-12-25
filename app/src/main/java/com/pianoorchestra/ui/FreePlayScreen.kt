package com.pianoorchestra.ui

import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.foundation.Canvas
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextStyle
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pianoorchestra.App
import com.pianoorchestra.R
import com.pianoorchestra.band.Band
import com.pianoorchestra.band.Style

/** Les familles de styles, à l'écran. */
private val FAMILY_NAMES = mapOf(
    "doux" to R.string.family_soft, "rythme" to R.string.family_groove, "danse" to R.string.family_dance, "jazz" to R.string.family_jazz,
)

/** Jeu libre : Bermet joue des accords de la main gauche, le groupe suit dans le style choisi. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FreePlayScreen(app: App, lang: String, onBack: () -> Unit, onIdea: () -> Unit = {}) {
    val st by app.band.state.collectAsState()
    val idea by app.lastIdea.collectAsState()
    // le groupe écoute le piano tant que l'écran est ouvert ; en partant (flèche, geste retour…), il s'arrête
    androidx.compose.runtime.DisposableEffect(Unit) {
        app.bandListening = true
        onDispose { app.bandListening = false; app.band.stop() }
    }
    val keys by app.live.keys.collectAsState()
    val names = stringArrayResource(R.array.note_names)
    var tempoDrag by remember { mutableStateOf<Float?>(null) }
    val style = Style.byId(st.style)
    val riffId = st.style.removePrefix("riff:").takeIf { st.style.startsWith("riff:") }
    val userRiffs by app.userRiffs.collectAsState()
    val riffEntry = riffId?.let { id -> (app.riffIndex + userRiffs).firstOrNull { it.id == id } }
    val context = androidx.compose.ui.platform.LocalContext.current
    val saved by app.lastSaved.collectAsState()
    androidx.compose.runtime.LaunchedEffect(saved) {
        saved?.let {
            android.widget.Toast.makeText(context, context.getString(R.string.composition_saved, it), android.widget.Toast.LENGTH_LONG).show()
            app.lastSaved.value = null
        }
    }

    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.menu_freeplay), { app.band.stop(); onBack() })
        BoxWithConstraints(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 20.dp)) {
            val wide = maxWidth > 760.dp
            val stage: @Composable (Modifier) -> Unit = { m ->
                Panel(m) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
                        modifier = Modifier.fillMaxSize()) {
                        // l'accord, en très grand, dans un anneau de lumière
                        val accent = Po.Gold
                        // un style Riffmaker a plus de boutons : l'anneau se fait un peu plus petit
                        Box(Modifier.size(if (riffEntry != null) 180.dp else 220.dp), contentAlignment = Alignment.Center) {
                            Canvas(Modifier.fillMaxSize()) {
                                val r = size.minDimension / 2f
                                drawCircle(Brush.radialGradient(listOf(accent.copy(alpha = 0.22f), Color.Transparent)), r)
                                drawCircle(accent.copy(alpha = 0.35f), r * 0.92f, style = Stroke(1.5.dp.toPx()))
                                drawCircle(Color.White.copy(alpha = 0.12f), r * 0.76f, style = Stroke(1.dp.toPx()))
                            }
                            Text(
                                st.chord?.let { MusicText.chord(it, lang) } ?: "—",
                                fontSize = if (riffEntry != null) 70.sp else 84.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                                style = TextStyle(brush = Brush.verticalGradient(listOf(Color(0xFFFFF4DE), Po.GoldSoft, Po.ambiance.accentDeep)),
                                    shadow = Shadow(accent.copy(alpha = 0.45f), blurRadius = 40f))
                            )
                        }
                        if (st.chord == null) Text(stringResource(R.string.chord_hint), color = Po.Muted, fontSize = 18.sp)
                        // les temps de la mesure
                        val heard by app.band.pulse.collectAsState()
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            for (b in 0 until style.beats) {
                                Box(Modifier.size(20.dp).clip(CircleShape).background(
                                    if (st.running && heard == b) (if (b == 0) Po.Gold else Po.Teal) else Color.White.copy(alpha = 0.16f)))
                            }
                        }
                        Box(
                                Modifier.size(96.dp).clip(CircleShape).background(if (st.running) Po.tealBrush else Po.accentBrush)
                                    .clickable { app.band.startStop() },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(if (st.running) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                                    stringResource(if (st.running) R.string.stop else R.string.start),
                                    tint = Po.Night, modifier = Modifier.size(60.dp))
                            }
                        if (riffEntry != null) {
                            // un style Riffmaker : ses parties, comme sur un clavier arrangeur
                            Text(riffEntry.name(lang) + riffEntry.variantName(lang).let { if (it.isBlank()) "" else " · $it" }, color = Po.Gold, fontSize = 18.sp)
                            val has = app.band.currentRiff?.parts?.keys ?: setOf("intro", "A", "B", "C", "D", "fin")
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                for ((p, label) in listOf("intro" to stringResource(R.string.riff_intro), "A" to "A", "B" to "B", "C" to "C", "D" to "D",
                                    "break" to stringResource(R.string.riff_break), "fin" to stringResource(R.string.ending))) {
                                    if (p != "break" && p !in has) continue
                                    val now = st.riffPart == p
                                    val next = st.riffNext == p
                                    PartButton(if (next) "→ $label" else label, when {
                                        p == "fin" && (now || next) -> Po.Danger
                                        now -> Po.Teal.copy(alpha = 0.55f)
                                        next -> Po.Gold.copy(alpha = 0.45f)
                                        else -> null
                                    }) { app.band.riffPart(p) }
                                }
                            }
                            RecordButton(st.recording, st.recordSeconds) { app.toggleComposition() }
                        } else FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally),
                            verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            BigButton("${stringResource(R.string.variation)} ${'A' + st.variation}", null) { app.band.variation() }
                            BigButton(stringResource(R.string.ending), if (st.ending) Po.Danger else null) { app.band.ending() }
                            RecordButton(st.recording, st.recordSeconds) { app.toggleComposition() }
                        }
                        // son idée vient d'être enregistrée : la tablette peut en faire un morceau complet
                        if (idea != null && !st.recording) {
                            Row(
                                Modifier.clip(RoundedCornerShape(50)).background(Brush.linearGradient(listOf(Color(0xFFFFB3CF), Color(0xFF8A6BFF))))
                                    .clickable { app.pendingIdea = idea; app.band.stop(); onIdea() }
                                    .padding(horizontal = 26.dp, vertical = 16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, null, tint = Color.White)
                                Spacer(Modifier.width(10.dp))
                                Column {
                                    Text(stringResource(R.string.idea_continue), color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                                    Text(stringResource(R.string.idea_continue_sub, idea!!.bars), color = Color.White.copy(alpha = 0.85f), fontSize = 14.sp)
                                }
                            }
                        }
                    }
                }
            }
            val settings: @Composable (Modifier) -> Unit = { m ->
                Column(m, verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Panel(Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            SectionTitle(stringResource(R.string.styles))
                            // les styles, rangés par familles
                            for (fam in Style.FAMILIES) {
                                Text(stringResource(FAMILY_NAMES[fam] ?: R.string.family_soft), color = Po.Muted, fontSize = 14.sp,
                                    modifier = Modifier.padding(top = 2.dp))
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    for (s in Style.ALL.filter { it.family == fam }) {
                                        Chip(s.name(lang), selected = st.style == s.id) { app.band.setStyle(s.id) }
                                    }
                                }
                            }
                            SwitchRow(stringResource(R.string.auto_vary),
                                if (riffEntry != null) stringResource(R.string.riff_auto_break) else stringResource(R.string.auto_vary_sub, st.grooves), st.autoVary) { app.band.setAutoVary(it) }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(stringResource(R.string.tempo), color = Po.Text, fontSize = 20.sp, modifier = Modifier.weight(1f))
                                Text(stringResource(R.string.bpm_value, (tempoDrag ?: st.bpm.toFloat()).toInt()), color = Po.Gold, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            }
                            Slider(
                                value = tempoDrag ?: st.bpm.toFloat(), valueRange = 40f..200f,
                                onValueChange = { tempoDrag = it; app.band.setTempo(it.toInt()) },
                                onValueChangeFinished = { tempoDrag = null },
                                colors = SliderDefaults.colors(thumbColor = Po.Gold, activeTrackColor = Po.Gold, inactiveTrackColor = Po.Stroke)
                            )
                        }
                    }
                    if (app.riffIndex.isNotEmpty()) RiffStylesPanel(app, lang, riffEntry, st.loading)
                    Panel(Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            SectionTitle(stringResource(R.string.instruments))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                for ((kind, res) in listOf(Band.PartKind.DRUMS to R.string.part_drums, Band.PartKind.BASS to R.string.part_bass,
                                    Band.PartKind.COMP to R.string.part_comp, Band.PartKind.PAD to R.string.part_pad)) {
                                    val on = kind in st.parts
                                    Chip(stringResource(res), selected = on) { app.band.setPart(kind, !on) }
                                }
                            }
                            SwitchRow(stringResource(R.string.sync_start), stringResource(R.string.sync_start_sub), st.armed) { app.band.setArmed(it) }
                            SwitchRow(stringResource(R.string.left_hand), stringResource(R.string.left_hand_sub), st.leftHandOnly) { app.band.setLeftHandOnly(it) }
                            // l'orchestre par les haut-parleurs du piano (ou du synthé) branché
                            val canSend by app.midi.canSend.collectAsState()
                            var ext by remember { mutableStateOf(app.prefs.externalSound) }
                            if (canSend) SwitchRow(stringResource(R.string.external_switch), stringResource(R.string.external_short), ext) {
                                ext = it; app.prefs.externalSound = it; app.applyExternal()
                            }
                        }
                    }
                }
            }
            if (wide) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxSize()) {
                    stage(Modifier.weight(1.15f).fillMaxHeight())
                    settings(Modifier.weight(1f).verticalScroll(rememberScrollState()))
                }
            } else {
                Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    stage(Modifier.fillMaxWidth())
                    settings(Modifier.fillMaxWidth())
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        PianoKeyboard(live = keys, noteNames = names,
            onNoteOn = { app.screenNoteOn(it) }, onNoteOff = { app.screenNoteOff(it) })
    }
}

/** Composer : enregistre Bermet et le groupe ; le morceau va dans « Mes morceaux » (et peut partir dans Riffmaker). */
@Composable
private fun RecordButton(recording: Boolean, seconds: Int, onClick: () -> Unit) {
    Row(
        (if (recording) Modifier.clip(RoundedCornerShape(22.dp)).background(Po.Danger.copy(alpha = 0.85f))
         else Modifier.glass(RoundedCornerShape(22.dp)))
            .clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(if (recording) 14.dp else 16.dp).clip(if (recording) RoundedCornerShape(3.dp) else CircleShape)
            .background(if (recording) Color.White else Po.Danger))
        Spacer(Modifier.width(10.dp))
        Text(if (recording) "%d:%02d".format(seconds / 60, seconds % 60) else stringResource(R.string.compose),
            color = Po.Text, fontSize = 20.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
private fun BigButton(label: String, color: Color?, onClick: () -> Unit) {
    Text(
        label, color = Po.Text, fontSize = 20.sp, fontWeight = FontWeight.Medium,
        modifier = (if (color != null) Modifier.clip(RoundedCornerShape(22.dp)).background(color) else Modifier.glass(RoundedCornerShape(22.dp)))
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 18.dp)
    )
}

/** Les 192 styles de Riffmaker : une famille, un genre, puis sa variante (posé, classique, autre couleur, qui pousse). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RiffStylesPanel(app: App, lang: String, current: com.pianoorchestra.band.RiffEntry?, loading: Boolean) {
    val mine by app.userRiffs.collectAsState()
    val all = app.riffIndex + mine
    var family by remember { mutableStateOf(current?.family ?: "pop") }
    var genre by remember { mutableStateOf(current?.genre) }
    androidx.compose.runtime.LaunchedEffect(current?.id) { current?.let { family = it.family; genre = it.genre } }
    Panel(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle(stringResource(R.string.riff_styles))
            Text(stringResource(if (loading) R.string.riff_loading else R.string.riff_styles_sub), color = Po.Muted, fontSize = 14.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((f, res) in (if (mine.isNotEmpty()) listOf("mine" to R.string.riff_fam_mine) else emptyList()) +
                    listOf("rock" to R.string.riff_fam_rock, "metal" to R.string.riff_fam_metal,
                    "pop" to R.string.riff_fam_pop, "monde" to R.string.riff_fam_world)) {
                    Chip(stringResource(res), selected = family == f) { family = f; genre = null }
                }
            }
            // (ses propres styles n'ont qu'une version)
            val genres = all.filter { it.family == family && (it.variant == 2 || it.family == "mine") }.sortedBy { it.name(lang).lowercase() }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (g in genres) Chip(g.name(lang), selected = genre == g.genre) {
                    genre = g.genre
                    // un genre choisi : sa version « classique »
                    app.band.setStyle("riff:" + g.id)
                }
            }
            if (family == "mine") Text(stringResource(R.string.riff_mine_hint), color = Po.Muted, fontSize = 13.sp)
            genre?.takeIf { family != "mine" }?.let { gk ->
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (v in all.filter { it.genre == gk }.sortedBy { it.variant }) {
                        Chip("${v.variant} ${v.variantName(lang)} (${v.tempo})", selected = current?.id == v.id) { app.band.setStyle("riff:" + v.id) }
                    }
                }
            }
        }
    }
}

/** Un bouton de partie (Intro, A, B, C, D, Break, Fin), plus compact que les grands boutons. */
@Composable
private fun PartButton(label: String, color: Color?, onClick: () -> Unit) {
    Text(
        label, color = Po.Text, fontSize = 18.sp, fontWeight = FontWeight.Medium,
        modifier = (if (color != null) Modifier.clip(RoundedCornerShape(18.dp)).background(color) else Modifier.glass(RoundedCornerShape(18.dp)))
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    )
}
