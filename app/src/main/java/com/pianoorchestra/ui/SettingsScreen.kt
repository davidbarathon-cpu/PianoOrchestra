package com.pianoorchestra.ui

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.background
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Icon
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import android.media.AudioDeviceInfo
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pianoorchestra.App
import com.pianoorchestra.R
import com.pianoorchestra.update.Updater
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.PasswordVisualTransformation

@Composable
fun SettingsScreen(app: App, onBack: () -> Unit) {
    var volume by remember { mutableFloatStateOf(app.prefs.masterVolume) }
    var outType by remember { mutableIntStateOf(app.prefs.outputType) }
    val outputs = remember { app.audio.outputs() }
    val update by app.updater.state.collectAsState()

    Column(Modifier.fillMaxSize()) {
        TopBar(stringResource(R.string.menu_settings), onBack)
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .widthIn(max = 900.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Panel(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    SectionTitle(stringResource(R.string.settings_decor))
                    Text(stringResource(R.string.settings_decor_sub), color = Po.Muted, fontSize = 15.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        for (d in Decor.entries) {
                            DecorTile(d, Po.decor == d, Modifier.weight(1f)) { Po.decor = d; app.prefs.decor = d.key }
                        }
                    }
                }
            }
            // les couleurs de l'aurore (seulement pour ce décor)
            if (Po.decor == Decor.AURORE) Panel(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    SectionTitle(stringResource(R.string.settings_ambiance))
                    Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        for (a in Ambiance.entries) {
                            AmbianceTile(a, Po.ambiance == a, Modifier.weight(1f)) {
                                Po.ambiance = a; app.prefs.ambiance = a.key
                            }
                        }
                    }
                }
            }
            Panel(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionTitle(stringResource(R.string.settings_sound))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.master_volume), color = Po.Text, fontSize = 20.sp, modifier = Modifier.weight(1f))
                        Text("${(volume * 100).toInt()} %", color = Po.Gold, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    }
                    Slider(
                        value = volume, valueRange = 0.1f..1.4f,
                        onValueChange = { volume = it; app.setMasterVolume(it) },
                        colors = SliderDefaults.colors(thumbColor = Po.Gold, activeTrackColor = Po.Gold, inactiveTrackColor = Po.Stroke)
                    )
                }
            }
            Panel(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    SectionTitle(stringResource(R.string.audio_output))
                    OutputRow(stringResource(R.string.audio_output_auto), outType == -1) {
                        outType = -1; app.prefs.outputType = -1; app.applyOutput()
                    }
                    for (d in outputs) {
                        OutputRow(outputName(d), outType == d.type) {
                            outType = d.type; app.prefs.outputType = d.type; app.applyOutput()
                        }
                    }
                    Text(stringResource(R.string.audio_output_hint), color = Po.Muted, fontSize = 15.sp, modifier = Modifier.padding(top = 8.dp))
                }
            }
            BluetoothPanel(app)
            ExternalSoundPanel(app)
            SyncPanel(app)
            WelcomePanel(app)
            AiPanel(app)
            Panel(Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SectionTitle(stringResource(R.string.updates_title))
                    Text(stringResource(R.string.version_label, app.updater.currentVersion), color = Po.Text, fontSize = 18.sp)
                    val u = update
                    val status = when (u) {
                        is Updater.State.Checking -> stringResource(R.string.update_checking)
                        is Updater.State.UpToDate -> stringResource(R.string.update_none)
                        is Updater.State.Offline -> stringResource(R.string.update_error)
                        is Updater.State.Available -> stringResource(R.string.update_available, u.version)
                        is Updater.State.Downloading -> stringResource(R.string.update_downloading, u.percent)
                        is Updater.State.NeedsPermission -> stringResource(R.string.update_allow)
                        else -> ""
                    }
                    if (status.isNotEmpty()) Text(status, color = Po.Muted, fontSize = 16.sp)
                    Row {
                        Button(onClick = { app.updater.check() },
                            colors = ButtonDefaults.buttonColors(containerColor = Po.CardHigh, contentColor = Po.Text)) {
                            Text(stringResource(R.string.update_check), fontSize = 17.sp)
                        }
                        if (u is Updater.State.Available || u is Updater.State.NeedsPermission) {
                            Spacer(Modifier.width(12.dp))
                            Button(onClick = {
                                val a = u as? Updater.State.Available
                                if (a != null) app.updater.install(a) else app.updater.check()
                            }, colors = ButtonDefaults.buttonColors(containerColor = Po.Gold, contentColor = Po.Night)) {
                                Text(stringResource(R.string.update_install), fontSize = 17.sp)
                            }
                        }
                    }
                }
            }
            Text(stringResource(R.string.credits), color = Po.Muted, fontSize = 14.sp, modifier = Modifier.padding(bottom = 24.dp))
        }
    }
}

