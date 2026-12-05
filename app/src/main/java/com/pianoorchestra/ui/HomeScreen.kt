package com.pianoorchestra.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pianoorchestra.App
import com.pianoorchestra.BuildConfig
import com.pianoorchestra.R
import com.pianoorchestra.library.SongLibrary
import com.pianoorchestra.update.Updater
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/** Une porte de l'accueil. */
private class Door(val screen: Screen, val icon: ImageVector, val title: Int, val sub: Int)

private val DOORS = listOf(
    Door(Screen.PLAYALONG, Icons.Rounded.LibraryMusic, R.string.menu_playalong, R.string.menu_playalong_sub),
    Door(Screen.COMPOSER, Icons.Rounded.AutoAwesome, R.string.menu_composer, R.string.menu_composer_sub),
    Door(Screen.FREEPLAY, Icons.Rounded.MusicNote, R.string.menu_freeplay, R.string.menu_freeplay_sub),
    Door(Screen.KEYBOARD, Icons.Rounded.Piano, R.string.menu_keyboard, R.string.menu_keyboard_sub),
    Door(Screen.SETTINGS, Icons.Rounded.Tune, R.string.menu_settings, R.string.menu_settings_sub),
)

/** Ce que l'accueil affiche, quel que soit le décor. */
private class HomeState(
    val device: String?, val sound: App.SoundState, val update: Updater.State, val last: SongLibrary.Entry?, val lang: String,
)

@Composable
fun HomeScreen(app: App, lang: String, onLang: (String) -> Unit, onOpen: (Screen) -> Unit, onResume: (String) -> Unit = {}) {
    val device by app.midi.deviceName.collectAsState()
    val sound by app.soundState.collectAsState()
    val update by app.updater.state.collectAsState()
    val lastId = app.prefs.lastSong
    val last = remember(lastId) { lastId?.let { id -> app.library.all().firstOrNull { it.id == id } } }
    val st = HomeState(device, sound, update, last, lang)
    val resume = { if (last != null) onResume(last.id) else onOpen(Screen.PLAYALONG) }
    when (Po.decor) {
        Decor.LAQUE -> LacquerHome(app, st, onLang, onOpen, resume)
        Decor.PLATEAU -> StageHome(app, st, onLang, onOpen, resume)
        Decor.AURORE -> AuroraHome(app, st, onLang, onOpen, resume)
    }
}

// ---------------------------------------------------------------------------------------------- pièces communes

@Composable
private fun greeting(): String {
    val h = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
    // bonsoir de 18 h à minuit ; ensuite, au cœur de la nuit comme le matin, bonjour
    return stringResource(if (h >= 18) R.string.home_evening else R.string.home_morning)
}

/** L'état du piano (et des sons), en une pastille. */
@Composable
private fun StatusChip(st: HomeState) {
    val on = st.device != null
    Row(
        Modifier.clip(RoundedCornerShape(50)).border(1.dp, Po.Stroke, RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.18f))
            .padding(horizontal = 16.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (st.sound == App.SoundState.LOADING) CircularProgressIndicator(Modifier.size(14.dp), color = Po.Gold, strokeWidth = 2.dp)
        else Box(Modifier.size(9.dp).shadow(if (on) 6.dp else 0.dp, CircleShape, ambientColor = Po.Teal, spotColor = Po.Teal)
            .clip(CircleShape).background(if (on) Po.Teal else Po.Muted.copy(alpha = 0.5f)))
        Spacer(Modifier.width(10.dp))
        Text(
            when {
                st.sound == App.SoundState.LOADING -> stringResource(R.string.sounds_loading)
                st.sound == App.SoundState.ERROR -> stringResource(R.string.sounds_error)
                on -> stringResource(R.string.piano_connected, st.device!!)
                else -> stringResource(R.string.piano_disconnected)
            },
            color = if (st.sound == App.SoundState.ERROR) Po.Danger else Po.Text, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.widthIn(max = 300.dp)
        )
    }
}

