package com.saqib.distancetracker

import kotlin.math.min

/** Splits distance into walking and bike by speed. */
class ModeSplitter(walk: Double = 0.0, bike: Double = 0.0) {
    var walkMeters = walk
        private set
    var bikeMeters = bike
        private set
    var onBike = false
        private set

    // Slow distance on the bike. Traffic is slow too, so it only becomes walking if it lasts.
    private var slowMeters = 0.0
    private var slowSeconds = 0.0

    fun add(meters: Double, seconds: Double) {
        if (meters <= 0 || seconds <= 0) return
        if (meters / seconds > BIKE_SPEED_MPS) {
            onBike = true
            slowMeters = 0.0
            slowSeconds = 0.0
            bikeMeters += meters
        } else if (!onBike) {
            walkMeters += meters
        } else {
            bikeMeters += meters
            slowMeters += meters
            slowSeconds += min(seconds, MAX_STEP_S) // a long step is mostly a stop at a signal
            if (slowSeconds >= WALK_AFTER_S) {
                bikeMeters -= slowMeters
                walkMeters += slowMeters
                slowMeters = 0.0
                slowSeconds = 0.0
                onBike = false
            }
        }
    }

    companion object {
        const val BIKE_SPEED_MPS = 2.8 // about 10 km/h
        const val WALK_AFTER_S = 60.0
        const val MAX_STEP_S = 15.0
    }
}
