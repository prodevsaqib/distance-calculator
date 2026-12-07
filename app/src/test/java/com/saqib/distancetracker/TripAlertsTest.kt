package com.saqib.distancetracker

import com.saqib.distancetracker.TripAlerts.Alert
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TripAlertsTest {
    @Test fun alertsEveryTwoKm() {
        val a = TripAlerts(emptyList())
        val got = (0..50).mapNotNull { a.update(it * 100.0, 24.0, 67.0) }
        assertEquals(listOf(Alert.Distance(2), Alert.Distance(4)), got)
    }

    @Test fun arrivesOnceAndNotAtTheStart() {
        val a = TripAlerts(listOf(TripAlerts.Place("Office", 24.0, 67.0), TripAlerts.Place("Flat", 24.01, 67.0)))
        // 1.1 km from office to flat, in steps of 11 m, then waiting there.
        val got = (0..120).mapNotNull { a.update(0.0, 24.0 + minOf(it, 100) * 0.0001, 67.0) }
        assertEquals(listOf(Alert.Arrived("Flat")), got)
    }

    @Test fun readsOnlyCoordinates() {
        assertEquals(24.5, TripAlerts.place("Flat", "24.5, 67.1")!!.lat, 0.0)
        assertNull(TripAlerts.place("Flat", "House 5, Street 2"))
        assertNull(TripAlerts.place("Flat", "24.5,667.1"))
        assertNull(TripAlerts.place("Flat", null))
    }

    @Test fun cleansPhoneNumbers() {
        assertEquals("923001234567", cleanNumber("+92 300-1234567"))
        assertEquals("923001234567", cleanNumber("0092 300 1234567"))
        assertNull(cleanNumber("0300 1234567"))
        assertNull(cleanNumber("12345"))
    }
}