@Composable
private fun UpdateBanner(app: App, st: HomeState, modifier: Modifier = Modifier) {
    val up = st.update
    if (up !is Updater.State.Available) return
    Row(modifier.glass(RoundedCornerShape(22.dp), strong = true).padding(horizontal = 20.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(Icons.Rounded.SystemUpdate, null, tint = Po.Gold)
        Spacer(Modifier.width(12.dp))
        Text(stringResource(R.string.update_available, up.version), color = Po.Text, fontSize = 16.sp, modifier = Modifier.weight(1f, fill = false))
        Spacer(Modifier.width(12.dp))
        Text(stringResource(R.string.update_install), color = Po.Night, fontSize = 16.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier.clip(RoundedCornerShape(50)).background(Po.accentBrush).clickable { app.updater.install(up) }
                .padding(horizontal = 18.dp, vertical = 8.dp))
    }
}

/** Le bouton doré principal (reprendre). */
@Composable
private fun GoldButton(text: String, onClick: () -> Unit) {
    Row(
        Modifier.shadow(16.dp, RoundedCornerShape(50), ambientColor = Po.Gold, spotColor = Po.Gold).clip(RoundedCornerShape(50))
            .background(Po.accentBrush).clickable(onClick = onClick).padding(start = 12.dp, end = 26.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(38.dp).clip(CircleShape).background(Po.Night), contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.PlayArrow, null, tint = Po.GoldSoft, modifier = Modifier.size(24.dp))
        }
        Spacer(Modifier.width(14.dp))
        Text(text, color = Po.Night, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun ExtraLinks(wide: Boolean, onOpen: (Screen) -> Unit) {
    @OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        GlassPill(stringResource(R.string.lessons_title), Icons.Rounded.School) { onOpen(Screen.LESSONS) }
        GlassPill(stringResource(R.string.progress_title), Icons.Rounded.Insights) { onOpen(Screen.PROGRESS) }
        GlassPill(stringResource(if (wide) R.string.exchange_title else R.string.exchange_short), Icons.Rounded.Computer) { onOpen(Screen.EXCHANGE) }
        GlassPill(stringResource(if (wide) R.string.catalog_title else R.string.catalog_short), Icons.Rounded.CloudDownload) { onOpen(Screen.CATALOG) }
    }
}

@Composable
private fun VersionLabel(modifier: Modifier = Modifier) {
    Text(stringResource(R.string.version_label, BuildConfig.VERSION_NAME), color = Po.Muted.copy(alpha = 0.6f), fontSize = 13.sp, modifier = modifier)
}

// ---------------------------------------------------------------------------------------------- A · la laque

private val Ink = Color(0xFF1C1A22)
private val InkSoft = Color(0xFF6E6555)
private val GoldDeep = Color(0xFFA9864E)

/** Laque de concert : le salut, la partition posée sur le pupitre, et le menu en touches de clavier. */
@Composable
private fun LacquerHome(app: App, st: HomeState, onLang: (String) -> Unit, onOpen: (Screen) -> Unit, resume: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > 760.dp
        val roomy = maxWidth > 1100.dp
        if (wide) {
            val keysH = (maxHeight * 0.42f).coerceIn(250.dp, 380.dp)
            Column(Modifier.fillMaxSize()) {
                Column(Modifier.weight(1f).fillMaxWidth().padding(start = 52.dp, end = 52.dp, top = 30.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.app_name), color = Po.Gold, fontSize = 27.sp, fontFamily = Cormorant, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.weight(1f))
                        UpdateBanner(app, st)
                        Spacer(Modifier.width(14.dp))
                        StatusChip(st)
                        Spacer(Modifier.width(14.dp))
                        LanguageToggle(st.lang, onLang)
                    }
                    Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(greeting(), color = Po.Text, fontFamily = Cormorant, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Medium,
                                fontSize = 78.sp, lineHeight = 74.sp)
                            Spacer(Modifier.height(12.dp))
                            Text(st.last?.let { stringResource(R.string.home_resume_line, it.title(st.lang)) } ?: stringResource(R.string.home_resume_none),
                                color = Po.Muted, fontSize = 18.sp, lineHeight = 26.sp, modifier = Modifier.widthIn(max = 460.dp))
                            Spacer(Modifier.height(22.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                GoldButton(stringResource(if (st.last != null) R.string.home_resume_button else R.string.home_choose), resume)
                                Spacer(Modifier.width(16.dp))
                                ExtraLinks(roomy, onOpen)
                            }
                        }
                        MusicStand(st, Modifier.width(430.dp).height(250.dp), resume)
                    }
                }
                IvoryKeyboard(Modifier.fillMaxWidth().height(keysH), onOpen)
            }
            VersionLabel(Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 4.dp))
        } else {
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 22.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(stringResource(R.string.app_name), color = Po.Gold, fontSize = 24.sp, fontFamily = Cormorant, modifier = Modifier.weight(1f))
                    LanguageToggle(st.lang, onLang)
                }
                StatusChip(st)
                UpdateBanner(app, st, Modifier.fillMaxWidth())
                Text(greeting(), color = Po.Text, fontFamily = Cormorant, fontStyle = FontStyle.Italic, fontSize = 56.sp, lineHeight = 54.sp)
                Text(st.last?.let { stringResource(R.string.home_resume_line, it.title(st.lang)) } ?: stringResource(R.string.home_resume_none),
                    color = Po.Muted, fontSize = 17.sp)
                GoldButton(stringResource(if (st.last != null) R.string.home_resume_button else R.string.home_choose), resume)
                Spacer(Modifier.height(4.dp))
                // sur le téléphone, les touches se lisent de haut en bas
                for (d in DOORS) IvoryBar(d) { onOpen(d.screen) }
                ExtraLinks(false, onOpen)
                VersionLabel()
            }
        }
    }
}

