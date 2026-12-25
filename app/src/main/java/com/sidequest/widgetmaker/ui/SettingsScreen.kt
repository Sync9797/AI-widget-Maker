@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.sidequest.widgetmaker.ui

import kotlinx.coroutines.launch
import com.sidequest.widgetmaker.music.Music
import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Switch
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.sidequest.widgetmaker.feeds.FeedSnapshot
import com.sidequest.widgetmaker.data.DesignStore
import com.sidequest.widgetmaker.spec.MaterialSlot
import com.sidequest.widgetmaker.spec.TapKind
import com.sidequest.widgetmaker.feeds.Health
import com.sidequest.widgetmaker.feeds.MonsterQuest
import androidx.health.connect.client.PermissionController
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import com.sidequest.widgetmaker.spec.Look
import com.sidequest.widgetmaker.spec.Starters
import com.sidequest.widgetmaker.widget.OneUiBackdrop
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.foundation.horizontalScroll
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.foundation.clickable
import androidx.compose.material3.Surface
import androidx.compose.ui.window.Dialog
import com.sidequest.widgetmaker.spec.WidgetTheme
import com.sidequest.widgetmaker.widget.AiWidget
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

/** Settings: the Claude key, and the data sources widgets can show. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsContent(viewModel: MakerViewModel, state: MakerState, columns: Int, header: @Composable () -> Unit) {
    var apiKey by remember { mutableStateOf(viewModel.apiKey) }
    var form by remember { mutableStateOf(SourcesForm.from(state.sources)) }
    val context = LocalContext.current

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, end = 16.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        header()
        // The sections in two columns on a big screen, each going under the shorter column so far.
        Masonry(columns, 14.dp) {
            Section("Widget style", "Restyles the colors of all your widgets. Layouts stay as designed.") {
                androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    WidgetTheme.everywhere.forEach { theme ->
                        FilterChip(state.theme == theme, { viewModel.setTheme(theme) }, { Text(theme.label) })
                    }
                }
                Text(
                    when (state.theme) {
                        WidgetTheme.glass -> "Smoky see-through glass with white text. Icons and bars keep their colors."
                        WidgetTheme.expressive -> "Material 3 Expressive, Google's newest design language: solid panels pooled from your " +
                            "phone's colors (wallpaper or One UI color palette), with a second color for what matters. Shaped widgets " +
                            "(cookie, flower, circle) are bold; cards are soft. Light or dark with your phone."
                        WidgetTheme.material -> "Your phone's colors (wallpaper or One UI color palette, Android 12+), light or dark with your phone."
                        WidgetTheme.original -> "The colors Claude chose for each design."
                        WidgetTheme.oneui -> "Like Samsung One UI: your wallpaper behind each widget, blurred and frosted, with " +
                            "text that turns dark or light to suit it and accents in your color palette."
                        WidgetTheme.ambient -> "Music widgets only: frosted from the album art of what's playing."
                        WidgetTheme.liquid -> "Clear glass: your wallpaper shows through, only lightly blurred, with a bright rim " +
                            "that glints at the corners."
                        WidgetTheme.tonal -> "Solid panels in a rich tone of your phone's colors, like Pixel's Material You widgets. " +
                            "Light or dark with your phone."
                        WidgetTheme.timeOfDay -> "Each panel takes the sky's color through the day: deep blue at night, warm at " +
                            "sunrise and sunset, blue by day (by your weather's sunrise and sunset when it's on)."
                        WidgetTheme.studio -> "Soft off-white cards (graphite in dark mode) with near-black text and one accent from your phone's colors " +
                            "for what matters: tick marks, level meters and date chips. Light or dark with your phone."
                        WidgetTheme.outline -> "No panel: just a thin outline, with your widget's content right on the wallpaper. " +
                            "Text turns dark or light to suit it. Best on calm wallpapers."
                    },
                    style = MaterialTheme.typography.bodySmall,
                )
                if (state.theme == WidgetTheme.oneui || state.theme == WidgetTheme.liquid) OneUiBlurControls(onChanged = viewModel::refreshWidgets)
                if (state.theme == WidgetTheme.liquid) LiquidClarityChips(onChanged = viewModel::refreshWidgets)
                if (state.theme == WidgetTheme.expressive) MaterialSwatches()
            }

            Section(
                "Widget look",
                "Shape and size for all your widgets. Each widget can also pick its own shape in its settings (long-press it).",
            ) { LookControls(state.theme, onChange = viewModel::setLook) }

            Section(
                "Updates",
                "You have version ${com.sidequest.widgetmaker.update.Updater.currentVersion}. New versions come from the app's GitHub page; " +
                    "updating keeps your widgets, designs and settings.",
            ) {
                val context = LocalContext.current
                var onStart by remember { mutableStateOf(com.sidequest.widgetmaker.update.Updater.checkOnStart(context)) }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedButton(onClick = { viewModel.checkForUpdates() }, enabled = !state.update.checking) { Text("Check for updates") }
                    state.update.note?.let { Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f)) }
                }
                state.update.available?.let { UpdateCard(it, state.update, viewModel::installUpdate, viewModel::laterUpdate) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Check when the app opens", modifier = Modifier.weight(1f))
                    Switch(checked = onStart, onCheckedChange = {
                        onStart = it
                        com.sidequest.widgetmaker.update.Updater.setCheckOnStart(context, it)
                    })
                }
            }

            Section(
                "Update frequency",
                "How often weather, health, calendar and the rest refresh in the background. More often uses a little " +
                    "more battery. Music and Side Quest update right away anyway.",
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(15 to "15 min", 30 to "30 min", 60 to "1 hour").forEach { (m, label) ->
                        FilterChip(state.sources.refreshMinutes == m, { viewModel.setRefreshMinutes(m) }, { Text(label) })
                    }
                }
            }

            Section(
                "Countdowns",
                "Days until things you're looking forward to, for the Countdown widget. Pick a date, or an event from your calendar.",
            ) { CountdownControls(state.sources.countdowns, viewModel::setCountdowns) }

            Section(
                "When you tap a widget",
                "Headlines, events and calendar entries open themselves. The rest of a widget opens an app " +
                    "for what it shows. Clock, calendar, maps and battery use your phone's defaults unless you pick one.",
            ) { TapChoices() }

            Section(
                "Claude",
                "Optional. Without a key, designs are made free in the Claude app or claude.ai and pasted back. " +
                    "With an Anthropic API key (from console.anthropic.com, paid per use) they're made automatically. " +
                    "Stored only on this phone.",
            ) {
                Secret("API key", apiKey, "sk-ant-…") { apiKey = it }
            }

            Section("Your town", "Used for weather, local news and nearby events. Free, no account needed.") {
                Field("Town or city", form.town, "Austin") { form = form.copy(town = it) }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(form.fahrenheit, { form = form.copy(fahrenheit = true) }, { Text("°F, miles") })
                    FilterChip(!form.fahrenheit, { form = form.copy(fahrenheit = false) }, { Text("°C, km") })
                }
                FollowLocation(form.weatherHere, WEATHER_HERE) { form = form.copy(weatherHere = it) }
            }

            Section("Crypto", "Prices from CoinGecko. Free, no account needed.") {
                Field("Coins", form.coins, "BTC, ETH, SOL") { form = form.copy(coins = it) }
                Field("Currency", form.currency, "USD") { form = form.copy(currency = it) }
            }

            Section(
                "Traffic",
                "Your commute time with live traffic, from TomTom. Get a free key at developer.tomtom.com " +
                    "(sign up, then copy the key from your dashboard). Mornings show the trip to work; from noon, the trip home (or let it follow where you are, below).",
            ) {
                Secret("TomTom key", form.tomtomKey, "") { form = form.copy(tomtomKey = it) }
                AddressField("Home address", form.home, "123 Main St, Austin TX", form.tomtomKey, viewModel) { form = form.copy(home = it) }
                AddressField("Work address", form.work, "500 Congress Ave, Austin TX", form.tomtomKey, viewModel) { form = form.copy(work = it) }
                FollowLocation(form.followLocation, TRAFFIC_HERE) { form = form.copy(followLocation = it) }
            }

            Section("Local news", "Headlines from Google News. Free, no account needed. Leave the topic blank for news about your town.") {
                Field("Topic (optional)", form.newsTopic, "Austin food, Texas Longhorns…") { form = form.copy(newsTopic = it) }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Hide obituaries", style = MaterialTheme.typography.bodyLarge)
                        Text("Leaves death notices and funeral announcements out of news and events.", style = MaterialTheme.typography.bodySmall)
                    }
                    Switch(checked = form.hideObituaries, onCheckedChange = { form = form.copy(hideObituaries = it) })
                }
                Field("Hide headlines with these words (optional)", form.mutedWords, "election, crash, …") { form = form.copy(mutedWords = it) }
            }

            Section(
                "Your calendar",
                "Your upcoming events (next 7 days) for \"up next\" widgets, from the calendars on this phone " +
                    "(Samsung Calendar, Google Calendar and any you subscribe to). Read on the phone only; nothing is uploaded.",
            ) {
                val askCalendar = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                    form = form.copy(calendar = granted)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Show my calendar", modifier = Modifier.weight(1f))
                    Switch(
                        checked = form.calendar,
                        onCheckedChange = { on ->
                            if (on && context.checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
                                askCalendar.launch(Manifest.permission.READ_CALENDAR)
                            } else {
                                form = form.copy(calendar = on)
                            }
                        },
                    )
                }
                if (form.calendar) {
                    CalendarChoices(form.hiddenCalendars) { form = form.copy(hiddenCalendars = it) }
                }
            }

            Section(
                "Device batteries",
                "Battery levels of your connected Bluetooth devices (earbuds, headphones, watches) for the Device batteries " +
                    "widgets, beside your phone and, with not-NOOP, your WHOOP strap. Read on the phone only.",
            ) {
                var allowed by remember { mutableStateOf(com.sidequest.widgetmaker.feeds.Devices.canSee(context)) }
                val askBluetooth = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
                    allowed = granted
                    if (granted) viewModel.refreshWidgets()
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("See Bluetooth devices", modifier = Modifier.weight(1f))
                    val context = androidx.compose.ui.platform.LocalContext.current
                    // Always enabled, so it's drawn in the app's colors (a disabled switch is near black in dark mode).
                    // Android only lets the app ask: turning it off opens the app's settings, where it's taken back.
                    Switch(
                        checked = allowed,
                        onCheckedChange = { on ->
                            if (on && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                                askBluetooth.launch(Manifest.permission.BLUETOOTH_CONNECT)
                            } else if (!on) {
                                context.startActivity(
                                    android.content.Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                                        .setData(android.net.Uri.fromParts("package", context.packageName, null)),
                                )
                            }
                        },
                    )
                }
                Text(
                    "Not every device tells Android its battery; those that don't are left out. Turning this off opens Android's settings for this app, where you take the permission back.",
                    style = MaterialTheme.typography.bodySmall,
                )
            }

            Section(
                "Exercise & health",
                "Steps, heart rate, kcal burned, workouts and sleep from Health Connect, where Samsung Health, WHOOP, " +
                    "Google Fit, Fitbit and others share their data (in Samsung Health: Settings → Health Connect). " +
                    "Read on the phone only. WHOOP keeps its strain score to itself, so \"effort\" is estimated from your heart rate.\n\n" +
                    "NOOP (the offline WHOOP app): turn on Health Connect in NOOP's Data Sources screen, and widgets get its HRV, " +
                    "resting heart rate, blood oxygen, breathing rate, VO2 max and sleep (its data comes first when other apps share too). " +
                    "NOOP keeps its Charge score to itself, so \"charge\" here is estimated the same way, from HRV and resting heart rate " +
                    "against your own 30-day baseline (it needs about 5 days of data). Tapping a health widget opens NOOP when it's installed.\n\n" +
                    "not-NOOP (the fork) shares straight with this app instead: its own Charge, Rest and Effort, live heart rate " +
                    "and strap battery, with no Health Connect in between and no estimates. Nothing to set up; just install a not-NOOP " +
                    "build with sharing.",
            ) {
                HealthControls(form.health) { form = form.copy(health = it) }
                Field("Daily step goal", form.stepGoal, "8000", KeyboardType.Number) { form = form.copy(stepGoal = it) }
            }

            Section(
                "Music",
                "A now-playing widget for Spotify, YouTube Music, podcasts or any player: the song, artist, album art and " +
                    "play/pause, next and previous buttons. Android only shares what's playing with apps allowed notification " +
                    "access; this app uses it for the music and nothing else.",
            ) {
                MusicControls()
            }

            Section(
                "Notifications",
                "A widget of notifications you haven't seen yet (a smile when there are none). It uses the same notification " +
                    "access as music, leaves out silent and ongoing ones, and keeps what it shows on this phone.",
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Only messaging apps", style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Texts and chats (Messages, WhatsApp, Signal, Telegram, Discord…). Off shows every app's notifications that alert you.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                    Switch(checked = form.messagesOnly, onCheckedChange = { form = form.copy(messagesOnly = it) })
                }
                MusicControls(forNotifications = true)
            }

            Section(
                "Side Quest",
                "Widgets for the game: your eggs and how far to hatch, monsters out on adventures, and your steps and sleep.",
            ) {
                MonsterQuestControls(form.monsterQuest) { form = form.copy(monsterQuest = it) }
            }

            Section(
                "Nearby events",
                "Works without an account: recent local articles about events and things to do in your town. " +
                    "Optional: a free Ticketmaster key (developer.ticketmaster.com, Consumer Key under My Apps) " +
                    "gives exact listings with dates and venues instead.",
            ) {
                Secret("Ticketmaster key (optional)", form.ticketmasterKey, "") { form = form.copy(ticketmasterKey = it) }
                Field("Within (miles, Ticketmaster only)", form.radiusMiles, "25", KeyboardType.Number) { form = form.copy(radiusMiles = it) }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = {
                        viewModel.setApiKey(apiKey)
                        viewModel.saveSources(form)
                    },
                    enabled = !state.sourcesBusy,
                ) {
                    if (state.sourcesBusy) {
                        CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.size(8.dp))
                    }
                    Text("Save and test")
                }
            }
            state.sourcesStatus?.let {
                Text(it, color = if (it.startsWith("Saved.")) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error)
            }
            }
            if (state.snapshot.values.isNotEmpty()) LatestValues(state.snapshot)
            Credits()
        }
    }
}

/** Open-source work the app ships with, and its license. */
@Composable
private fun Credits() {
    val context = LocalContext.current
    var showLicense by remember { mutableStateOf(false) }
    var showFontLicense by remember { mutableStateOf(false) }
    if (showFontLicense) {
        val text = remember {
            runCatching { context.resources.openRawResource(com.sidequest.widgetmaker.R.raw.inter_license).bufferedReader().readText() }.getOrDefault("")
        }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showFontLicense = false },
            title = { Text("Inter license") },
            text = { Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = { showFontLicense = false }) { Text("Close") } },
        )
    }
    Section("Credits", "Open-source work in this app.") {
        Text("Weather icons: Meteocons by Bas Milius (github.com/basmilius/meteocons), MIT License.", style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = { showLicense = true }) { Text("Read the license") }
        Text("Font: Inter by The Inter Project Authors (github.com/rsms/inter), SIL Open Font License 1.1.", style = MaterialTheme.typography.bodyMedium)
        TextButton(onClick = { showFontLicense = true }) { Text("Read the font license") }
    }
    if (showLicense) {
        val text = remember {
            runCatching { context.resources.openRawResource(com.sidequest.widgetmaker.R.raw.meteocons_license).bufferedReader().readText() }.getOrDefault("")
        }
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { showLicense = false },
            title = { Text("Meteocons license") },
            text = { Text(text, style = MaterialTheme.typography.bodySmall, modifier = Modifier.verticalScroll(rememberScrollState())) },
            confirmButton = { TextButton(onClick = { showLicense = false }) { Text("Close") } },
        )
    }
}

