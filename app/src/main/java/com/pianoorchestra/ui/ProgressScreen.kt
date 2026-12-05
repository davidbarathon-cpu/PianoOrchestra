package com.pianoorchestra.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FiberManualRecord
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pianoorchestra.App
import com.pianoorchestra.R
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Mes progrès : la régularité (jours d'affilée, minutes par semaine), les morceaux travaillés avec la courbe
 * de leur précision, et les enregistrements avec leur bilan.
 */
@Composable
fun ProgressScreen(app: App, lang: String, onBack: () -> Unit, onOpen: (String) -> Unit) {
    val pr = app.progress
    val weeks = remember { pr.weeks(8) }
    val pieces = remember { pr.playedPieces().filter { !it.first.startsWith("sight:") } }
    val sights = remember { (1..3).mapNotNull { lv -> pr.piece("sight:$lv")?.let { lv to it } } }
    val entries = remember { app.library.all().associateBy { it.id } }
    val takes = remember { pr.takes().filter { it.id in entries } }
    val locale = if (lang == "ru") Locale("ru") else Locale.FRANCE
    val date = remember(lang) { SimpleDateFormat("d MMM", locale) }

    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.progress_title), onBack)
        LazyVerticalGrid(
            columns = GridCells.Adaptive(340.dp),
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // quatre chiffres
            item(span = { GridItemSpan(maxLineSpan) }) {
                @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    BigStat(Icons.Rounded.LocalFireDepartment, "${pr.streak()}", stringResource(R.string.progress_streak))
                    BigStat(Icons.Rounded.Timer, "${weeks.last().second}", stringResource(R.string.progress_week))
                    BigStat(Icons.Rounded.MusicNote, "${pieces.size}", stringResource(R.string.progress_pieces))
                    BigStat(Icons.Rounded.Star, "${pr.totalStars()}", stringResource(R.string.progress_stars))
                }
            }
            // les minutes par semaine
            item(span = { GridItemSpan(maxLineSpan) }) {
                Panel(Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionTitle(stringResource(R.string.progress_weeks))
                        Text(stringResource(R.string.progress_total, pr.totalMinutes()), color = Po.Muted, fontSize = 15.sp)
                        WeekBars(weeks, SimpleDateFormat("d/MM", locale))
                    }
                }
            }
            if (pieces.isEmpty() && takes.isEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                Text(stringResource(R.string.progress_empty), color = Po.Muted, fontSize = 17.sp, modifier = Modifier.padding(vertical = 12.dp))
            }
            if (pieces.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle(stringResource(R.string.progress_pieces_title), Modifier.padding(top = 6.dp)) }
                items(pieces, key = { "p:" + it.first }) { (id, p) ->
                    val title = entries[id]?.title(lang) ?: com.pianoorchestra.learn.Lessons.byId(id)?.title(lang) ?: p.title
                    Row(
                        Modifier.fillMaxWidth().glass(RoundedCornerShape(22.dp))
                            .then(if (id in entries) Modifier.clickable { onOpen(id) } else Modifier).padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(title, color = Po.Text, fontSize = 18.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StarsRow(p.stars, 16.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.progress_piece_line, p.accuracy, p.plays, date.format(Date(p.last))),
                                    color = Po.Muted, fontSize = 13.sp, maxLines = 1)
                            }
                        }
                        Spacer(Modifier.width(10.dp))
                        Sparkline(p.sessions.map { it.accuracy }, Modifier.size(96.dp, 40.dp))
                    }
                }
            }
            if (sights.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle(stringResource(R.string.sight_title), Modifier.padding(top = 6.dp)) }
                items(sights, key = { "sight${it.first}" }) { (lv, p) ->
                    Row(Modifier.fillMaxWidth().glass(RoundedCornerShape(22.dp)).padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(stringResource(when (lv) { 1 -> R.string.sight_level_1; 2 -> R.string.sight_level_2; else -> R.string.sight_level_3 }),
                                color = Po.Text, fontSize = 18.sp)
                            Text(stringResource(R.string.sight_best, p.accuracy, p.plays), color = Po.Muted, fontSize = 13.sp)
                        }
                        Sparkline(p.sessions.map { it.accuracy }, Modifier.size(96.dp, 40.dp))
                    }
                }
            }
            if (takes.isNotEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { SectionTitle(stringResource(R.string.progress_takes), Modifier.padding(top = 6.dp)) }
                items(takes, key = { "t:" + it.id }) { t ->
                    Row(
                        Modifier.fillMaxWidth().glass(RoundedCornerShape(22.dp)).clickable { onOpen(t.id) }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(Modifier.size(44.dp).clip(CircleShape).background(Po.CardHigh), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.PlayArrow, stringResource(R.string.play), tint = Po.Text)
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(entries[t.id]?.title(lang) ?: t.title, color = Po.Text, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (t.accuracy >= 0) Row(verticalAlignment = Alignment.CenterVertically) {
                                StarsRow(t.stars, 15.dp)
                                Spacer(Modifier.width(8.dp))
                                Text(stringResource(R.string.progress_take_line, t.accuracy, date.format(Date(t.time))), color = Po.Muted, fontSize = 13.sp)
                            } else Text(date.format(Date(t.time)), color = Po.Muted, fontSize = 13.sp)
                        }
                        Icon(Icons.Rounded.FiberManualRecord, null, tint = Po.Danger.copy(alpha = 0.7f), modifier = Modifier.size(12.dp))
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun BigStat(icon: ImageVector, value: String, label: String) {
    Row(Modifier.glass(RoundedCornerShape(22.dp)).padding(horizontal = 18.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = Po.Gold, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(10.dp))
        Column {
            Text(value, color = Po.Text, fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
            Text(label, color = Po.Muted, fontSize = 13.sp)
        }
    }
}

/** Huit barres : les minutes de chaque semaine, la semaine en cours en or. */
@Composable
private fun WeekBars(weeks: List<Pair<Long, Int>>, fmt: SimpleDateFormat) {
    val max = maxOf(30, weeks.maxOf { it.second })
    Row(Modifier.fillMaxWidth().height(170.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Bottom) {
        weeks.forEachIndexed { i, (start, min) ->
            val last = i == weeks.size - 1
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(if (min > 0) "$min" else "", color = if (last) Po.Gold else Po.Muted, fontSize = 12.sp)
                val gold = Po.Gold
                val dim = Po.Teal.copy(alpha = 0.55f)
                val track = Po.Stroke
                Canvas(Modifier.fillMaxWidth().height(120.dp)) {
                    drawRoundRect(track.copy(alpha = 0.25f), cornerRadius = CornerRadius(10f, 10f))
                    val h = size.height * min / max
                    if (h > 0) drawRoundRect(if (last) gold else dim, topLeft = Offset(0f, size.height - h), size = Size(size.width, h),
                        cornerRadius = CornerRadius(10f, 10f))
                }
                Text(fmt.format(Date(start)), color = Po.Muted, fontSize = 11.sp, maxLines = 1)
            }
        }
    }
}

/** La précision de chaque séance, de gauche à droite : on voit si ça monte. */
@Composable
private fun Sparkline(values: List<Int>, modifier: Modifier) {
    val gold = Po.Gold
    val base = Po.Stroke
    Canvas(modifier) {
        drawLine(base.copy(alpha = 0.4f), Offset(0f, size.height), Offset(size.width, size.height), 1.5f)
        if (values.isEmpty()) return@Canvas
        val pts = values.takeLast(12)
        val step = if (pts.size > 1) size.width / (pts.size - 1) else 0f
        val path = Path()
        pts.forEachIndexed { i, v ->
            val x = if (pts.size > 1) i * step else size.width / 2
            val y = size.height - size.height * v.coerceIn(0, 100) / 100f
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, gold, style = Stroke(3f, cap = StrokeCap.Round))
        val lx = if (pts.size > 1) (pts.size - 1) * step else size.width / 2
        drawCircle(gold, 5f, Offset(lx, size.height - size.height * pts.last().coerceIn(0, 100) / 100f))
    }
}
