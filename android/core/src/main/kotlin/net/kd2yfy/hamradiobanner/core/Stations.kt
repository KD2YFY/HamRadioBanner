package net.kd2yfy.hamradiobanner.core

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/** Where the 24-hour high/low (and optionally the current temperature) comes from. */
enum class StationSource(val key: String, val title: String) {
    NWS("station", "NWS weather station (US)"),
    MODEL("model", "Weather model (worldwide)"),
    APRS("aprs", "CWOP / APRS weather near you (aprs.fi)"),
    SYNOPTIC("synoptic", "Synoptic Data: stations near you"),
    WU("wu", "My station: Weather Underground"),
    AMBIENT("ambient", "My station: Ambient Weather"),
    ECOWITT("ecowitt", "My station: Ecowitt");

    val ownStation get() = this == WU || this == AMBIENT || this == ECOWITT
    val needsKey get() = ownStation || this == APRS || this == SYNOPTIC
    val needsAppKey get() = this == AMBIENT || this == ECOWITT

    companion object { fun of(key: String) = entries.firstOrNull { it.key == key } ?: NWS }
}

data class StationSettings(
    val source: StationSource = StationSource.NWS,
    val station: String = "",
    val apiKey: String = "",
    val appKey: String = "",
    val useForNow: Boolean = true,
    /** aprs.fi only gives the latest reading; the app keeps a history file to work out the 24-hour high/low. */
    val historyFile: File? = null,
)

/** What a station gave: current temperature, readings in the 24-hour window (with times). */
private class Got(val now: Double?, val temps: List<Double>, val stamps: List<Long>, val label: String,
                  val collectingHours: Int? = null, val text: String = "")

private const val NWS_API = "https://api.weather.gov"
private val NWS_HEADERS = mapOf("Accept" to "application/geo+json")
private fun cToF(c: Double) = c * 9 / 5 + 32
private fun fToC(f: Double) = (f - 32) * 5 / 9
private fun iso(epoch: Long) = DateTimeFormatter.ISO_INSTANT.format(Instant.ofEpochSecond(epoch))
private fun parseInstant(s: String) = Instant.parse(if (s.endsWith("Z") || "+" in s.takeLast(6)) s.replace("+00:00", "Z") else s + "Z")

/** True if readings span the whole window with no gap over 2 hours (else the high or low may be missed). */
fun coversWholeDay(stamps: List<Long>, start: Long, end: Long, maxGap: Long = 2 * 3600): Boolean {
    if (stamps.size < 12) return false
    val edges = listOf(start) + stamps.sorted() + listOf(end)
    return edges.zipWithNext().maxOf { (a, b) -> b - a } <= maxGap
}

// ---- NWS ------------------------------------------------------------------------------------

private val nearestCache = mutableMapOf<Pair<Long, Long>, Pair<Long, String>>()

fun nearestNwsStation(lat: Double, lon: Double, fetch: Fetcher = Http): String {
    val key = Math.round(lat * 100) to Math.round(lon * 100)
    nearestCache[key]?.let { (t, id) -> if (System.currentTimeMillis() - t < 86_400_000) return id }
    val point = JSONObject(fetch.text("$NWS_API/points/${"%.4f".format(java.util.Locale.US, lat)},${"%.4f".format(java.util.Locale.US, lon)}", NWS_HEADERS))
    val list = JSONObject(fetch.text(point.getJSONObject("properties").getString("observationStations"), NWS_HEADERS))
    val id = list.getJSONArray("features").getJSONObject(0).getJSONObject("properties").getString("stationIdentifier")
    nearestCache[key] = System.currentTimeMillis() to id
    return id
}

private fun nwsLatest(id: String, celsius: Boolean, fetch: Fetcher): Got? {
    val p = JSONObject(fetch.text("$NWS_API/stations/$id/observations/latest", NWS_HEADERS)).getJSONObject("properties")
    val temp = p.optJSONObject("temperature")?.let { if (it.isNull("value")) null else it.getDouble("value") } ?: return null
    val age = System.currentTimeMillis() / 1000 - parseInstant(p.getString("timestamp")).epochSecond
    if (age > 2 * 3600) return null
    return Got(if (celsius) temp else cToF(temp), emptyList(), emptyList(), id, text = p.optString("textDescription", "").trim())
}