/** What the widgets will show right now, so you can check each source. */
@Composable
private fun LatestValues(snapshot: FeedSnapshot) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("Latest data", style = MaterialTheme.typography.titleMedium)
            snapshot.values.toSortedMap().forEach { (name, value) ->
                Text("$name: $value", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

@Composable
private fun Section(title: String, about: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth(), border = cardEdge()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(about, style = MaterialTheme.typography.bodySmall)
            content()
        }
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    hint: String,
    keyboard: KeyboardType = KeyboardType.Text,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(label) },
        placeholder = { Text(hint) },
        keyboardOptions = KeyboardOptions(keyboardType = keyboard),
    )
}

/**
 * An address field that suggests addresses as you type (from TomTom with the key entered above, else from
 * OpenStreetMap), nearest your town first. Picking one fills the field; typing on stays free text, looked up when
 * saved as before. A line under it says when it's looking, or why nothing came back.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddressField(label: String, value: String, hint: String, tomtomKey: String, viewModel: MakerViewModel, onChange: (String) -> Unit) {
    var suggestions by remember { mutableStateOf(emptyList<com.sidequest.widgetmaker.feeds.Place>()) }
    var note by remember { mutableStateOf<String?>(null) }
    // Only what you type asks for suggestions: not the saved address showing, nor one just picked.
    var typed by remember { mutableStateOf(false) }
    LaunchedEffect(value, tomtomKey, typed) {
        if (!typed || value.trim().length < 3) { suggestions = emptyList(); note = null; return@LaunchedEffect }
        // Wait for a pause in typing, so each letter doesn't cost a lookup.
        kotlinx.coroutines.delay(350)
        note = "Looking up addresses…"
        val found = viewModel.suggestAddresses(value, tomtomKey)
        suggestions = found.places.filter { it.name != value.trim() }
        note = found.note
    }
    Column {
        ExposedDropdownMenuBox(expanded = suggestions.isNotEmpty(), onExpandedChange = { if (!it) suggestions = emptyList() }) {
            OutlinedTextField(
                value = value,
                onValueChange = { typed = true; onChange(it) },
                modifier = Modifier.fillMaxWidth().menuAnchor(MenuAnchorType.PrimaryEditable),
                singleLine = true,
                label = { Text(label) },
                placeholder = { Text(hint) },
            )
            ExposedDropdownMenu(expanded = suggestions.isNotEmpty(), onDismissRequest = { suggestions = emptyList() }) {
                suggestions.forEach { place ->
                    DropdownMenuItem(
                        text = { Text(place.name, maxLines = 2) },
                        onClick = {
                            viewModel.pickAddress(place)
                            typed = false
                            suggestions = emptyList()
                            note = null
                            onChange(place.name)
                        },
                    )
                }
            }
        }
        note?.let { Text(it, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(start = 16.dp, top = 4.dp)) }
    }
}

@Composable
private fun Secret(label: String, value: String, hint: String, onChange: (String) -> Unit) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text(label) },
        placeholder = { Text(hint) },
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
    )
}

/**
 * The colors Material 3 widgets use on this phone right now, read from the
 * same system colors the launcher uses, to compare with the phone's palette.
 */
