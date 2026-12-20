package com.zlx.batgauge.data.ble

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryAdvertisementParserTest {
    @Test
    fun parsesManufacturerPayloadAndSignedValues() {
        val payload = byteArrayOf(
            0x05, 0xDC.toByte(),             // 15.00 V
            0xFF.toByte(), 0x9C.toByte(),    // -100 mA
            0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xF6.toByte(), // -0.10 W
            0x00, 0x00, 0x03, 0xE8.toByte(), // 10 Wh charged
            0x00, 0x00, 0x01, 0xF4.toByte(), // 5 Wh discharged
            0x00, 0xFA.toByte(),             // 25.0 C
            0x01                            // undervoltage
        )
        val advertisement = byteArrayOf(22, 0xFF.toByte(), 0xBA.toByte(), 0x07) + payload

        val result = BatteryAdvertisementParser.parse(
            advertisement,
            macAddress = "AA:BB:CC:DD:EE:FF",
            rssi = -62,
            deviceName = "Test"
        )

        requireNotNull(result)
        assertEquals(15.0, result.voltage, 0.0001)
        assertEquals(-100, result.current)
        assertEquals(-0.1, result.power, 0.0001)
        assertEquals(10.0, result.chargedEnergyWh, 0.0001)
        assertEquals(5.0, result.dischargedEnergyWh, 0.0001)
        assertEquals(250, result.temperature)
        assertTrue(result.isUnderVoltage)
        assertEquals(-62, result.rssi)
    }

    @Test
    fun ignoresUnknownCompanyAndMalformedAdvertisement() {
        val unknownCompany = byteArrayOf(22, 0xFF.toByte(), 0x34, 0x12) + ByteArray(19)
        assertNull(BatteryAdvertisementParser.parse(unknownCompany, "AA", -50, "Test"))
        assertNull(BatteryAdvertisementParser.parse(byteArrayOf(5, 0xFF.toByte()), "AA", -50, "Test"))
    }

    @Test
    fun statusBitCanBeClear() {
        val payload = ByteArray(19)
        val advertisement = byteArrayOf(22, 0xFF.toByte(), 0xBA.toByte(), 0x07) + payload
        val result = BatteryAdvertisementParser.parse(advertisement, "AA", -50, "Test")
        requireNotNull(result)
        assertFalse(result.isUnderVoltage)
    }
}
