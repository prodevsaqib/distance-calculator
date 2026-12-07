package com.saqib.distancetracker

/** Decides when a trip message is due: after each 2 km, and once on reaching a saved place. */
class TripAlerts(private val places: List<Place>, startMeters: Double = 0.0) {
    class Place(val name: String, val lat: Double, val lon: Double)

    sealed class Alert {
        data class Distance(val km: Int) : Alert()
        data class Arrived(val place: String) : Alert()
    }

    private var steps = (startMeters / STEP_M).toInt()
    private val left = mutableSetOf<Place>()

    fun update(meters: Double, lat: Double, lon: Double): Alert? {
        val nowSteps = (meters / STEP_M).toInt()
        val newStep = nowSteps > steps
        steps = nowSteps
        for (place in places) {
            val away = DistanceCounter.distance(lat, lon, place.lat, place.lon)
            if (away > LEFT_M) {
                left += place // being at a place when the trip starts is not an arrival
            } else if (away < ARRIVED_M && left.remove(place)) {
                return Alert.Arrived(place.name)
            }
        }
        return if (newStep) Alert.Distance(nowSteps * STEP_M / 1000) else null
    }

    companion object {
        const val STEP_M = 2000
        const val LEFT_M = 400.0
        const val ARRIVED_M = 120.0

        /** Reads "24.123,67.456". Typed addresses have no position, so they give null. */
        fun place(name: String, text: String?): Place? {
            val parts = text?.split(",")?.map { it.trim().toDoubleOrNull() } ?: return null
            val lat = parts.getOrNull(0) ?: return null
            val lon = parts.getOrNull(1) ?: return null
            if (parts.size != 2 || lat !in -90.0..90.0 || lon !in -180.0..180.0) return null
            return Place(name, lat, lon)
        }
    }
}
