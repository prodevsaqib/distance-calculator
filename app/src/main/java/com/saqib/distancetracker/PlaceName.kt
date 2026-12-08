package com.saqib.distancetracker

import android.content.Context
import android.location.Address
import android.location.Geocoder
import java.util.Locale

/** Turns a position into a short area name, such as "Gulberg III, Lahore", using the phone's own lookup. */
object PlaceName {
    /** Needs internet. Returns null when offline or when the phone has no lookup service. Call off the main thread. */
    fun lookup(context: Context, lat: Double, lon: Double): String? {
        if (!Geocoder.isPresent()) return null
        return try {
            @Suppress("DEPRECATION") // The newer callback version only exists from Android 13.
            val address = Geocoder(context, Locale.getDefault()).getFromLocation(lat, lon, 1)?.firstOrNull()
            address?.let { short(it) }
        } catch (e: Exception) {
            null
        }
    }

    private fun short(a: Address) = join(listOf(a.thoroughfare, a.subLocality, a.locality ?: a.subAdminArea))

    /** The street, area and city that are known, without repeats, joined with commas. */
    fun join(parts: List<String?>): String? =
        parts.mapNotNull { it?.trim()?.takeIf(String::isNotEmpty) }
            .distinct()
            .joinToString(", ")
            .takeIf { it.isNotEmpty() }
}