/** L'IA gratuite en ligne (Mistral ou Groq) : interrupteur, clé (jamais affichée en entier), meilleur ou rapide. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AiPanel(app: App) {
    var enabled by remember { mutableStateOf(app.prefs.aiEnabled) }
    var key by remember { mutableStateOf(app.prefs.aiKey) }
    var fast by remember { mutableStateOf(app.prefs.aiFast) }
    var typing by remember { mutableStateOf("") }
    Panel(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SectionTitle(stringResource(R.string.settings_ai))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_ai_on), color = Po.Text, fontSize = 19.sp)
                    Text(stringResource(R.string.settings_ai_on_sub), color = Po.Muted, fontSize = 15.sp)
                }
                Switch(enabled, { enabled = it; app.prefs.aiEnabled = it },
                    colors = SwitchDefaults.colors(checkedThumbColor = Po.Night, checkedTrackColor = Po.Gold, uncheckedTrackColor = Po.CardHigh))
            }
            if (key.isNotBlank()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Key, null, tint = Po.Teal, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(10.dp))
                    Text(stringResource(R.string.settings_ai_key_set) + " (" + com.pianoorchestra.compose.OnlineComposer.providerFor(key).label + ")  ····" + key.takeLast(4), color = Po.Text, fontSize = 17.sp,
                        modifier = Modifier.weight(1f))
                    GlassPill(stringResource(R.string.settings_ai_clear)) { key = ""; app.prefs.aiKey = "" }
                }
            } else {
                Text(stringResource(R.string.settings_ai_key), color = Po.Text, fontSize = 17.sp)
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(Color.Black.copy(alpha = 0.22f))
                        .border(1.dp, Po.Stroke, RoundedCornerShape(50)).padding(start = 20.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.weight(1f)) {
                        if (typing.isEmpty()) Text("Mistral / gsk_… (Groq)", color = Po.Muted, fontSize = 16.sp)
                        BasicTextField(typing, { typing = it.trim() }, singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            textStyle = TextStyle(color = Po.Text, fontSize = 17.sp), cursorBrush = SolidColor(Po.Gold),
                            modifier = Modifier.fillMaxWidth())
                    }
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).background(Po.accentBrush)
                            .clickable(enabled = typing.length > 10) { app.prefs.aiKey = typing; key = typing; typing = "" },
                        contentAlignment = Alignment.Center
                    ) { Icon(Icons.Rounded.Check, null, tint = Po.Night) }
                }
                Text(stringResource(R.string.settings_ai_key_hint), color = Po.Muted, fontSize = 15.sp)
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(stringResource(R.string.settings_ai_model_best), !fast) { fast = false; app.prefs.aiFast = false }
                Chip(stringResource(R.string.settings_ai_model_fast), fast) { fast = true; app.prefs.aiFast = true }
            }
        }
    }
}

/** Un aperçu de l'ambiance : son dégradé, ses lumières et une petite carte de verre. */
/** Un aperçu de chaque décor, dessiné en miniature. */
@Composable
internal fun DecorTile(d: Decor, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    val accent = when (d) { Decor.LAQUE -> Color(0xFFD9B77E); Decor.PLATEAU -> Color(0xFFD9AA60); Decor.AURORE -> Po.ambiance.accent }
    Column(
        modifier.clip(shape).border(if (selected) 2.dp else 1.dp, if (selected) accent else Po.Stroke, shape).clickable(onClick = onClick)
    ) {
        androidx.compose.foundation.Canvas(Modifier.fillMaxWidth().height(120.dp)) {
            val w = size.width; val h = size.height
            when (d) {
                Decor.LAQUE -> {
                    drawRect(Brush.verticalGradient(listOf(Color(0xFF151A2A), Color(0xFF0A0C15))))
                    drawRect(Brush.linearGradient(0f to Color.Transparent, 0.45f to Color.White.copy(alpha = 0.06f), 0.55f to Color.Transparent, start = Offset.Zero, end = Offset(w, h)))
                    // un petit clavier en bas
                    val top = h * 0.55f
                    val n = 7
                    val kw = w / n
                    for (i in 0 until n) drawRoundRect(Color(0xFFF4ECDD), Offset(i * kw + 1.5f, top), androidx.compose.ui.geometry.Size(kw - 3f, h - top),
                        androidx.compose.ui.geometry.CornerRadius(5f, 5f))
                    for (i in listOf(0, 1, 3, 4, 5)) drawRoundRect(Color(0xFF05060B), Offset((i + 1) * kw - kw * 0.28f, top), androidx.compose.ui.geometry.Size(kw * 0.56f, (h - top) * 0.6f),
                        androidx.compose.ui.geometry.CornerRadius(4f, 4f))
                    drawLine(Color(0xFFD9B77E), Offset(0f, top - 3f), Offset(w, top - 3f), strokeWidth = 2f)
                }
                Decor.PLATEAU -> {
                    drawRect(Brush.radialGradient(listOf(Color(0xFF4A1226), Color(0xFF16060C)), center = Offset(w / 2, 0f), radius = w))
                    val c = Offset(w / 2, h * 1.05f)
                    for (k in 0 until 5) {
                        val start = 180f + k * 36f + 1.5f
                        drawArc(if (k == 2) Color(0xFF8A3A2A) else Color(0xFF5E1A2E), start, 33f, true,
                            Offset(c.x - h * 0.95f, c.y - h * 0.95f), androidx.compose.ui.geometry.Size(h * 1.9f, h * 1.9f))
                    }
                    drawCircle(Color(0xFFE8C48A), radius = h * 0.26f, center = c)
                }
                Decor.AURORE -> {
                    val a = Po.ambiance
                    drawRect(Brush.linearGradient(a.bg))
                    drawCircle(Brush.radialGradient(listOf(a.glow1.copy(alpha = 0.7f), Color.Transparent), center = Offset(w * 0.15f, h * 0.1f), radius = w * 0.5f), radius = w * 0.5f, center = Offset(w * 0.15f, h * 0.1f))
                    drawCircle(Brush.radialGradient(listOf(a.glow2.copy(alpha = 0.6f), Color.Transparent), center = Offset(w * 0.9f, h), radius = w * 0.5f), radius = w * 0.5f, center = Offset(w * 0.9f, h))
                    for ((x, y) in listOf(0.08f to 0.2f, 0.55f to 0.2f)) drawRoundRect(Color.White.copy(alpha = 0.16f), Offset(w * x, h * y), androidx.compose.ui.geometry.Size(w * 0.37f, h * 0.6f),
                        androidx.compose.ui.geometry.CornerRadius(16f, 16f))
                }
            }
        }
        Row(Modifier.fillMaxWidth().background(Color.White.copy(alpha = 0.05f)).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(when (d) { Decor.LAQUE -> R.string.decor_laque; Decor.PLATEAU -> R.string.decor_plateau; Decor.AURORE -> R.string.decor_aurore }),
                color = Po.Text, fontSize = 18.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.weight(1f))
            if (selected) Icon(Icons.Rounded.Check, null, tint = accent)
        }
    }
}

