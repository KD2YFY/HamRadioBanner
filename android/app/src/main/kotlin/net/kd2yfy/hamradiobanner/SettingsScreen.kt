package net.kd2yfy.hamradiobanner

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import net.kd2yfy.hamradiobanner.core.ES_ITEMS
import net.kd2yfy.hamradiobanner.core.HF_GROUPS
import net.kd2yfy.hamradiobanner.core.StationSource
import net.kd2yfy.hamradiobanner.core.Release
import net.kd2yfy.hamradiobanner.core.desktopDownloads
import net.kd2yfy.hamradiobanner.core.newerRelease
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import java.io.File
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.clickable
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.text.input.PasswordVisualTransformation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Settings: edits a copy, saved together with Save (so typing doesn't trigger downloads). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(initial: Prefs, onSave: (Prefs) -> Unit, onCancel: (() -> Unit)?, onTest: (Prefs) -> String,
                   backgroundFile: File, installedVersion: String, loadReleases: () -> List<Release>,
                   onInstall: (Release) -> Unit) {
    var p by remember { mutableStateOf(initial) }
    var testing by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val uriHandler = LocalUriHandler.current
    var releases by remember { mutableStateOf<List<Release>?>(null) }
    var releasesError by remember { mutableStateOf(false) }
    var showReleases by remember { mutableStateOf(false) }
    var updateCheck by remember { mutableStateOf<String?>(null) }
    // Pick a background picture; the app keeps its own copy, so deleting the photo doesn't break it.
    val pickPicture = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)!!.use { input -> backgroundFile.outputStream().use { input.copyTo(it) } }
                }.isSuccess
            }
            if (ok) p = p.copy(bgImage = System.currentTimeMillis())
        }
    }
    val updating by Updater.status.collectAsStateWithLifecycle()
    UpdateProblems(updating)
    if (showReleases) {
        // Show off the other builds: the desktop app for Windows, macOS and Linux.
        val stable = releases?.firstOrNull { !it.prerelease } ?: releases?.firstOrNull()
        AlertDialog(onDismissRequest = { showReleases = false }, title = { Text("Get it on your computer") },
            confirmButton = { TextButton(onClick = { showReleases = false }) { Text("Close") } },
            dismissButton = {
                TextButton(onClick = {
                    val link = stable?.page ?: "https://github.com/KD2YFY/HamRadioBanner/releases/latest"
                    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                        .putExtra(Intent.EXTRA_SUBJECT, "Ham Radio Banner")
                        .putExtra(Intent.EXTRA_TEXT, "Ham Radio Banner for Windows, macOS and Linux: $link"), "Share download link"))
                }) { Text("Share link") }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Ham Radio Banner also runs on Windows, macOS and Linux as an always-on-top banner. " +
                        "Tap to download, or Share the link to open it on your computer.", color = Muted, fontSize = 12.sp)
                    when {
                        releasesError -> Text("Couldn't reach GitHub.", color = Dim)
                        stable == null -> Text("Loading…", color = Dim)
                        else -> (stable.desktopDownloads() + ("All downloads" to stable.page)).forEach { (label, url) ->
                            OutlinedButton(onClick = { runCatching { uriHandler.openUri(url) } }, modifier = Modifier.fillMaxWidth()) {
                                Text(label)
                            }
                        }
                    }
                }
            })
    }
    updateCheck?.let { msg ->
        AlertDialog(onDismissRequest = { updateCheck = null }, title = { Text("Check for updates") }, text = { Text(msg) },
            confirmButton = { TextButton(onClick = { updateCheck = null }) { Text("OK") } })
    }
    Column(
        Modifier.fillMaxSize().background(Bg).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Text("Ham Radio Banner", color = Amber, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        if (initial.firstRun) Text("Welcome! Enter your callsign and weather location to get started.", color = Muted)

        Section("Station")
        OutlinedTextField(p.callsign, { p = p.copy(callsign = it.uppercase().trim()) }, label = { Text("Callsign") },
            singleLine = true, modifier = Modifier.fillMaxWidth())

        Section("Weather")
        Toggle("Show weather", p.showWeather) { p = p.copy(showWeather = it) }
        OutlinedTextField(p.location, { p = p.copy(location = it) }, singleLine = true, modifier = Modifier.fillMaxWidth(),
            label = { Text("Location (town and state, ZIP code, or blank for automatic)") })
        Row(Modifier.selectableGroup(), verticalAlignment = Alignment.CenterVertically) {
            Choice("°F", !p.celsius) { p = p.copy(celsius = false) }
            Spacer(Modifier.padding(8.dp))
            Choice("°C", p.celsius) { p = p.copy(celsius = true) }
        }
        Toggle("Current conditions (sunny, rain, snow, windy…)", p.showConditions) { p = p.copy(showConditions = it) }
        Toggle("Today's forecast high/low", p.showHiLo) { p = p.copy(showHiLo = it) }
        Toggle("24-hour high/low", p.show24h) { p = p.copy(show24h = it) }
        Toggle("National Weather Service alerts (US)", p.showAlerts) { p = p.copy(showAlerts = it) }
        if (p.show24h) OutlinedTextField(p.dayEnd, { p = p.copy(dayEnd = it) }, singleLine = true,
            label = { Text("…ending at (24-hour time, e.g. 06:30)") })
        Text("Sunrise / sunset (for grey-line DX)", color = Color.White)
        Column(Modifier.selectableGroup()) {
            listOf("local" to "Local time (AM/PM)", "local24" to "Local time (24-hour)", "utc" to "UTC", "off" to "Off")
                .forEach { (key, label) -> Choice(label, p.showSun == key, Modifier.fillMaxWidth()) { p = p.copy(showSun = key) } }
        }

        Section("Station data")
        Text("Where the 24-hour high/low (and optionally the current temperature) comes from.", color = Muted, fontSize = 13.sp)
        val source = StationSource.of(p.stationSource)
        Column(Modifier.selectableGroup()) {
            StationSource.entries.forEach { src ->
                Choice(src.title, src == source, Modifier.fillMaxWidth()) { p = p.copy(stationSource = src.key) }
            }
        }
        val hint = when (source) {
            StationSource.NWS -> "Blank = the NWS station nearest your weather location, or an ID like KGFL. No account needed (US only)."
            StationSource.MODEL -> "Model data needs no station."
            StationSource.APRS -> "Backyard stations from the Citizen Weather Observer Program. Free account at aprs.fi (key under Account settings); find a station with a WX icon on the aprs.fi map. The 24-hour high/low appears after the app has a full day of readings."
            StationSource.SYNOPTIC -> "100,000+ stations near you. Request a free open-access token at synopticdata.com/open-access. Blank station = nearest."
            StationSource.WU -> "Your station ID and the API key from wunderground.com > My Profile > API Keys (free for station owners)."
            StationSource.AMBIENT -> "Both keys from ambientweather.net > Account > API Keys. MAC only if you have several stations."
            StationSource.ECOWITT -> "MAC address, API key and Application key from ecowitt.net > User Profile > Private Center."
        }
        Text(hint, color = Muted, fontSize = 12.sp)
        if (source != StationSource.MODEL) {
            val stationLabel = when (source) {
                StationSource.NWS -> "Station ID (blank = nearest)"; StationSource.APRS -> "Callsign or CWOP ID (e.g. KD2XXX-13)"
                StationSource.SYNOPTIC -> "Station ID (blank = nearest)"; StationSource.WU -> "Station ID (e.g. KNYWARRE12)"
                StationSource.AMBIENT -> "MAC address (optional)"; else -> "MAC address"
            }
            OutlinedTextField(p.station, { p = p.copy(station = it.uppercase()) }, label = { Text(stationLabel) },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            if (source.needsKey) OutlinedTextField(p.apiKey, { p = p.copy(apiKey = it.trim()) }, label = { Text(if (source == StationSource.SYNOPTIC) "API token" else "API key") },
                singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
            if (source.needsAppKey) OutlinedTextField(p.appKey, { p = p.copy(appKey = it.trim()) }, label = { Text("Application key") },
                singleLine = true, visualTransformation = PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth())
            Toggle("Also use the station for the current temperature", p.stationCurrent) { p = p.copy(stationCurrent = it) }
            OutlinedButton(enabled = !testing, onClick = {
                testing = true
                scope.launch {
                    testResult = withContext(Dispatchers.IO) { onTest(p) }
                    testing = false
                }
            }) { Text(if (testing) "Testing…" else "Test station") }
        }

        Section("Propagation")
        Toggle("Solar & band conditions ticker", p.showSolar) { p = p.copy(showSolar = it) }
        if (p.showSolar) {
            Check("Solar numbers (SFI, A/K, X-ray, wind, Bz…)", p.propSolar) { p = p.copy(propSolar = it) }
            Check("VHF outlook (aurora watch, 6m F2, sporadic-E season)", p.propVhf) { p = p.copy(propVhf = it) }
            Text("HF bands", color = Muted, fontSize = 13.sp)
            FlowRow { HF_GROUPS.forEach { b ->
                Check(b.replace("m-", "–"), b in p.propHf) { on -> p = p.copy(propHf = if (on) p.propHf + b else p.propHf - b) }
            } }
            Text("Sporadic-E / aurora", color = Muted, fontSize = 13.sp)
            FlowRow { ES_ITEMS.forEach { (k, label) ->
                Check(label.replace(" Es", ""), k in p.propEs) { on -> p = p.copy(propEs = if (on) p.propEs + k else p.propEs - k) }
            } }
            Text("HamQSL rates HF in these four groups (no 160m rating).", color = Muted, fontSize = 12.sp)
        }

        Section("News")
        Toggle("News ticker (tap it to read headlines)", p.showNews) { p = p.copy(showNews = it) }
        if (p.showNews) {
            OutlinedTextField(p.feeds, { p = p.copy(feeds = it) }, modifier = Modifier.fillMaxWidth().height(140.dp),
                label = { Text("Feeds: one per line, \"Name | address\" or a website") })
            Text("Headlines per feed: ${p.perFeed}", color = Color.White)
            Slider(p.perFeed.toFloat(), { p = p.copy(perFeed = it.roundToInt()) }, valueRange = 1f..10f, steps = 8)
        }

        Section("Display")
        Text("Text size: ${(p.textScale * 100).roundToInt()}%", color = Color.White)
        Slider(p.textScale, { p = p.copy(textScale = (it * 20).roundToInt() / 20f) }, valueRange = 0.6f..1.6f)
        Toggle("Keep the screen on (shack display)", p.keepScreenOn) { p = p.copy(keepScreenOn = it) }
        Toggle("Scroll the tickers", p.scrollTickers) { p = p.copy(scrollTickers = it) }
        Text("Turn off to keep the tickers still (swipe them sideways to read). They also stay still when " +
            "Android's Remove animations setting is on.", color = Muted, fontSize = 12.sp)

        Text("Background", color = Color.White)
        FlowRow(Modifier.selectableGroup(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf(0xFF0A0A0F to "Near black", 0xFF000000 to "Black", 0xFF0B1A33 to "Navy",
                   0xFF0F2A1D to "Dark green", 0xFF2A1030 to "Plum", 0xFF2B2B2B to "Charcoal").forEach { (c, name) ->
                val chosen = p.bgImage == 0L && p.bgColor == c
                Box(Modifier.size(48.dp)
                    .selectable(chosen, role = Role.RadioButton) { p = p.copy(bgColor = c, bgImage = 0) }
                    .semantics { contentDescription = "$name background" }
                    .padding(5.dp)
                    .background(Color(c), RoundedCornerShape(8.dp))
                    .border(if (chosen) 3.dp else 2.dp, if (chosen) Amber else Color(0xFF6A6A7A), RoundedCornerShape(8.dp)))
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = {
                pickPicture.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }) { Text(if (p.bgImage > 0) "Choose another picture" else "Use a picture…") }
            if (p.bgImage > 0) OutlinedButton(onClick = { p = p.copy(bgImage = 0) }) { Text("Remove picture") }
        }
        if (p.bgImage > 0) {
            Text("Darken picture: ${(p.bgDim * 100).roundToInt()}%", color = Color.White)
            Slider(p.bgDim, { p = p.copy(bgDim = it) }, valueRange = 0f..0.9f)
        }
        Text("Ticker band: ${(p.tickerOpacity * 100).roundToInt()}% solid", color = Color.White)
        Slider(p.tickerOpacity, { p = p.copy(tickerOpacity = it) }, valueRange = 0f..1f)

        Section("Updates")
        Text("Version $installedVersion", color = Color.White)
        if (!BuildConfig.SELF_UPDATE) {
            Text("Google Play keeps Ham Radio Banner up to date.", color = Muted, fontSize = 12.sp)
            OutlinedButton(onClick = {
                showReleases = true; releases = null; releasesError = false
                scope.launch {
                    runCatching { withContext(Dispatchers.IO) { loadReleases() } }
                        .onSuccess { releases = it }.onFailure { releasesError = true }
                }
            }) { Text("Get it on your computer") }
        } else {
        Toggle("Install updates automatically", p.autoUpdate) { p = p.copy(autoUpdate = it) }
        Text("On Android 12 and newer, updates install by themselves after the first one; older Android asks " +
            "you to tap Update. The app closes for a moment while it updates.", color = Muted, fontSize = 12.sp)
        Toggle("Also tell me about test versions (pre-releases)", p.betaUpdates) { p = p.copy(betaUpdates = it) }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            OutlinedButton(onClick = {
                scope.launch {
                    runCatching { withContext(Dispatchers.IO) { loadReleases() } }.onSuccess { list ->
                        val newer = newerRelease(list, installedVersion, p.betaUpdates)
                        if (newer == null) updateCheck = "You're up to date - version $installedVersion is the latest."
                        else onInstall(newer)
                    }.onFailure { updateCheck = "Couldn't reach GitHub to check for updates." }
                }
            }) { Text("Check for updates now") }
            OutlinedButton(onClick = {
                showReleases = true; releases = null; releasesError = false
                scope.launch {
                    runCatching { withContext(Dispatchers.IO) { loadReleases() } }
                        .onSuccess { releases = it }.onFailure { releasesError = true }
                }
            }) { Text("Get it on your computer") }
        }
        }

        HorizontalDivider(color = Color(0xFF3A3A4A))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(onClick = { onSave(p) }) { Text("Save") }
            if (onCancel != null) OutlinedButton(onClick = onCancel) { Text("Cancel") }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Section(title: String) {
    Text(title, color = Blue, fontSize = 16.sp, fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 10.dp).semantics { heading() })
}

/** A radio button with its label; the whole thing is one tappable, announced choice. */
@Composable
private fun Choice(label: String, selected: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(modifier.selectable(selected, role = Role.RadioButton, onClick = onClick).minimumInteractiveComponentSize(),
        verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected, null)
        Text(label, color = Color.White, modifier = Modifier.padding(end = 6.dp))
    }
}

@Composable
private fun Toggle(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    // The whole row is one switch for TalkBack and touch, read as "label, switch, on/off".
    Row(Modifier.fillMaxWidth().toggleable(on, role = Role.Switch, onValueChange = onChange).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, modifier = Modifier.weight(1f))
        Switch(on, null)
    }
}

@Composable
private fun Check(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.toggleable(on, role = Role.Checkbox, onValueChange = onChange).minimumInteractiveComponentSize(),
        verticalAlignment = Alignment.CenterVertically) {
        Checkbox(on, null)
        Text(label, color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(end = 6.dp))
    }
}
