package com.zlx.batgauge.data

/** Immutable snapshot decoded from one BatGauge BLE advertisement. */
data class BatteryData(
    val macAddress: String,
    val deviceName: String,
    val voltage: Double,
    val current: Int,
    val power: Double,
    val isUnderVoltage: Boolean,
    val chargedEnergyWh: Double,
    val dischargedEnergyWh: Double,
    val temperature: Int,
    val rssi: Int,
    val timestamp: Long
)
