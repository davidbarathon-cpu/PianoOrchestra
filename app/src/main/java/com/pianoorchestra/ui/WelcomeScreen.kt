package com.pianoorchestra.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pianoorchestra.App
import com.pianoorchestra.R

/**
 * Le premier lancement (une seule fois, puis « Revoir l'accueil » dans les réglages) :
 * la langue et le message de David, brancher le piano, choisir le décor, et par où commencer.
 */
@Composable
fun WelcomeScreen(app: App, lang: String, onLang: (String) -> Unit, onDecor: (Decor) -> Unit, onDone: (Screen) -> Unit) {
    var step by rememberSaveable { mutableIntStateOf(app.prefs.welcomeStep) }
    fun go(s: Int) { step = s; app.prefs.welcomeStep = s }
    fun finish(to: Screen) { app.prefs.welcomed = true; app.prefs.welcomeStep = 0; onDone(to) }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val wide = maxWidth > 700.dp
        Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = if (wide) 80.dp else 24.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // les étapes : quatre petits points
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for (i in 0..3) Box(Modifier.size(if (i == step) 24.dp else 8.dp, 8.dp).clip(CircleShape)
                    .background(if (i <= step) Po.Gold else Po.Stroke))
            }
            Spacer(Modifier.height(if (wide) 40.dp else 24.dp))
            AnimatedContent(step, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "accueil") { s ->
                Column(Modifier.widthIn(max = 760.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    when (s) {
                        0 -> MessagePage(app, lang, wide, onLang) { go(1) }
                        1 -> PianoPage(app, wide, onNext = { go(2) }, onBack = { go(0) })
                        2 -> DecorPage(onDecor, onNext = { go(3) }, onBack = { go(1) })
                        else -> StartPage(onBack = { go(2) }, onStart = { finish(it) })
                    }
                }
            }
        }
    }
}

@Composable
private fun MessagePage(app: App, lang: String, wide: Boolean, onLang: (String) -> Unit, onNext: () -> Unit) {
    // la langue d'abord : le message s'affiche dans la sienne
    Row(Modifier.clip(RoundedCornerShape(50)).border(1.dp, Po.Stroke, RoundedCornerShape(50)).padding(4.dp)) {
        for ((code, label) in listOf("fr" to "Français", "ru" to "Русский")) {
            Text(label, color = if (lang == code) Po.Night else Po.Text, fontSize = 18.sp, fontWeight = FontWeight.Medium,
                modifier = Modifier.clip(RoundedCornerShape(50)).then(if (lang == code) Modifier.background(Po.accentBrush) else Modifier)
                    .clickable { if (lang != code) onLang(code) }.padding(horizontal = 22.dp, vertical = 10.dp))
        }
    }
    Spacer(Modifier.height(36.dp))
    Text(stringResource(R.string.welcome_for), color = Po.Gold, fontSize = if (wide) 58.sp else 42.sp,
        fontFamily = Cormorant, fontStyle = FontStyle.Italic, textAlign = TextAlign.Center)
    Spacer(Modifier.height(24.dp))
    val custom = if (lang == "ru") app.prefs.welcomeRu else app.prefs.welcomeFr
    val def = stringResource(if (lang == "ru") R.string.welcome_message_ru_default else R.string.welcome_message_fr_default)
    Text(custom.ifBlank { def }, color = Po.Text, fontSize = if (wide) 24.sp else 19.sp,
        lineHeight = if (wide) 36.sp else 29.sp, fontFamily = Cormorant, textAlign = TextAlign.Center)
    Spacer(Modifier.height(20.dp))
    Text(stringResource(R.string.welcome_signature), color = Po.Gold, fontSize = if (wide) 26.sp else 22.sp,
        fontFamily = Cormorant, fontStyle = FontStyle.Italic)
    // l'air d'accueil : il commence tout seul, doucement ; on peut l'arrêter
    val tune = app.prefs.welcomeTune
    if (tune.isNotBlank() && com.pianoorchestra.learn.Lessons.byId(tune) != null) {
        val ps by app.player.state.collectAsState()
        androidx.compose.runtime.LaunchedEffect(tune) { app.playTune(tune) }
        androidx.compose.runtime.DisposableEffect(Unit) { onDispose { app.player.stop() } }
        Spacer(Modifier.height(24.dp))
        val title = com.pianoorchestra.learn.Lessons.byId(tune)!!.title(lang).substringBefore(" — ")
        Chip("♪  " + stringResource(if (ps.playing) R.string.welcome_music_stop else R.string.welcome_music_play, title), selected = ps.playing) {
            if (ps.playing) app.player.stop() else app.playTune(tune)
        }
    }
    Spacer(Modifier.height(40.dp))
    NextButton(stringResource(R.string.welcome_discover), onNext)
}

