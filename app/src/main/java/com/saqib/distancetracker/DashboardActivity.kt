package com.saqib.distancetracker

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import android.widget.TextView

/** Live figures for the current trip, or the last one when nothing is being tracked. */
class DashboardActivity : Activity() {
    private lateinit var store: TripStore
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            render()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_dashboard)
        store = TripStore(this)
        findViewById<View>(R.id.back).setOnClickListener { finish() }
        label(R.id.card_distance, R.string.dash_distance)
        label(R.id.card_bike, R.string.dash_bike)
        label(R.id.card_walk, R.string.dash_walk)
        label(R.id.card_today_bike, R.string.dash_today_bike)
        label(R.id.card_today_walk, R.string.dash_today_walk)
        label(R.id.card_time, R.string.dash_time)
        label(R.id.card_average, R.string.dash_average)
        label(R.id.card_top, R.string.dash_top)
        label(R.id.card_today, R.string.today_covered)
        label(R.id.card_gps, R.string.dash_gps)
        label(R.id.card_fuel, R.string.dash_fuel)
        label(R.id.card_today_fuel, R.string.dash_today_fuel)
    }

    override fun onStart() {
        super.onStart()
        tick.run()
    }

    override fun onStop() {
        handler.removeCallbacks(tick)
        super.onStop()
    }

    private fun label(card: Int, text: Int) =
        findViewById<View>(card).findViewById<TextView>(R.id.card_label).setText(text)

    private fun value(card: Int, text: String) {
        findViewById<View>(card).findViewById<TextView>(R.id.card_value).text = text
    }

    private fun fuel(cost: Double?) = if (cost == null) "–" else getString(R.string.rupees, cost)

    /** Each trip of today on its own row, numbered from the first, with the current one live. */
    private fun showTodayTrips(running: Boolean) {
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        val trips = TripHistory(this).all()
            .filter { Instant.ofEpochMilli(it.start).atZone(zone).toLocalDate() == today }.reversed()
        val list = findViewById<ViewGroup>(R.id.today_trips)
        list.removeAllViews()
        val time = DateTimeFormatter.ofPattern("h:mm a")
        fun row(title: String, details: String) {
            val row = layoutInflater.inflate(R.layout.trip_row, list, false)
            row.findViewById<TextView>(R.id.trip_title).text = title
            row.findViewById<TextView>(R.id.trip_details).text = details
            list.addView(row)
        }
        trips.forEachIndexed { i, trip ->
            val at = Instant.ofEpochMilli(trip.start).atZone(zone).format(time)
            val title = getString(R.string.trip_number, i + 1, at) +
                if (trip.reached.isEmpty()) "" else getString(R.string.to_place, trip.reached)
            row(title, getString(R.string.trip_short, trip.meters / 1000, trip.bike / 1000, trip.walk / 1000, (trip.ms / 60_000).toInt()))
        }
        if (running || store.active) {
            val at = Instant.ofEpochMilli(store.startedWall).atZone(zone).format(time)
            row(
                getString(if (running) R.string.trip_now else R.string.trip_paused, trips.size + 1, at),
                getString(R.string.trip_short, store.tripMeters / 1000, store.bikeMeters / 1000, store.walkMeters / 1000, (store.tripMs / 60_000).toInt())
            )
        }
        if (list.childCount == 0) row(getString(R.string.no_trips_today), "")
    }

    private fun render() {
        val running = TrackingService.isRunning
        keepScreenOn(running)
        val now = SystemClock.elapsedRealtime()
        val fresh = running && TrackingService.hasFix && now - TrackingService.lastFixAt < 10_000
        val ms = if (running) now - TrackingService.startedAt else store.tripMs
        val top = if (running) TrackingService.topSpeedMps else store.topSpeedMps
        val averageMps = if (ms > 0) store.tripMeters / (ms / 1000.0) else 0.0

        findViewById<TextView>(R.id.speed).text =
            getString(R.string.number1, if (fresh) TrackingService.speedMps * 3.6 else 0.0)
        findViewById<TextView>(R.id.live_status).setText(
            when {
                !running -> R.string.dash_stopped
                fresh && TrackingService.speedMps < 0.5f -> R.string.dash_still
                fresh && TrackingService.onBike -> R.string.dash_on_bike
                fresh -> R.string.dash_walking
                else -> R.string.status_waiting
            }
        )
        val seconds = ms / 1000
        value(R.id.card_distance, getString(R.string.km, store.tripMeters / 1000))
        value(R.id.card_bike, getString(R.string.km, store.bikeMeters / 1000))
        value(R.id.card_walk, getString(R.string.km, store.walkMeters / 1000))
        value(R.id.card_today_bike, getString(R.string.km, store.todayBikeMeters / 1000))
        value(R.id.card_today_walk, getString(R.string.km, store.todayWalkMeters / 1000))
        value(R.id.card_time, getString(R.string.hms, seconds / 3600, seconds / 60 % 60, seconds % 60))
        value(R.id.card_average, getString(R.string.kmh, averageMps * 3.6))
        value(R.id.card_top, getString(R.string.kmh, top * 3.6))
        val settings = AppSettings(this)
        value(R.id.card_fuel, fuel(settings.fuelCost(store.bikeMeters)))
        value(R.id.card_today_fuel, fuel(settings.fuelCost(store.todayBikeMeters)))
        value(R.id.card_today, getString(R.string.km, store.todayMeters / 1000))
        showTodayTrips(running)
        value(
            R.id.card_gps,
            if (fresh) getString(R.string.accuracy, TrackingService.accuracyM.toInt()) else "–"
        )
    }
}