@Composable
private fun MaterialSwatches() {
    val context = LocalContext.current
    val slots = listOf(
        "Background" to MaterialSlot.Surface,
        "Panel" to MaterialSlot.Container,
        "Text" to MaterialSlot.Text,
        "Accent" to MaterialSlot.Primary,
    )
    Text("Your phone's colors right now:", style = MaterialTheme.typography.bodySmall)
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        slots.forEach { (label, slot) ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Color(context.getColor(AiWidget.materialRes(slot))))
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                )
                Text(label, style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

/** One row per kind of tap, showing which app it opens; tap a row to change it. */
@Composable
private fun TapChoices() {
    val context = LocalContext.current
    val store = remember { DesignStore(context) }
    var version by remember { mutableStateOf(0) }
    var editing by remember { mutableStateOf<TapKind?>(null) }
    val labels = remember(version) {
        val pm = context.packageManager
        TapKind.entries.associateWith { kind ->
            when (val choice = store.tapApp(kind)) {
                null -> when {
                    kind == TapKind.health && Health.installedNoop(context) != null -> "NOOP"
                    kind == TapKind.music -> "The app that's playing"
                    AppOpener.hasSystemDefault(kind) -> "Phone's default"
                    else -> "Ask every time"
                }
                AppOpener.WEB -> "On the web"
                else -> runCatching { pm.getApplicationLabel(pm.getApplicationInfo(choice, 0)).toString() }.getOrDefault(choice)
            }
        }
    }
    Column {
        TapKind.entries.forEach { kind ->
            Row(
                Modifier.fillMaxWidth().clickable { editing = kind }.padding(vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(kind.label, modifier = Modifier.weight(1f))
                Text(labels.getValue(kind), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
    editing?.let { kind ->
        Dialog(onDismissRequest = { editing = null }) {
            Surface(shape = MaterialTheme.shapes.extraLarge) {
                AppPicker(
                    kind = kind,
                    offerAlways = false,
                    onPicked = { choice, _ ->
                        store.setTapApp(kind, choice)
                        version++
                        editing = null
                    },
                    onCancel = { editing = null },
                    onAskEveryTime = {
                        store.setTapApp(kind, null)
                        version++
                        editing = null
                    },
                )
            }
        }
    }
}

/** One UI blur: where the wallpaper comes from, and how to make the blur real. */
@Composable
private fun OneUiBlurControls(onChanged: () -> Unit) {
    val context = LocalContext.current
    var version by remember { mutableStateOf(0) }
    val source = remember(version) { OneUiBackdrop.source(context) }
    // Back from allowing wallpaper access (or a new wallpaper): read it again and redraw the widgets.
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        val now = OneUiBackdrop.source(context)
        OneUiBackdrop.forgetCached()
        if (now != source) {
            version++
            onChanged()
        }
        onPauseOrDispose {}
    }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null && OneUiBackdrop.savePicked(context, uri)) {
            version++
            onChanged()
        }
    }
    Text(source.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Button(onClick = { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }) {
            Text(if (source == OneUiBackdrop.Source.Picked) "Pick again" else "Pick my wallpaper picture")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && source != OneUiBackdrop.Source.System) {
            OutlinedButton(onClick = {
                runCatching {
                    context.startActivity(
                        Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:${context.packageName}")),
                    )
                }
            }) { Text("Allow wallpaper access") }
        }
        if (source == OneUiBackdrop.Source.Picked) {
            TextButton(onClick = { OneUiBackdrop.forgetPicked(context); version++; onChanged() }) { Text("Forget picture") }
        }
    }
    Text(
        "Best: allow wallpaper access. The app then reads your wallpaper exactly as your home screen shows it, " +
            "zoomed and placed as you set it, and follows when you change it. A picked picture only lines up if your " +
            "wallpaper isn't zoomed in or moved. Then tap each widget once: it learns where it sits, so the blur " +
            "lines up with what's behind it.",
        style = MaterialTheme.typography.bodySmall,
    )
}

/** Corner radius, edge, size and 1-row ovals, with a live preview. */
@Composable
private fun LookControls(theme: WidgetTheme, onChange: (Look) -> Unit) {
    val context = LocalContext.current
    var look by remember { mutableStateOf(DesignStore(context).look) }
    /** Saves and redraws the home screen widgets. */
    fun update(new: Look) {
        // Liquid glass's clarity is set in another section: keep what's saved for it.
        look = new.copy(liquidClarity = DesignStore(context).look.liquidClarity)
        onChange(look)
    }
    /** While a slider moves: only the preview follows; it's saved when let go. */
    fun preview(new: Look) {
        look = new
    }
    val save = { onChange(look.copy(liquidClarity = DesignStore(context).look.liquidClarity)) }
    val samples = remember { Starters.all }
    val wide = samples.first { it.title == "Battery" }.design
    val square = samples.first { it.title == "Clock and weather" }.design
    // Wrapping (not scrolling), so each preview gets the card's width and shrinks to fit it instead of running off.
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        DesignPreview(wide, PreviewSize.Strip, theme, look = look)
        DesignPreview(square, PreviewSize.Square, theme, look = look)
    }

    LookSlider(
        "Corner radius", look.cornerRadius?.let { "$it" } ?: "Design's", (look.cornerRadius ?: 24).toFloat(), 0f..40f, 40, save,
    ) { preview(look.copy(cornerRadius = it.toInt())) }
    if (look.cornerRadius != null) TextButton(onClick = { update(look.copy(cornerRadius = null)) }) { Text("Use each design's radius") }
    LookSlider("Edge", "%.1f".format(look.edge), look.edge, 0f..3f, 12, save) { preview(look.copy(edge = it)) }
    LookSlider("Size", if (look.inset == 0) "Full" else "-${look.inset}", (16 - look.inset).toFloat(), 0f..16f, 16, save) {
        preview(look.copy(inset = 16 - it.toInt()))
    }

    Text("Bigger screens (foldables, tablets)", style = MaterialTheme.typography.bodyLarge)
    Text(
        "When a widget is bigger than a standard 2×2, like on an open foldable, its text and icons can grow with it. " +
            "Your launcher gives each screen its own size, so this follows the fold by itself.",
        style = MaterialTheme.typography.bodySmall,
    )
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        com.sidequest.widgetmaker.spec.AutoScale.entries.forEach { mode ->
            FilterChip(look.autoScale == mode, { update(look.copy(autoScale = mode)) }, { Text(mode.label) })
        }
    }
    Text(look.autoScale.about, style = MaterialTheme.typography.bodySmall)

    Text("Glass tone (One UI and Ambient)", style = MaterialTheme.typography.bodyLarge)
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        com.sidequest.widgetmaker.spec.GlassTone.entries.forEach { tone ->
            FilterChip(look.glassTone == tone, { update(look.copy(glassTone = tone)) }, { Text(tone.label) })
        }
    }
    Text(look.glassTone.about, style = MaterialTheme.typography.bodySmall)

    Text("Weather icons", style = MaterialTheme.typography.bodyLarge)
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        com.sidequest.widgetmaker.spec.WeatherIcons.entries.forEach { style ->
            FilterChip(look.weatherIcons == style, { update(look.copy(weatherIcons = style)) }, { Text(style.label) })
        }
    }
    Text(
        when (look.weatherIcons) {
            com.sidequest.widgetmaker.spec.WeatherIcons.classic -> "Simple flat icons in your widget's colors."
            com.sidequest.widgetmaker.spec.WeatherIcons.meteocons -> "Meteocons by Bas Milius: detailed weather icons in their own colors."
            com.sidequest.widgetmaker.spec.WeatherIcons.animated -> "Meteocons, with the current weather's icon always animated on your home screen (the forecast's stay still, to spare the battery)."
            com.sidequest.widgetmaker.spec.WeatherIcons.calm -> "Meteocons, with the current weather's icon playing for 6 seconds, then resting for 24, so it isn't distracting. It plays first whenever the widget redraws."
        },
        style = MaterialTheme.typography.bodySmall,
    )

    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Weather moods", style = MaterialTheme.typography.bodyLarge)
            Text(
                "Weather widgets take the weather's color: sky blue by day, warm at sunrise and sunset, slate in rain, " +
                    "indigo in snow, lavender when cloudy. At night they keep their usual look, and Expressive, Tonal, " +
                    "Outline and Liquid glass always keep theirs.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        Switch(checked = look.weatherMoods, onCheckedChange = { update(look.copy(weatherMoods = it)) })
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Glassier glass", style = MaterialTheme.typography.bodyLarge)
            Text("A soft sheen across the top of each widget and an edge that catches the light, like polished glass.", style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = look.premium, onCheckedChange = { update(look.copy(premium = it)) })
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("One UI proportions", style = MaterialTheme.typography.bodyLarge)
            Text("2×2 and 4×4 widgets keep the shape of Samsung's own (a touch taller than wide) instead of stretching tall in their cell.", style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = look.squareCells, onCheckedChange = { update(look.copy(squareCells = it)) })
    }

    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Oval 1-row widgets", style = MaterialTheme.typography.bodyLarge)
            Text("2×1 and 4×1 widgets become pills of this height (it also sets the height of any widget given the Pill shape).", style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = look.pillMaxHeight != null, onCheckedChange = { update(look.copy(pillMaxHeight = if (it) 52 else null)) })
    }
    look.pillMaxHeight?.let { maxH ->
        LookSlider("Pill height", "$maxH dp", maxH.toFloat(), 32f..96f, 64, save) { preview(look.copy(pillMaxHeight = it.toInt())) }
    }
}