private fun nwsReadings(id: String, start: Long, end: Long, celsius: Boolean, fetch: Fetcher): Got {
    val j = JSONObject(fetch.text("$NWS_API/stations/$id/observations?start=${enc(iso(start))}&end=${enc(iso(end))}", NWS_HEADERS))
    val temps = mutableListOf<Double>(); val stamps = mutableListOf<Long>()
    val features = j.optJSONArray("features") ?: JSONArray()
    for (i in 0 until features.length()) {
        val p = features.getJSONObject(i).getJSONObject("properties")
        val t = p.optJSONObject("temperature") ?: continue
        if (t.isNull("value") || t.optString("qualityControl") in setOf("X", "Q")) continue  // missing or failed QC
        val at = parseInstant(p.getString("timestamp")).epochSecond
        if (at in start..end) { temps += if (celsius) t.getDouble("value") else cToF(t.getDouble("value")); stamps += at }
    }
    return Got(null, temps, stamps, id)
}

// ---- Your own station -----------------------------------------------------------------------

private fun wu(s: StationSettings, start: Long, end: Long, offsetSec: Int, celsius: Boolean, fetch: Fetcher): Got {
    require(s.station.isNotBlank() && s.apiKey.isNotBlank()) { "Weather Underground needs your station ID and API key" }
    val (u, key) = if (celsius) "m" to "metric" else "e" to "imperial"
    val common = "stationId=${enc(s.station)}&format=json&units=$u&apiKey=${enc(s.apiKey)}&numericPrecision=decimal"
    val temps = mutableListOf<Double>(); val stamps = mutableListOf<Long>()
    var day = Instant.ofEpochSecond(start + offsetSec).atOffset(ZoneOffset.UTC).toLocalDate()
    val last = Instant.ofEpochSecond(end + offsetSec).atOffset(ZoneOffset.UTC).toLocalDate()
    while (!day.isAfter(last)) {
        val r = fetch.get("https://api.weather.com/v2/pws/history/all?$common&date=${day.toString().replace("-", "")}", emptyMap())
        if (r.code == 401) throw IllegalArgumentException("Weather Underground rejected the API key")
        if (!r.ok) throw java.io.IOException("HTTP ${r.code}")
        val obs = if (r.body.isEmpty()) JSONArray() else JSONObject(r.text).optJSONArray("observations") ?: JSONArray()
        for (i in 0 until obs.length()) {
            val o = obs.getJSONObject(i)
            val at = parseInstant(o.getString("obsTimeUtc")).epochSecond
            val v = o.optJSONObject(key) ?: continue
            val here = listOf("tempHigh", "tempLow").mapNotNull { if (v.isNull(it)) null else v.optDouble(it) }
            if (at in start..end && here.isNotEmpty()) { temps += here; stamps += at }
        }
        day = day.plusDays(1)
    }
    val cur = fetch.get("https://api.weather.com/v2/pws/observations/current?$common", emptyMap())
    val now = if (cur.ok && cur.body.isNotEmpty()) JSONObject(cur.text).optJSONArray("observations")?.optJSONObject(0)
        ?.optJSONObject(key)?.let { if (it.isNull("temp")) null else it.getDouble("temp") } else null
    return Got(now, temps, stamps, s.station)
}

