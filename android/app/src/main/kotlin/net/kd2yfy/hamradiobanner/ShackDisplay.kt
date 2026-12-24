package net.kd2yfy.hamradiobanner

import androidx.compose.foundation.ExperimentalFoundationApi
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.delay
import net.kd2yfy.hamradiobanner.core.Rating
import net.kd2yfy.hamradiobanner.core.Weather
import net.kd2yfy.hamradiobanner.core.WeatherAlert
import net.kd2yfy.hamradiobanner.core.sunText
import net.kd2yfy.hamradiobanner.core.solarSegments
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

val Bg = Color(0xFF0A0A0F)
val Panel = Color(0xFF16161E)
val Amber = Color(0xFFE6A23C)
val Blue = Color(0xFF409EFF)
val Green = Color(0xFF67C23A)
val Red = Color(0xFFF56C6C)
val HiRed = Color(0xFFFF5F5F)
val LoBlue = Color(0xFF5FAFFF)
val Muted = Color(0xFF9AA4B2)
val Dim = Color(0xFF888888)

fun ratingColor(r: Rating) = when (r) {
    Rating.GOOD -> Green; Rating.FAIR -> Amber; Rating.POOR -> Red; Rating.DIM -> Dim; Rating.PLAIN -> Color.White
    Rating.AURORA -> Color(0xFFC084FC); Rating.AURORA_WATCH -> Color(0xFFD8B4FE); Rating.ES_SEASON -> Color(0xFFFDE047)
}

private val HMS = DateTimeFormatter.ofPattern("HH:mm:ss")
private val DATE = DateTimeFormatter.ofPattern("EEE yyyy-MM-dd")

/**
 * The shack display: callsign, big UTC and local clocks, weather, and scrolling propagation and
 * news tickers. Sizes follow the screen, so it works on a phone or a wall-mounted tablet.
 */