@Composable
private fun LookSlider(
    label: String,
    value: String,
    current: Float,
    range: ClosedFloatingPointRange<Float>,
    steps: Int,
    onDone: () -> Unit,
    onChange: (Float) -> Unit,
) {
    Column {
        Row {
            Text(label, modifier = Modifier.weight(1f))
            Text(value, style = MaterialTheme.typography.titleSmall)
        }
        Slider(value = current, onValueChange = onChange, onValueChangeFinished = onDone, valueRange = range, steps = steps - 1)
    }
}

/** Connects Health Connect: shows where it stands and asks for access. */
@Composable
private fun HealthControls(on: Boolean, onChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    var status by remember { mutableStateOf<Health.Status?>(null) }
    var version by remember { mutableStateOf(0) }
    LaunchedEffect(version) { status = Health.status(context) }
    val ask = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) { granted ->
        onChange(granted.isNotEmpty())
        version++
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Show exercise & health", modifier = Modifier.weight(1f))
        Switch(checked = on, onCheckedChange = { want ->
            if (!want) onChange(false)
            else when (status) {
                Health.Status.Ready, Health.Status.Partly -> onChange(true)
                Health.Status.NeedsPermission -> ask.launch(Health.permissions)
                Health.Status.NeedsInstall -> runCatching { context.startActivity(Health.installIntent()) }
                else -> Unit
            }
        })
    }
    Text(
        when (status) {
            Health.Status.Ready -> "Connected to Health Connect."
            Health.Status.Partly -> "Connected, but some data isn't allowed. Tap below to allow the rest."
            Health.Status.NeedsPermission -> "Turn it on to choose what to share from Health Connect."
            Health.Status.NeedsInstall -> "Health Connect needs installing or updating first (turn it on to open the Play Store)."
            Health.Status.Unavailable -> "Health Connect isn't available on this phone."
            null -> "Checking Health Connect…"
        },
        style = MaterialTheme.typography.bodySmall,
    )
    if (status == Health.Status.Partly) TextButton(onClick = { ask.launch(Health.permissions) }) { Text("Allow the rest") }
    // What Health Connect actually shares, to see why a widget shows "--".
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    var report by remember { mutableStateOf<List<String>?>(null) }
    if (status == Health.Status.Ready || status == Health.Status.Partly) {
        TextButton(onClick = {
            report = listOf("Checking…")
            scope.launch { report = com.sidequest.widgetmaker.feeds.NoopBridge.diagnose(context) + Health.diagnose(context) }
        }) { Text("Check where health data comes from") }
    }
    report?.forEach { Text(it, style = MaterialTheme.typography.bodySmall) }
}