private fun ambient(s: StationSettings, start: Long, end: Long, celsius: Boolean, fetch: Fetcher): Got {
    require(s.apiKey.isNotBlank() && s.appKey.isNotBlank()) { "Ambient Weather needs your API key and Application key" }
    val keys = "apiKey=${enc(s.apiKey)}&applicationKey=${enc(s.appKey)}"
    val r = fetch.get("https://rt.ambientweather.net/v1/devices?$keys", emptyMap())
    if (r.code == 401) throw IllegalArgumentException("Ambient Weather rejected the API key or Application key")
    if (!r.ok) throw java.io.IOException("HTTP ${r.code}")
    val devices = JSONArray(r.text)
    val dev = (0 until devices.length()).map { devices.getJSONObject(it) }
        .firstOrNull { s.station.isBlank() || it.optString("macAddress").equals(s.station.trim(), ignoreCase = true) }
        ?: throw IllegalArgumentException("no Ambient Weather station found" + if (s.station.isNotBlank()) " with MAC ${s.station}" else "")
    Thread.sleep(1100)  // Ambient allows one request per second
    val mac = dev.getString("macAddress")
    val rows = JSONArray(fetch.text("https://rt.ambientweather.net/v1/devices/${enc(mac)}?$keys&endDate=${end * 1000}&limit=290"))
    val conv = { f: Double -> if (celsius) fToC(f) else f }
    val temps = mutableListOf<Double>(); val stamps = mutableListOf<Long>()
    for (i in 0 until rows.length()) {
        val row = rows.getJSONObject(i)
        val at = row.optLong("dateutc") / 1000
        if (!row.isNull("tempf") && row.has("tempf") && at in start..end) { temps += conv(row.getDouble("tempf")); stamps += at }
    }
    val lastF = dev.optJSONObject("lastData")?.let { if (it.isNull("tempf") || !it.has("tempf")) null else it.getDouble("tempf") }
    return Got(lastF?.let(conv), temps, stamps, dev.optJSONObject("info")?.optString("name")?.ifBlank { null } ?: "Ambient")
}

private fun ecowitt(s: StationSettings, start: Long, end: Long, offsetSec: Int, celsius: Boolean, fetch: Fetcher): Got {
    require(s.station.isNotBlank() && s.apiKey.isNotBlank() && s.appKey.isNotBlank()) {
        "Ecowitt needs your station's MAC address, API key and Application key" }
    val common = "application_key=${enc(s.appKey)}&api_key=${enc(s.apiKey)}&mac=${enc(s.station)}&temp_unitid=${if (celsius) 1 else 2}"
    val local = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    fun fmt(t: Long) = Instant.ofEpochSecond(t + offsetSec).atOffset(ZoneOffset.UTC).format(local)
    val body = JSONObject(fetch.text("https://api.ecowitt.net/api/v3/device/history?$common&start_date=${enc(fmt(start))}" +
        "&end_date=${enc(fmt(end))}&cycle_type=5min&call_back=outdoor.temperature"))
    if (body.optInt("code", -1) != 0) throw IllegalArgumentException("Ecowitt: ${body.optString("msg", "error")}")
    val list = body.optJSONObject("data")?.optJSONObject("outdoor")?.optJSONObject("temperature")?.optJSONObject("list")
    val temps = mutableListOf<Double>(); val stamps = mutableListOf<Long>()
    list?.keys()?.forEach { ts ->
        val v = list.optString(ts).toDoubleOrNull(); val at = ts.toLongOrNull()
        if (v != null && at != null && at in start..end) { temps += v; stamps += at }
    }
    val rt = runCatching { JSONObject(fetch.text("https://api.ecowitt.net/api/v3/device/real_time?$common&call_back=outdoor")) }.getOrNull()
    val now = rt?.takeIf { it.optInt("code", -1) == 0 }?.optJSONObject("data")?.optJSONObject("outdoor")
        ?.optJSONObject("temperature")?.optString("value")?.toDoubleOrNull()
    return Got(now, temps, stamps, "Ecowitt")
}

// ---- Citizen stations near you ---------------------------------------------------------------

private fun aprs(s: StationSettings, start: Long, end: Long, celsius: Boolean, fetch: Fetcher): Got {
    val call = s.station.trim().uppercase()
    require(call.isNotEmpty() && s.apiKey.isNotBlank()) { "aprs.fi needs a station (callsign or CWOP ID) and your aprs.fi API key" }
    val (epoch, tempC) = aprsLatest(call, s.apiKey, fetch)
    val history = s.historyFile?.let { recordReading(it, call, epoch, tempC) } ?: listOf(epoch to tempC)
    val conv = { c: Double -> if (celsius) c else cToF(c) }
    val inside = history.filter { it.first in start..end }
    val covered = coversWholeDay(inside.map { it.first }, start, end)
    // Unbroken history since the last gap of over 2 hours, for "collecting (6h of 24)".
    var runStart = history.lastOrNull()?.first ?: end
    for (i in history.size - 1 downTo 1) { if (history[i].first - history[i - 1].first > 2 * 3600) break; runStart = history[i - 1].first }
    val have = ((minOf(end, System.currentTimeMillis() / 1000) - maxOf(runStart, start)) / 3600).toInt().coerceIn(0, 24)
    val fresh = System.currentTimeMillis() / 1000 - epoch < 2 * 3600
    return Got(if (fresh) conv(tempC) else null, if (covered) inside.map { conv(it.second) } else emptyList(),
        if (covered) inside.map { it.first } else emptyList(), call, collectingHours = if (covered) null else have)
}

