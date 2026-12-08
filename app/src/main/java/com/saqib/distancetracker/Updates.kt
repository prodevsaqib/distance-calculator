package com.saqib.distancetracker

import android.app.Activity
import android.content.Intent
import android.net.Uri
import org.json.JSONObject
import java.net.URL
import javax.net.ssl.HttpsURLConnection

/** A newer version published in the app's GitHub repository. */
class Update(val code: Int, val name: String, val url: String, val notes: String)

/**
 * Checks the app's GitHub repository for a newer version. Android only installs an update signed with the
 * same key as the installed app, so a changed download can't replace it.
 */
object Updates {
    private const val REPO = "https://github.com/prodevsaqib/distance-calculator/"
    private const val VERSION_FILE = "https://raw.githubusercontent.com/prodevsaqib/distance-calculator/main/version.json"

    /** Call off the main thread. Returns null when this version is the newest, or when offline. */
    fun check(installedCode: Int): Update? = try {
        val connection = URL(VERSION_FILE).openConnection() as HttpsURLConnection
        connection.connectTimeout = 10_000
        connection.readTimeout = 10_000
        connection.useCaches = false
        try {
            if (connection.responseCode != 200) null
            else parse(connection.inputStream.bufferedReader().use { it.readText() }, installedCode)
        } finally {
            connection.disconnect()
        }
    } catch (e: Exception) {
        null
    }

    /** Accepts only a newer version whose download is inside the app's own repository. */
    fun parse(json: String, installedCode: Int): Update? {
        val o = JSONObject(json)
        val update = Update(o.getInt("versionCode"), o.getString("versionName"), o.getString("url"), o.optString("notes"))
        return update.takeIf { it.code > installedCode && it.url.startsWith(REPO) }
    }

    /** Opens the download in the browser; the person then taps the file and Install. */
    fun download(activity: Activity, update: Update) =
        activity.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(update.url)))
}