/** A countdown's day ("2026-12-25") as month-day-year: 12-25-26. */
internal fun usDate(iso: String): String =
    runCatching { java.time.LocalDate.parse(iso).format(java.time.format.DateTimeFormatter.ofPattern("MM-dd-yy")) }.getOrDefault(iso)

/** The phone's calendars, each with a checkbox: unticked ones are left out of every widget. */
@Composable
private fun CalendarChoices(hidden: List<Long>, onChange: (List<Long>) -> Unit) {
    val context = LocalContext.current
    var calendars by remember { mutableStateOf<List<com.sidequest.widgetmaker.feeds.PhoneCalendar>?>(null) }
    LaunchedEffect(Unit) {
        calendars = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            com.sidequest.widgetmaker.feeds.Feeds(context).phoneCalendars()
        }
    }
    val list = calendars ?: return
    if (list.isEmpty()) {
        Text("No calendars found on this phone (or calendar access is off).", style = MaterialTheme.typography.bodySmall)
        return
    }
    Text("Calendars to show", style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 8.dp))
    list.forEach { cal ->
        val on = cal.id !in hidden
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().clickable { onChange(if (on) hidden + cal.id else hidden - cal.id) },
        ) {
            androidx.compose.material3.Checkbox(checked = on, onCheckedChange = { onChange(if (on) hidden + cal.id else hidden - cal.id) })
            // The calendar's own color, as the calendar app shows it.
            Box(Modifier.size(12.dp).background(androidx.compose.ui.graphics.Color(cal.color or 0xFF000000.toInt()), androidx.compose.foundation.shape.CircleShape))
            Column(Modifier.padding(start = 10.dp).weight(1f)) {
                Text(cal.name, style = MaterialTheme.typography.bodyLarge)
                if (cal.account.isNotBlank() && cal.account != cal.name) Text(cal.account, style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

/** The list of countdowns, with adding by date or from the calendar. */
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun CountdownControls(list: List<com.sidequest.widgetmaker.feeds.Countdown>, onChange: (List<com.sidequest.widgetmaker.feeds.Countdown>) -> Unit) {
    val context = LocalContext.current
    var name by remember { mutableStateOf("") }
    var picking by remember { mutableStateOf(false) }
    var fromCalendar by remember { mutableStateOf<List<com.sidequest.widgetmaker.feeds.Countdown>?>(null) }
    val today = java.time.LocalDate.now()
    list.forEach { c ->
        Row(verticalAlignment = Alignment.CenterVertically) {
            val days = runCatching { java.time.temporal.ChronoUnit.DAYS.between(today, java.time.LocalDate.parse(c.date)) }.getOrNull()
            Column(Modifier.weight(1f)) {
                Text(c.name, style = MaterialTheme.typography.bodyLarge)
                Text("${usDate(c.date)} · " + when {
                    days == null -> ""
                    days < 0 -> "passed"
                    days == 0L -> "today"
                    else -> "in $days days"
                }, style = MaterialTheme.typography.bodySmall)
            }
            TextButton(onClick = { onChange(list - c) }) { Text("Remove") }
        }
    }
    OutlinedTextField(name, { name = it }, label = { Text("Name, like \"Beach trip\"") }, singleLine = true, modifier = Modifier.fillMaxWidth())
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = { picking = true }, enabled = name.isNotBlank()) { Text("Pick date") }
        OutlinedButton(onClick = { fromCalendar = com.sidequest.widgetmaker.feeds.Feeds(context).upcomingEvents(days = 365) }) { Text("From calendar") }
    }
    if (picking) {
        val pickerState = androidx.compose.material3.rememberDatePickerState()
        androidx.compose.material3.DatePickerDialog(
            onDismissRequest = { picking = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { ms ->
                        // The picker gives midnight UTC of the chosen day.
                        val date = java.time.Instant.ofEpochMilli(ms).atZone(java.time.ZoneOffset.UTC).toLocalDate()
                        onChange(list + com.sidequest.widgetmaker.feeds.Countdown(name.trim(), date.toString()))
                        name = ""
                    }
                    picking = false
                }) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { picking = false }) { Text("Cancel") } },
        ) { androidx.compose.material3.DatePicker(pickerState) }
    }
    fromCalendar?.let { events ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { fromCalendar = null },
            title = { Text("Count down to…") },
            text = {
                if (events.isEmpty()) {
                    Text("No upcoming events found. Turn on Your calendar above (and allow access) first.")
                } else {
                    Column(Modifier.verticalScroll(rememberScrollState())) {
                        events.forEach { e ->
                            Text(
                                "${e.name}  ·  ${usDate(e.date)}",
                                modifier = Modifier.fillMaxWidth().clickable {
                                    onChange(list + e)
                                    fromCalendar = null
                                }.padding(vertical = 10.dp),
                            )
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { fromCalendar = null }) { Text("Close") } },
        )
    }
}

