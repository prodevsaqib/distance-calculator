package com.saqib.distancetracker

import android.content.Context
import java.time.LocalDate

/** Saves distances on the phone as they grow, so nothing is lost if the app is closed. */
class TripStore(context: Context) {
    private val prefs = context.getSharedPreferences("trips", Context.MODE_PRIVATE)

    val hasTrip get() = prefs.contains("trip")

    /** A trip was started and not finished. */
    val active get() = prefs.getBoolean("active", false)
    val startedWall get() = prefs.getLong("startedWall", 0L)
    val tripMeters get() = prefs.getFloat("trip", 0f).toDouble()
    val walkMeters get() = prefs.getFloat("walk", 0f).toDouble()
    val bikeMeters get() = prefs.getFloat("bike", 0f).toDouble()
    val todayWalkMeters get() = today("dayWalk")
    val todayBikeMeters get() = today("dayBike")
    val tripMs get() = prefs.getLong("tripMs", 0L)
    val topSpeedMps get() = prefs.getFloat("topSpeed", 0f)
    val todayMeters get() = today("dayMeters")

    var reached: String
        get() = prefs.getString("reached", "")!!
        set(value) = prefs.edit().putString("reached", value).apply()

    private fun today(key: String) = if (prefs.getString("day", null) == LocalDate.now().toString())
        prefs.getFloat(key, 0f).toDouble() else 0.0

    fun startTrip() = prefs.edit()
        .putBoolean("active", true).putLong("startedWall", System.currentTimeMillis()).putString("reached", "").remove("point")
        .putFloat("trip", 0f).putFloat("walk", 0f).putFloat("bike", 0f)
        .putLong("tripMs", 0L).putFloat("topSpeed", 0f).apply()

    /** Ends the trip and adds it to the history. */
    fun finish(context: Context) {
        if (!active) return
        prefs.edit().putBoolean("active", false).apply()
        if (tripMeters >= 10) {
            TripHistory(context).add(
                Trip(startedWall, tripMeters, bikeMeters, walkMeters, tripMs, topSpeedMps, reached)
            )
        }
    }

    /** The last counted point, with Android's clock time, to continue from after a restart. */
    fun savePoint(lat: Double, lon: Double, elapsedMs: Long) = prefs.edit()
        .putString("point", "$lat,$lon,$elapsedMs").apply()

    fun point(): Triple<Double, Double, Long>? {
        val p = prefs.getString("point", null)?.split(",")?.map { it.toDoubleOrNull() } ?: return null
        if (p.size != 3 || p.any { it == null }) return null
        return Triple(p[0]!!, p[1]!!, p[2]!!.toLong())
    }

    fun saveStats(ms: Long, topSpeedMps: Float) = prefs.edit()
        .putLong("tripMs", ms).putFloat("topSpeed", topSpeedMps).apply()

    fun save(tripMeters: Double, added: Double, walk: Double, bike: Double) = prefs.edit()
        .putFloat("trip", tripMeters.toFloat())
        .putFloat("dayMeters", (todayMeters + added).toFloat())
        .putFloat("dayWalk", (todayWalkMeters + walk - walkMeters).coerceAtLeast(0.0).toFloat())
        .putFloat("dayBike", (todayBikeMeters + bike - bikeMeters).coerceAtLeast(0.0).toFloat())
        .putFloat("walk", walk.toFloat())
        .putFloat("bike", bike.toFloat())
        .putString("day", LocalDate.now().toString())
        .apply()
}
