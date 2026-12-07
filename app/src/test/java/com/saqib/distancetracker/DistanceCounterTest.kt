package com.saqib.distancetracker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class DistanceCounterTest {
    // 0.001 degrees of latitude is about 111.2 m.
    @Test fun addsUpAStraightTrip() {
        val c = DistanceCounter()
        for (i in 0..10) c.add(24.0 + i * 0.001, 67.0, 5f, i * 10_000L)
        assertEquals(1112.0, c.meters, 2.0)
    }

    @Test fun slowWalkingStillCounts() {
        val c = DistanceCounter()
        for (i in 0..1000) c.add(24.0 + i * 0.00001, 67.0, 5f, i * 1000L)
        assertEquals(1112.0, c.meters, 15.0)
    }

    @Test fun standingStillAddsNothing() {
        val c = DistanceCounter()
        for (i in 0..100) c.add(24.0 + (i % 2) * 0.00005, 67.0, 8f, i * 2000L)
        assertEquals(0.0, c.meters, 0.0)
    }

    @Test fun recoversFromAWrongFirstFix() {
        val c = DistanceCounter()
        c.add(37.42, -122.08, 5f, 0)
        for (i in 0..10) c.add(24.0 + i * 0.001, 67.0, 5f, 2000 + i * 10_000L)
        assertEquals(1000.8, c.meters, 2.0) // the first step is spent spotting the wrong fix
    }

    @Test fun countsTheGapAfterTheAppWasClosed() {
        val c = DistanceCounter(4000.0)
        c.resumeFrom(24.0, 67.0, 0)
        c.add(24.01, 67.0, 5f, 120_000) // 1.1 km while closed for 2 minutes
        assertEquals(5112.0, c.meters, 2.0)
    }

    @Test fun ignoresPoorFixesAndJumps() {
        val c = DistanceCounter()
        c.add(24.0, 67.0, 100f, 0)
        assertFalse(c.hasFix)
        c.add(24.0, 67.0, 5f, 1000)
        c.add(25.0, 67.0, 5f, 3000)
        assertEquals(0.0, c.meters, 0.0)
        c.add(24.001, 67.0, 5f, 11_000)
        assertEquals(111.2, c.meters, 0.5)
    }
}

