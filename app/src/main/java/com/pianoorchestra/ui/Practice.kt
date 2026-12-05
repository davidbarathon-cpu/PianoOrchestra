package com.pianoorchestra.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pianoorchestra.App
import com.pianoorchestra.R
import com.pianoorchestra.library.Progress
import com.pianoorchestra.player.Part
import com.pianoorchestra.player.Report
import com.pianoorchestra.player.Simplify
import com.pianoorchestra.player.Song
import com.pianoorchestra.player.Spot
import com.pianoorchestra.player.TrackActivity
import com.pianoorchestra.player.cleanTrackName

/*
 * Ce qui sert à travailler, partagé par le lecteur et la partition : la liste des pistes (couper, seule,
 * « je joue cette piste »), le bilan après chaque passage, les étoiles et les passages à revoir.
 */

/** Les pistes du morceau : on choisit celle qu'on joue, on en coupe ou on en isole une pour l'écouter. */
@Composable
fun TracksPanel(
    app: App, song: Song, parts: List<Part>, userPart: Int, onUserPart: (Int) -> Unit,
    muted: SnapshotStateList<Boolean>, solo: SnapshotStateList<Boolean>, volume: SnapshotStateList<Float>,
    showVolume: Boolean, position: Double, playing: Boolean, modifier: Modifier = Modifier, panel: Boolean = true,
) {
    val activity = remember(song) { TrackActivity(song) }
    // un piano sur deux pistes (main droite, main gauche) : elle joue les deux
    val mine = remember(song, userPart) {
        if (userPart < 0) emptySet() else com.pianoorchestra.player.Hands.of(song, userPart, 0).let { h ->
            if (h.twoTracks) setOf(h.rightPart, h.leftPart) else setOf(userPart)
        }
    }
    val content: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectionTitle(stringResource(R.string.tracks), Modifier.weight(1f))
                if (muted.any { it } || solo.any { it }) Chip(stringResource(R.string.tracks_reset), selected = false) {
                    for (p in parts) {
                        if (muted.getOrElse(p.index) { false }) { muted[p.index] = false; app.player.setMuted(p.index, false) }
                        if (solo.getOrElse(p.index) { false }) { solo[p.index] = false; app.player.setSolo(p.index, false) }
                    }
                }
            }
            Text(stringResource(R.string.tracks_hint), color = Po.Muted, fontSize = 13.sp, lineHeight = 17.sp)
            val anySolo = solo.any { it }
            parts.forEachIndexed { k, p ->
                if (p.index !in muted.indices) return@forEachIndexed
                val heard = p.index !in mine && !muted[p.index] && (!anySolo || solo[p.index])
                MixerRow(
                    number = k + 1,
                    label = trackTitle(p),
                    sub = trackSub(p),
                    active = playing && activity.isActive(p.index, position),
                    heard = heard,
                    isUser = p.index in mine,
                    canPlay = !p.isDrums && p.name != Simplify.REST_NAME,
                    muted = muted[p.index],
                    solo = solo[p.index],
                    volume = volume[p.index],
                    showVolume = showVolume,
                    onPlay = { onUserPart(if (p.index in mine) -1 else p.index) },
                    onMute = { muted[p.index] = it; app.player.setMuted(p.index, it) },
                    onSolo = { solo[p.index] = it; app.player.setSolo(p.index, it) },
                    onVolume = { volume[p.index] = it; app.player.setVolume(p.index, it) },
                )
            }
        }
    }
    if (panel) Panel(modifier) { content() } else Box(modifier) { content() }
}

/** Trois étoiles, pleines ou vides. */
@Composable
fun StarsRow(stars: Int, size: Dp = 18.dp, modifier: Modifier = Modifier) {
    Row(modifier) {
        for (i in 1..3) Icon(if (i <= stars) Icons.Rounded.Star else Icons.Rounded.StarBorder, null,
            tint = if (i <= stars) Po.Gold else Po.Muted.copy(alpha = 0.6f), modifier = Modifier.size(size))
    }
}

