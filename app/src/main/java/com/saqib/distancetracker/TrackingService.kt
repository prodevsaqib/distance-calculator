package com.saqib.distancetracker

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import java.util.Locale
import kotlin.concurrent.thread

class TrackingService : Service(), LocationListener {
    private lateinit var counter: DistanceCounter
    private lateinit var splitter: ModeSplitter
    private lateinit var alerts: TripAlerts
    private lateinit var store: TripStore
    private lateinit var settings: AppSettings
    private lateinit var locationManager: LocationManager
    private var wakeLock: PowerManager.WakeLock? = null
    private val handler = Handler(Looper.getMainLooper())
    private var here: Location? = null
    private var wasBusy = false

    override fun onBind(intent: Intent?): IBinder? = null

    @SuppressLint("MissingPermission") // a refusal is caught below
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (isRunning) return START_STICKY
        store = TripStore(this)
        settings = AppSettings(this)
        // No intent means the system restarted the app in the middle of a trip.
        val resume = intent == null || intent.getBooleanExtra(RESUME, false)
        if (resume && !store.active) {
            stopSelf()
            return START_NOT_STICKY
        }
        counter = DistanceCounter(if (resume) store.tripMeters else 0.0)
        // A point from before a phone restart has a clock time from the future; it can't be used.
        store.point()?.takeIf { resume && it.third <= SystemClock.elapsedRealtime() }?.let {
            counter.resumeFrom(it.first, it.second, it.third)
        }
        splitter = if (resume) ModeSplitter(store.walkMeters, store.bikeMeters) else ModeSplitter()
        alerts = TripAlerts(AutoTrip.places(this), counter.meters)
        locationManager = getSystemService(LocationManager::class.java)
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL, getString(R.string.channel_name), NotificationManager.IMPORTANCE_LOW)
        )
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                startForeground(NOTIFICATION_ID, notification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION)
            } else {
                startForeground(NOTIFICATION_ID, notification())
            }
            locationManager.requestLocationUpdates(
                LocationManager.GPS_PROVIDER, 2000L, 0f, this, Looper.getMainLooper()
            )
        } catch (e: RuntimeException) {
            // Android may refuse a restart from the background. The trip is kept until it is resumed.
            AutoTrip.notifyTap(this, if (resume) R.string.paused_tap_to_resume else R.string.left_tap_to_start)
            stopSelf()
            return START_NOT_STICKY
        }
        // Released in onDestroy. Keeps counting while the screen is off.
        wakeLock = getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "DistanceTracker:trip")
            .apply { acquire() }
        if (!resume) {
            store.startTrip()
            MessageStore(this).latest = ""
        }
        isRunning = true
        hasFix = false
        startedAt = SystemClock.elapsedRealtime() - store.tripMs
        speedMps = 0f
        topSpeedMps = store.topSpeedMps
        onBike = false
        if (intent?.getBooleanExtra(AUTO, false) == true) {
            // Leaving was probably a GPS mistake if the phone is still near the place.
            handler.postDelayed({ if (counter.meters < 200) stopSelf() }, 10 * 60_000L)
        }
        handler.postDelayed(trafficCheck, 60_000L)
        onChange?.invoke()
        return START_STICKY
    }

    override fun onLocationChanged(location: Location) {
        if (!location.hasAccuracy()) return
        val added = counter.add(
            location.latitude, location.longitude, location.accuracy,
            location.elapsedRealtimeNanos / 1_000_000
        )
        if (counter.hasFix) hasFix = true
        val accurate = location.accuracy <= DistanceCounter.MAX_ACCURACY_M
        if (accurate) {
            here = location
            lastFixAt = SystemClock.elapsedRealtime()
            accuracyM = location.accuracy
            speedMps = if (location.hasSpeed()) location.speed else 0f
            topSpeedMps = maxOf(topSpeedMps, speedMps)
        }
        if (added > 0) {
            splitter.add(added, counter.stepSeconds)
            onBike = splitter.onBike
            store.save(counter.meters, added, splitter.walkMeters, splitter.bikeMeters)
            store.savePoint(location.latitude, location.longitude, location.elapsedRealtimeNanos / 1_000_000)
            saveStats()
            getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification())
        }
        if (accurate) {
            alerts.update(counter.meters, location.latitude, location.longitude)?.let { announce(it, location) }
        }
        onChange?.invoke()
    }

    private fun announce(alert: TripAlerts.Alert, location: Location) {
        if (alert is TripAlerts.Alert.Distance) {
            thread {
                val place = PlaceName.lookup(this, location.latitude, location.longitude)
                val text = if (place != null) getString(R.string.message_km_place, alert.km, place)
                else getString(R.string.message_km, alert.km, coordinates(location))
                handler.post { if (isRunning) share(text) }
            }
            return
        }
        alert as TripAlerts.Alert.Arrived
        share(getString(R.string.message_arrived, alert.place, counter.meters / 1000))
        store.reached = alert.place
        if (settings.autoTrip) handler.post { stopSelf() }
    }

    /** Saves the message for the Messages screen and tells the person it is ready to send. */
    private fun share(text: String) {
        val messages = MessageStore(this)
        messages.latest = text
        if (messages.numbers.isNotEmpty()) {
            notifyAlert(ALERT_ID, getString(R.string.alert_title), text, MessagesActivity::class.java)
        }
    }

    private val trafficCheck = object : Runnable {
        override fun run() {
            handler.postDelayed(this, 10 * 60_000L)
            val from = here ?: return
            val key = settings.routeKey
            val to = settings.watchTo
            val type = settings.watchType
            if (key.isEmpty() || to.isEmpty()) return
            thread {
                val route = try {
                    RouteClient.fetch(key, coordinates(from), to, type)
                } catch (e: Exception) {
                    return@thread // no internet now; the next check tries again
                }
                handler.post {
                    if (isRunning && route.busy && !wasBusy) {
                        notifyAlert(
                            TRAFFIC_ID, getString(R.string.traffic_title),
                            getString(R.string.traffic_text, route.delaySeconds / 60), RoutesActivity::class.java
                        )
                    }
                    wasBusy = route.busy
                }
            }
        }
    }

    private fun notifyAlert(id: Int, title: String, text: String, screen: Class<*>) {
        val manager = getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel("alerts", getString(R.string.alert_channel), NotificationManager.IMPORTANCE_HIGH)
        )
        val open = PendingIntent.getActivity(this, id, Intent(this, screen), PendingIntent.FLAG_IMMUTABLE)
        manager.notify(
            id,
            Notification.Builder(this, "alerts")
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(title)
                .setContentText(text)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
        )
    }

    private fun coordinates(location: Location) =
        String.format(Locale.US, "%.6f,%.6f", location.latitude, location.longitude)

    override fun onProviderEnabled(provider: String) { onChange?.invoke() }
    override fun onProviderDisabled(provider: String) { onChange?.invoke() }

    // Android 8 to 10 still calls this and crashes without it.
    @Deprecated("Needed on old Android versions")
    override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) = Unit

    override fun onDestroy() {
        handler.removeCallbacksAndMessages(null)
        if (isRunning) {
            locationManager.removeUpdates(this)
            saveStats()
            store.finish(this)
        }
        wakeLock?.release()
        isRunning = false
        onChange?.invoke()
        super.onDestroy()
    }

    private fun saveStats() = store.saveStats(SystemClock.elapsedRealtime() - startedAt, topSpeedMps)

    private fun notification(): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(getString(R.string.status_tracking))
            .setContentText(getString(R.string.km, counter.meters / 1000))
            .setContentIntent(open)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .build()
    }

    companion object {
        private const val CHANNEL = "trip"
        private const val RESUME = "resume"
        private const val AUTO = "auto"
        private const val NOTIFICATION_ID = 1
        private const val ALERT_ID = 2
        private const val TRAFFIC_ID = 5

        var isRunning = false
            private set
        var hasFix = false
            private set
        var onBike = false
            private set
        var startedAt = 0L
            private set
        var lastFixAt = 0L
            private set
        var accuracyM = 0f
            private set
        var speedMps = 0f
            private set
        var topSpeedMps = 0f
            private set
        var onChange: (() -> Unit)? = null

        fun start(context: Context, resume: Boolean = false, auto: Boolean = false) {
            context.startForegroundService(
                Intent(context, TrackingService::class.java).putExtra(RESUME, resume).putExtra(AUTO, auto)
            )
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, TrackingService::class.java))
        }
    }
}
