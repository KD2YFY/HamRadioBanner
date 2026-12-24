package net.kd2yfy.hamradiobanner

import android.content.Context
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import net.kd2yfy.hamradiobanner.core.DEFAULT_FEEDS
import net.kd2yfy.hamradiobanner.core.ES_ITEMS
import net.kd2yfy.hamradiobanner.core.HF_GROUPS
import net.kd2yfy.hamradiobanner.core.PropChoice
import net.kd2yfy.hamradiobanner.core.StationSettings
import net.kd2yfy.hamradiobanner.core.StationSource

val Context.dataStore by preferencesDataStore(name = "settings")

/** Everything the user can set (the same ideas as the desktop app's Settings). */
data class Prefs(
    val callsign: String = "N0CALL",
    val location: String = "",
    val celsius: Boolean = false,
    val showWeather: Boolean = true,
    val showConditions: Boolean = true,
    val showHiLo: Boolean = true,
    val show24h: Boolean = false,
    val showAlerts: Boolean = true,          // National Weather Service alerts for the location (US)
    val showSun: String = "local",           // sunrise/sunset: local (AM/PM), local24, utc or off
    val dayEnd: String = "06:30",
    val stationSource: String = "station",   // see StationSource: station (NWS), model, aprs, synoptic, wu, ambient, ecowitt
    val station: String = "",
    val apiKey: String = "",
    val appKey: String = "",
    val stationCurrent: Boolean = true,
    val showSolar: Boolean = true,
    val propSolar: Boolean = true,
    val propVhf: Boolean = true,
    val propHf: Set<String> = HF_GROUPS.toSet(),
    val propEs: Set<String> = ES_ITEMS.map { it.first }.toSet(),
    val showNews: Boolean = true,
    val feeds: String = DEFAULT_FEEDS,
    val perFeed: Int = 5,
    val textScale: Float = 1f,
    val keepScreenOn: Boolean = true,
    val scrollTickers: Boolean = true,      // off = tickers stand still (swipe them to read), for accessibility
    val bgColor: Long = 0xFF0A0A0F,          // solid background colour (ARGB)
    val bgImage: Long = 0,                   // 0 = no picture; otherwise when the picture was chosen
    val bgDim: Float = 0.45f,                // how much to darken a picture so text stays readable
    val tickerOpacity: Float = 0.85f,        // how solid the band behind the tickers is
    val betaUpdates: Boolean = false,        // also tell me about test versions
    val autoUpdate: Boolean = true,          // install new versions without asking (where Android allows)
    val firstRun: Boolean = true,
) {
    val propChoice get() = PropChoice(solar = propSolar, vhf = propVhf, hf = propHf, es = propEs)
    fun stationSettings(history: java.io.File?) = StationSettings(StationSource.of(stationSource), station.trim(),
        apiKey.trim(), appKey.trim(), stationCurrent, history)
}

private object K {
    val callsign = stringPreferencesKey("callsign")
    val location = stringPreferencesKey("location")
    val celsius = booleanPreferencesKey("celsius")
    val showWeather = booleanPreferencesKey("show_weather")
    val showConditions = booleanPreferencesKey("show_conditions")
    val showHiLo = booleanPreferencesKey("show_hilo")
    val show24h = booleanPreferencesKey("show_24h")
    val showSun = stringPreferencesKey("show_sun")
    val showAlerts = booleanPreferencesKey("show_alerts")
    val dayEnd = stringPreferencesKey("day_end")
    val stationSource = stringPreferencesKey("wx24_source")
    val station = stringPreferencesKey("station")
    val apiKey = stringPreferencesKey("api_key")
    val appKey = stringPreferencesKey("app_key")
    val stationCurrent = booleanPreferencesKey("station_current")
    val showSolar = booleanPreferencesKey("solar")
    val propSolar = booleanPreferencesKey("prop_solar")
    val propVhf = booleanPreferencesKey("prop_vhf")
    val propHf = stringSetPreferencesKey("prop_hf")
    val propEs = stringSetPreferencesKey("prop_es")
    val showNews = booleanPreferencesKey("rss")
    val feeds = stringPreferencesKey("rss_feeds")
    val perFeed = intPreferencesKey("rss_items")
    val textScale = floatPreferencesKey("text_scale")
    val keepScreenOn = booleanPreferencesKey("keep_screen_on")
    val scrollTickers = booleanPreferencesKey("scroll_tickers")
    val bgColor = androidx.datastore.preferences.core.longPreferencesKey("bg_color")
    val bgImage = androidx.datastore.preferences.core.longPreferencesKey("bg_image")
    val bgDim = floatPreferencesKey("bg_dim")
    val tickerOpacity = floatPreferencesKey("ticker_opacity")
    val betaUpdates = booleanPreferencesKey("beta_updates")
    val autoUpdate = booleanPreferencesKey("auto_update")
    val firstRun = booleanPreferencesKey("first_run")
}

