package com.pianoorchestra.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Piano
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pianoorchestra.App
import com.pianoorchestra.R

/**
 * Le piano sans câble : le Kawai ES-520 parle le « Bluetooth MIDI ». On le cherche une fois, on le touche,
 * et l'appli s'y reconnecte toute seule ensuite dès qu'il est allumé. Le câble, s'il est branché, passe d'abord.
 */
@Composable
fun BluetoothPanel(app: App, modifier: Modifier = Modifier.fillMaxWidth(), framed: Boolean = true) {
    val scanner = app.bleScanner
    val found by scanner.found.collectAsState()
    val scanning by scanner.scanning.collectAsState()
    val device by app.midi.deviceName.collectAsState()
    val bt by app.midi.bluetooth.collectAsState()
    var saved by remember { mutableStateOf(app.prefs.bluetoothPiano) }
    var problem by remember { mutableStateOf<Int?>(null) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res.values.all { it }) {
            if (!scanner.enabled) problem = R.string.bt_off else { problem = null; scanner.scan() }
        } else problem = R.string.bt_denied
    }
    val content: @Composable () -> Unit = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (framed) SectionTitle(stringResource(R.string.bt_title))
            Text(stringResource(R.string.bt_sub), color = Po.Muted, fontSize = 15.sp, lineHeight = 21.sp)
            when {
                bt && device != null -> Text(stringResource(R.string.bt_connected, device!!), color = Po.Teal, fontSize = 17.sp)
                device != null -> Text(stringResource(R.string.bt_cable, device!!), color = Po.Text, fontSize = 17.sp)
                saved.isNotBlank() -> Text(stringResource(R.string.bt_waiting), color = Po.Muted, fontSize = 16.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Chip(stringResource(if (scanning) R.string.bt_searching else R.string.bt_search), selected = true) {
                    if (!scanner.available) { problem = R.string.bt_none; return@Chip }
                    if (app.bluetoothAllowed()) {
                        if (!scanner.enabled) problem = R.string.bt_off else { problem = null; scanner.scan() }
                    } else ask.launch(com.pianoorchestra.midi.BleMidiScanner.permissions())
                }
                if (saved.isNotBlank()) Chip(stringResource(R.string.bt_forget), selected = false) {
                    app.forgetBluetoothPiano(); saved = ""
                }
            }
            problem?.let { Text(stringResource(it), color = Po.Danger, fontSize = 15.sp) }
            for (f in found) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Po.Night.copy(alpha = 0.45f))
                        .clickable { app.useBluetoothPiano(f); saved = f.address }.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.size(38.dp).clip(CircleShape).background(Po.accentBrush), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Piano, null, tint = Po.Night)
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(f.name, color = Po.Text, fontSize = 17.sp, modifier = Modifier.weight(1f))
                    Icon(Icons.Rounded.Bluetooth, null, tint = if (saved == f.address) Po.Teal else Po.Muted)
                }
            }
            if (!scanning && found.isEmpty() && problem == null && saved.isBlank())
                Text(stringResource(R.string.bt_tip), color = Po.Muted, fontSize = 13.sp, lineHeight = 18.sp)
        }
    }
    if (framed) Panel(modifier) { content() } else Box(modifier) { content() }
}
