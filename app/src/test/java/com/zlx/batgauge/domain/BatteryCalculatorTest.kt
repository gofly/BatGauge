package com.zlx.batgauge.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class BatteryCalculatorTest {
    @Test
    fun estimatesRestingBatteryPercentage() {
        assertEquals(0.5f, BatteryCalculator.percentage(12.2, 0, 25), 0.0001f)
        assertEquals(1.0f, BatteryCalculator.percentage(13.0, 0, 25), 0.0001f)
        assertEquals(0.0f, BatteryCalculator.percentage(11.0, 0, 25), 0.0001f)
    }

    @Test
    fun appliesHighDischargeVoltageCompensation() {
        val uncompensated = BatteryCalculator.percentage(12.0, -500, 25)
        val compensated = BatteryCalculator.percentage(12.0, -1500, 25)
        assertEquals(true, compensated > uncompensated)
    }

    @Test
    fun preservesChargingFullAndBulkChargingRules() {
        assertEquals(1.0f, BatteryCalculator.percentage(14.2, 200, 25), 0.0001f)
        assertEquals(0.95f, BatteryCalculator.percentage(14.2, 500, 25), 0.0001f)
        assertEquals("正在充电", BatteryCalculator.advice(0.7f, 500).text)
        assertEquals("已充满", BatteryCalculator.advice(1.0f, 200).text)
    }
}
