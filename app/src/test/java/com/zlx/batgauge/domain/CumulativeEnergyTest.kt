package com.zlx.batgauge.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class CumulativeEnergyTest {
    @Test
    fun subtractsResetBaselineWhenCounterHasNotRolledBack() {
        assertEquals(12.5, CumulativeEnergy.sinceBaseline(112.5, 100.0), 0.0001)
    }

    @Test
    fun ignoresBaselineWhenCounterIsLowerThanResetSnapshot() {
        assertEquals(80.0, CumulativeEnergy.sinceBaseline(80.0, 100.0), 0.0001)
    }

    @Test
    fun handlesCounterExactlyAtResetSnapshot() {
        assertEquals(0.0, CumulativeEnergy.sinceBaseline(100.0, 100.0), 0.0001)
    }
}
