package net.kd2yfy.hamradiobanner

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.kd2yfy.hamradiobanner.core.LocationNotFound
import net.kd2yfy.hamradiobanner.core.Place
import net.kd2yfy.hamradiobanner.core.WeatherAlert
import net.kd2yfy.hamradiobanner.core.alertsPage
import net.kd2yfy.hamradiobanner.core.fetchAlerts
import net.kd2yfy.hamradiobanner.core.NewsResult
import net.kd2yfy.hamradiobanner.core.SolarReport
import net.kd2yfy.hamradiobanner.core.Weather
import net.kd2yfy.hamradiobanner.core.fetchNews
import net.kd2yfy.hamradiobanner.core.fetchSolar
import net.kd2yfy.hamradiobanner.core.fetchWeather
import net.kd2yfy.hamradiobanner.core.findPlace
import net.kd2yfy.hamradiobanner.core.parseDayEnd
import net.kd2yfy.hamradiobanner.core.StationSource
import net.kd2yfy.hamradiobanner.core.aprsLatest
import net.kd2yfy.hamradiobanner.core.recordReading
import net.kd2yfy.hamradiobanner.core.withStation
import net.kd2yfy.hamradiobanner.core.Release
import net.kd2yfy.hamradiobanner.core.fetchReleases
import net.kd2yfy.hamradiobanner.core.newerRelease
import kotlin.math.roundToInt

/** Latest data for the display; null data with a message means "loading" or "couldn't get it". */
data class Loaded<T>(val data: T? = null, val message: String = "Loading…")

const val PERMISSION_NEEDED = "permission"