@Composable
fun ShackDisplay(vm: MainViewModel, p: Prefs, onSettings: () -> Unit) {
    val weather by vm.weather.collectAsStateWithLifecycle()
    val solar by vm.solar.collectAsStateWithLifecycle()
    val news by vm.news.collectAsStateWithLifecycle()
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = ZonedDateTime.now()
            delay(1000 - System.currentTimeMillis() % 1000)
        }
    }
    var showHeadlines by remember { mutableStateOf(false) }
    val alerts by vm.alerts.collectAsStateWithLifecycle()
    var showAlerts by remember { mutableStateOf(false) }
    // Tickers stand still if you turn scrolling off, or if Android's "Remove animations" is on.
    val ctx = LocalContext.current
    val scroll = p.scrollTickers && android.provider.Settings.Global.getFloat(ctx.contentResolver,
        android.provider.Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f
    val update by vm.update.collectAsStateWithLifecycle()
    val uriHandler = LocalUriHandler.current
    val band = Panel.copy(alpha = p.tickerOpacity)

    // Background: a solid colour, or the chosen picture darkened so the text stays readable.
    val picture = remember(p.bgImage) { if (p.bgImage > 0) loadBackground(vm.backgroundFile) else null }
    Box(Modifier.fillMaxSize().background(Color(p.bgColor))) {
        if (picture != null) {
            Image(picture, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = p.bgDim)))
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 12.dp)) {
        val wide = maxWidth > maxHeight
        // One "unit" of text size that scales with the screen and the Text size setting.
        val u = ((if (wide) maxWidth.value / 40f else maxWidth.value / 22f) * p.textScale)
        fun s(x: Float): TextUnit = (u * x).sp
        val local = now.withZoneSameInstant(ZoneId.systemDefault())
        val utc = now.withZoneSameInstant(ZoneOffset.UTC)
        val zoneName = ZoneId.systemDefault().id.substringAfterLast('/').replace('_', ' ')

        Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceEvenly) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(p.callsign, color = Amber, fontSize = s(1.6f), fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
                Spacer(Modifier.weight(1f))
                Text(local.format(DATE), color = Dim, fontSize = s(0.8f), fontFamily = FontFamily.Monospace)
                val updating by Updater.status.collectAsStateWithLifecycle()
                update?.let { u ->
                    TextButton(onClick = { if (u.apk.isNotEmpty()) vm.installUpdate(u) else runCatching { uriHandler.openUri(u.page) } }) {
                        Text(updating?.takeIf { it != PERMISSION_NEEDED && !it.startsWith("Update failed") } ?: "⬆ Update ${u.version}",
                            color = Amber, fontWeight = FontWeight.Bold)
                    }
                }
                UpdateProblems(updating)
                IconButton(onClick = { vm.refreshAll() }) { Icon(Icons.Filled.Refresh, "Refresh", tint = Muted) }
                IconButton(onClick = onSettings) { Icon(Icons.Filled.Settings, "Settings", tint = Muted) }
            }
            val clocks = @Composable {
                Clock("UTC", utc.format(HMS), Blue, s(0.8f), s(if (wide) 3.2f else 3f))
                if (wide) Spacer(Modifier.width(32.dp))
                Clock(zoneName, local.format(HMS), Amber, s(0.8f), s(if (wide) 3.2f else 3f))
            }
            if (wide) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) { clocks() }
            else Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { clocks() }

            if (p.showWeather) {
                val w = weather.data
                val centred = Modifier.fillMaxWidth()
                if (w == null) Text(weather.message, centred, color = Dim, fontSize = s(0.9f), textAlign = TextAlign.Center)
                else Text(weatherLine(w, p, s(0.75f)), centred, color = Color.White, fontSize = s(1.3f),
                          fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
            }
            if (p.showAlerts && alerts.isNotEmpty()) AlertBar(alerts, s(0.85f)) { showAlerts = true }
            if (p.showSolar) {
                val r = solar.data
                val text = if (r == null) AnnotatedString(solar.message) else solarLine(r, p)
                Ticker(text, s(0.9f), Modifier.tickerBox(band), scroll)
            }
            if (p.showNews) {
                val n = news.data
                val text = if (n == null) AnnotatedString(news.message) else buildAnnotatedString {
                    withStyle(SpanStyle(color = Blue)) { append("📰 NEWS  ") }
                    n.headlines.forEach {
                        withStyle(SpanStyle(color = Amber)) { append("${it.source} ▸ ") }
                        withStyle(SpanStyle(color = Color.White)) { append(it.title) }
                        withStyle(SpanStyle(color = Dim)) { append("   •   ") }
                    }
                    n.errors.forEach { withStyle(SpanStyle(color = Dim)) { append("$it   •   ") } }
                }
                // Tap the news row to see the headlines as a list and open one to read it.
                Ticker(text, s(0.9f), Modifier.tickerBox(band).clickable(onClickLabel = "show the headlines") { showHeadlines = true }, scroll)
            }
        }
    }

    if (showAlerts && alerts.isNotEmpty()) {
        val uri = LocalUriHandler.current
        AlertDialog(
            onDismissRequest = { showAlerts = false },
            confirmButton = { TextButton(onClick = { showAlerts = false }) { Text("Close") } },
            dismissButton = { TextButton(onClick = { runCatching { uri.openUri(vm.alertsUrl) } }) { Text("NWS page") } },
            title = { Text("Weather alerts") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    items(alerts) { a ->
                        Column {
                            Text(a.event, color = alertColors(a).first, fontSize = 17.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.semantics { heading() })
                            if (a.until.isNotEmpty()) Text(a.until.replaceFirstChar { it.uppercase() }, color = Color.White, fontSize = 13.sp)
                            if (a.area.isNotEmpty()) Text(a.area, color = Muted, fontSize = 13.sp)
                            if (a.description.isNotEmpty()) Text(a.description, color = Color.White, fontSize = 14.sp,
                                modifier = Modifier.padding(top = 6.dp))
                            if (a.instruction.isNotEmpty()) Text(a.instruction, color = Amber, fontSize = 14.sp,
                                modifier = Modifier.padding(top = 6.dp))
                        }
                    }
                }
            },
        )
    }

    if (showHeadlines) {
        val uri = LocalUriHandler.current
        AlertDialog(
            onDismissRequest = { showHeadlines = false },
            confirmButton = { TextButton(onClick = { showHeadlines = false }) { Text("Close") } },
            title = { Text("Headlines") },
            text = {
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(news.data?.headlines.orEmpty()) { h ->
                        Column(Modifier.fillMaxWidth().clickable(enabled = h.link.isNotEmpty(), onClickLabel = "read the story", role = Role.Button) {
                            runCatching { uri.openUri(h.link) }
                        }) {
                            Text(h.source, color = Amber, fontSize = 12.sp)
                            Text(h.title, color = Color.White, fontSize = 15.sp)
                        }
                    }
                }
            },
        )
    }
}