/** Le bilan du passage qu'elle vient de jouer, avec les mesures à reprendre. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReportCard(r: Report, onWork: (Spot) -> Unit, onAgain: () -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    Column(
        modifier.glass(RoundedCornerShape(22.dp), strong = true).padding(horizontal = 18.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            StarsRow(r.stars, 30.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(when {
                    r.stars == 3 -> R.string.report_title_3
                    r.accuracy >= 85 -> R.string.report_title_2
                    r.accuracy >= 65 -> R.string.report_title_1
                    else -> R.string.report_title_0
                }), color = Po.Text, fontSize = 19.sp, fontWeight = FontWeight.SemiBold)
                Text(stringResource(R.string.report_line, r.accuracy, r.correct, r.expected, r.wrong, r.hesitations),
                    color = Po.Muted, fontSize = 14.sp)
            }
            IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, stringResource(R.string.close), tint = Po.Muted) }
        }
        // le conseil du moment
        val tip = when {
            r.accuracy < 65 -> R.string.report_tip_slower
            r.weak.isNotEmpty() -> R.string.report_tip_spots
            r.waitMode && r.accuracy >= 90 -> R.string.report_tip_nowait
            r.tempo < 0.95 && r.accuracy >= 90 -> R.string.report_tip_faster
            r.stars == 3 -> R.string.report_tip_next
            else -> R.string.report_tip_again
        }
        Text(stringResource(tip), color = Po.Gold, fontSize = 15.sp)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for (sp in r.weak) Chip(stringResource(R.string.report_work, sp.firstBar, sp.lastBar), selected = false) { onWork(sp) }
            Chip(stringResource(R.string.report_again), selected = false, onClick = onAgain)
        }
    }
}

/** Les passages à revoir (tous morceaux confondus) : un geste et l'exercice est réglé. */
@Composable
fun ReviewList(app: App, lang: String, items: List<Pair<String, Progress.Point>>, onOpen: (String, Progress.Point) -> Unit,
               onDismiss: (String, Progress.Point) -> Unit, modifier: Modifier = Modifier) {
    Panel(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle(stringResource(R.string.review_title))
            Text(stringResource(R.string.review_sub), color = Po.Muted, fontSize = 14.sp)
            for ((id, pt) in items) {
                val title = app.library.all().firstOrNull { it.id == id }?.title(lang) ?: app.progress.title(id) ?: id
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Po.Night.copy(alpha = 0.45f))
                        .clickable { onOpen(id, pt) }.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(40.dp).clip(CircleShape).background(Po.accentBrush), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Replay, null, tint = Po.Night)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(title, color = Po.Text, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(stringResource(R.string.review_line, pt.firstBar, pt.lastBar, pt.misses), color = Po.Muted, fontSize = 13.sp)
                    }
                    IconButton(onClick = { onDismiss(id, pt) }) { Icon(Icons.Rounded.Close, stringResource(R.string.review_dismiss), tint = Po.Muted) }
                }
            }
        }
    }
}