/** La partition sur le pupitre : le morceau en cours, légèrement de biais. */
@Composable
private fun MusicStand(st: HomeState, modifier: Modifier, onClick: () -> Unit) {
    Column(
        modifier.rotate(-2.5f).shadow(30.dp, RoundedCornerShape(6.dp))
            .clip(RoundedCornerShape(6.dp)).background(Brush.verticalGradient(listOf(Color(0xFFFBF6EC), Color(0xFFEDE3D0))))
            .clickable(onClick = onClick).padding(horizontal = 26.dp, vertical = 20.dp)
    ) {
        Text(st.last?.title(st.lang) ?: stringResource(R.string.home_choose), color = Ink, fontFamily = Cormorant, fontWeight = FontWeight.SemiBold,
            fontSize = 30.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        st.last?.let { Text(if (st.lang == "ru") it.styleRu else it.styleFr, color = InkSoft, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        Canvas(Modifier.fillMaxWidth().weight(1f).padding(top = 12.dp)) { drawStaff() }
    }
}

/** Deux portées gravées, quelques notes, et le trait doré de l'endroit où elle s'était arrêtée. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawStaff() {
    val w = size.width; val h = size.height
    val line = Color(0xFF3A3328)
    val gap = h / 15f
    val tops = listOf(gap * 1.2f, gap * 8.6f)
    for (top in tops) for (i in 0 until 5) drawLine(line, Offset(0f, top + i * gap), Offset(w, top + i * gap), strokeWidth = 1.2f)
    for (x in listOf(w / 3, 2 * w / 3, w - 1)) drawLine(line, Offset(x, tops[0]), Offset(x, tops[1] + 4 * gap), strokeWidth = 1.2f)
    val melody = listOf(2.5f, 2f, 1.5f, 1f, 1.5f, 2.5f, 2f, 3f, 2.5f)
    melody.forEachIndexed { i, s ->
        val x = w * (0.07f + i * 0.105f)
        val y = tops[0] + s * gap
        drawOval(Ink, Offset(x - gap * 0.62f, y - gap * 0.45f), Size(gap * 1.24f, gap * 0.9f))
        drawLine(Ink, Offset(x + gap * 0.55f, y), Offset(x + gap * 0.55f, y - gap * 3.2f), strokeWidth = 1.8f)
    }
    for (i in 0 until 3) {
        val x = w * (0.1f + i * 0.33f)
        for (s in listOf(3f, 4f)) drawOval(Ink, Offset(x - gap * 0.62f, tops[1] + s * gap - gap * 0.45f), Size(gap * 1.24f, gap * 0.9f))
    }
    drawRect(Color(0xFFC9A15E), Offset(w * 0.64f, tops[0] - gap * 0.6f), Size(3f, tops[1] + 4.6f * gap - tops[0]))
}

/** Le clavier de l'accueil : cinq grandes touches blanches (les portes) et les noires entre elles. */
@Composable
private fun IvoryKeyboard(modifier: Modifier, onOpen: (Screen) -> Unit) {
    BoxWithConstraints(
        modifier.background(Brush.verticalGradient(listOf(Color(0xFF05060B), Color(0xFF0B0D16))))
            .padding(start = 40.dp, end = 40.dp, top = 22.dp)
    ) {
        val gap = 6.dp
        val keyW = (maxWidth - gap * 4) / 5
        val blackH = maxHeight * 0.30f
        // le feutre rouge au-dessus des touches
        Box(Modifier.fillMaxWidth().height(8.dp).offset(y = (-10).dp).clip(RoundedCornerShape(2.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF5A1E2A), Color(0xFF7A2A38), Color(0xFF5A1E2A)))))
        Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
            for (d in DOORS) IvoryKey(d, blackH, Modifier.weight(1f).fillMaxHeight()) { onOpen(d.screen) }
        }
        for (i in 1 until 5) {
            val x = keyW * i + gap * (i - 1) + gap / 2 - 29.dp
            Box(
                Modifier.offset(x = x).width(58.dp).height(blackH).shadow(10.dp, RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
                    .clip(RoundedCornerShape(bottomStart = 8.dp, bottomEnd = 8.dp))
                    .background(Brush.verticalGradient(listOf(Color(0xFF2A2D3A), Color(0xFF05060B))))
            ) {
                Box(Modifier.padding(horizontal = 8.dp).fillMaxWidth().fillMaxHeight(0.55f)
                    .background(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.16f), Color.Transparent))))
            }
        }
    }
}

