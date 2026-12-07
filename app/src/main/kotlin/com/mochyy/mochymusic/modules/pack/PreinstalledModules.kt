// the zip modules that come inside echo's own apk: they go in on the first start, and a newer bundled copy replaces them on update

package com.mochyy.mochymusic.modules.pack

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import org.json.JSONObject
import timber.log.Timber
import java.io.File
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

internal object PreinstalledModules {

    // bundled modules are trusted whatever signed their code, since they ship inside the apk
    private val ModuleAssets = listOf(
        "modules/pure_wave.zip",
        "modules/kanso.zip",
        "modules/qtide_tidal.zip",
    )

    // the hash of the bundled copy that went in, so an update only replaces the app's own copy
    private const val ShaKeyPrefix = "preinstalled_module_sha_"

    private const val MaxZipEntries = 200
    private const val MaxManifestBytes = 256 * 1024

    /** a bundled module waiting in the cache to be checked like a zip picked from the phone */
    data class Bundled(
        val id: String,
        val name: String,
        val sha256: String,
        val code: Boolean,
        val file: File,
    )

    /** the bundled modules that should go in now: missing ones nobody has, or a newer copy of one that came with the app */
    fun due(context: Context, prefs: SharedPreferences, installedIds: Set<String>): List<Bundled> {
        if (PreinstalledPacks.isChecked(context, prefs)) return emptyList()
        val dir = File(context.cacheDir, "module_preinstall").apply {
            deleteRecursively()
            mkdirs()
        }
        val ready = ArrayList<Bundled>(ModuleAssets.size)
        for (asset in ModuleAssets) {
            val manifest = runCatching { readManifest(context, asset) }.getOrNull()
            val id = manifest?.optString("id")?.trim().orEmpty()
            if (id.isBlank()) {
                Timber.w("The preinstalled module %s has no id", asset)
                continue
            }
            val sha = runCatching { sha256(context.assets.open(asset)) }.getOrElse {
                Timber.w(it, "Couldn't read the preinstalled module %s", asset)
                continue
            }
            val bundledSha = prefs.getString(ShaKeyPrefix + id, null)
            val installed = id in installedIds
            // theirs to keep: added by hand, or the bundled copy was removed on purpose
            if (bundledSha == null && installed) continue
            if (bundledSha != null && !installed) continue
            if (bundledSha != null && bundledSha.equals(sha, ignoreCase = true)) continue
            val file = File(dir, id.replace(Regex("[^A-Za-z0-9._-]"), "_") + ".zip")
            val copied = runCatching {
                context.assets.open(asset).use { input -> file.outputStream().use(input::copyTo) }
            }.isSuccess
            if (!copied) {
                file.delete()
                continue
            }
            ready.add(
                Bundled(
                    id = id,
                    name = manifest?.optString("name")?.ifBlank { id } ?: id,
                    sha256 = sha,
                    code = manifest?.optString("code")?.isNotBlank() == true,
                    file = file,
                ),
            )
        }
        return ready
    }

    /** records the bundled copy that went in; a later app update with a different copy replaces it */
    fun markInstalled(prefs: SharedPreferences, module: Bundled) {
        prefs.edit { putString(shaKey(module.id), module.sha256) }
    }

    /** the pref a bundled copy's hash is kept under; cleared when someone installs their own copy */
    fun shaKey(id: String): String = ShaKeyPrefix + id

    fun cleanup(context: Context) {
        File(context.cacheDir, "module_preinstall").deleteRecursively()
    }

    // the module's manifest.json, at the zip's root or in the one folder most zip tools wrap things in
    private fun readManifest(context: Context, asset: String): JSONObject? =
        context.assets.open(asset).use { raw ->
            ZipInputStream(raw.buffered()).use { zip ->
                val entry = generateSequence { zip.nextEntry }.take(MaxZipEntries).firstOrNull { entry ->
                    val parts = entry.name.trimStart('/').split('/')
                    !entry.isDirectory && parts.last() == "manifest.json" && parts.size <= 2 && parts.first() != "__MACOSX"
                } ?: return null
                val bytes = entry.readBytesCapped(MaxManifestBytes, zip) ?: return null
                runCatching { JSONObject(bytes.toString(Charsets.UTF_8)) }.getOrNull()
            }
        }

    private fun java.util.zip.ZipEntry.readBytesCapped(limit: Int, zip: ZipInputStream): ByteArray? {
        val out = java.io.ByteArrayOutputStream()
        val buffer = ByteArray(8 * 1024)
        while (true) {
            val read = zip.read(buffer)
            if (read < 0) break
            out.write(buffer, 0, read)
            if (out.size() > limit) return null
        }
        return out.toByteArray()
    }

    private fun sha256(input: InputStream): String = input.use { stream ->
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val read = stream.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }
}
