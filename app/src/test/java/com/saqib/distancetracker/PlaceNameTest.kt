package com.saqib.distancetracker

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaceNameTest {
    @Test fun joinsKnownPartsWithoutRepeats() {
        assertEquals("Main Boulevard, Gulberg III, Lahore", PlaceName.join(listOf("Main Boulevard", "Gulberg III", "Lahore")))
        assertEquals("Lahore", PlaceName.join(listOf(null, " ", "Lahore", "Lahore")))
    }

    @Test fun nothingKnownGivesNull() {
        assertNull(PlaceName.join(listOf(null, "")))
    }
}