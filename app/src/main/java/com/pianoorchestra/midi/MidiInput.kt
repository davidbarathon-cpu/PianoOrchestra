package com.pianoorchestra.midi

import android.content.Context
import android.media.midi.MidiDevice
import android.media.midi.MidiDeviceInfo
import android.media.midi.MidiManager
import android.media.midi.MidiOutputPort
import android.media.midi.MidiReceiver
import android.os.Handler
import android.os.Looper
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.CopyOnWriteArrayList

/**
 * Le piano côté tablette : trouve le clavier branché en USB (ou déjà connu en Bluetooth),
 * s'y connecte tout seul, et redistribue ses messages MIDI aux écouteurs.
 * Se reconnecte quand on débranche puis rebranche le câble.
 */
class MidiInput(context: Context) {

    fun interface Listener {
        fun onMidi(status: Int, d1: Int, d2: Int)
    }

    private val manager = context.getSystemService(Context.MIDI_SERVICE) as? MidiManager
    private val handler = Handler(Looper.getMainLooper())
    private val listeners = CopyOnWriteArrayList<Listener>()

    private val _deviceName = MutableStateFlow<String?>(null)
    /** Le nom du piano connecté, ou null. */
    val deviceName: StateFlow<String?> = _deviceName

    val available: Boolean get() = manager != null

    private var device: MidiDevice? = null
    private var port: MidiOutputPort? = null
    /** Le port pour envoyer des notes à l'instrument (s'il en accepte). */
    @Volatile private var sendPort: android.media.midi.MidiInputPort? = null
    private val _canSend = MutableStateFlow(false)
    /** L'instrument connecté peut-il jouer les notes qu'on lui envoie ? */
    val canSend: StateFlow<Boolean> = _canSend
    private val out = ByteArray(3)

    /** Envoie un message MIDI à l'instrument (depuis n'importe quel fil). */
    fun send(status: Int, d1: Int, d2: Int) {
        val p = sendPort ?: return
        val len = if ((status and 0xF0) == 0xC0 || (status and 0xF0) == 0xD0) 2 else 3
        synchronized(out) {
            out[0] = status.toByte(); out[1] = (d1 and 0x7F).toByte(); out[2] = (d2 and 0x7F).toByte()
            try { p.send(out, 0, len) } catch (_: Exception) {}
        }
    }
    private var info: MidiDeviceInfo? = null

    // --- le piano en Bluetooth : l'adresse retenue, et la reconnexion toute seule quand il s'allume
    /** L'adresse Bluetooth du piano à rejoindre (null : aucun). Fournie et gardée par l'application. */
    @Volatile var bluetoothAddress: String? = null
    /** Fourni par l'application : l'appareil Bluetooth pour une adresse (null sans autorisation). */
    @Volatile var bluetoothDevice: ((String) -> android.bluetooth.BluetoothDevice?)? = null
    private val _bluetooth = MutableStateFlow(false)
    /** Le piano est-il relié en Bluetooth (et non par le câble) ? */
    val bluetooth: StateFlow<Boolean> = _bluetooth
    private var btOpening = false

    /** Rejoindre un instrument Bluetooth MIDI (trouvé par la recherche, ou déjà connu). */
    fun connectBluetooth(dev: android.bluetooth.BluetoothDevice) {
        val m = manager ?: return
        if (btOpening) return
        if (info != null && info?.type == MidiDeviceInfo.TYPE_USB) return       // le câble passe d'abord
        btOpening = true
        runCatching {
            m.openBluetoothDevice(dev, { d ->
                btOpening = false
                if (d == null) return@openBluetoothDevice
                if (info != null) { d.close(); return@openBluetoothDevice }
                openFrom(d, d.info)
            }, handler)
        }.onFailure { btOpening = false }
    }

    private val retry = object : Runnable {
        override fun run() {
            val a = bluetoothAddress
            if (info == null && a != null) bluetoothDevice?.invoke(a)?.let { connectBluetooth(it) }
            handler.postDelayed(this, 15_000)
        }
    }

    private val parser = MidiStreamParser { s, a, b -> for (l in listeners) l.onMidi(s, a, b) }

    private val receiver = object : MidiReceiver() {
        override fun onSend(msg: ByteArray, offset: Int, count: Int, timestamp: Long) {
            parser.feed(msg, offset, count)
        }
    }

    private val callback = object : MidiManager.DeviceCallback() {
        override fun onDeviceAdded(device: MidiDeviceInfo) {
            // le câble branché pendant que le Bluetooth joue : on passe au câble
            if (info?.type == MidiDeviceInfo.TYPE_BLUETOOTH && device.type == MidiDeviceInfo.TYPE_USB) close()
            if (info == null) tryOpen(device)
        }

        override fun onDeviceRemoved(device: MidiDeviceInfo) {
            if (device.id == info?.id) {
                close()
                pickAny()
            }
        }
    }

    fun addListener(l: Listener) { listeners.add(l) }
    fun removeListener(l: Listener) { listeners.remove(l) }

    @Suppress("DEPRECATION")
    fun start() {
        val m = manager ?: return
        m.registerDeviceCallback(callback, handler)
        pickAny()
        handler.postDelayed(retry, 1500)
    }

    @Suppress("DEPRECATION")
    private fun pickAny() {
        val m = manager ?: return
        val candidates = m.devices
            .filter { it.outputPortCount > 0 && it.type != MidiDeviceInfo.TYPE_VIRTUAL }
            .sortedBy { if (it.type == MidiDeviceInfo.TYPE_USB) 0 else 1 }
        candidates.firstOrNull()?.let { tryOpen(it) }
    }

    private fun tryOpen(target: MidiDeviceInfo) {
        val m = manager ?: return
        if (target.outputPortCount == 0 || target.type == MidiDeviceInfo.TYPE_VIRTUAL) return
        m.openDevice(target, { dev ->
            if (dev == null) return@openDevice
            openFrom(dev, target)
        }, handler)
    }

    private fun openFrom(dev: MidiDevice, target: MidiDeviceInfo) {
        val p = dev.openOutputPort(0)
        if (p == null) {
            dev.close()
            return
        }
        p.connect(receiver)
        device = dev
        port = p
        if (target.inputPortCount > 0) sendPort = runCatching { dev.openInputPort(0) }.getOrNull()
        _canSend.value = sendPort != null
        info = target
        _bluetooth.value = target.type == MidiDeviceInfo.TYPE_BLUETOOTH
        _deviceName.value = nameOf(target)
        Log.i("PianoOrchestra", "MIDI connecté : ${nameOf(target)}")
    }

    /** Oublier le piano Bluetooth (et le déconnecter s'il l'est). */
    fun forgetBluetooth() {
        bluetoothAddress = null
        if (info?.type == MidiDeviceInfo.TYPE_BLUETOOTH) { close(); pickAny() }
    }

    private fun close() {
        try { port?.disconnect(receiver) } catch (_: Exception) {}
        try { port?.close() } catch (_: Exception) {}
        try { sendPort?.close() } catch (_: Exception) {}
        sendPort = null
        _canSend.value = false
        try { device?.close() } catch (_: Exception) {}
        port = null
        device = null
        info = null
        _bluetooth.value = false
        _deviceName.value = null
    }

    private fun nameOf(i: MidiDeviceInfo): String {
        val p = i.properties
        return p.getString(MidiDeviceInfo.PROPERTY_PRODUCT)
            ?: p.getString(MidiDeviceInfo.PROPERTY_NAME)
            ?: p.getString(MidiDeviceInfo.PROPERTY_MANUFACTURER)
            ?: "MIDI"
    }
}
