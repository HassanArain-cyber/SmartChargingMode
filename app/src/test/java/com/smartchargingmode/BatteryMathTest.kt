package com.smartchargingmode

import org.junit.Assert.*
import org.junit.Test

class BatteryMathTest {
    @Test fun percentValidAndInvalid() {
        assertEquals(75, batteryPercent(150, 200))
        assertEquals(0, batteryPercent(0, 100))
        assertNull(batteryPercent(-1, 100))
        assertNull(batteryPercent(10, 0))
        assertNull(batteryPercent(101, 100))
    }

    @Test fun powerUsesBatterySideUnits() {
        assertEquals(4.2, batteryVolts(4200)!!, 0.0001)
        assertEquals(2.0, batteryAmps(2_000_000)!!, 0.0001)
        assertEquals(8.4, batteryWatts(batteryVolts(4200), batteryAmps(2_000_000))!!, 0.0001)
        assertEquals(8.4, batteryWatts(4.2, -2.0)!!, 0.0001)
        assertEquals(0.0, batteryWatts(4.2, 0.0)!!, 0.0001)
        assertNull(batteryAmps(Int.MIN_VALUE))
        assertNull(batteryVolts(-1))
        assertNull(batteryWatts(null, 2.0))
    }

    @Test fun temperatureHistoryTracksExtremes() {
        val range = TemperatureRange(null, null).record(32f).record(28f).record(41f).record(35f)
        assertEquals(TemperatureRange(28f, 41f), range)
        assertEquals(range, range.record(null).record(Float.NaN))
        assertEquals(TemperatureRange(30f, 30f), TemperatureRange(null, null).record(30f))
    }
    @Test fun activeCurrentUsesAverageWhenInstantUnavailable() {
        assertEquals(CurrentReading(1.5), chooseCurrent(1500000, 2000000, true))
        assertEquals(CurrentReading(2.0, true), chooseCurrent(0, 2000000, true))
        assertEquals(CurrentReading(-0.8, true), chooseCurrent(Int.MIN_VALUE, -800000, true))
        assertEquals(CurrentReading(null), chooseCurrent(0, 0, true))
        assertEquals(CurrentReading(0.0), chooseCurrent(0, 0, false))
    }
}