@Composable
private fun IvoryKey(d: Door, topSpace: androidx.compose.ui.unit.Dp, modifier: Modifier, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val shape = RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp)
    Column(
        modifier
            .offset(y = if (pressed) 6.dp else 0.dp)
            .shadow(if (pressed) 0.dp else 6.dp, shape)
            .clip(shape)
            .background(Brush.verticalGradient(if (pressed) listOf(Color(0xFFEFE5D2), Color(0xFFF8F1E3))
                else listOf(Po.Ivory, Color(0xFFFFFBF2), Color(0xFFE4D8C2))))
            .clickable(interactionSource = source, indication = null, onClick = onClick)
            .padding(start = 22.dp, end = 18.dp, top = topSpace + 14.dp, bottom = 16.dp)
    ) {
        Icon(d.icon, null, tint = GoldDeep, modifier = Modifier.size(34.dp))
        Spacer(Modifier.height(10.dp))
        Text(stringResource(d.title), color = Ink, fontFamily = Cormorant, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, lineHeight = 30.sp)
        Spacer(Modifier.height(6.dp))
        Text(stringResource(d.sub), color = InkSoft, fontSize = 14.sp, lineHeight = 19.sp, maxLines = 3, overflow = TextOverflow.Ellipsis)
    }
}

/** Sur le téléphone : une touche ivoire couchée, avec sa touche noire. */
@Composable
private fun IvoryBar(d: Door, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    Box(Modifier.fillMaxWidth().offset(x = if (pressed) 4.dp else 0.dp)) {
        Row(
            Modifier.fillMaxWidth().shadow(4.dp, RoundedCornerShape(topEnd = 14.dp, bottomEnd = 14.dp)).clip(RoundedCornerShape(topEnd = 14.dp, bottomEnd = 14.dp))
                .background(Brush.horizontalGradient(listOf(Color(0xFFE4D8C2), Po.Ivory, Color(0xFFFFFBF2))))
                .clickable(interactionSource = source, indication = null, onClick = onClick).padding(horizontal = 18.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(d.icon, null, tint = GoldDeep, modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(d.title), color = Ink, fontFamily = Cormorant, fontWeight = FontWeight.SemiBold, fontSize = 26.sp)
                Text(stringResource(d.sub), color = InkSoft, fontSize = 13.sp)
            }
            Spacer(Modifier.width(48.dp))
        }
        Box(Modifier.align(Alignment.CenterEnd).width(40.dp).height(26.dp).clip(RoundedCornerShape(topStart = 6.dp, bottomStart = 6.dp))
            .background(Brush.horizontalGradient(listOf(Color(0xFF05060B), Color(0xFF2A2D3A)))))
    }
}

// ---------------------------------------------------------------------------------------------- C · le plateau

