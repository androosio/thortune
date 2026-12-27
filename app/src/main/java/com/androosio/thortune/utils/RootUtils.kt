package com.androosio.thortune.utils

import android.content.Context
import android.content.pm.PackageManager
import android.util.Log
import com.androosio.thortune.AppSettings
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * Recursively copy a bundled asset (file or folder) into the app's private filesDir, keeping its
 * relative path. Returns true only if every file was copied, so the caller can tell a complete
 * staging from a partial one.
 */
fun copyAssetFolderToFilesDir(context: Context, assetPath: String): Boolean {
    // AssetManager has no "is directory" query: a path with children is a folder, anything else
    // is treated as a file (empty folders aren't packaged into an APK).
    val children = try {
        context.assets.list(assetPath)
    } catch (e: IOException) {
        null
    }
    if (children.isNullOrEmpty()) return copyAssetFileToFilesDir(context, assetPath)

    var ok = true
    for (child in children) {
        ok = copyAssetFolderToFilesDir(context, "$assetPath/$child") && ok
    }
    return ok
}

private fun copyAssetFileToFilesDir(context: Context, assetPath: String): Boolean = try {
    val outFile = File(context.filesDir, assetPath)
    outFile.parentFile?.mkdirs()
    // Write a sibling temp file and rename it into place rather than overwriting in place.
    // jdsp.enable.sh bind-mounts the staged audio_effects configs over the system ones and then
    // chowns/chcons the mount targets — which are these very files — to root, so after the engine
    // has been enabled once the app can no longer open them for writing. Replacing the directory
    // entry only needs write access to our own folder. (An active bind mount keeps the old file
    // until the next boot, when the script mounts the new one.)
    val tmpFile = File(outFile.parentFile, outFile.name + ".staging")
    context.assets.open(assetPath).use { input ->
        FileOutputStream(tmpFile).use { output -> input.copyTo(output) }
    }
    tmpFile.setReadable(true)
    tmpFile.setExecutable(true)
    if (!tmpFile.renameTo(outFile)) {
        tmpFile.delete()
        throw IOException("could not replace ${outFile.path}")
    }
    true
} catch (e: IOException) {
    Log.e("RootUtils", "Failed to stage asset $assetPath", e)
    false
}

/**
 * Stage the bundled assets into filesDir once per install or update, instead of on every process
 * start (the bundle is ~37 MB and this runs on the main thread, including for [BootReceiver]).
 *
 * The stamp combines the version code with the package's last-update time, so any (re)install —
 * including a debug build with an unchanged version — restages. It is only recorded after a
 * complete copy, so an interrupted or failed staging is retried on the next start, and a missing
 * staged folder (e.g. app data cleared) always restages.
 */
fun stageAssetsIfNeeded(context: Context) {
    val prefs = AppSettings.getSharedPrefs(context)
    val stamp = try {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        "${info.longVersionCode}:${info.lastUpdateTime}"
    } catch (e: PackageManager.NameNotFoundException) {
        null
    }
    val stagedDir = File(context.filesDir, RootUtils.subfolder)
    if (stamp != null && stagedDir.isDirectory && AppSettings.getStagedAssetsStamp(prefs) == stamp) return

    if (copyAssetFolderToFilesDir(context, RootUtils.subfolder) && stamp != null) {
        AppSettings.setStagedAssetsStamp(prefs, stamp)
    }
}

object RootUtils {

    private const val TAG = "RootUtils"

    /** Subfolder under filesDir where bundled assets are staged. */
    const val subfolder = "app"

    /** True when the manufacturer's "run script as root" PServer binder is available. */
    fun hasPServer(): Boolean {
        return RootExec().pServerAvailable
    }

    fun runRootCommand(context: Context, command: String): String? {
        Log.d(TAG, "running root command= $command")
        val result = RootExec().executeAsRoot(command)
        Log.d(TAG, "command finished with result: $result")
        return result.getOrNull()
    }

    /** Run one of the bundled support scripts (in assets/app/support/subscripts) as root. */
    fun runRootScript(context: Context, script: String): String? {
        val filespath = File(context.filesDir, subfolder).absolutePath
        val logpath = getLogFile(context)
        val cmd = "sh $filespath/support/subscripts/$script $filespath > $logpath"
        Log.d(TAG, "running root script with cmd= $cmd")
        val result = RootExec().executeAsRoot(cmd)
        Log.d(TAG, "$script finished with result: $result")
        return result.getOrNull()
    }
}
