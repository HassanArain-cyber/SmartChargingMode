package com.smartchargingmode

import org.junit.Assert.*
import org.junit.Test

class WidgetPlacementTest {
    @Test fun savesAndRestoresPlacement() {
        val expected = WidgetPlacement(.2f, .7f, .6f, 1.2f)
        assertEquals(expected, parsePlacement(expected.encode(), defaultPlacement("Voltage")))
    }

    @Test fun invalidInputFallsBack() {
        val fallback = defaultPlacement("Voltage")
        assertEquals(fallback, parsePlacement(null, fallback))
        assertEquals(fallback, parsePlacement("NaN,0,0,1", fallback))
        assertEquals(fallback, parsePlacement("0,0", fallback))
    }

    @Test fun draggingIsClampedToCanvas() {
        val initial = WidgetPlacement(.5f, .5f, .5f)
        assertEquals(1f, initial.moved(500f, 0f, 100f, 300f).x, .0001f)
        assertEquals(0f, initial.moved(0f, -500f, 100f, 300f).y, .0001f)
        assertEquals(.5f, initial.moved(100f, 0f, 0f, 300f).x, .0001f)
        assertEquals(.75f, initial.moved(25f, 0f, 100f, 300f).x, .0001f)
    }
}
