package net.kd2yfy.hamradiobanner.core

import org.json.JSONObject
import java.time.OffsetDateTime
import java.util.Locale

/** One active National Weather Service watch, warning or advisory. */
data class WeatherAlert(
    val event: String,          // "Winter Storm Warning"
    val severity: String,       // Extreme, Severe, Moderate, Minor or Unknown
    val headline: String,
    val area: String,
    val ends: OffsetDateTime?,  // when it ends (or expires), in the alert area's own time
    val description: String,
    val instruction: String,
) {
    /** 4 = Extreme ... 0 = Unknown, for sorting and colouring. */
    val level: Int get() = when (severity) { "Extreme" -> 4; "Severe" -> 3; "Moderate" -> 2; "Minor" -> 1; else -> 0 }

    /** "until Fri 6:00p", or "" when it has no end time. */
    val until: String get() = ends?.let { t ->
        val h = t.hour % 12
        String.format(Locale.US, "until %s %d:%02d%s",
            t.dayOfWeek.getDisplayName(java.time.format.TextStyle.SHORT, Locale.US),
            if (h == 0) 12 else h, t.minute, if (t.hour < 12) "a" else "p")
    } ?: ""
}

/** The NWS forecast page for a point; its hazards box links each alert's full text. */
fun alertsPage(place: Place) = String.format(Locale.US,
    "https://forecast.weather.gov/MapClick.php?lat=%.4f&lon=%.4f", place.lat, place.lon)

/** Active alerts from an api.weather.gov /alerts reply, most severe first. */
fun parseAlerts(json: String): List<WeatherAlert> {
    val features = JSONObject(json).optJSONArray("features") ?: return emptyList()
    val seen = HashSet<String>()
    val out = mutableListOf<WeatherAlert>()
    for (i in 0 until features.length()) {
        val a = features.optJSONObject(i)?.optJSONObject("properties") ?: continue
        fun s(k: String) = if (a.isNull(k)) "" else a.optString(k).trim()
        if ((s("status").ifEmpty { "Actual" }) != "Actual" || s("messageType") == "Cancel") continue  // tests, cancellations
        if (!seen.add(s("id").ifEmpty { s("event") + s("headline") })) continue  // listed for several zones
        val end = s("ends").ifEmpty { s("expires") }
        out += WeatherAlert(
            event = s("event").ifEmpty { "Weather alert" }, severity = s("severity").ifEmpty { "Unknown" },
            headline = s("headline"), area = s("areaDesc"),
            ends = runCatching { OffsetDateTime.parse(end) }.getOrNull(),
            description = s("description"), instruction = s("instruction"))
    }
    return out.sortedByDescending { it.level }
}

/** Alerts for a place. Outside the US there are none (NWS answers 400 or 404). */
fun fetchAlerts(place: Place, fetch: Fetcher = Http): List<WeatherAlert> {
    val url = String.format(Locale.US, "https://api.weather.gov/alerts/active?point=%.4f,%.4f", place.lat, place.lon)
    val r = fetch.get(url, mapOf("Accept" to "application/geo+json"))
    if (r.code == 400 || r.code == 404) return emptyList()
    if (!r.ok) throw java.io.IOException("NWS alerts: HTTP ${r.code}")
    return parseAlerts(String(r.body))
}
