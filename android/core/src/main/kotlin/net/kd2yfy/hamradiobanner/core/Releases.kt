package net.kd2yfy.hamradiobanner.core

import org.json.JSONArray

data class Release(val version: String, val date: String, val prerelease: Boolean, val page: String, val apk: String,
                   val assets: Map<String, String> = emptyMap())

/** Downloads for other devices from a release: Windows, macOS, Linux packages. */
fun Release.desktopDownloads(): List<Pair<String, String>> = listOf(
    "Windows" to { n: String -> n == "HamRadioBanner-Windows.zip" },
    "macOS" to { n: String -> n == "HamRadioBanner-macOS.zip" },
    "Linux .deb (Mint, Ubuntu, Debian)" to { n: String -> n.endsWith(".deb") },
    "Linux .rpm (Fedora)" to { n: String -> n.endsWith(".rpm") },
    "Arch Linux" to { n: String -> n.endsWith(".pkg.tar.zst") },
).mapNotNull { (label, match) -> assets.entries.firstOrNull { match(it.key) }?.let { label to it.value } }

const val RELEASES_URL = "https://api.github.com/repos/KD2YFY/HamRadioBanner/releases"

/** "v1.2.3" -> [1,2,3,0]; "1.3.0-beta.2" -> [1,3,0,-1,2], which sorts below the final 1.3.0. */
fun versionKey(v: String): List<Int> {
    val m = Regex("""^[vV]?(\d+(?:\.\d+)*)(?:-[A-Za-z]*\.?(\d*))?$""").find(v.trim()) ?: return emptyList()
    val nums = m.groupValues[1].split(".").map { it.toInt() }
    return if ("-" in v) nums + listOf(-1, m.groupValues[2].toIntOrNull() ?: 0) else nums + 0
}

fun compareVersions(a: String, b: String): Int {
    val x = versionKey(a); val y = versionKey(b)
    for (i in 0 until maxOf(x.size, y.size)) {
        val c = (x.getOrNull(i) ?: Int.MIN_VALUE).compareTo(y.getOrNull(i) ?: Int.MIN_VALUE)
        if (c != 0) return c
    }
    return 0
}

/** Recent releases, newest first, each with its Android APK link (if it has one). */
fun fetchReleases(fetch: Fetcher = Http, limit: Int = 15): List<Release> {
    val arr = JSONArray(fetch.text("$RELEASES_URL?per_page=$limit", mapOf("Accept" to "application/vnd.github+json")))
    return (0 until arr.length()).map { arr.getJSONObject(it) }.filter { !it.optBoolean("draft") }.map { r ->
        val assets = r.optJSONArray("assets") ?: JSONArray()
        val apk = (0 until assets.length()).map { assets.getJSONObject(it) }
            .firstOrNull { it.optString("name").endsWith(".apk") }?.optString("browser_download_url") ?: ""
        val all = (0 until assets.length()).map { assets.getJSONObject(it) }
            .associate { it.optString("name") to it.optString("browser_download_url") }
        Release(r.optString("tag_name"), r.optString("published_at").take(10), r.optBoolean("prerelease"),
            r.optString("html_url"), apk, all)
    }.sortedWith { a, b -> compareVersions(b.version, a.version) }
}

/** The newest release with an APK that's newer than [installed], or null. */
fun newerRelease(releases: List<Release>, installed: String, includeTest: Boolean): Release? =
    releases.firstOrNull { it.apk.isNotEmpty() && (includeTest || !it.prerelease) && compareVersions(it.version, installed) > 0 }