@Composable
private fun AmbianceTile(a: Ambiance, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        modifier
            .clip(shape)
            .border(if (selected) 2.dp else 1.dp, if (selected) a.accent else Po.Stroke, shape)
            .clickable(onClick = onClick)
    ) {
        Box(
            Modifier.fillMaxWidth().height(110.dp)
                .background(Brush.linearGradient(a.bg))
                .background(Brush.radialGradient(listOf(a.glow1.copy(alpha = 0.55f), Color.Transparent), center = Offset(40f, 20f), radius = 260f))
                .background(Brush.radialGradient(listOf(a.glow2.copy(alpha = 0.45f), Color.Transparent), center = Offset(600f, 300f), radius = 300f)),
            contentAlignment = Alignment.Center
        ) {
            Box(Modifier.size(width = 120.dp, height = 56.dp).glass(RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                Box(Modifier.size(26.dp).clip(CircleShape).background(Brush.linearGradient(listOf(a.accentLight, a.accentDeep))))
            }
        }
        Row(Modifier.fillMaxWidth().background(Color.White.copy(alpha = 0.05f)).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(when (a) {
                Ambiance.NUIT -> R.string.ambiance_nuit
                Ambiance.AURORE -> R.string.ambiance_aurore
                Ambiance.OCEAN -> R.string.ambiance_ocean
            }), color = Po.Text, fontSize = 18.sp, fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal, modifier = Modifier.weight(1f))
            if (selected) Icon(Icons.Rounded.Check, null, tint = a.accent)
        }
    }
}

