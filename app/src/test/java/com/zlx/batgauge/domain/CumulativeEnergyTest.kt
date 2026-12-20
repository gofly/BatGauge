package com.zlx.batgauge.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class CumulativeEnergyTest {
    @Test
    fun subtractsResetBaselineWhenCounterHasNotRolledBack() {
        assertEquals(12.5, adjustedEnergy(112.5, 100.0), 0.0001)
    }

    @Test
    fun ignoresBaselineWhenCounterIsLowerThanResetSnapshot() {
        assertEquals(80.0, adjustedEnergy(80.0, 100.0), 0.0001)
    }

    @Test
    fun handlesCounterExactlyAtResetSnapshot() {
        assertEquals(0.0, adjustedEnergy(100.0, 100.0), 0.0001)
    }

    private fun adjustedEnergy(current: Double, baseline: Double): Double =
        if (current >= baseline) current - baseline else current
}
