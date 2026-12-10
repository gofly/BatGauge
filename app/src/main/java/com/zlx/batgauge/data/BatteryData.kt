package com.zlx.batgauge.data

data class BatteryData(
    val macAddress: String,
    var deviceName: String,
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