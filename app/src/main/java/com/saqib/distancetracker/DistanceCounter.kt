package com.saqib.distancetracker

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

/** Adds up distance between GPS fixes while ignoring fixes that are only GPS noise. */
class DistanceCounter(startMeters: Double = 0.0) {
    var meters = startMeters
        private set

    var hasFix = false
        private set

    /** Time taken by the last counted step. */
    var stepSeconds = 0.0
        private set

    private var lastLat = 0.0
    private var lastLon = 0.0
    private var lastTimeMs = 0L

    /** Returns the meters added by this fix. */
    fun add(lat: Double, lon: Double, accuracyM: Float, timeMs: Long): Double {
        if (accuracyM > MAX_ACCURACY_M) return 0.0
        if (!hasFix) {
            setLast(lat, lon, timeMs)
            hasFix = true
            return 0.0
        }
        val step = distance(lastLat, lastLon, lat, lon)
        // Standing still makes GPS wander. The last point stays put, so slow walking still adds up.
        if (step < max(MIN_STEP_M, accuracyM.toDouble())) return 0.0
        if (!plausible(step, timeMs - lastTimeMs)) {
            // A jump. If the next fix agrees with it, the old point was the wrong one, so
            // continue from here without counting the jump.
            val agrees = jump?.let { (jLat, jLon, jTime) ->
                plausible(distance(jLat, jLon, lat, lon), timeMs - jTime)
            } ?: false
            if (agrees) setLast(lat, lon, timeMs) else jump = Triple(lat, lon, timeMs)
            return 0.0
        }
        stepSeconds = (timeMs - lastTimeMs) / 1000.0
        setLast(lat, lon, timeMs)
        meters += step
        return step
    }

    private var jump: Triple<Double, Double, Long>? = null

    private fun plausible(meters: Double, ms: Long) = ms > 0 && meters / (ms / 1000.0) <= MAX_SPEED_MPS

    /** Continues from a point saved before the app was closed, so the gap is counted. */
    fun resumeFrom(lat: Double, lon: Double, timeMs: Long) {
        setLast(lat, lon, timeMs)
        hasFix = true
    }

    private fun setLast(lat: Double, lon: Double, timeMs: Long) {
        jump = null
        lastLat = lat
        lastLon = lon
        lastTimeMs = timeMs
    }

    companion object {
        const val MAX_ACCURACY_M = 30f
        const val MIN_STEP_M = 10.0
        const val MAX_SPEED_MPS = 83.0 // about 300 km/h

        fun distance(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
            val dLat = Math.toRadians(lat2 - lat1)
            val dLon = Math.toRadians(lon2 - lon1)
            val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2) * sin(dLon / 2)
            return 2 * 6_371_008.8 * asin(sqrt(a))
        }
    }
}
