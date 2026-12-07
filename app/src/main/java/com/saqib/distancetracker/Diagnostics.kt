package com.saqib.distancetracker

import android.app.ActivityManager
import android.app.Application
import android.app.ApplicationExitInfo
import android.content.Context
import android.os.Build

/** Keeps a note of app errors, so a stopped trip can be explained. */
class TrackerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            // commit, not apply: the process ends right after this.
            getSharedPreferences("diagnostics", MODE_PRIVATE).edit()
                .putString("crash", "v${BuildConfigInfo.version(this)}\n" + error.stackTraceToString().take(4000))
                .commit()
            previous?.uncaughtException(thread, error)
        }
    }
}

object BuildConfigInfo {
    fun version(context: Context): String =
        context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"
}

object Diagnostics {
    fun crash(context: Context) =
        context.getSharedPreferences("diagnostics", Context.MODE_PRIVATE).getString("crash", null)

    fun clearCrash(context: Context) =
        context.getSharedPreferences("diagnostics", Context.MODE_PRIVATE).edit().remove("crash").apply()

    /** Why Android last ended the app, in plain words, or null before Android 11. */
    fun lastExit(context: Context): Int? {
        if (Build.VERSION.SDK_INT < 30) return null
        val info = context.getSystemService(ActivityManager::class.java)
            .getHistoricalProcessExitReasons(context.packageName, 0, 1).firstOrNull() ?: return null
        return when (info.reason) {
            ApplicationExitInfo.REASON_CRASH, ApplicationExitInfo.REASON_CRASH_NATIVE,
            ApplicationExitInfo.REASON_ANR -> R.string.exit_crash
            ApplicationExitInfo.REASON_LOW_MEMORY -> R.string.exit_memory
            ApplicationExitInfo.REASON_USER_REQUESTED, ApplicationExitInfo.REASON_USER_STOPPED -> R.string.exit_stopped
            ApplicationExitInfo.REASON_PERMISSION_CHANGE -> R.string.exit_permission
            else -> R.string.exit_battery
        }
    }
}
