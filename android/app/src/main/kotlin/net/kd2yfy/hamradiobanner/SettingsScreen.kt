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
import kotlin.math.roundToInt

/** Settings: edits a copy, saved together with Save (so typing doesn't trigger downloads). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsScreen(initial: Prefs, onSave: (Prefs) -> Unit, onCancel: (() -> Unit)?) {
    var p by remember { mutableStateOf(initial) }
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
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(!p.celsius, { p = p.copy(celsius = false) }); Text("°F", color = Color.White)
            Spacer(Modifier.padding(8.dp))
            RadioButton(p.celsius, { p = p.copy(celsius = true) }); Text("°C", color = Color.White)
        }
        Toggle("Current conditions (sunny, rain, snow, windy…)", p.showConditions) { p = p.copy(showConditions = it) }
        Toggle("Today's forecast high/low", p.showHiLo) { p = p.copy(showHiLo = it) }
        Toggle("24-hour high/low", p.show24h) { p = p.copy(show24h = it) }
        if (p.show24h) OutlinedTextField(p.dayEnd, { p = p.copy(dayEnd = it) }, singleLine = true,
            label = { Text("…ending at (24-hour time, e.g. 06:30)") })

        Section("Propagation")
        Toggle("Solar & band conditions ticker", p.showSolar) { p = p.copy(showSolar = it) }
        if (p.showSolar) {
            Check("Solar numbers (SFI, A/K, X-ray, wind, Bz…)", p.propSolar) { p = p.copy(propSolar = it) }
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
    Text(title, color = Blue, fontSize = 16.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 10.dp))
}

@Composable
private fun Toggle(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = Color.White, modifier = Modifier.weight(1f))
        Switch(on, onChange)
    }
}

@Composable
private fun Check(label: String, on: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(on, onChange)
        Text(label, color = Color.White, fontSize = 13.sp, modifier = Modifier.padding(end = 6.dp))
    }
}
