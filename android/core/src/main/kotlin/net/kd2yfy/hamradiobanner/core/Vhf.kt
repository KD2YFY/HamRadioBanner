package net.kd2yfy.hamradiobanner.core

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

/** VHF outlook: "AURORA WATCH - monitor 6m/2m to the north" plus the numbers behind it. */
data class VhfOutlook(val text: String, val rating: Rating, val detail: String)

// NOAA aurora model + 30-minute average Bz, pre-digested by KD2YFY.net (functions/api/aurora.js).
const val AURORA_URL = "https://kd2yfy.net/api/aurora"
const val KP_FORECAST_URL = "https://services.swpc.noaa.gov/products/noaa-planetary-k-index-forecast.json"

/** Sun's elevation in degrees (same formula as KD2YFY.net/solar and the desktop app). */
fun sunElevation(atUtc: ZonedDateTime, lat: Double, lon: Double): Double {
    val rad = Math.PI / 180
    val d = atUtc.toEpochSecond() / 86400.0 - 10957.5
    val g = (357.529 + 0.98560028 * d) * rad
    val q = 280.459 + 0.98564736 * d
    val l = (q + 1.915 * sin(g) + 0.020 * sin(2 * g)) * rad
    val e = (23.439 - 0.00000036 * d) * rad
    val ra = atan2(cos(e) * sin(l), cos(l)) / rad
    val dec = asin(sin(e) * sin(l))
    val gmst = (18.697374558 + 24.06570982441908 * d) % 24
    val ha = (gmst * 15 + lon - ra) * rad
    return asin(sin(lat * rad) * sin(dec) + cos(lat * rad) * cos(dec) * cos(ha)) / rad
}

/** The rules from KD2YFY.net/solar. */
fun vhfStatus(k: Double?, sfi: Double?, wind: Double?, bz30: Double?, auroraNorth: Double?, kpForecast: Double?,
              isDay: Boolean, now: ZonedDateTime): Pair<String, Rating> {
    val kk = k ?: 0.0
    val bz = bz30 ?: Double.POSITIVE_INFINITY
    val north = auroraNorth ?: -1.0
    val fc = kpForecast ?: 0.0
    if (kk >= 6 || north >= 20 || (kk >= 5 && bz <= -10)) return "AURORA LIKELY - beam north on 6m/2m" to Rating.AURORA
    if (kk >= 5 || north >= 5 || bz <= -8 || (bz <= -5 && (wind ?: 0.0) >= 500) || fc >= 6)
        return "AURORA WATCH - monitor 6m/2m to the north" to Rating.AURORA_WATCH
    val m = now.monthValue
    if ((m >= 9 || m <= 4) && (sfi ?: 0.0) >= 150 && isDay) return "POSSIBLE 6M F2 - check 50.313 FT8" to Rating.GOOD
    if (m in 5..8) return "E-SKIP SEASON - watch 6m & 10m" to Rating.ES_SEASON
    if ((m == 12 && now.dayOfMonth >= 15) || (m == 1 && now.dayOfMonth <= 15))
        return "FLAT / TROPO - winter Es peak, short 6m openings" to Rating.DIM
    return "FLAT / TROPO" to Rating.DIM
}

/** NOAA's highest predicted Kp in the next 24 hours, with its time. */
fun kpForecastMax(fetch: Fetcher = Http, now: ZonedDateTime = ZonedDateTime.now(ZoneOffset.UTC)): Pair<Double, ZonedDateTime>? {
    val arr = JSONArray(fetch.text(KP_FORECAST_URL))
    // Either rows with a header row, or a list of objects.
    val rows: List<Map<String, Any?>> = if (arr.length() > 0 && arr.get(0) is JSONArray) {
        val header = arr.getJSONArray(0).let { h -> (0 until h.length()).map { h.getString(it).lowercase() } }
        (1 until arr.length()).map { i -> val r = arr.getJSONArray(i); header.indices.associate { header[it] to r.opt(it) } }
    } else (0 until arr.length()).map { i -> val o = arr.getJSONObject(i); o.keys().asSequence().associate { it.lowercase() to o.opt(it) } }
    var best: Pair<Double, ZonedDateTime>? = null
    val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    for (r in rows) {
        if (r["observed"]?.toString() != "predicted") continue
        val kp = r["kp"]?.toString()?.toDoubleOrNull() ?: continue
        val t = runCatching { LocalDateTime.parse(r["time_tag"].toString().take(19).replace('T', ' '), fmt).atZone(ZoneOffset.UTC) }
            .getOrNull() ?: continue
        if (t.isBefore(now.minusHours(3)) || t.isAfter(now.plusHours(24))) continue
        if (best == null || kp > best.first) best = kp to t
    }
    return best
}

/** Work out the VHF outlook. Each extra source may fail on its own without breaking it. */
fun fetchVhfOutlook(report: SolarReport, place: Place?, fetch: Fetcher = Http,
                    now: ZonedDateTime = ZonedDateTime.now(ZoneOffset.UTC)): VhfOutlook {
    var bz30: Double? = null
    var north: Double? = null
    runCatching {
        val q = place?.let { "?lat=${"%.1f".format(java.util.Locale.US, it.lat)}&lon=${"%.1f".format(java.util.Locale.US, it.lon)}" } ?: ""
        val a = JSONObject(fetch.text(AURORA_URL + q))
        bz30 = a.optJSONObject("bz30")?.let { if (it.isNull("avg")) null else it.optDouble("avg") }
        north = a.optJSONObject("aurora")?.let { if (it.isNull("north")) null else it.optDouble("north") }
    }
    val fc = runCatching { kpForecastMax(fetch, now) }.getOrNull()
    val isDay = place?.let { sunElevation(now, it.lat, it.lon) > 0 } ?: (now.hour in 6..17)
    val (text, rating) = vhfStatus(report.kIndex, report.sfi, report.wind, bz30, north, fc?.first, isDay, now)
    val detail = listOfNotNull(
        report.kIndex?.let { "Kp %.1f".format(java.util.Locale.US, it) },
        bz30?.let { "Bz 30m avg %+.1f nT".format(java.util.Locale.US, it) },
        north?.let { "Aurora N ${it.toInt()}%" },
        fc?.let { "Kp fcst max %.1f @ %02dZ".format(java.util.Locale.US, it.first, it.second.hour) },
    ).joinToString(" · ")
    return VhfOutlook(text, rating, detail)
}
