package com.pianoorchestra.midi

import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Cherche les instruments « Bluetooth MIDI » autour de la tablette (le Kawai ES-520 en est un : Bluetooth Low
 * Energy MIDI), pendant quelques secondes. Le premier branchement se fait ici ; ensuite l'appli se reconnecte seule.
 */
class BleMidiScanner(context: Context) {

    class Found(val name: String, val address: String, val device: BluetoothDevice)

    private val adapter = (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter
    private val handler = Handler(Looper.getMainLooper())
    private val _found = MutableStateFlow<List<Found>>(emptyList())
    val found: StateFlow<List<Found>> = _found
    private val _scanning = MutableStateFlow(false)
    val scanning: StateFlow<Boolean> = _scanning

    /** Le Bluetooth de la tablette est-il allumé ? */
    val enabled: Boolean get() = runCatching { adapter?.isEnabled == true }.getOrDefault(false)
    val available: Boolean get() = adapter != null

    private val callback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val d = result.device ?: return
            if (_found.value.any { it.address == d.address }) return
            val name = runCatching { d.name }.getOrNull() ?: result.scanRecord?.deviceName ?: d.address
            _found.value = _found.value + Found(name, d.address, d)
        }
        override fun onScanFailed(errorCode: Int) { _scanning.value = false }
    }

    @SuppressLint("MissingPermission")
    fun scan(seconds: Int = 12) {
        val s = adapter?.bluetoothLeScanner ?: return
        if (_scanning.value) return
        _found.value = emptyList()
        _scanning.value = true
        val filter = ScanFilter.Builder().setServiceUuid(ParcelUuid.fromString(MIDI_SERVICE)).build()
        val settings = ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build()
        runCatching { s.startScan(listOf(filter), settings, callback) }.onFailure { _scanning.value = false; return }
        handler.postDelayed({ stop() }, seconds * 1000L)
    }

    @SuppressLint("MissingPermission")
    fun stop() {
        if (!_scanning.value) return
        runCatching { adapter?.bluetoothLeScanner?.stopScan(callback) }
        _scanning.value = false
    }

    /** Un instrument déjà connu, par son adresse (pour se reconnecter sans chercher). */
    fun remote(address: String): BluetoothDevice? = runCatching { adapter?.getRemoteDevice(address) }.getOrNull()

    companion object {
        /** Le service « MIDI over Bluetooth LE » (spécification MMA / Apple). */
        const val MIDI_SERVICE = "03B80E5A-EDE8-4B33-A751-6CE34EC4C700"

        /** Les autorisations à demander pour chercher et joindre un instrument Bluetooth. */
        fun permissions(): Array<String> =
            if (android.os.Build.VERSION.SDK_INT >= 31) arrayOf(android.Manifest.permission.BLUETOOTH_SCAN, android.Manifest.permission.BLUETOOTH_CONNECT)
            else arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION)
    }
}
