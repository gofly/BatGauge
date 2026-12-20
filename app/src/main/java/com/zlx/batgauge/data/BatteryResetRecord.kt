package com.zlx.batgauge.data

/** Snapshot of cumulative counters when the user resets one device's statistics. */
data class BatteryResetRecord(
    val id: String,
    val macAddress: String,
    val deviceName: String,
    val chargedEnergyWh: Double,
    val dischargedEnergyWh: Double,
    val recordedAt: Long
)
