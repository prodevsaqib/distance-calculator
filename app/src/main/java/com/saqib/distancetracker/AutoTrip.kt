package com.saqib.distancetracker

import android.Manifest
import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.os.Build

/** Starts a trip when the phone leaves the office or flat. */
object AutoTrip {
    private const val RADIUS_M = 200f

    fun places(context: Context): List<TripAlerts.Place> {
        val prefs = context.getSharedPreferences("places", Context.MODE_PRIVATE)
        return listOfNotNull(
            TripAlerts.place(context.getString(R.string.office), prefs.getString("office", null)),
            TripAlerts.place(context.getString(R.string.flat), prefs.getString("flat", null))
        )
    }

    fun allowed(context: Context): Boolean {
        fun granted(p: String) = context.checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED
        return granted(Manifest.permission.ACCESS_FINE_LOCATION) &&
            (Build.VERSION.SDK_INT < 29 || granted(Manifest.permission.ACCESS_BACKGROUND_LOCATION))
    }

    @SuppressLint("MissingPermission") // checked by allowed()
    fun register(context: Context) {
        val manager = context.getSystemService(LocationManager::class.java)
        for (i in 0..1) manager.removeProximityAlert(intent(context, i))
        if (!AppSettings(context).autoTrip || !allowed(context)) return
        places(context).forEachIndexed { i, place ->
            manager.addProximityAlert(place.lat, place.lon, RADIUS_M, -1, intent(context, i))
        }
    }

    private fun intent(context: Context, i: Int): PendingIntent {
        // Mutable so the system can say whether the phone is entering or leaving.
        val mutable = if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0
        return PendingIntent.getBroadcast(
            context, 10 + i, Intent(context, PlaceReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or mutable
        )
    }

    fun notifyTap(context: Context, text: Int) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel("alerts", context.getString(R.string.alert_channel), NotificationManager.IMPORTANCE_HIGH)
        )
        val open = PendingIntent.getActivity(
            context, 3, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE
        )
        manager.notify(
            4,
            Notification.Builder(context, "alerts").setSmallIcon(R.drawable.ic_notification)
                .setContentTitle(context.getString(R.string.app_name)).setContentText(context.getString(text))
                .setContentIntent(open).setAutoCancel(true).build()
        )
    }
}

class PlaceReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (!intent.hasExtra(LocationManager.KEY_PROXIMITY_ENTERING)) return
        if (intent.getBooleanExtra(LocationManager.KEY_PROXIMITY_ENTERING, true)) return
        if (!AppSettings(context).autoTrip || !AutoTrip.allowed(context)) return
        if (TrackingService.isRunning || TripStore(context).active) return
        try {
            TrackingService.start(context, auto = true)
        } catch (e: RuntimeException) {
            AutoTrip.notifyTap(context, R.string.left_tap_to_start)
        }
    }
}

/** Place alerts are lost when the phone restarts or the app is updated. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = AutoTrip.register(context)
}
