package com.zlx.batgauge.domain

/**
 * Converts a cumulative meter reading into the amount since the latest reset.
 * If the meter reading has moved backwards, the old baseline is ignored until
 * the reading catches up with it.
 */
object CumulativeEnergy {
    fun sinceBaseline(currentWh: Double, baselineWh: Double): Double =
        if (currentWh >= baselineWh) currentWh - baselineWh else currentWh
}