/** Le plateau : l'orchestre assis en demi-cercle, chaque rang est une porte ; le pupitre du chef, au centre, pour reprendre. */
@Composable
private fun StageHome(app: App, st: HomeState, onLang: (String) -> Unit, onOpen: (Screen) -> Unit, resume: () -> Unit) {
    // dans l'ordre de gauche à droite sur la scène
    val order = listOf(DOORS[4], DOORS[3], DOORS[0], DOORS[1], DOORS[2])
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > 760.dp
        Column(Modifier.fillMaxSize().padding(start = if (wide) 52.dp else 20.dp, end = if (wide) 52.dp else 20.dp, top = if (wide) 30.dp else 22.dp)) {
            Row(verticalAlignment = Alignment.Top) {
                Column(Modifier.weight(1f)) {
                    Text(greeting().replace("\n", " "), color = Po.Text, fontFamily = Cormorant, fontWeight = FontWeight.Medium,
                        fontSize = if (wide) 56.sp else 40.sp, lineHeight = if (wide) 58.sp else 42.sp)
                    Text(stringResource(R.string.home_stage_line), color = Po.Muted, fontSize = 16.sp)
                }
                if (wide) Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { StatusChip(st); Spacer(Modifier.width(12.dp)); LanguageToggle(st.lang, onLang) }
                    UpdateBanner(app, st)
                }
            }
            if (!wide) {
                Spacer(Modifier.height(10.dp))
                Row(verticalAlignment = Alignment.CenterVertically) { StatusChip(st); Spacer(Modifier.weight(1f)); LanguageToggle(st.lang, onLang) }
                UpdateBanner(app, st, Modifier.fillMaxWidth().padding(top = 10.dp))
            }
            OrchestraSeating(order, st, Modifier.weight(1f).fillMaxWidth(), onOpen, resume)
        }
        Row(Modifier.align(Alignment.BottomStart).padding(start = if (wide) 30.dp else 14.dp, bottom = 14.dp)) { if (wide) ExtraLinks(true, onOpen) }
        VersionLabel(Modifier.align(Alignment.BottomEnd).padding(end = 14.dp, bottom = 6.dp))
        if (!wide) Row(Modifier.align(Alignment.BottomStart).padding(start = 14.dp, bottom = 28.dp)) { ExtraLinks(false, onOpen) }
    }
}

@Composable
private fun OrchestraSeating(order: List<Door>, st: HomeState, modifier: Modifier, onOpen: (Screen) -> Unit, resume: () -> Unit) {
    var pressed by remember { mutableIntStateOf(-1) }
    BoxWithConstraints(modifier) {
        val density = LocalDensity.current
        val wPx = with(density) { maxWidth.toPx() }
        val hPx = with(density) { maxHeight.toPx() }
        val cx = wPx / 2
        val cy = hPx - with(density) { 6.dp.toPx() }
        val r1 = minOf(wPx * 0.49f, hPx * 0.97f)
        val r0 = r1 * 0.34f
        val n = order.size
        val a0 = Math.PI * 1.02
        val span = Math.PI * 0.96 / n
        fun sectorAt(o: Offset): Int {
            val dx = o.x - cx; val dy = o.y - cy
            val r = hypot(dx, dy)
            if (r < r0 || r > r1) return -1
            var a = atan2(dy.toDouble(), dx.toDouble())
            if (a < 0) a += Math.PI * 2
            val k = ((a - a0) / span).toInt()
            return if (a >= a0 && k in 0 until n) k else -1
        }
        Canvas(Modifier.fillMaxSize().pointerInput(order) {
            detectTapGestures(
                onPress = { o -> pressed = sectorAt(o); tryAwaitRelease(); pressed = -1 },
                onTap = { o ->
                    if (hypot(o.x - cx, o.y - (cy - r0 * 0.15f)) < r0 * 0.9f) resume()
                    else sectorAt(o).takeIf { it >= 0 }?.let { onOpen(order[it].screen) }
                }
            )
        }) {
            for (i in 0 until n) {
                val s0 = Math.toDegrees(a0 + i * span).toFloat() + 0.8f
                val sw = Math.toDegrees(span).toFloat() - 1.6f
                val on = i == pressed
                val main = i == 2
                // le rang : un secteur d'anneau
                val path = Path().apply {
                    arcTo(androidx.compose.ui.geometry.Rect(cx - r1, cy - r1, cx + r1, cy + r1), s0, sw, true)
                    arcTo(androidx.compose.ui.geometry.Rect(cx - r0, cy - r0, cx + r0, cy + r0), s0 + sw, -sw, false)
                    close()
                }
                drawPath(path, Brush.radialGradient(
                    if (on) listOf(Color(0xFFA2483A), Color(0xFF6A2026)) else if (main) listOf(Color(0xFF8A3A2A), Color(0xFF5A1E22)) else listOf(Color(0xFF5E1A2E), Color(0xFF3A0D1C)),
                    center = Offset(cx, cy), radius = r1))
                drawPath(path, Color(0xFFD2A35B).copy(alpha = if (main || on) 0.9f else 0.35f), style = Stroke(width = if (main || on) 3f else 1.5f))
                // les chaises des musiciens
                var r = r0 + r1 * 0.07f
                val labelRoom = r1 * 0.26f
                while (r < r1 - labelRoom) {
                    val aStart = Math.toRadians(s0.toDouble()); val aEnd = Math.toRadians((s0 + sw).toDouble())
                    val k = maxOf(2, ((aEnd - aStart) * r / (r1 * 0.052f)).toInt())
                    for (j in 1 until k) {
                        val a = aStart + (aEnd - aStart) * j / k
                        drawCircle(if (main || on) Color(0xFFF0C27E) else Color(0xFF9A6A3E).copy(alpha = 0.7f), radius = r1 * 0.0075f,
                            center = Offset(cx + (r * cos(a)).toFloat(), cy + (r * sin(a)).toFloat()))
                    }
                    r += r1 * 0.078f
                }
            }
            // le pupitre du chef
            drawCircle(Brush.radialGradient(listOf(Color(0xFFFFE9C2), Color(0xFFC8954E)), center = Offset(cx, cy - r0 * 0.4f), radius = r0),
                radius = r0 * 0.86f, center = Offset(cx, cy - r0 * 0.15f))
            drawCircle(Color(0xFFFFE7BF), radius = r0 * 0.86f, center = Offset(cx, cy - r0 * 0.15f), style = Stroke(2f))
        }
        // les noms des rangs, et le pupitre
        val labelR = r1 - r1 * 0.14f
        val fs = (r1 / with(density) { 1.sp.toPx() } * 0.052f).coerceIn(15f, 30f)
        for (i in 0 until n) {
            val a = a0 + (i + 0.5) * span
            val x = cx + labelR * cos(a); val y = cy + labelR * sin(a)
            val boxW = with(density) { (r1 * 0.42f).toDp() }
            Column(
                Modifier.offset { IntOffset((x - with(density) { boxW.toPx() } / 2).toInt(), (y - with(density) { (fs * 1.1f).sp.toPx() }).toInt()) }.width(boxW),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(stringResource(order[i].title), color = Po.Text, fontFamily = Cormorant, fontWeight = FontWeight.SemiBold,
                    fontSize = (if (i == 2) fs * 1.05f else fs).sp, lineHeight = (fs * 1.05f).sp, textAlign = TextAlign.Center, maxLines = 2)
                if (r1 > with(density) { 260.dp.toPx() }) Text(stringResource(order[i].sub), color = Po.Muted, fontSize = (fs * 0.46f).coerceAtLeast(11f).sp,
                    textAlign = TextAlign.Center, maxLines = 2, lineHeight = (fs * 0.58f).sp)
            }
        }
        val podW = with(density) { (r0 * 1.5f).toDp() }
        Column(
            Modifier.offset { IntOffset((cx - with(density) { podW.toPx() } / 2).toInt(), (cy - r0 * 0.78f).toInt()) }.width(podW),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.PlayArrow, null, tint = Color(0xFF2A120A), modifier = Modifier.size(20.dp))
                Text(stringResource(if (st.last != null) R.string.resume else R.string.home_choose), color = Color(0xFF2A120A), fontSize = 15.sp, fontWeight = FontWeight.Bold)
            }
            st.last?.let { Text(it.title(st.lang), color = Color(0xFF2A120A), fontFamily = Cormorant, fontStyle = FontStyle.Italic,
                fontSize = (fs * 0.85f).sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center) }
        }
    }
}

