package net.kd2yfy.hamradiobanner.core

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.LocalTime
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Fake internet: answers from a map of address -> content. */
private class FakeWeb(private val pages: Map<String, String>) : Fetcher {
    val asked = mutableListOf<String>()
    override fun get(url: String, headers: Map<String, String>): Response {
        asked += url
        val key = pages.keys.firstOrNull { url.startsWith(it) } ?: return Response(url, 404, ByteArray(0))
        return Response(url, 200, pages.getValue(key).toByteArray())
    }
}

class WeatherTest {
    @Test fun dayWindow() {
        val e = LocalTime.of(6, 30)
        assertEquals(LocalDateTime.parse("2026-11-14T06:30"), windowEnd(LocalDateTime.parse("2026-11-14T09:15"), e))
        assertEquals(LocalDateTime.parse("2026-11-13T06:30"), windowEnd(LocalDateTime.parse("2026-11-14T05:00"), e))
        assertEquals(LocalTime.of(6, 30), parseDayEnd("junk"))
    }

    @Test fun conditions() {
        assertEquals("Sunny", conditionsText(0, true, 5.0, 8.0, false))
        assertEquals("Clear", conditionsText(0, false, 5.0, 8.0, false))
        assertEquals("Cloudy · Windy (gusts 35 mph)", conditionsText(3, true, 22.0, 35.0, false))
        assertEquals("Light snow", conditionsText(71, true, 5.0, 10.0, false))
    }

    @Test fun placeWithStateHintWithoutComma() {
        val results = JSONArray()
            .put(JSONObject(mapOf("name" to "Warrensburg", "latitude" to 38.76, "longitude" to -93.74, "admin1" to "Missouri", "country" to "United States", "country_code" to "US")))
            .put(JSONObject(mapOf("name" to "Warrensburg", "latitude" to 43.5, "longitude" to -73.77, "admin1" to "New York", "country" to "United States", "country_code" to "US")))
        val web = object : Fetcher {
            override fun get(url: String, headers: Map<String, String>): Response {
                val body = if ("name=Warrensburg&" in url) JSONObject().put("results", results).toString() else "{}"
                return Response(url, 200, body.toByteArray())
            }
        }
        assertEquals(Place(43.5, -73.77, "Warrensburg"), findPlace("Warrensburg NY", web))
        assertEquals(Place(42.65, -73.75, ""), findPlace("42.65, -73.75", web))
        assertFailsWith<LocationNotFound> { findPlace("Nowhereville Zz", web) }
    }

    @Test fun weatherAnd24HourWindowIgnoresOutsideReadings() {
        val start = LocalDateTime.parse("2026-11-12T00:00")
        val times = JSONArray(); val temps = JSONArray()
        for (i in 0 until 96 * 3) {
            val t = start.plusMinutes(15L * i)
            times.put(t.toString().take(16))
            temps.put(when (t) {
                LocalDateTime.parse("2026-11-13T06:15") -> 99.0     // just before the window
                LocalDateTime.parse("2026-11-14T06:45") -> -40.0    // just after
                LocalDateTime.parse("2026-11-13T14:00") -> 52.4     // real high
                LocalDateTime.parse("2026-11-14T06:30") -> 28.6     // real low, exactly at the end
                else -> 40.0
            })
        }
        val body = JSONObject()
            .put("current", JSONObject(mapOf("time" to "2026-11-14T09:15", "temperature_2m" to 41.2, "weather_code" to 73, "wind_speed_10m" to 5.0, "wind_gusts_10m" to 9.0, "is_day" to 1)))
            .put("daily", JSONObject().put("time", JSONArray(listOf("2026-11-12", "2026-11-13", "2026-11-14")))
                .put("temperature_2m_max", JSONArray(listOf(60, 55, 48.4))).put("temperature_2m_min", JSONArray(listOf(30, 33, 31.2)))
                .put("sunrise", JSONArray(listOf("2026-11-12T06:50", "2026-11-13T06:51", "2026-11-14T06:52")))
                .put("sunset", JSONArray(listOf("2026-11-12T16:30", "2026-11-13T16:29", "2026-11-14T16:28"))))
            .put("minutely_15", JSONObject().put("time", times).put("temperature_2m", temps))
            .put("utc_offset_seconds", -18000)
        val w = fetchWeather(Place(43.5, -73.77, "Warrensburg"), false, LocalTime.of(6, 30),
            FakeWeb(mapOf("https://api.open-meteo.com" to body.toString())))
        assertEquals(48.4, w.high); assertEquals(31.2, w.low)
        assertEquals("↑6:52a ↓4:28p", w.sunText(false))
        assertEquals("↑1152z ↓2128z", w.sunText(true))
        assertEquals("↑06:52 ↓16:28", w.sunText(false, h24 = true))
        assertEquals(null, w.copy(sunrise = null).sunText(false))
        assertEquals(52.4, w.high24); assertEquals(28.6, w.low24)
        assertEquals("Snow", w.conditions)
    }
}

