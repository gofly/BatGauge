package com.zlx.batgauge.data.repository

import android.content.Context
import androidx.core.content.edit
import com.zlx.batgauge.data.BatteryData
import com.zlx.batgauge.data.ble.BluetoothLeScannerDataSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Coordinates BLE input, device-name persistence and the current device snapshot. */
class BatteryRepository(context: Context) {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val scanner = BluetoothLeScannerDataSource(appContext)
    private val mutableDevices = MutableStateFlow<List<BatteryData>>(emptyList())
    val devices: StateFlow<List<BatteryData>> = mutableDevices.asStateFlow()

    private val devicesByAddress = LinkedHashMap<String, BatteryData>()

    fun startScanning(): Boolean = scanner.start { incoming ->
        synchronized(devicesByAddress) {
            // Preserve the original app behavior: use the saved alias, or "未命名"
            // rather than replacing it with the BLE-advertised local name.
            val savedName = preferences.getString(incoming.macAddress, "未命名") ?: "未命名"
            val device = incoming.copy(deviceName = savedName)
            devicesByAddress[device.macAddress] = device
            mutableDevices.value = devicesByAddress.values.toList()
        }
    }

    fun stopScanning() = scanner.stop()

    fun renameDevice(macAddress: String, requestedName: String) {
        val finalName = requestedName.trim().ifEmpty { "未命名" }
        preferences.edit { putString(macAddress, finalName) }
        synchronized(devicesByAddress) {
            val existing = devicesByAddress[macAddress] ?: return
            val updated = existing.copy(deviceName = finalName)
            devicesByAddress[macAddress] = updated
            mutableDevices.value = devicesByAddress.values.toList()
        }
    }

    private companion object {
        const val PREFERENCES_NAME = "DeviceNames"
    }
}