// ---------------------------------------------------------------------------------------------- B · l'aurore

/** Aurore vivante : des cartes de verre, chacune avec son illustration. */
@Composable
private fun AuroraHome(app: App, st: HomeState, onLang: (String) -> Unit, onOpen: (Screen) -> Unit, resume: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > 760.dp
        val greet = greeting().replace("\n", " ").replace(",", "")
        if (wide) Column(Modifier.fillMaxSize().padding(horizontal = 46.dp, vertical = 30.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(greet, color = Po.Text, fontFamily = Unbounded, fontWeight = FontWeight.Bold, fontSize = 40.sp, modifier = Modifier.weight(1f))
                UpdateBanner(app, st); Spacer(Modifier.width(12.dp)); StatusChip(st); Spacer(Modifier.width(12.dp)); LanguageToggle(st.lang, onLang)
            }
            Row(Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                AuroraCard(DOORS[0], 0, Modifier.weight(1.25f).fillMaxHeight(), big = true, onClick = { onOpen(Screen.PLAYALONG) }) {
                    ResumeStrip(st, resume)
                }
                Column(Modifier.weight(2f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        AuroraCard(DOORS[1], 1, Modifier.weight(1f).fillMaxHeight(), onClick = { onOpen(Screen.COMPOSER) }) { }
                        AuroraCard(DOORS[2], 2, Modifier.weight(1f).fillMaxHeight(), onClick = { onOpen(Screen.FREEPLAY) }) { }
                    }
                    Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                        AuroraCard(DOORS[3], 3, Modifier.weight(1f).fillMaxHeight(), onClick = { onOpen(Screen.KEYBOARD) }) { }
                        AuroraCard(DOORS[4], 4, Modifier.weight(1f).fillMaxHeight(), onClick = { onOpen(Screen.SETTINGS) }) { }
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) { ExtraLinks(true, onOpen); Spacer(Modifier.weight(1f)); VersionLabel() }
        } else Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(greet, color = Po.Text, fontFamily = Unbounded, fontWeight = FontWeight.Bold, fontSize = 28.sp, modifier = Modifier.weight(1f))
                LanguageToggle(st.lang, onLang)
            }
            StatusChip(st)
            UpdateBanner(app, st, Modifier.fillMaxWidth())
            ResumeStrip(st, resume)
            DOORS.forEachIndexed { i, d -> AuroraCard(d, i, Modifier.fillMaxWidth().height(150.dp), onClick = { onOpen(d.screen) }) { } }
            ExtraLinks(false, onOpen)
            VersionLabel()
        }
    }
}