class SolarTest {
    private val xml = javaClass.getResource("/hamqsl.xml")!!.readBytes()

    @Test fun parsesReport() {
        val r = parseSolar(xml)
        assertEquals(Reading("SFI", "142", Rating.GOOD), r.solar.first())
        assertEquals(HF_GROUPS, r.hf.map { it.key })
        assertEquals("Fair", r.hf.first().day.value)
        assertEquals(Rating.GOOD, r.es.getValue("6m").rating)  // "50MHz ES" = open
        assertEquals("Closed", r.es.getValue("aurora").value)
    }

    @Test fun hfOnlySelection() {
        val r = parseSolar(xml)
        val text = solarSegments(r, PropChoice(solar = false, vhf = false, hf = setOf("80m-40m", "30m-20m"), es = emptySet()))
            .flatten().joinToString(" ") { it.text }
        assertTrue("80m-40m" in text && "30m-20m" in text)
        assertTrue("17m-15m" !in text && "Es" !in text && "SFI" !in text)
        assertTrue(solarSegments(r, PropChoice(solar = false, vhf = false, hf = emptySet(), es = emptySet())).isEmpty())
    }

    @Test fun fallsBackToHamqsl() {
        val web = FakeWeb(mapOf("https://www.hamqsl.com" to String(xml)))
        val r = fetchSolar(web)
        assertEquals("142", r.solar.first().value)
        assertEquals(SOLAR_URLS, web.asked.take(2))         // tried KD2YFY.net first, then HamQSL
        assertTrue(r.vhf != null)                           // aurora/Kp sources failing doesn't lose the outlook
    }
}

class NewsTest {
    private val rss = """<rss><channel><title>ARRL - News</title>
        <item><title>ARRL Announces &amp;amp; New &lt;b&gt;Contest&lt;/b&gt; Rules</title><link>https://www.arrl.org/news/a</link></item>
        <item><title>Relative</title><link>/news/b</link></item>
        <item><title>Bad scheme</title><link>javascript:alert(1)</link></item></channel></rss>"""
    private val atom = """<feed xmlns="http://www.w3.org/2005/Atom"><title>DX-World</title><entry><title>3Y0K Update</title>
        <link rel="replies" href="https://x/comments"/><link rel="alternate" href="https://www.dx-world.net/3y0k/"/></entry></feed>"""
    private val home = """<!DOCTYPE html><html><head><link rel="alternate" type="application/rss+xml" href="/news?format=rss"></head></html>"""
    private val nl = """<rss><channel><title>Newsline</title><item><title>Report 2510</title><guid>https://www.arnewsline.org/r/2510</guid></item></channel></rss>"""