/** Shows whether music access is allowed, with the way to allow it. */
@Composable
private fun MusicControls(forNotifications: Boolean = false) {
    val context = LocalContext.current
    var allowed by remember { mutableStateOf(Music.hasAccess(context)) }
    // Checks again on coming back from Android's settings.
    androidx.lifecycle.compose.LifecycleResumeEffect(Unit) {
        allowed = Music.hasAccess(context)
        onPauseOrDispose {}
    }
    Text(
        when {
            forNotifications && allowed -> "Allowed: the notifications widget is ready."
            forNotifications -> "Not allowed yet: the notifications widget asks you to allow it."
            allowed -> "Allowed: music widgets show what's playing."
            else -> "Not allowed yet. Play/pause still works, but the widget can't show the song."
        },
        style = MaterialTheme.typography.bodySmall,
    )
    if (!allowed) {
        TextButton(onClick = { runCatching { context.startActivity(Music.accessIntent(context)) } }) { Text(if (forNotifications) "Allow notification access" else "Allow music access") }
        Text(
            "If Android says it's a restricted setting (apps not from the Play Store, Android 13+): open App info below, " +
                "tap ⋮ at the top, choose \"Allow restricted settings\", then come back and try again.",
            style = MaterialTheme.typography.bodySmall,
        )
        TextButton(onClick = { runCatching { context.startActivity(Music.appInfoIntent(context)) } }) { Text("Open App info") }
    }
}

