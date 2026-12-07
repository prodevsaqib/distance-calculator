package com.saqib.distancetracker

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.EditText
import android.widget.Toast
import java.util.Locale
import kotlin.concurrent.thread

/** Saves the office and flat locations and opens the route between them in Google Maps. */
class RoutesActivity : Activity() {
    private val prefs by lazy { getSharedPreferences("places", Context.MODE_PRIVATE) }
    private lateinit var office: EditText
    private lateinit var flat: EditText
    private var pending: EditText? = null
    private var search: CancellationSignal? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_routes)
        office = findViewById(R.id.office)
        flat = findViewById(R.id.flat)
        office.setText(prefs.getString("office", ""))
        flat.setText(prefs.getString("flat", ""))
        click(R.id.back) { finish() }
        click(R.id.office_here) { useCurrentLocation(office) }
        click(R.id.flat_here) { useCurrentLocation(flat) }
        click(R.id.to_flat) { openRoute(office, flat) }
        click(R.id.to_office) { openRoute(flat, office) }
        click(R.id.compare_to_flat) { compare(office, flat) }
        click(R.id.compare_to_office) { compare(flat, office) }
    }

    override fun onStop() {
        save()
        search?.cancel()
        search = null
        super.onStop()
    }

    private fun click(id: Int, action: () -> Unit) =
        findViewById<View>(id).setOnClickListener { action() }

    private fun save() = prefs.edit()
        .putString("office", office.text.toString().trim())
        .putString("flat", flat.text.toString().trim())
        .apply().also { AutoTrip.register(this) }

    private fun compare(from: EditText, to: EditText) {
        save()
        val key = AppSettings(this).routeKey
        val a = from.text.toString().replace(" ", "")
        val b = to.text.toString().replace(" ", "")
        if (key.isEmpty()) {
            toast(R.string.need_key)
            return
        }
        if (TripAlerts.place("", a) == null || TripAlerts.place("", b) == null) {
            toast(R.string.need_coordinates)
            return
        }
        toast(R.string.checking_routes)
        thread {
            val routes = try {
                listOf("shortest", "fastest").map { it to RouteClient.fetch(key, a, b, it) }
            } catch (e: Exception) {
                null
            }
            runOnUiThread { if (!isFinishing && !isDestroyed) choose(routes, b) }
        }
    }

    private fun choose(routes: List<Pair<String, RouteInfo>>?, to: String) {
        if (routes == null) {
            toast(R.string.routes_failed)
            return
        }
        val items = routes.map { (type, route) ->
            getString(
                R.string.route_line,
                getString(if (type == "shortest") R.string.shortest else R.string.fastest),
                route.meters / 1000.0, route.seconds / 60, route.delaySeconds / 60
            )
        }
        AlertDialog.Builder(this).setTitle(R.string.choose_route)
            .setItems(items.toTypedArray()) { _, i ->
                val settings = AppSettings(this)
                settings.watchTo = to
                settings.watchType = routes[i].first
                val route = routes[i].second
                AlertDialog.Builder(this)
                    .setTitle(if (route.busy) R.string.traffic_title else R.string.route_clear)
                    .setMessage(
                        if (route.busy) getString(R.string.traffic_text, route.delaySeconds / 60)
                        else getString(R.string.route_watched)
                    )
                    .setPositiveButton(android.R.string.ok, null).show()
            }
            .setNegativeButton(android.R.string.cancel, null).show()
    }

    private fun openRoute(from: EditText, to: EditText) {
        val origin = from.text.toString().trim()
        val destination = to.text.toString().trim()
        if (origin.isEmpty() || destination.isEmpty()) {
            toast(R.string.add_both)
            return
        }
        val uri = Uri.parse("https://www.google.com/maps/dir/").buildUpon()
            .appendQueryParameter("api", "1")
            .appendQueryParameter("origin", origin)
            .appendQueryParameter("destination", destination)
            .appendQueryParameter("travelmode", "two-wheeler")
            .build()
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (e: ActivityNotFoundException) {
            toast(R.string.no_maps)
        }
    }

    private fun useCurrentLocation(field: EditText) {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) {
            pending = field
            requestPermissions(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), 1
            )
            return
        }
        val manager = getSystemService(LocationManager::class.java)
        val provider = if (Build.VERSION.SDK_INT >= 31 && LocationManager.FUSED_PROVIDER in manager.allProviders)
            LocationManager.FUSED_PROVIDER else LocationManager.GPS_PROVIDER
        if (provider !in manager.allProviders || !manager.isProviderEnabled(provider)) {
            toast(R.string.turn_on_location_routes)
            return
        }
        toast(R.string.finding_location)
        search?.cancel()
        val cancel = CancellationSignal().also { search = it }
        if (Build.VERSION.SDK_INT >= 30) {
            manager.getCurrentLocation(provider, cancel, mainExecutor) { fill(field, it) }
        } else {
            val listener = object : LocationListener {
                override fun onLocationChanged(location: Location) {
                    manager.removeUpdates(this)
                    if (!cancel.isCanceled) fill(field, location)
                }

                override fun onProviderEnabled(provider: String) = Unit
                override fun onProviderDisabled(provider: String) = Unit

                @Deprecated("Needed on old Android versions")
                override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit
            }
            manager.requestLocationUpdates(provider, 1000L, 0f, listener, Looper.getMainLooper())
            cancel.setOnCancelListener { manager.removeUpdates(listener) }
            Handler(Looper.getMainLooper()).postDelayed({
                if (search === cancel) {
                    search = null
                    cancel.cancel()
                    toast(R.string.location_not_found)
                }
            }, 30_000)
        }
    }

    private fun fill(field: EditText, location: Location?) {
        search = null
        if (location == null) {
            toast(R.string.location_not_found)
            return
        }
        field.setText(String.format(Locale.US, "%.6f,%.6f", location.latitude, location.longitude))
        save()
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<String>, results: IntArray) {
        super.onRequestPermissionsResult(code, permissions, results)
        val field = pending ?: return
        pending = null
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            useCurrentLocation(field)
        } else if (permissions.isNotEmpty()) {
            toast(R.string.need_precise_routes)
        }
    }

    private fun toast(text: Int) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()
}
