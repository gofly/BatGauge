package com.zlx.batgauge.data.repository

import android.content.Context
import androidx.core.content.edit
import com.zlx.batgauge.data.BatteryData
import com.zlx.batgauge.data.BatteryResetRecord
import com.zlx.batgauge.data.ble.BluetoothLeScannerDataSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Coordinates BLE input, device-name persistence and cumulative-energy reset history. */
class BatteryRepository(context: Context) {
    private val appContext = context.applicationContext
    private val preferences = appContext.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    private val scanner = BluetoothLeScannerDataSource(appContext)

    private val mutableDevices = MutableStateFlow<List<BatteryData>>(emptyList())
    val devices: StateFlow<List<BatteryData>> = mutableDevices.asStateFlow()

    private val mutableResetRecords = MutableStateFlow(loadResetRecords())
    val resetRecords: StateFlow<List<BatteryResetRecord>> = mutableResetRecords.asStateFlow()

    /** Raw cumulative counters from BLE. Never replace these with UI-adjusted counters. */
    private val rawDevicesByAddress = LinkedHashMap<String, BatteryData>()

    fun startScanning(): Boolean = scanner.start { incoming ->
        synchronized(rawDevicesByAddress) {
            val savedName = preferences.getString(incoming.macAddress, "未命名") ?: "未命名"
            val raw = incoming.copy(deviceName = savedName)
            rawDevicesByAddress[raw.macAddress] = raw
            publishDevicesLocked()
        }
    }

    fun stopScanning() = scanner.stop()

    fun renameDevice(macAddress: String, requestedName: String) {
        val finalName = requestedName.trim().ifEmpty { "未命名" }
        preferences.edit { putString(macAddress, finalName) }
        synchronized(rawDevicesByAddress) {
            val existing = rawDevicesByAddress[macAddress] ?: return
            rawDevicesByAddress[macAddress] = existing.copy(deviceName = finalName)
            publishDevicesLocked()
        }
    }

    /**
     * Saves the current raw BLE counters as this device's new baseline.
     * Older reset records remain in the history; only the newest record per device
     * is used when calculating the counters shown on the device card.
     */
    fun resetEnergyStatistics(macAddress: String): Boolean {
        val record = synchronized(rawDevicesByAddress) {
            val current = rawDevicesByAddress[macAddress] ?: return false
            BatteryResetRecord(
                id = UUID.randomUUID().toString(),
                macAddress = current.macAddress,
                deviceName = current.deviceName,
                chargedEnergyWh = current.chargedEnergyWh,
                dischargedEnergyWh = current.dischargedEnergyWh,
                recordedAt = System.currentTimeMillis()
            )
        }

        val updated = (listOf(record) + mutableResetRecords.value)
        mutableResetRecords.value = updated
        persistResetRecords(updated)

        synchronized(rawDevicesByAddress) {
            publishDevicesLocked()
        }
        return true
    }

    private fun publishDevicesLocked() {
        val latestBaselineByAddress = mutableResetRecords.value
            .distinctBy { it.macAddress }
            .associateBy { it.macAddress }

        mutableDevices.value = rawDevicesByAddress.values.map { raw ->
            val baseline = latestBaselineByAddress[raw.macAddress]
            if (baseline == null) {
                raw
            } else {
                raw.copy(
                    chargedEnergyWh = adjustedCounter(raw.chargedEnergyWh, baseline.chargedEnergyWh),
                    dischargedEnergyWh = adjustedCounter(raw.dischargedEnergyWh, baseline.dischargedEnergyWh)
                )
            }
        }
    }

    private fun adjustedCounter(current: Double, baseline: Double): Double =
        if (current >= baseline) current - baseline else current

    private fun persistResetRecords(records: List<BatteryResetRecord>) {
        val json = JSONArray()
        records.forEach { record ->
            json.put(
                JSONObject().apply {
                    put("id", record.id)
                    put("macAddress", record.macAddress)
                    put("deviceName", record.deviceName)
                    put("chargedEnergyWh", record.chargedEnergyWh)
                    put("dischargedEnergyWh", record.dischargedEnergyWh)
                    put("recordedAt", record.recordedAt)
                }
            )
        }
        preferences.edit { putString(RESET_RECORDS_KEY, json.toString()) }
    }

    private fun loadResetRecords(): List<BatteryResetRecord> {
        val stored = preferences.getString(RESET_RECORDS_KEY, null) ?: return emptyList()
        return try {
            val json = JSONArray(stored)
            buildList {
                for (index in 0 until json.length()) {
                    val item = json.getJSONObject(index)
                    add(
                        BatteryResetRecord(
                            id = item.getString("id"),
                            macAddress = item.getString("macAddress"),
                            deviceName = item.optString("deviceName", "未命名"),
                            chargedEnergyWh = item.getDouble("chargedEnergyWh"),
                            dischargedEnergyWh = item.getDouble("dischargedEnergyWh"),
                            recordedAt = item.getLong("recordedAt")
                        )
                    )
                }
            }.sortedByDescending { it.recordedAt }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private companion object {
        const val PREFERENCES_NAME = "DeviceNames"
        const val RESET_RECORDS_KEY = "EnergyStatisticsResetRecords"
    }
}
