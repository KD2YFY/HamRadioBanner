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
import net.kd2yfy.hamradiobanner.core.NewsResult
import net.kd2yfy.hamradiobanner.core.SolarReport
import net.kd2yfy.hamradiobanner.core.Weather
import net.kd2yfy.hamradiobanner.core.fetchNews
import net.kd2yfy.hamradiobanner.core.fetchSolar
import net.kd2yfy.hamradiobanner.core.fetchWeather
import net.kd2yfy.hamradiobanner.core.findPlace
import net.kd2yfy.hamradiobanner.core.parseDayEnd

/** Latest data for the display; null data with a message means "loading" or "couldn't get it". */
data class Loaded<T>(val data: T? = null, val message: String = "Loading…")

class MainViewModel(app: Application) : AndroidViewModel(app) {
    /** null until the saved settings have been read. */
    val prefs: StateFlow<Prefs?> = app.dataStore.data.map { it.toPrefs() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val weather = MutableStateFlow(Loaded<Weather>())
    val solar = MutableStateFlow(Loaded<SolarReport>())
    val news = MutableStateFlow(Loaded<NewsResult>())
    private val refreshTick = MutableStateFlow(0)

    init {
        // Each kind of data refreshes on its own timer, restarting when its settings change.
        loop({ p -> if (p.showWeather) Triple(p.location, p.celsius, p.dayEnd) else null }, 30) { (loc, c, end) ->
            try {
                weather.value = Loaded(fetchWeather(findPlace(loc), c, parseDayEnd(end)))
            } catch (e: LocationNotFound) {
                weather.value = Loaded(null, "Location not found - check the spelling in Settings, or use a ZIP code")
            } catch (e: Exception) {
                // Keep the last good reading through a brief outage.
                weather.value = weather.value.copy(message = "Weather unavailable - will retry")
            }
        }
        loop({ p -> if (p.showSolar) Unit else null }, 60) {
            try {
                solar.value = Loaded(fetchSolar())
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

    /** Download everything again now. */
    fun refreshAll() { refreshTick.value++ }

    fun save(p: Prefs) = viewModelScope.launch { getApplication<Application>().savePrefs(p) }
}