@Composable
private fun OutputRow(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected, onClick, colors = RadioButtonDefaults.colors(selectedColor = Po.Gold))
        Spacer(Modifier.width(8.dp))
        Text(label, color = Po.Text, fontSize = 19.sp)
    }
}

@Composable
private fun outputName(d: AudioDeviceInfo): String = stringResource(
    when (d.type) {
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> R.string.out_speaker
        AudioDeviceInfo.TYPE_WIRED_HEADSET, AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_LINE_ANALOG -> R.string.out_wired
        AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET -> R.string.out_usb
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP, AudioDeviceInfo.TYPE_BLE_HEADSET, AudioDeviceInfo.TYPE_BLE_SPEAKER -> R.string.out_bluetooth
        else -> R.string.out_other
    }
)

/**
 * La synchronisation avec le piano : la latence du son est mesurée toute seule ; le décalage du piano
 * (câble, oreille) se mesure en jouant un do sur huit clics. Le bilan s'en sert pour juger le rythme.
 */
@Composable
private fun SyncPanel(app: App) {
    var offset by remember { mutableIntStateOf(app.prefs.inputOffsetMs) }
    var running by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<String?>(null) }
    val okText = stringResource(R.string.sync_done)
    val failText = stringResource(R.string.sync_failed)
    val latency = (app.audio.outputLatency * 1000).toInt()
    androidx.compose.runtime.DisposableEffect(Unit) {
        onDispose { if (running) { app.player.onCalibrationTake = null; app.player.stop() } }
    }
    Panel(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle(stringResource(R.string.sync_title))
            Text(stringResource(R.string.sync_sub), color = Po.Muted, fontSize = 15.sp)
            Text(stringResource(R.string.sync_values, latency, offset), color = Po.Text, fontSize = 17.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Chip(stringResource(if (running) R.string.sync_running else R.string.calib_start), selected = true) {
                    if (running) return@Chip
                    running = true
                    result = null
                    val song = com.pianoorchestra.player.Song.parse(com.pianoorchestra.learn.Calibration.midi(), "Calibrage")
                    app.band.stop()
                    app.player.stop()
                    app.player.load(song)
                    app.player.setUserPart(song.parts.first { it.name == "Piano" }.index)
                    app.player.setWaitMode(false)
                    app.player.setTempo(1.0)
                    app.player.setLoop(-1.0, -1.0)
                    app.player.onCalibrationTake = { exp, played ->
                        app.player.onCalibrationTake = null
                        val o = com.pianoorchestra.learn.Calibration.offset(exp, played)
                        if (o != null) {
                            val ms = (o * 1000).toInt().coerceIn(-200, 400)
                            app.prefs.inputOffsetMs = ms
                            app.player.inputOffset = ms / 1000.0
                            offset = ms
                            result = okText.format(ms)
                        } else result = failText
                        running = false
                    }
                    app.player.seek(0.0)
                    app.player.play()
                }
                if (offset != 0) Chip(stringResource(R.string.sync_reset), selected = false) {
                    offset = 0; app.prefs.inputOffsetMs = 0; app.player.inputOffset = 0.0; result = null
                }
            }
            result?.let { Text(it, color = Po.Gold, fontSize = 16.sp) }
        }
    }
}

