package com.smartchargingmode

import kotlin.math.abs

internal fun batteryPercent(level: Int, scale: Int): Int? =
    if (level >= 0 && scale > 0 && level <= scale) (level.toLong() * 100 / scale).toInt() else null

internal fun batteryVolts(millivolts: Int): Double? =
    millivolts.takeIf { it > 0 }?.div(1000.0)

internal fun batteryAmps(microamps: Int): Double? =
    microamps.takeIf { it != Int.MIN_VALUE }?.div(1_000_000.0)

internal fun batteryWatts(volts: Double?, amps: Double?): Double? =
    if (volts != null && amps != null) volts * abs(amps) else null

internal data class TemperatureRange(val low: Float?, val high: Float?) {
    fun record(value: Float?): TemperatureRange {
        if (value == null || !value.isFinite()) return this
        return TemperatureRange(low?.let { minOf(it, value) } ?: value, high?.let { maxOf(it, value) } ?: value)
    }
}
