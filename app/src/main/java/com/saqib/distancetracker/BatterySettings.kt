package com.saqib.distancetracker

import android.annotation.SuppressLint
import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.WindowManager
import android.widget.Toast

/**
 * Asks Android to let this app skip battery saving. The system shows its own Allow dialog, which also
 * puts the app in the battery list on phones where it was missing.
 */
@SuppressLint("BatteryLife") // A trip tracker must keep running with the screen off; only on the person's tap.
fun openBatterySettings(activity: Activity) {
    val app = Uri.parse("package:${activity.packageName}")
    try {
        activity.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, app))
    } catch (e: ActivityNotFoundException) {
        Toast.makeText(activity, R.string.battery_steps, Toast.LENGTH_LONG).show()
        try {
            activity.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        } catch (e: ActivityNotFoundException) {
            activity.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, app))
        }
    }
}

/** Keeps the screen awake while this screen is open and a trip is being counted. */
fun Activity.keepScreenOn(on: Boolean) {
    if (on) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
}
/**
 * Opens the phone maker's own auto-start or background screen. Phones such as Infinix, Tecno, itel,
 * Xiaomi, Oppo, Vivo and Huawei force stop apps with the screen off unless the person allows them here.
 */
fun openAutoStart(activity: Activity) {
    Toast.makeText(activity, R.string.autostart_steps, Toast.LENGTH_LONG).show()
    val screens = listOf(
        "com.transsion.phonemaster" to "com.cyin.himgr.autostart.AutoStartActivity",
        "com.miui.securitycenter" to "com.miui.permcenter.autostart.AutoStartManagementActivity",
        "com.coloros.safecenter" to "com.coloros.safecenter.permission.startup.StartupAppListActivity",
        "com.coloros.safecenter" to "com.coloros.safecenter.startupapp.StartupAppListActivity",
        "com.oplus.battery" to "com.oplus.startupapp.view.StartupAppListActivity",
        "com.vivo.permissionmanager" to "com.vivo.permissionmanager.activity.BgStartUpManagerActivity",
        "com.iqoo.secure" to "com.iqoo.secure.ui.phoneoptimize.AddWhiteListActivity",
        "com.huawei.systemmanager" to "com.huawei.systemmanager.startupmgr.ui.StartupNormalAppListActivity",
        "com.oneplus.security" to "com.oneplus.security.chainlaunch.view.ChainLaunchAppListActivity",
        "com.samsung.android.lool" to "com.samsung.android.sm.battery.ui.BatteryActivity",
    )
    for ((pkg, cls) in screens) {
        try {
            activity.startActivity(Intent().setComponent(ComponentName(pkg, cls)))
            return
        } catch (e: Exception) {
            // Not this phone maker; try the next one.
        }
    }
    activity.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${activity.packageName}"))
    )
}