@Composable
private fun PianoPage(app: App, wide: Boolean, onNext: () -> Unit, onBack: () -> Unit) {
    val device by app.midi.deviceName.collectAsState()
    PageIcon(Icons.Rounded.Usb)
    PageTitle(stringResource(R.string.welcome_piano_title), wide)
    PageText(stringResource(R.string.welcome_piano_text))
    Spacer(Modifier.height(20.dp))
    Row(
        Modifier.clip(RoundedCornerShape(50)).border(1.dp, if (device != null) Po.Teal else Po.Stroke, RoundedCornerShape(50))
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(Modifier.size(10.dp).clip(CircleShape).background(if (device != null) Po.Teal else Po.Muted.copy(alpha = 0.5f)))
        Spacer(Modifier.width(10.dp))
        Text(device?.let { stringResource(R.string.piano_connected, it) } ?: stringResource(R.string.welcome_piano_waiting),
            color = Po.Text, fontSize = 17.sp)
    }
    Spacer(Modifier.height(16.dp))
    // ou sans câble : le Bluetooth du piano
    BluetoothPanel(app, Modifier.fillMaxWidth().glass(RoundedCornerShape(22.dp)).padding(18.dp), framed = false)
    Spacer(Modifier.height(12.dp))
    PageText(stringResource(R.string.welcome_piano_sound))
    Spacer(Modifier.height(32.dp))
    Nav(onBack, onNext)
}

@Composable
private fun DecorPage(onDecor: (Decor) -> Unit, onNext: () -> Unit, onBack: () -> Unit) {
    var chosen by rememberSaveable { mutableStateOf(Po.decor.key) }
    PageIcon(Icons.Rounded.AutoAwesome)
    PageTitle(stringResource(R.string.welcome_decor_title), true)
    PageText(stringResource(R.string.welcome_decor_text))
    Spacer(Modifier.height(24.dp))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        for (d in Decor.entries) DecorTile(d, chosen == d.key, Modifier.weight(1f)) { chosen = d.key; onDecor(d) }
    }
    Spacer(Modifier.height(32.dp))
    Nav(onBack, onNext)
}

@Composable
private fun StartPage(onBack: () -> Unit, onStart: (Screen) -> Unit) {
    PageIcon(Icons.Rounded.MusicNote)
    PageTitle(stringResource(R.string.welcome_start_title), true)
    PageText(stringResource(R.string.welcome_start_text))
    Spacer(Modifier.height(24.dp))
    for ((screen, icon, title, sub) in listOf(
        Quad(Screen.PLAYALONG, Icons.Rounded.LibraryMusic, R.string.welcome_start_play, R.string.welcome_start_play_sub),
        Quad(Screen.LESSONS, Icons.Rounded.School, R.string.welcome_start_lessons, R.string.welcome_start_lessons_sub),
        Quad(Screen.FREEPLAY, Icons.Rounded.Piano, R.string.welcome_start_free, R.string.welcome_start_free_sub),
    )) {
        Row(
            Modifier.fillMaxWidth().padding(vertical = 6.dp).glass(RoundedCornerShape(22.dp)).clickable { onStart(screen) }.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.size(52.dp).clip(CircleShape).background(Po.accentBrush), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = Po.Night, modifier = Modifier.size(28.dp))
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f)) {
                Text(stringResource(title), color = Po.Text, fontSize = 21.sp, fontFamily = Po.Display)
                Text(stringResource(sub), color = Po.Muted, fontSize = 15.sp)
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Chip(stringResource(R.string.welcome_back), selected = false, onClick = onBack)
        Chip(stringResource(R.string.welcome_later), selected = false) { onStart(Screen.HOME) }
    }
}

private data class Quad(val screen: Screen, val icon: ImageVector, val title: Int, val sub: Int)

@Composable
private fun PageIcon(icon: ImageVector) {
    Box(Modifier.size(84.dp).clip(CircleShape).background(Po.accentBrush), contentAlignment = Alignment.Center) {
        Icon(icon, null, tint = Po.Night, modifier = Modifier.size(44.dp))
    }
    Spacer(Modifier.height(20.dp))
}

@Composable
private fun PageTitle(text: String, wide: Boolean) {
    Text(text, color = Po.Text, fontSize = if (wide) 40.sp else 32.sp, fontFamily = Po.Display, textAlign = TextAlign.Center)
    Spacer(Modifier.height(12.dp))
}

@Composable
private fun PageText(text: String) {
    Text(text, color = Po.Muted, fontSize = 18.sp, lineHeight = 26.sp, textAlign = TextAlign.Center)
}

@Composable
private fun NextButton(text: String, onClick: () -> Unit) {
    Text(text, color = Po.Night, fontSize = 20.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.clip(RoundedCornerShape(50)).background(Po.accentBrush).clickable(onClick = onClick)
            .padding(horizontal = 36.dp, vertical = 16.dp))
}

@Composable
private fun Nav(onBack: () -> Unit, onNext: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        Chip(stringResource(R.string.welcome_back), selected = false, onClick = onBack)
        NextButton(stringResource(R.string.welcome_next), onNext)
    }
}
