// keeps one bad module from locking people out of the app: a module that was just turned on stays on probation until the app has run a while with it on,
// and if the app crashes in that time the module is turned back off before anything loads on the next start

package com.mochyy.mochymusic.modules

import android.app.ActivityManager
import android.app.ApplicationExitInfo
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.core.content.edit

internal object ModuleCrashGuard {
    private const val PrefsName = "source_modules"
    private const val UnprovenKey = "unproven_modules"
    private const val CrashedKey = "last_exit_crashed"
    private const val TurnedOffKey = "auto_disabled_modules"

    /** how long the app has to run with a new module on before the module counts as safe */
    const val StableAfterMs = 30_000L

    /** a module that was just turned on, written to disk right away because the crash can come before anything else is saved */
    fun probation(prefs: SharedPreferences, id: String) {
        prefs.edit(commit = true) { putStringSet(UnprovenKey, unproven(prefs) + id) }
    }

    /** the app ran long enough with these on, so they are trusted from here */
    fun trusted(prefs: SharedPreferences) {
        if (prefs.contains(UnprovenKey) || prefs.getBoolean(CrashedKey, false)) {
            prefs.edit(commit = true) {
                remove(UnprovenKey)
                remove(CrashedKey)
            }
        }
    }

    fun unproven(prefs: SharedPreferences): Set<String> = prefs.getStringSet(UnprovenKey, null).orEmpty().toSet()

    /** called by the crash handler as the app goes down; only matters while a module is on probation */
    fun noteCrash(context: Context) {
        val prefs = context.getSharedPreferences(PrefsName, Context.MODE_PRIVATE)
        if (unproven(prefs).isNotEmpty()) prefs.edit(commit = true) { putBoolean(CrashedKey, true) }
    }

    /** at the start of the app: if the last run crashed with modules on probation, they go off. Returns the ones turned off */
    fun recover(context: Context, prefs: SharedPreferences): List<String> {
        // a crash in native code never reaches the crash handler, so the system's own record of how the last run ended counts too
        val crashed = prefs.getBoolean(CrashedKey, false) || (unproven(prefs).isNotEmpty() && lastRunEndedBadly(context))
        if (!crashed) return emptyList()
        val suspects = unproven(prefs)
        prefs.edit(commit = true) {
            remove(CrashedKey)
            remove(UnprovenKey)
            suspects.forEach { putBoolean("enabled_$it", false) }
            if (suspects.isNotEmpty()) putStringSet(TurnedOffKey, suspects)
        }
        return suspects.toList()
    }

    private fun lastRunEndedBadly(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return false
        return runCatching {
            val manager = context.getSystemService(ActivityManager::class.java)
            val last = manager.getHistoricalProcessExitReasons(context.packageName, 0, 1).firstOrNull() ?: return false
            last.reason == ApplicationExitInfo.REASON_CRASH ||
                last.reason == ApplicationExitInfo.REASON_CRASH_NATIVE ||
                last.reason == ApplicationExitInfo.REASON_ANR
        }.getOrDefault(false)
    }

    /** the same step for a module whose switch threw while the app was still running */
    fun turnOff(prefs: SharedPreferences, id: String) {
        prefs.edit(commit = true) {
            putBoolean("enabled_$id", false)
            putStringSet(UnprovenKey, unproven(prefs) - id)
        }
    }
}
