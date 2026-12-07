package com.saqib.distancetracker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class ImprovementsTest {
    @Test fun addsTripsSinceADay() {
        val day = LocalDate.of(2026, 12, 2)
        fun trip(d: LocalDate, m: Double) =
            Trip(d.atTime(9, 0).toInstant(ZoneOffset.UTC).toEpochMilli(), m, m, 0.0, 1000, 1f, "")
        val trips = listOf(trip(day, 100.0), trip(day.minusDays(1), 50.0), trip(day.minusDays(3), 7.0))
        assertEquals(150.0, metersSince(trips, day.minusDays(1), ZoneOffset.UTC), 0.0)
    }

    @Test fun readsARoute() {
        val busy = RouteClient.parse(
            """{"routes":[{"summary":{"lengthInMeters":1147,"travelTimeInSeconds":961,"trafficDelayInSeconds":315}}]}"""
        )
        assertEquals(1147, busy.meters)
        assertTrue(busy.busy)
        val clear = RouteClient.parse("""{"routes":[{"summary":{"lengthInMeters":1,"travelTimeInSeconds":1}}]}""")
        assertFalse(clear.busy)
    }

    @Test fun resumedTripKeepsItsDistance() {
        val counter = DistanceCounter(4100.0)
        assertEquals(4100.0, counter.meters, 0.0)
        val alerts = TripAlerts(emptyList(), counter.meters)
        assertNull(alerts.update(counter.meters, 24.0, 67.0))
        assertEquals(TripAlerts.Alert.Distance(6), alerts.update(6000.0, 24.0, 67.0))
        val splitter = ModeSplitter(100.0, 4000.0)
        splitter.add(14.0, 10.0)
        assertEquals(114.0, splitter.walkMeters, 0.01)
        assertEquals(4000.0, splitter.bikeMeters, 0.01)
    }
}
