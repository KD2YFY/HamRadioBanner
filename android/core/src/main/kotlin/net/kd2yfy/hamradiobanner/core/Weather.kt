package net.kd2yfy.hamradiobanner.core

import org.json.JSONObject
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.math.roundToInt

data class Place(val lat: Double, val lon: Double, val name: String)

class LocationNotFound(text: String) : Exception(text)

data class Weather(
    val place: String,
    val now: Double,
    val high: Double,
    val low: Double,
    val conditions: String,
    val high24: Double?,
    val low24: Double?,
    val windowEnd: LocalDateTime,
    val utcOffsetSeconds: Int,
    /** "model", a station ID like "KGFL", "home", "collecting KD2XXX-13", or "model (no station)". */
    val source24: String = "model",
    val nowSource: String? = null,
    val collectingHours: Int? = null,
    val readings24: Int = 0,
    /** Why a chosen station couldn't be used, e.g. "Ambient Weather rejected the API key". */
    val stationNote: String? = null,
    /** Today's sunrise and sunset at the weather location, in its local time. */
    val sunrise: LocalDateTime? = null,
    val sunset: LocalDateTime? = null,
)

private val US_STATES = mapOf(
    "AL" to "Alabama", "AK" to "Alaska", "AZ" to "Arizona", "AR" to "Arkansas", "CA" to "California",
    "CO" to "Colorado", "CT" to "Connecticut", "DE" to "Delaware", "FL" to "Florida", "GA" to "Georgia",
    "HI" to "Hawaii", "ID" to "Idaho", "IL" to "Illinois", "IN" to "Indiana", "IA" to "Iowa", "KS" to "Kansas",
    "KY" to "Kentucky", "LA" to "Louisiana", "ME" to "Maine", "MD" to "Maryland", "MA" to "Massachusetts",
    "MI" to "Michigan", "MN" to "Minnesota", "MS" to "Mississippi", "MO" to "Missouri", "MT" to "Montana",
    "NE" to "Nebraska", "NV" to "Nevada", "NH" to "New Hampshire", "NJ" to "New Jersey", "NM" to "New Mexico",
    "NY" to "New York", "NC" to "North Carolina", "ND" to "North Dakota", "OH" to "Ohio", "OK" to "Oklahoma",
    "OR" to "Oregon", "PA" to "Pennsylvania", "RI" to "Rhode Island", "SC" to "South Carolina",
    "SD" to "South Dakota", "TN" to "Tennessee", "TX" to "Texas", "UT" to "Utah", "VT" to "Vermont",
    "VA" to "Virginia", "WA" to "Washington", "WV" to "West Virginia", "WI" to "Wisconsin", "WY" to "Wyoming",
    "DC" to "District of Columbia", "PR" to "Puerto Rico",
)

/**
 * Where to get the weather for. Blank = guess from the internet connection; otherwise a place
 * ("Albany, NY", "Warrensburg NY", "London, United Kingdom"), a ZIP/postal code, or "lat, lon".
 */
fun findPlace(text: String, fetch: Fetcher = Http): Place {
    val t = text.trim().replace(Regex("\\s+"), " ")
    if (t.isEmpty()) {
        val j = JSONObject(fetch.text("https://ipapi.co/json/"))
        return Place(j.getDouble("latitude"), j.getDouble("longitude"), j.optString("city", ""))
    }
    val parts = t.split(",").map { it.trim() }
    if (parts.size == 2) {
        val lat = parts[0].toDoubleOrNull()
        val lon = parts[1].toDoubleOrNull()
        if (lat != null && lon != null) return Place(lat, lon, "")
    }
    // Ways to split "Name, hint" or "Name hint" into a name to search and state/country hints.
    val candidates = mutableListOf<Pair<String, List<String>>>()
    if ("," in t) {
        candidates += parts[0] to parts.drop(1).filter { it.isNotEmpty() }
    } else {
        val words = t.split(" ")
        candidates += t to emptyList()
        for (i in words.size - 1 downTo 1) candidates += words.take(i).joinToString(" ") to listOf(words.drop(i).joinToString(" "))
    }
    var fallback: JSONObject? = null
    for ((name, hints) in candidates) {
        if (name.length < 2) continue
        val res = JSONObject(fetch.text(
            "https://geocoding-api.open-meteo.com/v1/search?name=${enc(name)}&count=20&language=en&format=json"))
        val results = res.optJSONArray("results") ?: continue
        for (i in 0 until results.length()) {
            val r = results.getJSONObject(i)
            val fields = listOf("admin1", "country", "country_code").map { r.optString(it, "").lowercase() }
            val wanted = hints.map { (US_STATES[it.uppercase()] ?: it).lowercase() }
            if (wanted.isNotEmpty() && wanted.all { it in fields }) {
                return Place(r.getDouble("latitude"), r.getDouble("longitude"), r.getString("name"))
            }
        }
        if (fallback == null && results.length() > 0) fallback = results.getJSONObject(0)
    }
    fallback?.let { return Place(it.getDouble("latitude"), it.getDouble("longitude"), it.getString("name")) }
    throw LocationNotFound(text)
}

private val WMO = mapOf(
    0 to "Clear", 1 to "Mostly clear", 2 to "Partly cloudy", 3 to "Cloudy", 45 to "Fog", 48 to "Freezing fog",
    51 to "Light drizzle", 53 to "Drizzle", 55 to "Heavy drizzle", 56 to "Freezing drizzle", 57 to "Freezing drizzle",
    61 to "Light rain", 63 to "Rain", 65 to "Heavy rain", 66 to "Freezing rain", 67 to "Freezing rain",
    71 to "Light snow", 73 to "Snow", 75 to "Heavy snow", 77 to "Snow grains", 80 to "Rain showers",
    81 to "Rain showers", 82 to "Heavy showers", 85 to "Snow showers", 86 to "Heavy snow showers",
    95 to "Thunderstorm", 96 to "Thunderstorm, hail", 99 to "Thunderstorm, hail",
)