/** Shows whether Side Quest is there and sharing. */
@Composable
private fun MonsterQuestControls(on: Boolean, onChange: (Boolean) -> Unit) {
    val context = LocalContext.current
    val status = remember { MonsterQuest.status(context) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Show Side Quest", modifier = Modifier.weight(1f))
        Switch(checked = on, onCheckedChange = onChange)
    }
    Text(
        when (status) {
            MonsterQuest.Status.Ready -> "Found Side Quest. Its widgets update whenever the game changes."
            MonsterQuest.Status.NeedsUpdate -> "Update Side Quest to the latest version so it can share with widgets."
            MonsterQuest.Status.NotInstalled -> "Side Quest isn't installed."
        },
        style = MaterialTheme.typography.bodySmall,
    )
}

/** Liquid glass: soft (fine while swiping pages) or clear (sharper when still). */
@Composable
private fun LiquidClarityChips(onChanged: () -> Unit) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val store = remember { com.sidequest.widgetmaker.data.DesignStore(context) }
    var look by remember { mutableStateOf(store.look.liquidClarity) }
    Text("Liquid glass clarity", style = MaterialTheme.typography.bodyLarge)
    androidx.compose.foundation.layout.FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        com.sidequest.widgetmaker.spec.LiquidClarity.entries.forEach { c ->
            FilterChip(look == c, {
                look = c
                store.look = store.look.copy(liquidClarity = c)
                onChanged()
            }, { Text(c.label) })
        }
    }
    Text(look.about, style = MaterialTheme.typography.bodySmall)
}