    @Test fun feedsAndLinks() {
        val web = FakeWeb(mapOf("https://www.arrl.org/arrl.rss" to rss, "https://www.dx-world.net" to atom,
            "https://www.arnewsline.org/news?format=rss" to nl, "https://www.arnewsline.org" to home))
        val (title, items) = fetchFeed("https://www.arrl.org/arrl.rss", 5, web)
        assertEquals("ARRL - News", title)
        assertEquals("ARRL Announces & New Contest Rules" to "https://www.arrl.org/news/a", items[0])
        assertEquals("https://www.arrl.org/news/b", items[1].second)
        assertEquals("", items[2].second)  // javascript: refused
        assertEquals("https://www.dx-world.net/3y0k/", fetchFeed("https://www.dx-world.net", 5, web).second[0].second)
        assertEquals("Report 2510", fetchFeed("https://www.arnewsline.org", 5, web).second[0].first)

        val news = fetchNews("ARRL | https://www.arrl.org/arrl.rss\nwww.dx-world.net\nBroken | https://nope.example/rss\n# comment", 2, web)
        assertEquals(listOf("ARRL", "DX-World", "ARRL"), news.headlines.map { it.source })
        assertEquals(listOf("Broken: couldn't load"), news.errors)
    }
}

class VhfTest {
    private val nov = java.time.ZonedDateTime.parse("2026-11-14T15:00:00Z")
    private val june = java.time.ZonedDateTime.parse("2026-06-10T15:00:00Z")

    @Test fun rulesMatchTheDesktopAndWebsite() {
        fun st(k: Double, sfi: Double, bz: Double?, north: Double?, fc: Double?, day: Boolean, at: java.time.ZonedDateTime) =
            vhfStatus(k, sfi, 400.0, bz, north, fc, day, at).first.substringBefore(" -")
        assertEquals("AURORA LIKELY", st(6.0, 100.0, null, null, null, true, nov))
        assertEquals("AURORA WATCH", st(2.0, 100.0, -6.3, 7.0, 4.7, true, nov))
        assertEquals("POSSIBLE 6M F2", st(2.0, 160.0, null, 0.0, null, true, nov))
        assertEquals("FLAT / TROPO", st(2.0, 160.0, null, 0.0, null, false, nov))
        assertEquals("E-SKIP SEASON", st(2.0, 100.0, null, 0.0, null, true, june))
        assertEquals("AURORA LIKELY", st(5.0, 100.0, -11.0, 0.0, null, true, nov))
    }

    @Test fun sunIsUpAtNoonAndDownAtMidnight() {
        // Warrensburg NY: noon local = 17:00 UTC in November
        assertTrue(sunElevation(java.time.ZonedDateTime.parse("2026-11-14T17:00:00Z"), 43.5, -73.77) > 20)
        assertTrue(sunElevation(java.time.ZonedDateTime.parse("2026-11-15T05:00:00Z"), 43.5, -73.77) < -20)
    }

    @Test fun outlookFromAuroraAndKpForecast() {
        val now = java.time.ZonedDateTime.parse("2026-11-14T15:00:00Z")
        val kp = """[["time_tag","kp","observed","noaa_scale"],["2026-11-14 18:00:00","3.33","predicted",null],
            ["2026-11-15 00:00:00","4.67","predicted",null],["2026-11-16 12:00:00","7.00","predicted",null],
            ["2026-11-14 12:00:00","2.00","observed",null]]"""
        val web = Fetcher { url, _ ->
            val body = when {
                url.startsWith(AURORA_URL) -> """{"aurora":{"north":7,"overhead":1},"bz30":{"avg":-6.3}}"""
                url == KP_FORECAST_URL -> kp
                else -> "{}"
            }
            Response(url, 200, body.toByteArray())
        }
        val report = SolarReport(emptyList(), emptyList(), emptyMap(), "", sfi = 142.0, kIndex = 2.0, wind = 412.0)
        val v = fetchVhfOutlook(report, Place(43.5, -73.77, "W"), web, now)
        assertEquals("AURORA WATCH - monitor 6m/2m to the north", v.text)
        assertEquals(Rating.AURORA_WATCH, v.rating)
        assertEquals("Kp 2.0 · Bz 30m avg -6.3 nT · Aurora N 7% · Kp fcst max 4.7 @ 00Z", v.detail)
        val shown = solarSegments(report.copy(vhf = v), PropChoice(solar = false, hf = emptySet(), es = emptySet()))
            .flatten().joinToString(" ") { it.text }
        assertTrue(shown.startsWith("VHF AURORA WATCH"))
        assertTrue(solarSegments(report.copy(vhf = v), PropChoice(solar = false, vhf = false, hf = emptySet(), es = emptySet())).isEmpty())
    }
}

