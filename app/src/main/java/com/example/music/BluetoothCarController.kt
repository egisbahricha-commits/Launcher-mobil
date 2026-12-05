package com.example.music

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class PairedBluetoothDevice(
    val name: String,
    val address: String,
    val isCarCandidate: Boolean
)

data class BluetoothCarStatus(
    val hasBluetoothPermission: Boolean = false,
    val isBluetoothEnabled: Boolean = false,
    val connectedDeviceName: String? = null,
    val connectedDeviceAddress: String? = null,
    val isCarModeActive: Boolean = false,
    val pairedDevices: List<PairedBluetoothDevice> = emptyList()
)

class BluetoothCarController(
    private val context: Context,
    private val onCarConnectedTrigger: (deviceName: String, deviceAddress: String) -> Unit,
    private val onCarDisconnectedTrigger: (previousDeviceName: String?) -> Unit = {}
) {
    private val _status = MutableStateFlow(BluetoothCarStatus())
    val status: StateFlow<BluetoothCarStatus> = _status.asStateFlow()

    private var registered = false

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(ctx: Context?, intent: Intent?) {
            val action = intent?.action ?: return
            when (action) {
                BluetoothDevice.ACTION_ACL_CONNECTED -> {
                    val device = extractDevice(intent)
                    handleDeviceConnected(device)
                }
                BluetoothDevice.ACTION_ACL_DISCONNECTED -> {
                    handleDeviceDisconnected()
                }
                BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED -> {
                    val state = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, BluetoothProfile.STATE_DISCONNECTED)
                    val device = extractDevice(intent)
                    if (state == BluetoothProfile.STATE_CONNECTED) {
                        handleDeviceConnected(device)
                    } else if (state == BluetoothProfile.STATE_DISCONNECTED) {
                        handleDeviceDisconnected()
                    }
                }
            }
        }
    }

    fun hasBluetoothPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    @SuppressLint("MissingPermission")
    fun refreshPairedDevices() {
        val permitted = hasBluetoothPermission()
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter: BluetoothAdapter? = manager?.adapter

        if (!permitted || adapter == null) {
            _status.value = _status.value.copy(
                hasBluetoothPermission = permitted,
                isBluetoothEnabled = adapter?.isEnabled == true,
                pairedDevices = emptyList()
            )
            return
        }

        val bonded = try {
            adapter.bondedDevices.orEmpty().map { device ->
                val name = device.name ?: "Perangkat Bluetooth"
                val addr = device.address ?: ""
                val carHint = listOf("car", "auto", "toyota", "honda", "suzuki", "hyundai", "byd", "wuling", "mazda", "mitsubishi", "bt-audio", "headunit", "monyet")
                    .any { it in name.lowercase() }
                PairedBluetoothDevice(name = name, address = addr, isCarCandidate = carHint)
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Bluetooth permission rejected while listing bonded devices", e)
            emptyList()
        }

        _status.value = _status.value.copy(
            hasBluetoothPermission = true,
            isBluetoothEnabled = adapter.isEnabled,
            pairedDevices = bonded
        )
    }

    fun register() {
        if (registered) return
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(BluetoothA2dp.ACTION_CONNECTION_STATE_CHANGED)
        }
        ContextCompat.registerReceiver(
            context,
            receiver,
            filter,
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        registered = true
        refreshPairedDevices()
    }

    fun unregister() {
        if (!registered) return
        try {
            context.unregisterReceiver(receiver)
        } catch (_: IllegalArgumentException) {
        }
        registered = false
    }

    fun setManualCarMode(enabled: Boolean, label: String = "Car Mode Manual") {
        val previousName = _status.value.connectedDeviceName
        val wasActive = _status.value.isCarModeActive
        _status.value = _status.value.copy(
            isCarModeActive = enabled,
            connectedDeviceName = if (enabled) label else null,
            connectedDeviceAddress = if (enabled) "MANUAL" else null
        )
        if (enabled) {
            onCarConnectedTrigger(label, "MANUAL")
        } else if (wasActive) {
            onCarDisconnectedTrigger(previousName)
        }
    }

    @SuppressLint("MissingPermission")
    private fun handleDeviceConnected(device: BluetoothDevice?) {
        if (!hasBluetoothPermission() || device == null) return
        val name = try { device.name ?: "Bluetooth Audio" } catch (_: SecurityException) { "Bluetooth Audio" }
        val address = device.address ?: ""
        _status.value = _status.value.copy(
            connectedDeviceName = name,
            connectedDeviceAddress = address,
            isCarModeActive = true
        )
        onCarConnectedTrigger(name, address)
    }

    private fun handleDeviceDisconnected() {
        val previousName = _status.value.connectedDeviceName
        val wasActive = _status.value.isCarModeActive
        _status.value = _status.value.copy(
            connectedDeviceName = null,
            connectedDeviceAddress = null,
            isCarModeActive = false
        )
        if (wasActive) {
            onCarDisconnectedTrigger(previousName)
        }
    }

    private fun extractDevice(intent: Intent): BluetoothDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
    }

    private companion object {
        const val TAG = "BluetoothCarController"
    }
}