/** Explains what to do if an update couldn't install, or asks for the install permission. */
@Composable
fun UpdateProblems(status: String?) {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    when {
        status == PERMISSION_NEEDED -> AlertDialog(onDismissRequest = { Updater.status.value = null },
            title = { Text("Allow updates") },
            text = { Text("To update itself, Ham Radio Banner needs your OK to install apps. On the next screen, " +
                "switch on \"Allow from this source\", then come back and tap Update again.") },
            confirmButton = { TextButton(onClick = { Updater.status.value = null; ctx.startActivity(Updater.permissionIntent(ctx)) }) { Text("Open settings") } },
            dismissButton = { TextButton(onClick = { Updater.status.value = null }) { Text("Not now") } })
        status != null && status.startsWith("Update failed") -> AlertDialog(onDismissRequest = { Updater.status.value = null },
            title = { Text("Update") }, text = { Text(status) },
            confirmButton = { TextButton(onClick = { Updater.status.value = null }) { Text("OK") } })
    }
}

private fun Modifier.tickerBox(band: Color) = this.fillMaxWidth()
    .background(band, RoundedCornerShape(8.dp)).padding(horizontal = 10.dp, vertical = 6.dp)

/** Load the background picture, scaled down so a big photo doesn't use lots of memory. */
fun loadBackground(file: java.io.File): ImageBitmap? = runCatching {
    if (!file.exists()) return null
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, bounds)
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 2560) sample *= 2
    BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = sample })?.asImageBitmap()
}.getOrNull()

