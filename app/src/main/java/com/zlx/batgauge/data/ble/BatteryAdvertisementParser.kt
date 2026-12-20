package com.zlx.batgauge.data.ble

import com.zlx.batgauge.data.BatteryData

/**
 * Decodes the BatGauge manufacturer-specific BLE advertisement.
 *
 * AD structure: length, type (0xFF), little-endian company ID (0x07BA),
 * followed by the fixed 19-byte application payload.
 */
object BatteryAdvertisementParser {
    private const val COMPANY_ID = 0x07BA
    private const val MANUFACTURER_DATA_TYPE = 0xFF
    private const val PAYLOAD_SIZE = 19
    private const val MIN_AD_LENGTH = 1 + 2 + PAYLOAD_SIZE

    fun parse(scanRecord: ByteArray, macAddress: String, rssi: Int, deviceName: String): BatteryData? {
        val payload = findPayload(scanRecord) ?: return null
        if (payload.size < PAYLOAD_SIZE) return null

        return BatteryData(
            macAddress = macAddress,
            deviceName = deviceName,
            voltage = readUInt16(payload, 0) * 0.01,
            current = readInt16(payload, 2),
            power = readInt32(payload, 4) * 0.01,
            isUnderVoltage = (payload[18].toInt() and 0x01) != 0,
            chargedEnergyWh = readUInt32(payload, 8) / 100.0,
            dischargedEnergyWh = readUInt32(payload, 12) / 100.0,
            temperature = readInt16(payload, 16),
            rssi = rssi,
            timestamp = System.currentTimeMillis()
        )
    }

    private fun findPayload(scanRecord: ByteArray): ByteArray? {
        var index = 0
        while (index < scanRecord.size) {
            val length = scanRecord[index].toInt() and 0xFF
            if (length == 0) break

            val adEnd = index + 1 + length
            if (adEnd > scanRecord.size || length < 1) break

            val type = scanRecord[index + 1].toInt() and 0xFF
            if (type == MANUFACTURER_DATA_TYPE && length >= MIN_AD_LENGTH) {
                // Bluetooth manufacturer company identifiers are little-endian.
                val companyId = (scanRecord[index + 2].toInt() and 0xFF) or
                    ((scanRecord[index + 3].toInt() and 0xFF) shl 8)
                if (companyId == COMPANY_ID) {
                    val payloadStart = index + 4
                    return scanRecord.copyOfRange(payloadStart, payloadStart + PAYLOAD_SIZE)
                }
            }
            index = adEnd
        }
        return null
    }

    private fun readUInt16(data: ByteArray, offset: Int): Int =
        ((data[offset].toInt() and 0xFF) shl 8) or (data[offset + 1].toInt() and 0xFF)

    private fun readInt16(data: ByteArray, offset: Int): Int =
        readUInt16(data, offset).toShort().toInt()

    private fun readUInt32(data: ByteArray, offset: Int): Long =
        ((data[offset].toLong() and 0xFF) shl 24) or
            ((data[offset + 1].toLong() and 0xFF) shl 16) or
            ((data[offset + 2].toLong() and 0xFF) shl 8) or
            (data[offset + 3].toLong() and 0xFF)

    private fun readInt32(data: ByteArray, offset: Int): Long =
        readUInt32(data, offset).toInt().toLong()
}
