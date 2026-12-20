package com.zlx.batgauge.domain

/** Presentation-independent battery status and its ARGB display color. */
data class BatteryAdvice(val text: String, val colorArgb: Long)

/** Lead-acid battery estimation rules used by the BatGauge device. */
object BatteryCalculator {
    /**
     * Estimates state of charge from voltage, current and temperature.
     * The result is clamped to the 0.0..1.0 range.
     */
    fun percentage(voltage: Double, current: Int, temperatureC: Int): Float {
        val temperatureDelta = (temperatureC - 25) * -0.024
        val result = if (current > 50) {
            val emptyLine = 13.0 + temperatureDelta
            val fullLine = 14.2 + temperatureDelta
            when {
                voltage >= fullLine -> if (current < 300) 1.0f else 0.95f
                voltage >= emptyLine -> {
                    val ratio = (voltage - emptyLine) / (fullLine - emptyLine)
                    (0.3 + ratio * 0.6).toFloat()
                }
                voltage >= 11.5 -> {
                    val ratio = (voltage - 11.5) / (emptyLine - 11.5)
                    (ratio * 0.3).toFloat()
                }
                else -> 0.0f
            }
        } else {
            val fullVoltage = 12.7 + temperatureDelta
            val emptyVoltage = 11.7 + temperatureDelta
            val correctedVoltage = if (current < -1000) {
                voltage + (kotlin.math.abs(current) / 1000.0) * 0.02
            } else {
                voltage
            }
            when {
                correctedVoltage >= fullVoltage -> 1.0f
                correctedVoltage >= emptyVoltage ->
                    ((correctedVoltage - emptyVoltage) / (fullVoltage - emptyVoltage)).toFloat()
                else -> 0.0f
            }
        }
        return result.coerceIn(0.0f, 1.0f)
    }

    fun advice(percentage: Float, current: Int): BatteryAdvice {
        val isCharging = current > 50
        val isDischarging = current < -50
        return when {
            isCharging && current < 300 && percentage >= 0.95f ->
                BatteryAdvice("已充满", 0xFF00C853)
            isCharging && current >= 300 ->
                BatteryAdvice("正在充电", 0xFFFDAB3B)
            isCharging ->
                BatteryAdvice("涓流浮充", 0xFF85CB25)
            isDischarging ->
                BatteryAdvice("正在放电", 0xFFFF1744)
            percentage >= 0.95f ->
                BatteryAdvice("电量已满", 0xFF00C853)
            percentage >= 0.9f ->
                BatteryAdvice("电量充足", 0xFF85CB25)
            percentage >= 0.7f ->
                BatteryAdvice("电量尚可", 0xFFC9B300)
            percentage >= 0.5f ->
                BatteryAdvice("建议充电", 0xFFFF9100)
            else ->
                BatteryAdvice("立即充电", 0xFFFF1744)
        }
    }
}