class MainViewModel(app: Application) : AndroidViewModel(app) {
    /** null until the saved settings have been read. */
    val prefs: StateFlow<Prefs?> = app.dataStore.data.map { it.toPrefs() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val weather = MutableStateFlow(Loaded<Weather>())
    val solar = MutableStateFlow(Loaded<SolarReport>())
    val news = MutableStateFlow(Loaded<NewsResult>())
    /** Active NWS alerts for the weather location, most serious first, and the NWS page for them. */
    val alerts = MutableStateFlow<List<WeatherAlert>>(emptyList())
    var alertsUrl = "https://www.weather.gov/"
        private set
    private var alertPlace: Pair<String, Place>? = null
    /** A newer version to offer on the display, if there is one. */
    val update = MutableStateFlow<Release?>(null)
    val installedVersion: String = runCatching {
        app.packageManager.getPackageInfo(app.packageName, 0).versionName ?: "0"
    }.getOrDefault("0")
    /** The picture chosen as the display's background (copied into the app). */
    val backgroundFile get() = java.io.File(getApplication<Application>().filesDir, "background.jpg")
    private val refreshTick = MutableStateFlow(0)

    init {
        // Each kind of data refreshes on its own timer, restarting when its settings change.
        // Re-download the weather only when a setting it depends on changes.
        loop({ p -> if (p.showWeather) listOf(p.location, p.celsius, p.dayEnd, p.show24h, p.stationSource, p.station,
                p.apiKey, p.appKey, p.stationCurrent) else null }, 30) {
            try {
                weather.value = Loaded(loadWeather(prefs.value ?: return@loop))
            } catch (e: LocationNotFound) {
                weather.value = Loaded(null, "Location not found - check the spelling in Settings, or use a ZIP code")
            } catch (e: Exception) {
                // Keep the last good reading through a brief outage.
                weather.value = weather.value.copy(message = "Weather unavailable - will retry")
            }
        }
        startAprsSampler()
        // NWS alerts change quickly in bad weather: check every 5 minutes.
        loop({ p -> if (p.showAlerts) p.location else null }, 5) { loc ->
            runCatching {
                val place = alertPlace?.takeIf { it.first == loc }?.second ?: findPlace(loc).also { alertPlace = loc to it }
                alerts.value = fetchAlerts(place)
                alertsUrl = alertsPage(place)
            }  // on a failure keep the last alerts through a brief outage
        }
        // Check GitHub for a newer release shortly after start, then once a day.
        // (Not in the Google Play build: Play keeps that one up to date.)
        if (BuildConfig.SELF_UPDATE) loop({ p -> p.betaUpdates to p.autoUpdate }, 24 * 60) { (test, auto) ->
            runCatching {
                val found = newerRelease(fetchReleases(), installedVersion, test)
                update.value = found
                // Automatic updates: install straight away if Android lets this app install updates.
                if (found != null && auto && Updater.allowed(getApplication())) Updater.install(getApplication(), found)
            }
        }
        loop({ p -> if (p.showSolar) p.location to p.propVhf else null }, 60) { (loc, vhf) ->
            try {
                // The VHF outlook uses your location (aurora chance overhead/north, day or night).
                val place = if (vhf) runCatching { findPlace(loc) }.getOrNull() else null
                solar.value = Loaded(fetchSolar(place = place, withVhf = vhf))
            } catch (e: Exception) {
                solar.value = solar.value.copy(message = "Solar & band conditions unavailable - will retry")
            }
        }
        loop({ p -> if (p.showNews) p.feeds to p.perFeed else null }, 30) { (feeds, n) ->
            try {
                news.value = Loaded(fetchNews(feeds, n))
            } catch (e: Exception) {
                news.value = news.value.copy(message = "News unavailable - will retry")
            }
        }
    }

    private val history get() = java.io.File(getApplication<Application>().filesDir, "station_history.json")

    /** Model weather, improved by the chosen station (NWS, your own, CWOP...). */
    fun loadWeather(p: Prefs): Weather {
        val place = findPlace(p.location)
        val w = fetchWeather(place, p.celsius, parseDayEnd(p.dayEnd))
        return withStation(w, place, p.stationSettings(history), p.celsius, p.show24h)
    }

    /** For Settings > Test station: fetch now and describe the result in plain words. */
    fun testStation(p: Prefs): String = try {
        val w = loadWeather(p.copy(show24h = true, stationCurrent = true))
        val u = if (p.celsius) "°C" else "°F"
        val src = w.source24
        when {
            w.stationNote != null -> "The station didn't answer, so the model data would be used.\n\nReason: ${w.stationNote}"
            src.startsWith("collecting") -> "Connected.\n" + (w.nowSource?.let { "Current temperature: ${w.now.roundToInt()}$u\n" } ?: "") +
                "24-hour high/low: not yet - it needs readings covering a whole day ending at ${p.dayEnd}" +
                (w.collectingHours?.let { " (${it}h of 24 so far)" } ?: " (normal for a new station or one that was offline)") + "."
            else -> "Connected to ${w.nowSource ?: src}.\n" +
                (w.nowSource?.let { "Current temperature: ${w.now.roundToInt()}$u (${w.conditions})\n" } ?: "") +
                (if (w.high24 != null) "24-hour high/low: ${w.high24!!.roundToInt()}$u / ${w.low24!!.roundToInt()}$u (${w.readings24} readings)" else "")
        }
    } catch (e: LocationNotFound) {
        "Couldn't find the weather location \"${p.location}\". Check the spelling, or use a ZIP code."
    } catch (e: Exception) {
        "Couldn't get the weather: ${e.message}"
    }

    private fun startAprsSampler() {
        // aprs.fi only gives a station's latest report: sample every 10 minutes to build a day of history.
        loop({ p -> if (p.showWeather && p.stationSource == StationSource.APRS.key) p.station.trim().uppercase() to p.apiKey.trim() else null }, 10) { (call, key) ->
            runCatching { val (t, c) = aprsLatest(call, key); recordReading(history, call, t, c) }
        }
    }

    private fun <K : Any> loop(key: (Prefs) -> K?, minutes: Long, work: suspend (K) -> Unit) {
        viewModelScope.launch {
            prefs.filterNotNull().map(key).distinctUntilChanged().collectLatest { k ->
                if (k == null) return@collectLatest
                refreshTick.collectLatest {
                    while (true) {
                        withContext(Dispatchers.IO) { work(k) }
                        delay(minutes * 60_000)
                    }
                }
            }
        }
    }

    /** Install a release now (from the update notice or Settings > Available versions). */
    fun installUpdate(r: Release) {
        val app = getApplication<Application>()
        if (!Updater.allowed(app)) {
            Updater.status.value = PERMISSION_NEEDED
            return
        }
        viewModelScope.launch(Dispatchers.IO) { Updater.install(app, r) }
    }

    /** Download everything again now. */
    fun refreshAll() { refreshTick.value++ }

    fun save(p: Prefs) = viewModelScope.launch { getApplication<Application>().savePrefs(p) }
}
