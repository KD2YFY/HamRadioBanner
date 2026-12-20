package net.kd2yfy.hamradiobanner

import android.content.Context
import android.content.Intent
import kotlinx.coroutines.flow.MutableStateFlow
import net.kd2yfy.hamradiobanner.core.Release

/**
 * The Google Play build never installs anything itself: Google Play keeps the app up to date.
 * (The GitHub build's Updater downloads and installs new versions from GitHub releases.)
 */
object Updater {
    val status = MutableStateFlow<String?>(null)
    fun allowed(ctx: Context) = false
    fun permissionIntent(ctx: Context): Intent = Intent(Intent.ACTION_VIEW)
        .setData(android.net.Uri.parse("market://details?id=${ctx.packageName}"))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    fun install(ctx: Context, release: Release) {}
}
