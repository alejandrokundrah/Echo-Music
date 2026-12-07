// the packs that come inside echo's own apk: they go in on the first start and again when an update brings a newer copy

package com.mochyy.mochymusic.modules.pack

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import timber.log.Timber

internal object PreinstalledPacks {

    // bundled packs are trusted whatever signed them, since they ship inside the apk
    private val PackAssets = listOf(
        "packs/mochy-essentials.mochypck",
        "packs/mochy-spotify.mochypck",
    )

    // the apk install this was last looked at for, so a normal start doesn't copy and hash 6 mb again
    private const val CheckedKey = "preinstalled_checked_for"

    /** true once this exact apk install has already been looked at */
    fun isChecked(context: Context, prefs: SharedPreferences): Boolean =
        prefs.getLong(CheckedKey, 0L) == installStamp(context)

    /** the bundled packs when they should go in now: missing, or an older preinstalled copy; never over a copy someone added themselves */
    fun due(context: Context, prefs: SharedPreferences): List<PreparedPack> {
        if (isChecked(context, prefs)) return emptyList()
        val saved = MochyPackManager.savedPacks(prefs)
        val savedIds = saved.map { it.packId }.toSet()
        val ready = ArrayList<PreparedPack>(PackAssets.size)
        val seen = HashSet<String>(savedIds)
        for (asset in PackAssets) {
            when (val outcome = MochyPackManager.checkPreinstalled(context, asset, seen)) {
                is PackCheckOutcome.Ready -> {
                    val prepared = outcome.prepared
                    val current = saved.firstOrNull { it.packId == prepared.index.packId }
                    val wanted = current == null || (current.preinstalled && !current.packSha256.equals(prepared.packSha256, ignoreCase = true))
                    if (wanted) {
                        ready.add(prepared)
                        seen.add(prepared.index.packId)
                    } else {
                        prepared.stagedFile.delete()
                    }
                }
                is PackCheckOutcome.Invalid -> {
                    // the file in the apk won't change until the next update, so there's no point trying again on every start
                    Timber.w("The preinstalled pack %s didn't pass its checks: %s", asset, outcome.reason)
                }
            }
        }
        return ready
    }

    /** called once every bundled pack has been looked at, so the next start skips the check */
    fun markChecked(context: Context, prefs: SharedPreferences) {
        prefs.edit { putLong(CheckedKey, installStamp(context)) }
    }

    // changes on every install and update of the apk, debug builds included, unlike the version code
    private fun installStamp(context: Context): Long = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
    }.getOrDefault(0L)
}