/** Plain words for the weather: "Sunny", "Light snow", "Cloudy · Windy (gusts 34 mph)". */
fun conditionsText(code: Int?, isDay: Boolean, wind: Double?, gust: Double?, celsius: Boolean): String {
    var text = WMO[code] ?: ""
    if (isDay && code == 0) text = "Sunny"
    if (isDay && code == 1) text = "Mostly sunny"
    val (windyAt, gustyAt, unit) = if (celsius) Triple(32.0, 48.0, "km/h") else Triple(20.0, 30.0, "mph")
    if ((wind ?: 0.0) >= windyAt || (gust ?: 0.0) >= gustyAt) {
        val windy = if (gust != null && gust > 0) "Windy (gusts ${gust.roundToInt()} $unit)" else "Windy"
        text = if (text.isNotEmpty()) "$text · $windy" else windy
    }
    return text
}

fun parseDayEnd(text: String): LocalTime = runCatching {
    val (h, m) = text.trim().split(":").map { it.toInt() }
    LocalTime.of(h, m)
}.getOrDefault(LocalTime.of(6, 30))

/** End of the latest completed 24-hour period: today at dayEnd if passed, else yesterday. */
fun windowEnd(nowLocal: LocalDateTime, dayEnd: LocalTime): LocalDateTime {
    val end = nowLocal.toLocalDate().atTime(dayEnd)
    return if (nowLocal < end) end.minusDays(1) else end
}

/**
 * Current temperature and conditions, today's forecast high/low, and the high/low over the
 * 24 hours ending at dayEnd (Open-Meteo 15-minute data).
 */
fun fetchWeather(place: Place, celsius: Boolean, dayEnd: LocalTime, fetch: Fetcher = Http): Weather {
    val url = "https://api.open-meteo.com/v1/forecast?latitude=${place.lat}&longitude=${place.lon}" +
        "&current=temperature_2m,weather_code,wind_speed_10m,wind_gusts_10m,is_day" +
        "&daily=temperature_2m_max,temperature_2m_min,sunrise,sunset&minutely_15=temperature_2m" +
        "&temperature_unit=${if (celsius) "celsius" else "fahrenheit"}" +
        "&wind_speed_unit=${if (celsius) "kmh" else "mph"}&timezone=auto&past_days=2&forecast_days=1"
    val j = JSONObject(fetch.text(url))
    val cur = j.getJSONObject("current")
    val nowLocal = LocalDateTime.parse(cur.getString("time"))
    val daily = j.getJSONObject("daily")
    val days = daily.getJSONArray("time")
    var i = days.length() - 1
    for (k in 0 until days.length()) if (days.getString(k) == nowLocal.toLocalDate().toString()) i = k
    val end = windowEnd(nowLocal, dayEnd)
    val start = end.minusHours(24)
    var hi24: Double? = null
    var lo24: Double? = null
    j.optJSONObject("minutely_15")?.let { m ->
        val times = m.getJSONArray("time")
        val temps = m.getJSONArray("temperature_2m")
        val inside = (0 until times.length()).mapNotNull { k ->
            if (temps.isNull(k)) return@mapNotNull null
            val t = LocalDateTime.parse(times.getString(k))
            if (t < start || t > end) null else temps.getDouble(k)
        }
        if (inside.size >= 48) { hi24 = inside.max(); lo24 = inside.min() }
    }
    fun optD(o: JSONObject, k: String) = if (o.isNull(k)) null else o.optDouble(k)
    fun sunTime(k: String) = daily.optJSONArray(k)?.let { a ->
        if (i < a.length() && !a.isNull(i)) runCatching { LocalDateTime.parse(a.getString(i)) }.getOrNull() else null
    }
    return Weather(
        place = place.name,
        now = cur.getDouble("temperature_2m"),
        high = daily.getJSONArray("temperature_2m_max").getDouble(i),
        low = daily.getJSONArray("temperature_2m_min").getDouble(i),
        conditions = conditionsText(if (cur.isNull("weather_code")) null else cur.getInt("weather_code"),
            cur.optInt("is_day", 1) == 1, optD(cur, "wind_speed_10m"), optD(cur, "wind_gusts_10m"), celsius),
        high24 = hi24, low24 = lo24, windowEnd = end,
        utcOffsetSeconds = j.optInt("utc_offset_seconds", 0),
        sunrise = sunTime("sunrise"), sunset = sunTime("sunset"),
    )
}

/** "↑7:12a ↓4:22p" in local time, "↑07:12 ↓16:22" with h24, or "↑1212z ↓2122z" in UTC; null when unknown. */
fun Weather.sunText(utc: Boolean, h24: Boolean = false): String? {
    val rise = sunrise ?: return null
    val set = sunset ?: return null
    fun fmt(t: LocalDateTime): String = if (utc) {
        val u = t.minusSeconds(utcOffsetSeconds.toLong())
        String.format(java.util.Locale.US, "%02d%02dz", u.hour, u.minute)
    } else if (h24) {
        String.format(java.util.Locale.US, "%02d:%02d", t.hour, t.minute)
    } else {
        val h = t.hour % 12
        String.format(java.util.Locale.US, "%d:%02d%s", if (h == 0) 12 else h, t.minute, if (t.hour < 12) "a" else "p")
    }
    return "↑${fmt(rise)} ↓${fmt(set)}"
}