@Composable
private fun Clock(label: String, time: String, color: Color, labelSize: TextUnit, timeSize: TextUnit) {
    Row(verticalAlignment = Alignment.Bottom) {
        Text(label, color = color, fontSize = labelSize, fontWeight = FontWeight.Bold, modifier = Modifier.padding(end = 8.dp, bottom = 6.dp))
        Text(time, color = color, fontSize = timeSize, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Ticker(text: AnnotatedString, size: TextUnit, modifier: Modifier, scroll: Boolean) {
    // When scrolling is off the line stands still and you can swipe it sideways to read it.
    Text(text, color = Color.White, fontSize = size, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace,
        maxLines = 1, softWrap = false,
        modifier = if (scroll) modifier.basicMarquee(iterations = Int.MAX_VALUE, velocity = 55.dp)
                   else modifier.horizontalScroll(rememberScrollState()))
}

private fun weatherLine(w: Weather, p: Prefs, small: TextUnit) = buildAnnotatedString {
    withStyle(SpanStyle(color = Green, fontSize = small)) { append("WX ") }
    if (w.place.isNotEmpty()) append("${w.place} ")
    append("${w.now.roundToInt()}°")
    if (p.showConditions && w.conditions.isNotEmpty()) withStyle(SpanStyle(color = Color(0xFFB8C7DD))) { append("  ${w.conditions}") }
    if (p.showHiLo) {
        withStyle(SpanStyle(color = HiRed)) { append("  H:${w.high.roundToInt()}°") }
        withStyle(SpanStyle(color = LoBlue)) { append(" L:${w.low.roundToInt()}°") }
    }
    val hi24 = w.high24
    val lo24 = w.low24
    val end = w.windowEnd.toLocalTime()
    val h = end.hour % 12
    val ends = "${if (h == 0) 12 else h}:${"%02d".format(end.minute)}${if (end.hour < 12) "a" else "p"}"
    // Say where the 24-hour numbers come from: "24h KGFL→6:30a", "24h home→", "24h model→"...
    val src = w.source24
    val tag = when {
        src == "model" -> "24h→$ends"
        src.startsWith("model") -> "24h model→$ends"
        src.startsWith("collecting") -> "24h ${src.removePrefix("collecting ")}: " +
            (w.collectingHours?.let { "collecting (${it}h of 24)" } ?: "waiting for a full day")
        else -> "24h $src→$ends"
    }
    if (p.show24h && (hi24 == null || lo24 == null)) withStyle(SpanStyle(color = Dim, fontSize = small)) { append("  $tag") }
    if (p.show24h && hi24 != null && lo24 != null) {
        withStyle(SpanStyle(color = Dim, fontSize = small)) { append("  $tag ") }
        withStyle(SpanStyle(color = HiRed)) { append("H:${hi24.roundToInt()}°") }
        withStyle(SpanStyle(color = LoBlue)) { append(" L:${lo24.roundToInt()}°") }
    }
    if (p.showSun != "off") w.sunText(p.showSun == "utc", p.showSun == "local24")?.let { sun ->
        withStyle(SpanStyle(color = Dim, fontSize = small)) { append("  ☀") }
        withStyle(SpanStyle(color = Color(0xFFFFD75F))) { append(sun) }
    }
}

private fun solarLine(r: net.kd2yfy.hamradiobanner.core.SolarReport, p: Prefs) = buildAnnotatedString {
    withStyle(SpanStyle(color = Amber)) { append("☀ SOLAR") }
    val groups = solarSegments(r, p.propChoice)
    if (groups.isEmpty()) {
        withStyle(SpanStyle(color = Dim)) { append("  nothing selected - see Settings") }
        return@buildAnnotatedString
    }
    groups.forEach { g ->
        withStyle(SpanStyle(color = Color(0xFF4A4A5A))) { append("  │  ") }
        g.forEachIndexed { i, seg ->
            if (i > 0 && seg.text != "/" && g[i - 1].text != "/") append(" ")
            withStyle(SpanStyle(color = if (seg.label) Muted else ratingColor(seg.rating))) { append(seg.text) }
        }
    }
}

/** Background and text colour for an alert: red for severe and extreme, orange moderate, yellow minor. */
private fun alertColors(a: WeatherAlert): Pair<Color, Color> = when {
    a.level >= 3 -> Color(0xFFB91C1C) to Color.White
    a.level == 2 -> Color(0xFFC2410C) to Color.White
    else -> Color(0xFFFACC15) to Color(0xFF111111)
}

/** Every active alert side by side on one line, each coloured by its severity, most serious first.
 *  Swipe sideways if they don't all fit; tap for every alert in full. */
@Composable
private fun AlertBar(alerts: List<WeatherAlert>, size: TextUnit, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())
            .clickable(onClickLabel = "read the alert details", role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) {
                contentDescription = "Weather alert: " + alerts.joinToString("; ") { "${it.event} ${it.until}".trim() }
            },
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
    ) {
        for (a in alerts) {
            val (bg, fg) = alertColors(a)
            Text(listOf("⚠ ${a.event.uppercase()}", a.until).filter { it.isNotEmpty() }.joinToString(" "),
                color = fg, fontSize = size, fontWeight = FontWeight.Bold, maxLines = 1,
                modifier = Modifier.background(bg, RoundedCornerShape(8.dp)).padding(horizontal = 12.dp, vertical = 6.dp))
        }
    }
}
