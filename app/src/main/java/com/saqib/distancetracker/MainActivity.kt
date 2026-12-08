package com.saqib.distancetracker

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.net.Uri
import android.os.PowerManager
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.view.View
import android.provider.Settings
import android.widget.Button
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var distance: TextView
    private lateinit var today: TextView
    private lateinit var ring: RingView
    private lateinit var start: Button
    private lateinit var stop: Button
    private lateinit var store: TripStore
    private var askedBattery = false
    private val ticker = object : android.os.Handler(android.os.Looper.getMainLooper()), Runnable {
        // Moves the trip clock on even when no GPS reading arrives.
        override fun run() {
            if (TrackingService.isRunning) render()
            postDelayed(this, 30_000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        store = TripStore(this)
        status = findViewById(R.id.status)
        distance = findViewById(R.id.distance)
        today = findViewById(R.id.today)
        ring = findViewById(R.id.ring)
        start = findViewById(R.id.start)
        stop = findViewById(R.id.stop)
        start.setOnClickListener { onStartPressed() }
        findViewById<Button>(R.id.dashboard).setOnClickListener {
            startActivity(Intent(this, DashboardActivity::class.java))
        }
        findViewById<Button>(R.id.routes).setOnClickListener {
            startActivity(Intent(this, RoutesActivity::class.java))
        }
        findViewById<Button>(R.id.messages).setOnClickListener {
            startActivity(Intent(this, MessagesActivity::class.java))
        }
        findViewById<Button>(R.id.history).setOnClickListener {
            startActivity(Intent(this, HistoryActivity::class.java))
        }
        findViewById<View>(R.id.settings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<TextView>(R.id.greeting).setText(
            when (java.time.LocalTime.now().hour) {
                in 5..11 -> R.string.greeting_morning
                in 12..16 -> R.string.greeting_afternoon
                else -> R.string.greeting_evening
            }
        )
        checkForUpdate()
        stop.setOnClickListener {
            if (TrackingService.isRunning) TrackingService.stop(this) else store.finish(this)
            render()
        }
    }

    override fun onStart() {
        super.onStart()
        TrackingService.onChange = { render() }
        AutoTrip.register(this)
        render()
        ticker.run()
        showCrash()
    }

    override fun onStop() {
        TrackingService.onChange = null
        ticker.removeCallbacksAndMessages(null)
        super.onStop()
    }

    private fun onStartPressed() {
        if (!hasPreciseLocation()) {
            val wanted = mutableListOf(
                Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION
            )
            if (Build.VERSION.SDK_INT >= 33) wanted += Manifest.permission.POST_NOTIFICATIONS
            requestPermissions(wanted.toTypedArray(), 1)
            return
        }
        val manager = getSystemService(LocationManager::class.java)
        if (LocationManager.GPS_PROVIDER !in manager.allProviders) {
            toast(R.string.no_gps)
            return
        }
        if (!manager.isProviderEnabled(LocationManager.GPS_PROVIDER)) {
            toast(R.string.turn_on_location)
            startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            return
        }
        val power = getSystemService(PowerManager::class.java)
        if (!power.isIgnoringBatteryOptimizations(packageName) && !askedBattery) {
            askedBattery = true
            AlertDialog.Builder(this)
                .setTitle(R.string.battery_title)
                .setMessage(R.string.battery_message)
                .setPositiveButton(R.string.battery_allow) { _, _ -> askBattery() }
                .setNegativeButton(R.string.not_now) { _, _ -> onStartPressed() }
                .show()
            return
        }
        askedBattery = false
        TrackingService.start(this, resume = store.active)
    }

    private fun askBattery() = openBatterySettings(this)

    /** Shows a banner when a newer version is on GitHub. Checked once each time the app opens. */
    private fun checkForUpdate() {
        val info = packageManager.getPackageInfo(packageName, 0)
        @Suppress("DEPRECATION") // versionCode is the only one on Android 8.
        val installed = if (Build.VERSION.SDK_INT >= 28) info.longVersionCode.toInt() else info.versionCode
        kotlin.concurrent.thread {
            val update = Updates.check(installed)
            runOnUiThread { if (!isDestroyed) showUpdate(update) }
        }
    }

    private fun showUpdate(update: Update?) {
        val banner = findViewById<View>(R.id.update_banner)
        banner.visibility = if (update == null) View.GONE else View.VISIBLE
        update ?: return
        findViewById<TextView>(R.id.update_text).text = getString(R.string.update_available, update.name)
        findViewById<View>(R.id.update_go).setOnClickListener {
            toast(R.string.update_steps)
            Updates.download(this, update)
        }
    }

    private var offeredAutoStart = false

    /** Once per app opening: the phone stopped the trip, so point to its own auto-start screen. */
    private fun offerAutoStart() {
        if (offeredAutoStart) return
        offeredAutoStart = true
        AlertDialog.Builder(this)
            .setTitle(R.string.autostart_title)
            .setMessage(R.string.autostart_message)
            .setPositiveButton(R.string.autostart_open) { _, _ -> openAutoStart(this) }
            .setNegativeButton(R.string.not_now, null)
            .show()
    }

    private fun showCrash() {
        val crash = Diagnostics.crash(this) ?: return
        AlertDialog.Builder(this)
            .setTitle(R.string.crash_title)
            .setMessage(crash.take(1500))
            .setPositiveButton(R.string.copy) { _, _ ->
                getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText("Distance Tracker error", crash))
                Diagnostics.clearCrash(this)
                toast(R.string.copied)
            }
            .setNegativeButton(R.string.close) { _, _ -> Diagnostics.clearCrash(this) }
            .show()
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<String>, results: IntArray) {
        super.onRequestPermissionsResult(code, permissions, results)
        if (permissions.isEmpty()) return
        if (hasPreciseLocation()) onStartPressed() else toast(R.string.need_precise)
    }

    private fun hasPreciseLocation() =
        checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED

    private fun toast(text: Int) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    private fun render() {
        val running = TrackingService.isRunning
        val gpsOn = getSystemService(LocationManager::class.java)
            .isProviderEnabled(LocationManager.GPS_PROVIDER)
        status.setText(
            when {
                running && !gpsOn -> R.string.status_gps_off
                running && !TrackingService.hasFix -> R.string.status_waiting
                running -> R.string.status_tracking
                store.active -> R.string.status_interrupted
                store.hasTrip -> R.string.status_finished
                else -> R.string.status_ready
            }
        )
        if (!running && store.active) {
            Diagnostics.lastExit(this)?.let {
                status.text = getString(R.string.paused_because, getString(it))
                if (it == R.string.exit_stopped || it == R.string.exit_battery) offerAutoStart()
            }
        }
        distance.text = getString(R.string.number, store.tripMeters / 1000)
        today.text = getString(R.string.km, store.todayMeters / 1000)
        keepScreenOn(running)
        findViewById<TextView>(R.id.live_speed).apply {
            // A speed older than 10 s means the phone has stopped moving or lost GPS.
            val fresh = SystemClock.elapsedRealtime() - TrackingService.lastFixAt < 10_000
            text = getString(R.string.live_speed, if (running && fresh) TrackingService.speedMps * 3.6f else 0f)
        }
        val minutes = ((if (running) SystemClock.elapsedRealtime() - TrackingService.startedAt else store.tripMs) / 60_000).toInt()
        findViewById<TextView>(R.id.trip_time).text = getString(R.string.trip_clock, minutes / 60, minutes % 60)
        ring.active = running && gpsOn
        start.isEnabled = !running
        stop.isEnabled = running || store.active
        start.setText(if (!running && store.active) R.string.resume else R.string.start)
    }
}