@Composable
private fun ResumeStrip(st: HomeState, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(24.dp)).background(Color(0xFF140828).copy(alpha = 0.45f)).clickable(onClick = onClick).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(52.dp).shadow(12.dp, CircleShape, ambientColor = Po.Gold, spotColor = Po.Gold).clip(CircleShape).background(Po.accentBrush),
            contentAlignment = Alignment.Center) { Icon(Icons.Rounded.PlayArrow, null, tint = Po.Night, modifier = Modifier.size(28.dp)) }
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(st.last?.let { stringResource(R.string.resume) + " « " + it.title(st.lang) + " »" } ?: stringResource(R.string.home_choose),
                color = Po.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            st.last?.let { Text(if (st.lang == "ru") it.styleRu else it.styleFr, color = Po.Muted, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) }
        }
    }
}

@Composable
private fun AuroraCard(d: Door, kind: Int, modifier: Modifier, big: Boolean = false, onClick: (() -> Unit)? = null, bottom: @Composable () -> Unit) {
    Box(modifier.glass(RoundedCornerShape(32.dp)).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)) {
        Canvas(Modifier.fillMaxSize()) { drawIllustration(kind, big) }
        Column(Modifier.fillMaxSize().padding(if (big) 32.dp else 24.dp)) {
            Text(stringResource(d.title), color = Po.Text, fontFamily = Unbounded, fontWeight = FontWeight.Medium,
                fontSize = if (big) 34.sp else 22.sp, lineHeight = if (big) 38.sp else 26.sp)
            Spacer(Modifier.height(6.dp))
            Text(stringResource(d.sub), color = Po.Text.copy(alpha = 0.82f), fontSize = 15.sp, lineHeight = 20.sp, modifier = Modifier.widthIn(max = 280.dp))
            Spacer(Modifier.weight(1f))
            bottom()
        }
    }
}

