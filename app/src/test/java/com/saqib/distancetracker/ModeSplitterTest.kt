package com.saqib.distancetracker

import org.junit.Assert.assertEquals
import org.junit.Test

class ModeSplitterTest {
    @Test fun walkingOnly() {
        val m = ModeSplitter()
        repeat(50) { m.add(14.0, 10.0) } // 5 km/h
        assertEquals(700.0, m.walkMeters, 0.01)
        assertEquals(0.0, m.bikeMeters, 0.01)
    }

    @Test fun rideThenWalk() {
        val m = ModeSplitter()
        repeat(100) { m.add(20.0, 2.0) } // 36 km/h
        repeat(30) { m.add(14.0, 10.0) }
        assertEquals(2000.0, m.bikeMeters, 0.01)
        assertEquals(420.0, m.walkMeters, 0.01)
    }

    @Test fun slowTrafficAndSignalsStayOnTheBike() {
        val m = ModeSplitter()
        repeat(10) { m.add(20.0, 2.0) }
        m.add(12.0, 90.0) // waiting at a signal
        m.add(12.0, 10.0)
        repeat(10) { m.add(20.0, 2.0) }
        assertEquals(424.0, m.bikeMeters, 0.01)
        assertEquals(0.0, m.walkMeters, 0.01)
    }
}
