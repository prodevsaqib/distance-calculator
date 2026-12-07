package com.saqib.distancetracker

import android.content.Context

class AppSettings(context: Context) {
    private val prefs = context.getSharedPreferences("settings", Context.MODE_PRIVATE)

    var kmPerLitre: Double
        get() = prefs.getFloat("kmPerLitre", 0f).toDouble()
        set(value) = prefs.edit().putFloat("kmPerLitre", value.toFloat()).apply()
    var pricePerLitre: Double
        get() = prefs.getFloat("price", 0f).toDouble()
        set(value) = prefs.edit().putFloat("price", value.toFloat()).apply()
    var autoTrip: Boolean
        get() = prefs.getBoolean("autoTrip", false)
        set(value) = prefs.edit().putBoolean("autoTrip", value).apply()
    var routeKey: String
        get() = prefs.getString("routeKey", "")!!
        set(value) = prefs.edit().putString("routeKey", value).apply()

    /** Route watched for traffic during a trip, as "lat,lon" and a TomTom route type. */
    var watchTo: String
        get() = prefs.getString("watchTo", "")!!
        set(value) = prefs.edit().putString("watchTo", value).apply()
    var watchType: String
        get() = prefs.getString("watchType", "shortest")!!
        set(value) = prefs.edit().putString("watchType", value).apply()

    /** Fuel cost of a bike distance, or null until mileage and price are set. */
    fun fuelCost(bikeMeters: Double): Double? =
        if (kmPerLitre > 0 && pricePerLitre > 0) bikeMeters / 1000 / kmPerLitre * pricePerLitre else null
}