/** Le message d'accueil (réécrit sur cet appareil si on veut) et « Revoir l'accueil ». */
@Composable
@OptIn(ExperimentalLayoutApi::class)
private fun WelcomePanel(app: App) {
    var fr by remember { mutableStateOf(app.prefs.welcomeFr) }
    var ru by remember { mutableStateOf(app.prefs.welcomeRu) }
    var shown by remember { mutableStateOf(false) }
    val defFr = stringResource(R.string.welcome_message_fr_default)
    val defRu = stringResource(R.string.welcome_message_ru_default)
    Panel(Modifier.fillMaxWidth()) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionTitle(stringResource(R.string.welcome_settings_title))
            Text(stringResource(R.string.welcome_settings_sub), color = Po.Muted, fontSize = 15.sp)
            androidx.compose.material3.OutlinedTextField(fr.ifBlank { defFr }, { fr = it; app.prefs.welcomeFr = if (it == defFr) "" else it },
                label = { Text("Français") }, modifier = Modifier.fillMaxWidth(), minLines = 3,
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(focusedTextColor = Po.Text, unfocusedTextColor = Po.Text,
                    focusedBorderColor = Po.Gold, unfocusedBorderColor = Po.Stroke, focusedLabelColor = Po.Gold, unfocusedLabelColor = Po.Muted))
            androidx.compose.material3.OutlinedTextField(ru.ifBlank { defRu }, { ru = it; app.prefs.welcomeRu = if (it == defRu) "" else it },
                label = { Text("Русский") }, modifier = Modifier.fillMaxWidth(), minLines = 3,
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(focusedTextColor = Po.Text, unfocusedTextColor = Po.Text,
                    focusedBorderColor = Po.Gold, unfocusedBorderColor = Po.Stroke, focusedLabelColor = Po.Gold, unfocusedLabelColor = Po.Muted))
            // l'air joué sous le message
            var tune by remember { mutableStateOf(app.prefs.welcomeTune) }
            Text(stringResource(R.string.welcome_tune_title), color = Po.Text, fontSize = 17.sp)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(stringResource(R.string.welcome_tune_none), selected = tune.isBlank()) { tune = ""; app.prefs.welcomeTune = ""; app.player.stop() }
                for (id in app.welcomeTunes) {
                    val l = com.pianoorchestra.learn.Lessons.byId(id) ?: continue
                    Chip(l.title(app.prefs.lang).substringBefore(" — "), selected = tune == id) { tune = id; app.prefs.welcomeTune = id; app.playTune(id) }
                }
                if (tune.isNotBlank()) Chip(stringResource(R.string.welcome_tune_stop), selected = false) { app.player.stop() }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(stringResource(R.string.welcome_settings_replay), selected = false) {
                    app.prefs.welcomed = false; app.prefs.welcomeStep = 0; shown = true
                }
            }
            if (shown) Text(stringResource(R.string.welcome_settings_replay_done), color = Po.Gold, fontSize = 15.sp)
        }
    }
}

/** L'orchestre joué par l'instrument branché : ses sons et ses haut-parleurs, par le câble USB (MIDI). */
@Composable
fun ExternalSoundPanel(app: App, modifier: Modifier = Modifier.fillMaxWidth()) {
    val canSend by app.midi.canSend.collectAsState()
    val device by app.midi.deviceName.collectAsState()
    var on by remember { mutableStateOf(app.prefs.externalSound) }
    Panel(modifier) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            SectionTitle(stringResource(R.string.external_title))
            SwitchRow(stringResource(R.string.external_switch),
                if (device == null) stringResource(R.string.external_no_device)
                else if (!canSend) stringResource(R.string.external_cannot, device!!)
                else stringResource(R.string.external_device, device!!), on) {
                on = it; app.prefs.externalSound = it; app.applyExternal()
            }
            Text(stringResource(R.string.external_hint), color = Po.Muted, fontSize = 14.sp, lineHeight = 19.sp)
        }
    }
}