class ReleasesTest {
    @Test fun versionsSortLikeTheDesktop() {
        assertTrue(compareVersions("v1.8.0", "1.8.0-beta.2") > 0)
        assertTrue(compareVersions("1.8.0-beta.2", "v1.8.0-beta.1") > 0)
        assertTrue(compareVersions("v1.10.0", "v1.9.9") > 0)
        assertEquals(0, compareVersions("v1.7.3", "1.7.3"))
    }

    @Test fun listAndNewer() {
        val json = """[
          {"tag_name":"v1.7.3","published_at":"2026-12-02T16:00:00Z","prerelease":false,"html_url":"p173","assets":[{"name":"HamRadioBanner-Windows.zip","browser_download_url":"w"}]},
          {"tag_name":"v1.8.0-beta.2","published_at":"2026-12-06T10:00:00Z","prerelease":true,"html_url":"pb2","assets":[{"name":"HamRadioBanner-Android.apk","browser_download_url":"apk-b2"}]},
          {"tag_name":"v1.8.0-beta.1","published_at":"2026-12-05T12:00:00Z","prerelease":true,"html_url":"pb1","assets":[{"name":"HamRadioBanner-Android.apk","browser_download_url":"apk-b1"}]},
          {"tag_name":"v9.9.9","draft":true,"assets":[]}]"""
        val rel = fetchReleases(Fetcher { url, _ -> Response(url, 200, json.toByteArray()) })
        assertEquals(listOf("v1.8.0-beta.2", "v1.8.0-beta.1", "v1.7.3"), rel.map { it.version })
        assertEquals("apk-b2", rel[0].apk); assertEquals("", rel[2].apk)
        assertEquals("v1.8.0-beta.2", newerRelease(rel, "1.8.0-beta.1", includeTest = true)?.version)
        assertEquals(null, newerRelease(rel, "1.8.0-beta.1", includeTest = false))   // only test versions are newer
        assertEquals(null, newerRelease(rel, "1.8.0-beta.2", includeTest = true))
        assertEquals(listOf("Windows" to "w"), rel[2].desktopDownloads())
    }
}

class AlertsTest {
    private val json = """{"features":[
      {"properties":{"id":"a1","event":"Winter Weather Advisory","severity":"Moderate","status":"Actual","messageType":"Alert",
        "headline":"Advisory until Dec 25 7AM","areaDesc":"Warren; Washington","ends":"2026-12-25T07:00:00-05:00",
        "description":"Snow expected.","instruction":"Slow down."}},
      {"properties":{"id":"a2","event":"Winter Storm Warning","severity":"Severe","status":"Actual","messageType":"Update",
        "headline":"Warning until Dec 25 6PM","areaDesc":"Warren","ends":null,"expires":"2026-12-25T18:00:00-05:00"}},
      {"properties":{"id":"a2","event":"Winter Storm Warning","severity":"Severe","status":"Actual"}},
      {"properties":{"id":"t","event":"Test Message","severity":"Minor","status":"Test"}},
      {"properties":{"id":"c","event":"Flood Watch","severity":"Moderate","status":"Actual","messageType":"Cancel"}}]}"""

    @Test fun parsesSortsAndFilters() {
        val a = parseAlerts(json)
        assertEquals(listOf("Winter Storm Warning", "Winter Weather Advisory"), a.map { it.event })
        assertEquals("until Fri 6:00p", a[0].until)
        assertEquals("until Fri 7:00a", a[1].until)
        assertEquals("Slow down.", a[1].instruction)
    }

    @Test fun outsideTheUsHasNoAlerts() {
        val place = Place(51.5, -0.12, "London")
        assertEquals(emptyList(), fetchAlerts(place, FakeWeb(emptyMap())))
        val us = Place(43.31, -73.64, "Glens Falls")
        assertEquals(2, fetchAlerts(us, FakeWeb(mapOf("https://api.weather.gov/alerts/active?point=43.3100,-73.6400" to json))).size)
        assertEquals("https://forecast.weather.gov/MapClick.php?lat=43.3100&lon=-73.6400", alertsPage(us))
    }
}
