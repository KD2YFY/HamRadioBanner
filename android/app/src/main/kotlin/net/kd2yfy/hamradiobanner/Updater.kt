package net.kd2yfy.hamradiobanner

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.IntentCompat
import kotlinx.coroutines.flow.MutableStateFlow
import net.kd2yfy.hamradiobanner.core.Release
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Updates the app from its GitHub releases: downloads the new APK and hands it to Android's
 * installer. On Android 12+, once the app has installed an update itself, later updates need no
 * confirmation; otherwise Android shows a one-tap "Update" prompt.
 */
object Updater {
    /** What's happening, for the display: "Downloading v1.8.0…", or a problem to show. */
    val status = MutableStateFlow<String?>(null)

    /** Android asks once whether this app may install apps ("Install unknown apps"). */
    fun allowed(ctx: Context) = Build.VERSION.SDK_INT < 26 || ctx.packageManager.canRequestPackageInstalls()

    fun permissionIntent(ctx: Context) = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
        Uri.parse("package:${ctx.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    /** Download and install [release]. Call off the main thread. */
    fun install(ctx: Context, release: Release) {
        val apk = File(ctx.cacheDir, "update.apk")
        try {
            status.value = "Downloading ${release.version}…"
            val conn = URL(release.apk).openConnection() as HttpURLConnection
            conn.connectTimeout = 20_000; conn.readTimeout = 60_000
            conn.instanceFollowRedirects = true
            if (conn.responseCode !in 200..299) throw java.io.IOException("download failed (HTTP ${conn.responseCode})")
            conn.inputStream.use { input -> apk.outputStream().use { input.copyTo(it) } }
            // An APK is a zip file: refuse anything else (an error page, a cut-off download).
            val magic = apk.inputStream().use { it.readNBytes2(2) }
            if (apk.length() < 500_000 || !(magic[0] == 'P'.code.toByte() && magic[1] == 'K'.code.toByte()))
                throw java.io.IOException("the download wasn't a complete app file")

            status.value = "Installing ${release.version}…"
            val installer = ctx.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
            params.setAppPackageName(ctx.packageName)
            if (Build.VERSION.SDK_INT >= 31) params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            val id = installer.createSession(params)
            installer.openSession(id).use { session ->
                session.openWrite("update.apk", 0, apk.length()).use { out ->
                    apk.inputStream().use { it.copyTo(out) }
                    session.fsync(out)
                }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                val done = PendingIntent.getBroadcast(ctx, id, Intent(ctx, InstallReceiver::class.java), flags)
                session.commit(done.intentSender)
            }
        } catch (e: Exception) {
            status.value = "Update failed: ${e.message}"
        }
    }

    private fun java.io.InputStream.readNBytes2(n: Int): ByteArray {
        val b = ByteArray(n); var got = 0
        while (got < n) { val r = read(b, got, n - got); if (r < 0) break; got += r }
        return b
    }
}

/** Hears back from Android's installer: show its confirmation prompt if needed, or report a problem. */
class InstallReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                IntentCompat.getParcelableExtra(intent, Intent.EXTRA_INTENT, Intent::class.java)?.let {
                    ctx.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                }
            }
            PackageInstaller.STATUS_SUCCESS -> Updater.status.value = null
            else -> {
                val msg = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "unknown problem"
                Updater.status.value = if ("signatures" in msg.lowercase() || "conflict" in msg.lowercase())
                    "Update failed: this version is signed differently. Uninstall the app once, then install the new version."
                else "Update failed: $msg"
            }
        }
    }
}

/** After an update, try to bring the shack display straight back (Android may not allow it). */
class UpdatedReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        runCatching {
            ctx.startActivity(Intent(ctx, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }
    }
}
