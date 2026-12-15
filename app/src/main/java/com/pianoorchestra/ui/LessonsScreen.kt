package com.pianoorchestra.ui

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pianoorchestra.App
import com.pianoorchestra.Practice
import com.pianoorchestra.R
import com.pianoorchestra.learn.HolidayLessons
import com.pianoorchestra.learn.Lessons

/**
 * Les cours (repris de Flowkey) : cinq chapitres de leçons courtes, chacune avec ses étoiles,
 * les passages à revoir et la régularité (jours d'affilée, minutes du jour).
 */
@Composable
fun LessonsScreen(app: App, lang: String, onBack: () -> Unit, onOpen: (String) -> Unit, onProgress: () -> Unit = {}) {
    var ver by remember { mutableIntStateOf(0) }
    var level by remember { mutableIntStateOf(app.prefs.lessonsLevel) }
    val progress = app.progress
    val context = androidx.compose.ui.platform.LocalContext.current
    fun open(id: String, practice: Practice) { app.pendingPractice = practice; onOpen(id) }

    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.lessons_title), onBack)
        LazyVerticalGrid(
            columns = GridCells.Adaptive(300.dp),
            modifier = Modifier.fillMaxSize().padding(horizontal = 20.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // la régularité : jours d'affilée, minutes jouées aujourd'hui
            item(span = { GridItemSpan(maxLineSpan) }) {
                // le texte, puis la régularité (à côté sur tablette, dessous sur téléphone)
                @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(stringResource(R.string.lessons_sub), color = Po.Muted, fontSize = 16.sp,
                        modifier = Modifier.widthIn(max = 760.dp).align(Alignment.CenterVertically))
                    val streak = progress.streak()
                    if (streak > 0) StatPill(Icons.Rounded.LocalFireDepartment, stringResource(R.string.lessons_streak, streak), onProgress)
                    StatPill(Icons.Rounded.Timer, stringResource(R.string.lessons_today, progress.minutesToday()), onProgress)
                    StatPill(Icons.Rounded.Insights, stringResource(R.string.progress_title), onProgress)
                }
            }
            // débuter (chapitres 1 à 5) ou se perfectionner (6 à 11)
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for ((lv, label) in listOf(1 to R.string.lessons_advanced, 0 to R.string.lessons_basics)) {
                        Chip(stringResource(label), selected = level == lv) { level = lv; app.prefs.lessonsLevel = lv }
                    }
                }
            }
            // le déchiffrage : une partition nouvelle à chaque fois
            item(span = { GridItemSpan(maxLineSpan) }) {
                SightCard(app, lang, defaultLevel = if (level == 1) 2 else 1) { lv ->
                    val seed = (System.currentTimeMillis() / 1000).toInt()
                    val e = app.library.registerSight(lv, seed, lang, context.cacheDir)
                    app.noHints = true
                    open(e.id, Practice(e.id, tempo = 1.0, wait = true))
                }
            }
            val review = ver.let { progress.toReview().take(3) }
            if (review.isNotEmpty()) item(span = { GridItemSpan(maxLineSpan) }) {
                ReviewList(app, lang, review,
                    onOpen = { id, pt -> open(id, Practice(id, pt.start, pt.end, tempo = 0.7, wait = true)) },
                    onDismiss = { id, pt -> progress.dismiss(id, pt); ver++ })
            }
            // les fêtes : dans les deux niveaux, en tête en décembre et en janvier
            val month = java.util.Calendar.getInstance().get(java.util.Calendar.MONTH)
            val festive = month == java.util.Calendar.DECEMBER || month == java.util.Calendar.JANUARY
            val shown = Lessons.chapters.filter { it.number == HolidayLessons.CHAPTER || (it.number >= 6) == (level == 1) }
                .sortedBy { if (it.number == HolidayLessons.CHAPTER) (if (festive) -1 else 99) else it.number }
            for (ch in shown) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    SectionTitle("${ch.number}. ${ch.title(lang)}", Modifier.padding(top = 10.dp))
                }
                items(Lessons.all.filter { it.chapter == ch.number }, key = { it.id }) { l ->
                    LessonCard(if (l.chapter == HolidayLessons.CHAPTER) Lessons.all.filter { it.chapter == l.chapter }.indexOf(l) + 1
                        else Lessons.all.filter { it.advanced == l.advanced && it.chapter != HolidayLessons.CHAPTER }.indexOf(l) + 1, l.title(lang), l.text(lang), progress.stars(l.entryId), progress.played(l.entryId)) {
                        open(l.entryId, Practice(l.entryId, tempo = 1.0, wait = true))
                    }
                }
            }
            item(span = { GridItemSpan(maxLineSpan) }) { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
private fun StatPill(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String, onClick: () -> Unit) {
    Row(
        Modifier.glass(RoundedCornerShape(50)).clip(RoundedCornerShape(50)).clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, tint = Po.Gold, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(6.dp))
        Text(text, color = Po.Text, fontSize = 15.sp)
    }
}

@Composable
private fun LessonCard(number: Int, title: String, text: String, stars: Int, played: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().glass(RoundedCornerShape(22.dp)).clickable(onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            Modifier.size(48.dp).clip(CircleShape).background(if (stars > 0) Po.accentBrush else androidx.compose.ui.graphics.SolidColor(Po.CardHigh)),
            contentAlignment = Alignment.Center
        ) {
            if (stars > 0) Icon(Icons.Rounded.Check, null, tint = Po.Night)
            else Text("$number", color = Po.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = Po.Text, fontSize = 18.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text(text, color = Po.Muted, fontSize = 13.sp, lineHeight = 17.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (played) StarsRow(stars, 18.dp, Modifier.padding(top = 4.dp))
        }
    }
}

/** Le déchiffrage : un niveau, un bouton, une partition jamais vue. */
@Composable
private fun SightCard(app: App, lang: String, defaultLevel: Int, onStart: (Int) -> Unit) {
    var lv by remember { mutableIntStateOf(defaultLevel) }
    Column(
        Modifier.fillMaxWidth().glass(RoundedCornerShape(24.dp), strong = true).padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        SectionTitle(stringResource(R.string.sight_title))
        app.progress.piece("sight:$lv")?.let { best ->
            Row(verticalAlignment = Alignment.CenterVertically) {
                StarsRow(best.stars, 20.dp)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.sight_best, best.accuracy, best.plays), color = Po.Muted, fontSize = 14.sp)
            }
        }
        Text(stringResource(R.string.sight_sub), color = Po.Muted, fontSize = 15.sp)
        @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
        androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            for ((n, label) in listOf(1 to R.string.sight_level_1, 2 to R.string.sight_level_2, 3 to R.string.sight_level_3)) {
                Chip(stringResource(label), selected = lv == n) { lv = n }
            }
            GlassPill(stringResource(R.string.sight_new), Icons.Rounded.AutoAwesome) { onStart(lv) }
        }
        Text(stringResource(when (lv) { 1 -> R.string.sight_level_1_sub; 2 -> R.string.sight_level_2_sub; else -> R.string.sight_level_3_sub }),
            color = Po.Muted, fontSize = 13.sp, lineHeight = 17.sp)
    }
}