fun aprsLatest(call: String, key: String, fetch: Fetcher = Http): Pair<Long, Double> {
    val j = JSONObject(fetch.text("https://api.aprs.fi/api/get?name=${enc(call)}&what=wx&apikey=${enc(key)}&format=json"))
    if (j.optString("result") != "ok") throw IllegalArgumentException("aprs.fi: ${j.optString("description", "request failed")}")
    val e = j.optJSONArray("entries")?.optJSONObject(0) ?: throw IllegalArgumentException("aprs.fi has no reports from $call")
    val t = e.optString("temp").toDoubleOrNull() ?: throw IllegalArgumentException("aprs.fi has no temperature reports from $call")
    return e.getString("time").toLong() to t
}

/** Keep a station's readings (last 48 hours) in a small file; returns them oldest first. */
@Synchronized
fun recordReading(file: File, station: String, epoch: Long, tempC: Double): List<Pair<Long, Double>> {
    val all = runCatching { JSONObject(file.readText()) }.getOrDefault(JSONObject())
    val rows = sortedMapOf<Long, Double>()
    all.optJSONArray(station)?.let { a -> for (i in 0 until a.length()) a.getJSONArray(i).let { rows[it.getLong(0)] = it.getDouble(1) } }
    rows[epoch] = tempC
    val cutoff = System.currentTimeMillis() / 1000 - 48 * 3600
    val kept = rows.filterKeys { it >= cutoff }
    all.put(station, JSONArray(kept.map { (t, v) -> JSONArray(listOf(t, v)) }))
    runCatching { file.parentFile?.mkdirs(); file.writeText(all.toString()) }
    return kept.map { it.key to it.value }
}

private fun synoptic(s: StationSettings, lat: Double, lon: Double, start: Long, end: Long, celsius: Boolean, fetch: Fetcher): Got {
    require(s.apiKey.isNotBlank()) { "Synoptic Data needs your API token (free at synopticdata.com)" }
    val base = "https://api.synopticdata.com/v2/stations"
    fun get(path: String, params: String): JSONArray {
        val j = JSONObject(fetch.text("$base/$path?token=${enc(s.apiKey)}&vars=air_temp&$params"))
        val sum = j.optJSONObject("SUMMARY")
        if (sum?.optInt("RESPONSE_CODE") != 1) throw IllegalArgumentException("Synoptic Data: ${sum?.optString("RESPONSE_MESSAGE") ?: "request failed"}")
        return j.optJSONArray("STATION") ?: JSONArray()
    }
    var stid = s.station.trim().uppercase()
    if (stid.isEmpty()) {
        val near = get("latest", "radius=${"%.4f".format(java.util.Locale.US, lat)},${"%.4f".format(java.util.Locale.US, lon)},15&limit=1&status=active")
        if (near.length() == 0) throw IllegalArgumentException("Synoptic Data found no station within 15 miles")
        stid = near.getJSONObject(0).getString("STID")
    }
    val fmt = DateTimeFormatter.ofPattern("yyyyMMddHHmm").withZone(ZoneOffset.UTC)
    val nowSec = System.currentTimeMillis() / 1000
    val st = get("timeseries", "stid=${enc(stid)}&start=${fmt.format(Instant.ofEpochSecond(start))}" +
        "&end=${fmt.format(Instant.ofEpochSecond(maxOf(end, nowSec)))}&obtimezone=UTC&units=metric")
    if (st.length() == 0) throw IllegalArgumentException("Synoptic Data has no readings for $stid")
    val obs = st.getJSONObject(0).optJSONObject("OBSERVATIONS") ?: JSONObject()
    val times = obs.optJSONArray("date_time") ?: JSONArray()
    val values = obs.keys().asSequence().firstOrNull { it.startsWith("air_temp_set") }?.let { obs.getJSONArray(it) } ?: JSONArray()
    val conv = { c: Double -> if (celsius) c else cToF(c) }
    val readings = (0 until minOf(times.length(), values.length())).mapNotNull { i ->
        if (values.isNull(i)) null else parseInstant(times.getString(i)).epochSecond to values.getDouble(i)
    }
    val inside = readings.filter { it.first in start..end }
    val now = readings.lastOrNull()?.takeIf { nowSec - it.first < 2 * 3600 }?.second?.let(conv)
    return Got(now, inside.map { conv(it.second) }, inside.map { it.first }, stid)
}