fun Preferences.toPrefs(): Prefs {
    val d = Prefs()
    return Prefs(
        callsign = this[K.callsign] ?: d.callsign,
        location = this[K.location] ?: d.location,
        celsius = this[K.celsius] ?: d.celsius,
        showWeather = this[K.showWeather] ?: d.showWeather,
        showConditions = this[K.showConditions] ?: d.showConditions,
        showHiLo = this[K.showHiLo] ?: d.showHiLo,
        show24h = this[K.show24h] ?: d.show24h,
        showSun = this[K.showSun] ?: d.showSun,
        showAlerts = this[K.showAlerts] ?: d.showAlerts,
        dayEnd = this[K.dayEnd] ?: d.dayEnd,
        stationSource = this[K.stationSource] ?: d.stationSource,
        station = this[K.station] ?: d.station,
        apiKey = this[K.apiKey] ?: d.apiKey,
        appKey = this[K.appKey] ?: d.appKey,
        stationCurrent = this[K.stationCurrent] ?: d.stationCurrent,
        showSolar = this[K.showSolar] ?: d.showSolar,
        propSolar = this[K.propSolar] ?: d.propSolar,
        propVhf = this[K.propVhf] ?: d.propVhf,
        propHf = this[K.propHf] ?: d.propHf,
        propEs = this[K.propEs] ?: d.propEs,
        showNews = this[K.showNews] ?: d.showNews,
        feeds = this[K.feeds] ?: d.feeds,
        perFeed = this[K.perFeed] ?: d.perFeed,
        textScale = this[K.textScale] ?: d.textScale,
        keepScreenOn = this[K.keepScreenOn] ?: d.keepScreenOn,
        scrollTickers = this[K.scrollTickers] ?: d.scrollTickers,
        bgColor = this[K.bgColor] ?: d.bgColor,
        bgImage = this[K.bgImage] ?: d.bgImage,
        bgDim = this[K.bgDim] ?: d.bgDim,
        tickerOpacity = this[K.tickerOpacity] ?: d.tickerOpacity,
        betaUpdates = this[K.betaUpdates] ?: d.betaUpdates,
        autoUpdate = this[K.autoUpdate] ?: d.autoUpdate,
        firstRun = this[K.firstRun] ?: d.firstRun,
    )
}

suspend fun Context.savePrefs(p: Prefs) {
    dataStore.edit {
        it[K.callsign] = p.callsign
        it[K.location] = p.location
        it[K.celsius] = p.celsius
        it[K.showWeather] = p.showWeather
        it[K.showConditions] = p.showConditions
        it[K.showHiLo] = p.showHiLo
        it[K.show24h] = p.show24h
        it[K.showSun] = p.showSun
        it[K.showAlerts] = p.showAlerts
        it[K.dayEnd] = p.dayEnd
        it[K.stationSource] = p.stationSource
        it[K.station] = p.station
        it[K.apiKey] = p.apiKey
        it[K.appKey] = p.appKey
        it[K.stationCurrent] = p.stationCurrent
        it[K.showSolar] = p.showSolar
        it[K.propSolar] = p.propSolar
        it[K.propVhf] = p.propVhf
        it[K.propHf] = p.propHf
        it[K.propEs] = p.propEs
        it[K.showNews] = p.showNews
        it[K.feeds] = p.feeds
        it[K.perFeed] = p.perFeed
        it[K.textScale] = p.textScale
        it[K.keepScreenOn] = p.keepScreenOn
        it[K.scrollTickers] = p.scrollTickers
        it[K.bgColor] = p.bgColor
        it[K.bgImage] = p.bgImage
        it[K.bgDim] = p.bgDim
        it[K.tickerOpacity] = p.tickerOpacity
        it[K.betaUpdates] = p.betaUpdates
        it[K.autoUpdate] = p.autoUpdate
        it[K.firstRun] = p.firstRun
    }
}