private const val TRAFFIC_HERE = "At home, the drive to work; anywhere else, the drive home from where you are, with the map around you. "
private const val WEATHER_HERE = "The weather where you are, not just in your town. "
private const val HERE_HOW = "Your location is read only when widgets refresh (every 30 or 60 minutes is easiest on the battery), " +
    "from the last spot your phone knows, without turning on GPS."

/**
 * The switch for traffic (or weather) that follows you: at home it shows the drive to work, anywhere else the drive home from
 * where you are. It asks for location, then for "Allow all the time" (widgets refresh while the app is closed).
 */
@Composable
private fun FollowLocation(on: Boolean, about: String, set: (Boolean) -> Unit) {
    val context = LocalContext.current
    var background by remember { mutableStateOf(com.sidequest.widgetmaker.feeds.Here.allowedInBackground(context)) }
    val askBackground = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        background = com.sidequest.widgetmaker.feeds.Here.allowedInBackground(context)
    }
    val askLocation = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        val ok = granted.values.any { it }
        set(ok)
        if (ok && !com.sidequest.widgetmaker.feeds.Here.allowedInBackground(context) && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) {
            askBackground.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("Use where I am", style = MaterialTheme.typography.bodyLarge)
            Text(about + HERE_HOW, style = MaterialTheme.typography.bodySmall)
        }
        Switch(checked = on, onCheckedChange = { want ->
            when {
                !want -> set(false)
                com.sidequest.widgetmaker.feeds.Here.allowed(context) -> {
                    set(true)
                    if (!background && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q) askBackground.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
                }
                else -> askLocation.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
            }
        })
    }
    if (on && !background) {
        Text(
            "To update while the app is closed, set this app's location to \"Allow all the time\" in your phone's settings.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
}

