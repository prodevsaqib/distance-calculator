package com.saqib.distancetracker

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class Trip(
    val start: Long, val meters: Double, val bike: Double, val walk: Double,
    val ms: Long, val topMps: Float, val reached: String
)

/** Metres travelled on or after a day. */
fun metersSince(trips: List<Trip>, from: LocalDate, zone: ZoneId) =
    trips.filter { !Instant.ofEpochMilli(it.start).atZone(zone).toLocalDate().isBefore(from) }.sumOf { it.meters }

/** Finished trips, newest first. */
class TripHistory(context: Context) {
    private val prefs = context.getSharedPreferences("history", Context.MODE_PRIVATE)

    fun all(): List<Trip> {
        val array = JSONArray(prefs.getString("trips", "[]"))
        return (0 until array.length()).map { i ->
            val o = array.getJSONObject(i)
            Trip(
                o.getLong("start"), o.getDouble("meters"), o.getDouble("bike"), o.getDouble("walk"),
                o.getLong("ms"), o.getDouble("top").toFloat(), o.getString("reached")
            )
        }
    }

    fun add(trip: Trip) {
        val array = JSONArray()
        for (t in (listOf(trip) + all()).take(1000)) {
            array.put(
                JSONObject().put("start", t.start).put("meters", t.meters).put("bike", t.bike)
                    .put("walk", t.walk).put("ms", t.ms).put("top", t.topMps.toDouble()).put("reached", t.reached)
            )
        }
        prefs.edit().putString("trips", array.toString()).apply()
    }
}