/** Les illustrations des cartes : des formes en dégradé, dessinées à la main. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawIllustration(kind: Int, big: Boolean) {
    val w = size.width; val h = size.height
    val a = Po.ambiance
    val warm = listOf(Color(0xFFFFC27A), Color(0xFFE2477F))
    val cool = listOf(Color(0xFF8CF0E0), Color(0xFF3C7BE6))
    val violet = listOf(Color(0xFFC9A4FF), Color(0xFF6A3BD6))
    when (kind) {
        0 -> { // l'orchestre : une harpe de cordes, un pavillon, une timbale
            val bx = w * 0.62f; val by = h * 0.62f; val s = minOf(w, h) * 0.34f
            drawCircle(Brush.linearGradient(cool, Offset(bx, by - s), Offset(bx + s, by)), radius = s * 0.55f, center = Offset(bx + s * 0.45f, by - s * 0.2f))
            drawCircle(Color(0xFF1B1450).copy(alpha = 0.45f), radius = s * 0.32f, center = Offset(bx + s * 0.45f, by - s * 0.2f))
            val harp = Path().apply { moveTo(bx - s * 0.9f, by + s * 0.1f); cubicTo(bx - s * 0.7f, by - s * 1.6f, bx + s * 0.2f, by - s * 1.5f, bx + s * 0.1f, by - s * 0.9f)
                lineTo(bx - s * 0.75f, by + s * 0.1f); close() }
            drawPath(harp, Brush.linearGradient(warm, Offset(bx - s, by - s * 1.5f), Offset(bx, by)))
            for (i in 1..6) { val x = bx - s * 0.85f + i * s * 0.13f
                drawLine(Color.White.copy(alpha = 0.55f), Offset(x, by + s * 0.05f), Offset(x, by - s * (0.35f + i * 0.14f)), strokeWidth = 2f) }
            drawOval(Brush.verticalGradient(violet), Offset(bx - s * 1.5f, by + s * 0.25f), Size(s * 1.2f, s * 0.36f))
            drawRect(Color(0xFF5A2EC0).copy(alpha = 0.8f), Offset(bx - s * 1.5f, by + s * 0.43f), Size(s * 1.2f, s * 0.3f))
        }
        1 -> { // composer : une plume et des étincelles
            val p = Path().apply { moveTo(w * 0.98f, h * 0.28f); cubicTo(w * 0.78f, h * 0.36f, w * 0.64f, h * 0.62f, w * 0.56f, h * 0.98f)
                lineTo(w * 0.62f, h * 1.0f); cubicTo(w * 0.7f, h * 0.68f, w * 0.82f, h * 0.46f, w * 0.99f, h * 0.36f); close() }
            drawPath(p, Brush.linearGradient(listOf(Color(0xFFFFE6A8), Color(0xFFF07FA8)), Offset(w, h * 0.3f), Offset(w * 0.5f, h)))
            for ((x, y, r) in listOf(Triple(0.6f, 0.55f, 14f), Triple(0.78f, 0.78f, 9f), Triple(0.88f, 0.6f, 5f))) star(Offset(w * x, h * y), r * density)
        }
        2 -> { // jeu libre : des vagues d'accords
            for ((i, al) in listOf(10f to 1f, 6f to 0.7f, 3f to 0.5f).withIndex()) {
                val y0 = h * (0.88f - i * 0.12f)
                val path = Path().apply { moveTo(w * 0.42f, y0); cubicTo(w * 0.56f, y0 - h * 0.28f, w * 0.7f, y0 - h * 0.28f, w * 0.8f, y0)
                    cubicTo(w * 0.88f, y0 + h * 0.2f, w * 0.96f, y0 + h * 0.1f, w * 1.04f, y0 - h * 0.12f) }
                drawPath(path, Brush.horizontalGradient(listOf(Color(0xFF8CF0E0), Color(0xFFC9A4FF))), alpha = al.second,
                    style = Stroke(width = al.first * density, cap = androidx.compose.ui.graphics.StrokeCap.Round))
            }
        }
        3 -> { // clavier : quelques touches en perspective, une dorée
            val kw = w * 0.085f; val top = h * 0.6f
            for (i in 0 until 5) {
                val x = w * 0.5f + i * kw * 1.08f
                drawRoundRect(if (i == 2) a.accentLight else Color.White.copy(alpha = 0.92f), Offset(x, top), Size(kw, h - top + 20f), CornerRadius(10f, 10f))
            }
            for (i in listOf(0, 1, 3)) drawRoundRect(Color(0xFF2A1046), Offset(w * 0.5f + (i + 1) * kw * 1.08f - kw * 0.34f, top), Size(kw * 0.6f, (h - top) * 0.55f), CornerRadius(8f, 8f))
        }
        else -> { // réglages : un bouton de réglage
            val c = Offset(w * 0.8f, h * 0.78f); val r = minOf(w, h) * 0.3f
            drawCircle(Brush.linearGradient(listOf(Color(0xFFFFC27A), a.glow1), Offset(c.x - r, c.y - r), Offset(c.x + r, c.y + r)), radius = r, center = c)
            drawCircle(Color(0xFF2A1046).copy(alpha = 0.5f), radius = r * 0.38f, center = c)
            drawLine(Color.White, Offset(c.x + r * 0.2f, c.y - r * 0.45f), Offset(c.x + r * 0.55f, c.y - r * 0.95f), strokeWidth = 7f * density,
                cap = androidx.compose.ui.graphics.StrokeCap.Round)
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.star(c: Offset, r: Float) {
    val p = Path().apply {
        moveTo(c.x, c.y - r); quadraticTo(c.x, c.y, c.x + r, c.y); quadraticTo(c.x, c.y, c.x, c.y + r); quadraticTo(c.x, c.y, c.x - r, c.y); quadraticTo(c.x, c.y, c.x, c.y - r); close()
    }
    drawPath(p, Color.White.copy(alpha = 0.9f))
}