@Composable
private fun MixerRow(
    number: Int, label: String, sub: String?, active: Boolean, heard: Boolean, isUser: Boolean, canPlay: Boolean,
    muted: Boolean, solo: Boolean, volume: Float, showVolume: Boolean,
    onPlay: () -> Unit, onMute: (Boolean) -> Unit, onSolo: (Boolean) -> Unit, onVolume: (Float) -> Unit,
) {
    Column(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
            .background(if (isUser) Po.Gold.copy(alpha = 0.14f) else Po.Night.copy(alpha = 0.55f))
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // le numéro de la piste, qui s'allume quand elle joue
            Box(
                Modifier.size(30.dp).clip(CircleShape)
                    .background(if (active && heard) Po.Teal else if (active) Po.Gold.copy(alpha = 0.6f) else Po.Night)
                    .border(1.dp, if (active) androidx.compose.ui.graphics.Color.Transparent else Po.Stroke, CircleShape),
                contentAlignment = Alignment.Center
            ) { Text("$number", color = if (active) Po.Night else Po.Muted, fontSize = 14.sp, fontWeight = FontWeight.Bold) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text(label, color = if (heard || isUser) Po.Text else Po.Muted, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val line = if (isUser) stringResource(R.string.you_play_track) else sub
                if (line != null) Text(line, color = if (isUser) Po.Gold else Po.Muted, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    fontWeight = if (isUser) FontWeight.Bold else FontWeight.Normal)
            }
            if (canPlay) {
                Spacer(Modifier.width(6.dp))
                Box(
                    Modifier.size(40.dp).clip(CircleShape).background(if (isUser) Po.Gold else androidx.compose.ui.graphics.Color.Transparent)
                        .border(1.dp, if (isUser) Po.Gold else Po.Stroke, CircleShape).clickable(onClick = onPlay),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Rounded.Piano, stringResource(R.string.i_play), tint = if (isUser) Po.Night else Po.Text, modifier = Modifier.size(22.dp)) }
            }
            Spacer(Modifier.width(6.dp))
            MixButton("M", muted && !isUser, Po.Danger, enabled = !isUser) { onMute(!muted) }
            Spacer(Modifier.width(6.dp))
            MixButton("S", solo && !isUser, Po.Teal, enabled = !isUser) { onSolo(!solo) }
        }
        if (showVolume && !isUser) Slider(
            value = volume, onValueChange = onVolume, modifier = Modifier.fillMaxWidth().height(28.dp).padding(start = 40.dp),
            colors = SliderDefaults.colors(thumbColor = Po.Teal, activeTrackColor = Po.Teal, inactiveTrackColor = Po.Stroke)
        )
    }
}

/** Un bouton carré « M » (couper) ou « S » (seule), comme sur une table de mixage. */
@Composable
private fun MixButton(text: String, on: Boolean, color: androidx.compose.ui.graphics.Color, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier.size(40.dp).clip(RoundedCornerShape(10.dp))
            .background(if (on) color else androidx.compose.ui.graphics.Color.Transparent)
            .border(1.dp, if (on) color else Po.Stroke, RoundedCornerShape(10.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Text(text, color = if (on) Po.Night else if (enabled) Po.Text else Po.Stroke, fontSize = 16.sp, fontWeight = FontWeight.Bold) }
}

/** Le nom de la piste écrit dans le fichier (« Lead Vocal », « Piano RH »…), sinon le rôle et l'instrument. */
@Composable
fun trackTitle(p: Part): String =
    if (p.name == Simplify.REST_NAME) stringResource(R.string.easy_rest) else cleanTrackName(p.name) ?: partLabel(p)

/** Sous le nom : l'instrument (« Guitare », « Batterie »…), quand le nom vient du fichier. */
@Composable
fun trackSub(p: Part): String? {
    if (p.name == Simplify.REST_NAME) return null
    val name = cleanTrackName(p.name) ?: return null
    val fam = partLabel(p)
    // « Basse » sous « Basse » n'apprend rien
    return if (name.lowercase().contains(fam.lowercase()) || fam.lowercase().contains(name.lowercase())) null else fam
}

/** « Pédale » : s'allume quand le pied est sur la pédale de sustain du piano. */
@Composable
fun PedalBadge(app: App, modifier: Modifier = Modifier) {
    val down by app.live.pedal.collectAsState()
    if (down) Text(stringResource(R.string.pedal_badge), color = Po.Night, fontSize = 13.sp, fontWeight = FontWeight.Bold,
        modifier = modifier.clip(RoundedCornerShape(50)).background(Po.Gold).padding(horizontal = 12.dp, vertical = 4.dp))
}
