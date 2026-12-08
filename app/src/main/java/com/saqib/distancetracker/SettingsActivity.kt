package com.saqib.distancetracker

import android.Manifest
import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.view.View
import android.widget.EditText
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class SettingsActivity : Activity() {
    private lateinit var settings: AppSettings
    private lateinit var mileage: EditText
    private lateinit var price: EditText
    private lateinit var key: EditText
    private lateinit var autoTrip: Switch

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        settings = AppSettings(this)
        mileage = findViewById(R.id.mileage)
        price = findViewById(R.id.price)
        key = findViewById(R.id.route_key)
        autoTrip = findViewById(R.id.auto_trip)
        if (settings.kmPerLitre > 0) mileage.setText(settings.kmPerLitre.toString())
        if (settings.pricePerLitre > 0) price.setText(settings.pricePerLitre.toString())
        key.setText(settings.routeKey)
        autoTrip.isChecked = settings.autoTrip
        findViewById<View>(R.id.back).setOnClickListener { finish() }
        findViewById<View>(R.id.battery).setOnClickListener { askBattery() }
        findViewById<View>(R.id.autostart).setOnClickListener { openAutoStart(this) }
        autoTrip.setOnClickListener {
            settings.autoTrip = autoTrip.isChecked
            if (autoTrip.isChecked && !AutoTrip.allowed(this)) askLocation() else AutoTrip.register(this)
            if (autoTrip.isChecked && AutoTrip.places(this).isEmpty()) toast(R.string.auto_needs_places)
        }
    }

    override fun onStart() {
        super.onStart()
        // The person may have changed a permission in the phone's settings.
        if (settings.autoTrip && AutoTrip.allowed(this)) AutoTrip.register(this)
        val power = getSystemService(PowerManager::class.java)
        findViewById<TextView>(R.id.battery_state).setText(
            if (power.isIgnoringBatteryOptimizations(packageName)) R.string.battery_ok else R.string.battery_limited
        )
    }

    override fun onStop() {
        settings.kmPerLitre = mileage.text.toString().toDoubleOrNull() ?: 0.0
        settings.pricePerLitre = price.text.toString().toDoubleOrNull() ?: 0.0
        settings.routeKey = key.text.toString().trim()
        super.onStop()
    }

    private fun granted(p: String) = checkSelfPermission(p) == PackageManager.PERMISSION_GRANTED

    private fun askLocation() {
        if (!granted(Manifest.permission.ACCESS_FINE_LOCATION)) {
            requestPermissions(
                arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION), LOCATION
            )
        } else if (Build.VERSION.SDK_INT >= 29) {
            toast(R.string.choose_all_the_time)
            requestPermissions(arrayOf(Manifest.permission.ACCESS_BACKGROUND_LOCATION), BACKGROUND)
        }
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<String>, results: IntArray) {
        super.onRequestPermissionsResult(code, permissions, results)
        when (code) {
            LOCATION -> if (granted(Manifest.permission.ACCESS_FINE_LOCATION) && !AutoTrip.allowed(this)) {
                askLocation()
            } else finishLocation()
            BACKGROUND -> finishLocation()
        }
    }

    private fun finishLocation() {
        if (!AutoTrip.allowed(this)) {
            settings.autoTrip = false
            autoTrip.isChecked = false
            toast(R.string.auto_denied)
        }
        AutoTrip.register(this)
    }

    private fun askBattery() = openBatterySettings(this)

    private fun toast(text: Int) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    private companion object {
        const val LOCATION = 1
        const val BACKGROUND = 2
    }
}
