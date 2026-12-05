package net.kd2yfy.hamradiobanner.core

/** How good a value is, for colouring: green / yellow / red, grey for "closed", white plain;
 *  purple shades for aurora and yellow for sporadic-E season (VHF outlook). */
enum class Rating { GOOD, FAIR, POOR, DIM, PLAIN, AURORA, AURORA_WATCH, ES_SEASON }

data class Reading(val label: String, val value: String, val rating: Rating)

data class HfBand(val key: String, val label: String, val day: Reading, val night: Reading)

/** The solar-terrestrial report (N0NBH / HamQSL), split into pieces the ticker can pick from. */
data class SolarReport(
    val solar: List<Reading>,       // SFI, SSN, A, K, X-ray, wind, Bz, geomag, noise
    val hf: List<HfBand>,           // 80m-40m ... 12m-10m, day/night
    val es: Map<String, Reading>,   // 6m, 4m, 2m_na, 2m_eu, aurora
    val updated: String,
    val sfi: Double? = null,
    val kIndex: Double? = null,
    val wind: Double? = null,
    val vhf: VhfOutlook? = null,     // filled in by fetchSolar when a place is known
)

val HF_GROUPS = listOf("80m-40m", "30m-20m", "17m-15m", "12m-10m")
val ES_ITEMS = listOf("6m" to "6m Es EU", "4m" to "4m Es EU", "2m_na" to "2m Es NA", "2m_eu" to "2m Es EU",
    "aurora" to "Aurora")

// KD2YFY.net keeps an edge-cached copy (kinder to HamQSL); HamQSL itself is the fallback.
val SOLAR_URLS = listOf("https://kd2yfy.net/api/hamqsl", "https://www.hamqsl.com/solarxml.php")

fun fetchSolar(fetch: Fetcher = Http, place: Place? = null, withVhf: Boolean = true): SolarReport {
    var last: Exception? = null
    for (url in SOLAR_URLS) {
        try {
            val r = fetch.get(url, emptyMap())
            if (r.ok) {
                val report = parseSolar(r.body)
                return if (withVhf) report.copy(vhf = fetchVhfOutlook(report, place, fetch)) else report
            }
            last = java.io.IOException("HTTP ${r.code} from $url")
        } catch (e: Exception) {
            last = e
        }
    }
    throw last ?: java.io.IOException("no solar data")
}