// ---- Putting it together ---------------------------------------------------------------------

/**
 * Improve model weather with real station readings: the 24-hour high/low and, if wanted, the
 * current temperature (and, for NWS, the observed conditions). Never fails: if a station can't
 * be reached, the model numbers stay and [Weather.stationNote] says why.
 */
fun withStation(w: Weather, place: Place, s: StationSettings, celsius: Boolean, want24: Boolean, fetch: Fetcher = Http): Weather {
    if (s.source == StationSource.MODEL) return w.copy(source24 = "model")
    val offset = ZoneOffset.ofTotalSeconds(w.utcOffsetSeconds)
    val end = w.windowEnd.toEpochSecond(offset)
    val start = end - 24 * 3600
    var out = w.copy(source24 = "model (no station)")
    try {
        val got: Got = when (s.source) {
            StationSource.NWS -> {
                val id = s.station.trim().uppercase().ifEmpty { nearestNwsStation(place.lat, place.lon, fetch) }
                val latest = if (s.useForNow) runCatching { nwsLatest(id, celsius, fetch) }.getOrNull() else null
                if (latest != null) {
                    out = out.copy(now = latest.now!!, nowSource = id,
                        conditions = if (latest.text.isEmpty()) out.conditions else nwsConditions(latest.text, out.conditions))
                }
                if (!want24) return out.copy(source24 = id)
                nwsReadings(id, start, end, celsius, fetch)
            }
            StationSource.WU -> wu(s, start, end, w.utcOffsetSeconds, celsius, fetch)
            StationSource.AMBIENT -> ambient(s, start, end, celsius, fetch)
            StationSource.ECOWITT -> ecowitt(s, start, end, w.utcOffsetSeconds, celsius, fetch)
            StationSource.APRS -> aprs(s, start, end, celsius, fetch)
            StationSource.SYNOPTIC -> synoptic(s, place.lat, place.lon, start, end, celsius, fetch)
            StationSource.MODEL -> error("unreachable")
        }
        if (s.source != StationSource.NWS && s.useForNow && got.now != null) out = out.copy(now = got.now, nowSource = got.label)
        val tag = if (s.source.ownStation) "home" else got.label
        out = when {
            got.collectingHours != null -> out.copy(high24 = null, low24 = null, source24 = "collecting $tag", collectingHours = got.collectingHours)
            coversWholeDay(got.stamps, start, end) ->
                out.copy(high24 = got.temps.max(), low24 = got.temps.min(), source24 = tag, readings24 = got.temps.size)
            // The station answered but its history doesn't cover the whole day yet (new, or was offline).
            else -> out.copy(high24 = null, low24 = null, source24 = "collecting $tag", collectingHours = null, readings24 = got.temps.size)
        }
    } catch (e: Exception) {
        out = out.copy(stationNote = e.message ?: e.toString())
    }
    return out
}

/** The station's own description ("Light Snow"), keeping the model's "Windy" note if it's missing. */
fun nwsConditions(text: String, modelText: String): String {
    var t = text.lowercase().replaceFirstChar { it.uppercase() }
    if ("Windy" in modelText && "wind" !in t.lowercase()) t += " · " + modelText.substring(modelText.indexOf("Windy"))
    return t
}
