package net.kd2yfy.hamradiobanner.core

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StationsTest {
    private val offset = ZoneOffset.ofHours(-5)
    private val nowSec = System.currentTimeMillis() / 1000
    private val end = windowEnd(LocalDateTime.ofEpochSecond(nowSec, 0, offset), LocalTime.of(6, 30))
    private val endSec = end.toEpochSecond(offset)
    private val startSec = endSec - 24 * 3600
    private val base = Weather("Warrensburg", 41.0, 48.0, 31.0, "Cloudy", 40.0, 40.0, end, -5 * 3600)
    private val place = Place(43.5, -73.77, "Warrensburg")

    /** Readings every 5 minutes from `from` until now, with a warm spell and a cold spell. */
    private fun fiveMin(from: Long, gap: LongRange? = null) = generateSequence(from) { it + 300 }.takeWhile { it <= nowSec }
        .filter { gap == null || it !in gap }
        .map { t -> t to (if (t in startSec + 12 * 3600..startSec + 13 * 3600) 53.6 else if (t in startSec + 22 * 3600..startSec + 23 * 3600) 22.1 else 35.0) }
        .toList()

    private fun ambientWeb(rows: List<Pair<Long, Double>>) = Fetcher { url, _ ->
        val body = when {
            "/devices?" in url -> if ("apiKey=bad" in url) null else JSONArray().put(JSONObject()
                .put("macAddress", "NEW:MAC").put("info", JSONObject().put("name", "Backyard")).put("lastData", JSONObject().put("tempf", 36.4))).toString()
            "/devices/" in url -> {
                val endMs = Regex("endDate=(\\d+)").find(url)!!.groupValues[1].toLong()
                JSONArray(rows.filter { it.first * 1000 <= endMs }.takeLast(290).reversed()
                    .map { JSONObject().put("dateutc", it.first * 1000).put("tempf", it.second) }).toString()
            }
            else -> null
        }
        if (body == null) Response(url, 401, ByteArray(0)) else Response(url, 200, body.toByteArray())
    }

    private val ambient = StationSettings(StationSource.AMBIENT, "NEW:MAC", "k", "a")

    @Test fun brandNewOwnStationUsesLiveTempAndWaitsForAFullDay() {
        val w = withStation(base, place, ambient, false, true, ambientWeb(fiveMin(nowSec - 3600)))
        assertEquals(36.4, w.now); assertEquals("Backyard", w.nowSource)
        assertEquals("collecting home", w.source24); assertNull(w.high24); assertNull(w.stationNote)
    }

    @Test fun ownStationWithAFullDay() {
        val w = withStation(base, place, ambient, false, true, ambientWeb(fiveMin(startSec - 3600)))
        assertEquals("home", w.source24); assertEquals(53.6, w.high24); assertEquals(22.1, w.low24)
    }

    @Test fun offlineOvernightIsNotAFullDay() {
        val w = withStation(base, place, ambient, false, true,
            ambientWeb(fiveMin(startSec - 3600, startSec + 14 * 3600 until startSec + 17 * 3600)))
        assertEquals("collecting home", w.source24)
    }

    @Test fun wrongKeyKeepsModelAndSaysWhy() {
        val w = withStation(base, place, ambient.copy(apiKey = "bad"), false, true, ambientWeb(emptyList()))
        assertEquals(41.0, w.now); assertEquals("model (no station)", w.source24)
        assertEquals("Ambient Weather rejected the API key or Application key", w.stationNote)
    }

    @Test fun nwsCurrentConditionsAnd24Hours() {
        val obs = JSONArray()
        var t = startSec - 600
        while (t <= nowSec) {
            val c = if (t in startSec + 12 * 3600..startSec + 13 * 3600) 12.0 else if (t in startSec + 20 * 3600..startSec + 21 * 3600) -5.0 else 2.0
            obs.put(JSONObject().put("properties", JSONObject().put("timestamp", Instant.ofEpochSecond(t).toString())
                .put("temperature", JSONObject().put("value", c).put("qualityControl", "V"))))
            t += 3600
        }
        val web = Fetcher { url, _ ->
            val body = when {
                "/points/" in url -> """{"properties":{"observationStations":"https://api.weather.gov/gridpoints/ALY/1,1/stations"}}"""
                url.endsWith("/stations") -> """{"features":[{"properties":{"stationIdentifier":"KGFL"}}]}"""
                url.endsWith("/latest") -> JSONObject().put("properties", JSONObject().put("timestamp", Instant.ofEpochSecond(nowSec - 900).toString())
                    .put("temperature", JSONObject().put("value", 1.1)).put("textDescription", "Light Snow")).toString()
                "/observations?" in url -> JSONObject().put("features", obs).toString()
                else -> "{}"
            }
            Response(url, 200, body.toByteArray())
        }
        val w = withStation(base, place, StationSettings(), false, true, web)
        assertEquals("KGFL", w.nowSource); assertEquals("Light snow", w.conditions)
        assertTrue(kotlin.math.abs(w.now - 33.98) < 0.01)
        assertEquals("KGFL", w.source24); assertEquals(53.6, w.high24!!, 0.01); assertEquals(23.0, w.low24!!, 0.01)
    }

    @Test fun aprsBuildsItsOwnHistory() {
        val file = File.createTempFile("history", ".json").also { it.delete() }
        val web = Fetcher { url, _ ->
            Response(url, 200, """{"result":"ok","entries":[{"time":"${nowSec - 300}","temp":"2.5"}]}""".toByteArray())
        }
        val s = StationSettings(StationSource.APRS, "kd2xxx-13", "key", historyFile = file)
        var w = withStation(base, place, s, false, true, web)
        assertEquals("collecting KD2XXX-13", w.source24); assertEquals(36.5, w.now, 0.01)
        // a day of samples recorded by the app every 10 minutes
        var t = startSec - 600
        while (t <= endSec) { recordReading(file, "KD2XXX-13", t, if (t == startSec + 6000) 15.0 else 1.0); t += 600 }
        w = withStation(base, place, s, false, true, web)
        assertEquals("KD2XXX-13", w.source24); assertEquals(59.0, w.high24!!, 0.01)
    }
}