fun parseSolar(xml: ByteArray): SolarReport {
    val root = parseXml(xml)
    val d = root.all().firstOrNull { it.name == "solardata" } ?: throw IllegalArgumentException("not a HamQSL report")
    fun t(tag: String) = d.childText(tag) ?: ""
    fun num(tag: String) = t(tag).toDoubleOrNull()
    val out = mutableListOf<Reading>()
    num("solarflux")?.let { out += Reading("SFI", it.toInt().toString(), if (it >= 120) Rating.GOOD else if (it >= 90) Rating.FAIR else Rating.POOR) }
    t("sunspots").takeIf { it.isNotEmpty() }?.let { out += Reading("SSN", it, Rating.PLAIN) }
    num("aindex")?.let { out += Reading("A", it.toInt().toString(), if (it < 10) Rating.GOOD else if (it < 30) Rating.FAIR else Rating.POOR) }
    num("kindex")?.let { out += Reading("K", it.toInt().toString(), if (it <= 2) Rating.GOOD else if (it <= 4) Rating.FAIR else Rating.POOR) }
    t("xray").takeIf { it.isNotEmpty() }?.let {
        out += Reading("X-ray", it, when (it.first()) { 'A', 'B' -> Rating.GOOD; 'C' -> Rating.FAIR; else -> Rating.POOR })
    }
    num("solarwind")?.let { out += Reading("Wind", "${it.toInt()} km/s", if (it < 500) Rating.GOOD else if (it < 700) Rating.FAIR else Rating.POOR) }
    num("magneticfield")?.let { out += Reading("Bz", "%+.1f".format(it), if (it > -5) Rating.GOOD else if (it > -10) Rating.FAIR else Rating.POOR) }
    t("geomagfield").takeIf { it.isNotEmpty() }?.let {
        val g = it.uppercase()
        out += Reading("Geomag", it.lowercase().replaceFirstChar { c -> c.uppercase() },
            if ("STORM" in g) Rating.POOR else if ("ACTIVE" in g || "UNSET" in g) Rating.FAIR else Rating.GOOD)
    }
    t("signalnoise").takeIf { it.isNotEmpty() }?.let { out += Reading("Noise", it, Rating.PLAIN) }

    fun rate(v: String) = when (v.lowercase()) { "good" -> Rating.GOOD; "fair" -> Rating.FAIR; "poor" -> Rating.POOR; else -> Rating.DIM }
    val bands = linkedMapOf<String, MutableMap<String, String>>()
    d.all().filter { it.name == "band" }.forEach { b ->
        bands.getOrPut(b.getAttribute("name").lowercase()) { mutableMapOf() }[b.getAttribute("time")] = b.textContent.trim()
    }
    val hf = bands.map { (name, times) ->
        val day = times["day"] ?: "?"
        val night = times["night"] ?: "?"
        HfBand(name, name, Reading("day", day, rate(day)), Reading("night", night, rate(night)))
    }

    val names = mapOf(("vhf-aurora" to "northern_hemi") to "aurora", ("e-skip" to "north_america") to "2m_na",
        ("e-skip" to "europe") to "2m_eu", ("e-skip" to "europe_6m") to "6m", ("e-skip" to "europe_4m") to "4m")
    val labels = ES_ITEMS.toMap()
    val es = linkedMapOf<String, Reading>()
    d.all().filter { it.name == "phenomenon" }.forEach { ph ->
        val key = names[ph.getAttribute("name").lowercase() to ph.getAttribute("location").lowercase()] ?: return@forEach
        val value = ph.textContent.trim()
        val open = value.isNotEmpty() && "closed" !in value.lowercase()
        es[key] = Reading(labels.getValue(key), if (open) value else "Closed", if (open) Rating.GOOD else Rating.DIM)
    }
    return SolarReport(out, hf, es, t("updated"), num("solarflux"), num("kindex"), num("solarwind"))
}

/** Which parts of the propagation ticker to show (matches the desktop app's settings). */
data class PropChoice(
    val solar: Boolean = true,
    val vhf: Boolean = true,
    val hf: Set<String> = HF_GROUPS.toSet(),
    val es: Set<String> = ES_ITEMS.map { it.first }.toSet(),
)

/** One coloured piece of ticker text. */
data class Segment(val text: String, val rating: Rating, val label: Boolean = false)

/** The propagation ticker as coloured pieces, showing only what's chosen. */
fun solarSegments(r: SolarReport, choice: PropChoice): List<List<Segment>> {
    val groups = mutableListOf<List<Segment>>()
    if (choice.solar) r.solar.forEach { groups += listOf(Segment(it.label, Rating.PLAIN, true), Segment(it.value, it.rating)) }
    val hf = r.hf.filter { it.key in choice.hf }
    if (hf.isNotEmpty()) {
        groups += listOf(Segment("HF day/night", Rating.PLAIN, true)) + hf.flatMap {
            listOf(Segment(it.label, Rating.PLAIN, true), Segment(it.day.value, it.day.rating), Segment("/", Rating.DIM),
                Segment(it.night.value, it.night.rating))
        }
    }
    if (choice.vhf) r.vhf?.let { v ->
        groups += listOfNotNull(Segment("VHF", Rating.PLAIN, true), Segment(v.text, v.rating),
            v.detail.takeIf { it.isNotEmpty() }?.let { Segment("($it)", Rating.DIM) })
    }
    val es = ES_ITEMS.mapNotNull { (k, _) -> if (k in choice.es) r.es[k] else null }
    if (es.isNotEmpty()) groups += listOf(Segment("Es", Rating.PLAIN, true)) + es.flatMap {
        listOf(Segment(it.label, Rating.PLAIN, true), Segment(it.value, it.rating))
    }
    if (r.updated.isNotEmpty() && groups.isNotEmpty()) groups += listOf(Segment("Updated ${r.updated} · N0NBH hamqsl.com", Rating.DIM))
    return groups
}
