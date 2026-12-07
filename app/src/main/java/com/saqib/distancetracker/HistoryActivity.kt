package com.saqib.distancetracker

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.TemporalAdjusters

class HistoryActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_history)
        findViewById<View>(R.id.back).setOnClickListener { finish() }
    }

    override fun onStart() {
        super.onStart()
        val trips = TripHistory(this).all()
        val settings = AppSettings(this)
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now()
        val monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        card(R.id.card_week, R.string.week, getString(R.string.km, metersSince(trips, monday, zone) / 1000))
        card(R.id.card_month, R.string.month, getString(R.string.km, metersSince(trips, today.withDayOfMonth(1), zone) / 1000))
        findViewById<View>(R.id.empty).visibility = if (trips.isEmpty()) View.VISIBLE else View.GONE

        val list = findViewById<ViewGroup>(R.id.trips)
        list.removeAllViews()
        val format = DateTimeFormatter.ofPattern("d MMM yyyy, h:mm a")
        for (trip in trips.take(100)) {
            val row = layoutInflater.inflate(R.layout.trip_row, list, false)
            val date = Instant.ofEpochMilli(trip.start).atZone(zone).format(format)
            row.findViewById<TextView>(R.id.trip_title).text =
                if (trip.reached.isEmpty()) date else getString(R.string.trip_to, date, trip.reached)
            val minutes = (trip.ms / 60_000).toInt()
            val average = if (trip.ms > 0) trip.meters / (trip.ms / 1000.0) * 3.6 else 0.0
            val details = getString(
                R.string.trip_details, trip.meters / 1000, trip.bike / 1000, trip.walk / 1000, minutes, average
            )
            val cost = settings.fuelCost(trip.bike)
            row.findViewById<TextView>(R.id.trip_details).text =
                if (cost == null) details else details + "\n" + getString(R.string.trip_fuel, cost)
            list.addView(row)
        }
    }

    private fun card(id: Int, label: Int, value: String) {
        val card = findViewById<View>(id)
        card.findViewById<TextView>(R.id.card_label).setText(label)
        card.findViewById<TextView>(R.id.card_value).text = value
    }
}
