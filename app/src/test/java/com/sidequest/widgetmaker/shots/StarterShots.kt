package com.sidequest.widgetmaker.shots

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.activity.ComponentActivity
import android.graphics.Canvas
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.sidequest.widgetmaker.spec.Starters
import com.sidequest.widgetmaker.spec.WidgetTheme
import com.sidequest.widgetmaker.ui.DesignPreview
import com.sidequest.widgetmaker.ui.PreviewSize
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.sidequest.widgetmaker.feeds.FeedSnapshot
import com.sidequest.widgetmaker.spec.DesignParser
import com.sidequest.widgetmaker.spec.Look
import com.sidequest.widgetmaker.spec.WidgetShape

/** Draws every starter at every size and theme into build/screenshots, for looking at by eye. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w1400dp-h1200dp-xhdpi")
class StarterShots {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    @Test
    fun render() {
        val out = File("build/screenshots").apply { mkdirs() }
        // Realistic sample data, as if every data source were set up.
        val context = ApplicationProvider.getApplicationContext<Context>()
        File(context.filesDir, "feeds.json").writeText(
            DesignParser.json.encodeToString(FeedSnapshot.serializer(), FeedSnapshot(SAMPLE, System.currentTimeMillis())),
        )
        // Previews share live values across the run: start from this sample, not an earlier test's.
        com.sidequest.widgetmaker.ui.PreviewTokens.forget()
        // A battery level, so battery widgets (and the battery fill) have something to show.
        org.robolectric.Shadows.shadowOf(context.getSystemService(android.os.BatteryManager::class.java))
            .setIntProperty(android.os.BatteryManager.BATTERY_PROPERTY_CAPACITY, 64)
        // Previews refresh on a timer; drive the clock by hand so the test can settle.
        compose.mainClock.autoAdvance = false
        // -Dshots.only=Title,Title draws just those starters.
        val only = System.getProperty("shots.only")?.split(',')?.map { it.trim() }?.toSet()
        // -Dshots.themes=expressive,material draws just those themes.
        val themes = System.getProperty("shots.themes")?.split(',')?.map { it.trim() }?.toSet()
        val shots = WidgetTheme.everywhere.filter { themes == null || it.name in themes }
            .flatMap { theme -> Starters.all.mapIndexed { i, s -> Triple(theme, i, s) } }
            .filter { only == null || it.third.title in only }
        if (shots.isEmpty()) return
        var current by mutableStateOf(shots.first())
        compose.setContent {
            val (theme, _, starter) = current
            // A wallpaper-like backdrop, so glass reads as it would on a home screen.
            Column(
                Modifier.testTag("shot")
                    .background(Brush.linearGradient(listOf(Color(0xFF4B6CB7), Color(0xFFE1A95F))))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text("${starter.title} · ${theme.label}", color = Color.White)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.Top) {
                    PreviewSize.entries.forEach { DesignPreview(starter.design, it, theme) }
                }
            }
        }
        shots.forEach { shot ->
            compose.runOnUiThread { current = shot }
            // Backgrounds are built off the main thread: give them real time to arrive.
            repeat(4) {
                compose.mainClock.advanceTimeBy(250)
                compose.waitForIdle()
                Thread.sleep(150)
            }
            val (theme, i, starter) = shot
            compose.waitForIdle()
            val view = compose.activity.window.decorView
            val full = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            // The first draw can still show the previous shot; settle once more, then draw for real.
            view.draw(Canvas(full))
            compose.mainClock.advanceTimeBy(500)
            compose.waitForIdle()
            full.eraseColor(0)
            view.draw(Canvas(full))
            val bounds = compose.onNodeWithTag("shot").fetchSemanticsNode().boundsInRoot
            val bitmap = Bitmap.createBitmap(full, 0, 0, bounds.right.toInt().coerceAtMost(full.width), bounds.bottom.toInt().coerceAtMost(full.height))
            File(out, "%s-%d-%s.png".format(theme.name, i + 1, starter.title.replace(' ', '_'))).outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            }
        }
    }

    /** Every shape, and the oval 1-row look, in each theme. */
    @Test
    @Config(qualifiers = "w1400dp-h2000dp-xhdpi")
    fun shapes() {
        val out = File("build/screenshots").apply { mkdirs() }
        val context = ApplicationProvider.getApplicationContext<Context>()
        File(context.filesDir, "feeds.json").writeText(
            DesignParser.json.encodeToString(FeedSnapshot.serializer(), FeedSnapshot(SAMPLE, System.currentTimeMillis())),
        )
        // Previews share live values across the run: start from this sample, not an earlier test's.
        com.sidequest.widgetmaker.ui.PreviewTokens.forget()
        compose.mainClock.autoAdvance = false
        val clock = Starters.all.first { it.title == "Clock and weather" }.design
        val pill = Starters.all.first { it.title == "Battery" }.design
        var theme by mutableStateOf(WidgetTheme.glass)
        compose.setContent {
            Column(
                Modifier.testTag("shot")
                    .background(Brush.linearGradient(listOf(Color(0xFF4B6CB7), Color(0xFFE1A95F))))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Shapes · ${theme.label}", color = Color.White)
                WidgetShape.entries.chunked(6).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        row.forEach { DesignPreview(clock, PreviewSize.Square, theme, shape = it) }
                    }
                }
                Text("Leaf with One UI-style weather; stadium, ticket and pebble at other sizes", color = Color.White)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    val weather = Starters.all.first { it.title == "Weather forecast" }.design
                    DesignPreview(weather, PreviewSize.Square, theme, shape = WidgetShape.leaf)
                    DesignPreview(weather, PreviewSize.Wide, theme, shape = WidgetShape.leaf)
                    DesignPreview(Starters.all.first { it.title == "Countdown" }.design, PreviewSize.Square, theme, shape = WidgetShape.leafReverse)
                    DesignPreview(weather, PreviewSize.Square, theme, shape = WidgetShape.sideCircle)
                    DesignPreview(pill, PreviewSize.Tall, theme, shape = WidgetShape.stadium)
                    DesignPreview(pill, PreviewSize.Strip, theme, shape = WidgetShape.stadium)
                    DesignPreview(clock, PreviewSize.Wide, theme, shape = WidgetShape.ticket)
                    DesignPreview(clock, PreviewSize.Tall, theme, shape = WidgetShape.pebble)
                }
                Text("The agenda in every shape: its rows keep inside the outline", color = Color.White)
                val agenda = Starters.all.first { it.title == "Upcoming events" }.design
                WidgetShape.entries.chunked(6).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        row.forEach { DesignPreview(agenda, PreviewSize.Square, theme, shape = it) }
                    }
                }
                Text("Oval 1-row widgets, max height 64 · edge 1.5 · radius 32", color = Color.White)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    val look = Look(cornerRadius = 32, edge = 1.5f, pillMaxHeight = 64)
                    DesignPreview(pill, PreviewSize.Strip, theme, look = look)
                    DesignPreview(pill, PreviewSize.Small, theme, look = look)
                    DesignPreview(clock, PreviewSize.Square, theme, look = look)
                }
            }
        }
        WidgetTheme.everywhere.forEach { t ->
            compose.runOnUiThread { theme = t }
            compose.mainClock.advanceTimeBy(500)
            compose.waitForIdle()
            val view = compose.activity.window.decorView
            val full = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
            view.draw(Canvas(full))
            compose.mainClock.advanceTimeBy(500)
            compose.waitForIdle()
            full.eraseColor(0)
            view.draw(Canvas(full))
            val bounds = compose.onNodeWithTag("shot").fetchSemanticsNode().boundsInRoot
            val bitmap = Bitmap.createBitmap(full, 0, 0, bounds.right.toInt().coerceAtMost(full.width), bounds.bottom.toInt().coerceAtMost(full.height))
            File(out, "shapes-${t.name}.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    companion object {
        // not-NOOP's stress and Coach brief, as the bridge would turn them into values.
        private val NOOP_SAMPLE = com.sidequest.widgetmaker.feeds.NoopMath.stress(
            "1762927200:0.1:0,1762930800:-:0,1762934400:2.8:0,1762938000:1.5:0,1762941600:1.3:0,1762945200:2.9:0,1762948800:2.0:0," +
                "1762952400:1.5:0,1762956000:0.8:0,1762959600:2.6:0,1762963200:2.2:0,1762966800:2.0:0,1762970400:1.9:0,1762974000:2.7:0,1762977600:2.8:0,1762981200:1.6:0",
            java.time.ZoneOffset.UTC,
        ) + com.sidequest.widgetmaker.feeds.NoopMath.coach(
            "### Today's Coaching Brief\n* **Readiness:** Your **charge is 67%** with an **HRV of 108ms** and a rock-solid **RHR of 45bpm**: you are in the green zone today.\n" +
                "* **Training Plan:** Hit a quality session today to capitalise on that strong HRV, or a sharp 45-minute Zone 2 effort.\n" +
                "* **Charge Booster:** Prioritise an early wind-down and extend your sleep tonight.",
            1763011680000L, java.time.ZoneOffset.UTC, today = java.time.LocalDate.of(2025, 11, 13),
        )

        val SAMPLE = NOOP_SAMPLE + mapOf(
            "battery.temp" to "91°F", "battery.tempPct" to "44", "battery.tempState" to "Normal",
            "phone.ram" to "5.2 GB of 8.0 GB", "phone.ramPct" to "65", "phone.ramFree" to "2.8 GB free",
            "phone.storage" to "143 GB of 256 GB", "phone.storagePct" to "56", "phone.storageFree" to "113 GB free", "phone.storageFreePct" to "44",
            "notify.access" to "yes", "notify.empty" to "Nothing new", "notify.phrase" to "All good",
            "notify.count" to "3", "notify.new" to "3 new",
            "notify.1.who" to "Mom", "notify.1.text" to "Call me when you're free tonight", "notify.1.app" to "Messages", "notify.1.package" to "com.google.android.apps.messaging",
            "notify.1.initial" to "M", "notify.1.ago" to "2m", "notify.1.line" to "Mom · Call me when you're free tonight", "notify.1.open" to "notify:a1",
            "notify.2.who" to "Sam · Group chat", "notify.2.text" to "See you at 7, bring the speaker", "notify.2.app" to "WhatsApp", "notify.2.package" to "com.whatsapp",
            "notify.2.initial" to "S", "notify.2.ago" to "18m", "notify.2.line" to "Sam · See you at 7", "notify.2.open" to "notify:a2",
            "notify.3.who" to "Jordan", "notify.3.text" to "Photo", "notify.3.app" to "Signal", "notify.3.package" to "org.thoughtcrime.securesms",
            "notify.3.initial" to "J", "notify.3.ago" to "1h", "notify.3.line" to "Jordan · Photo", "notify.3.open" to "notify:a3",
            "weather.event" to "Rain possible tonight", "weather.code" to "61", "weather.isDay" to "1",
            "weather.mc" to "partly_cloudy_day_rain", "weather.h1.mc" to "clear_day", "weather.h2.mc" to "partly_cloudy_day",
            "weather.h3.mc" to "rain", "weather.h4.mc" to "thunderstorms_day_rain", "weather.h5.mc" to "overcast_day",
            "weather.d1.mc" to "clear_day", "weather.d2.mc" to "thunderstorms_day_rain", "weather.d3.mc" to "partly_cloudy_day",
            "weather.temp" to "72°", "weather.feelsLike" to "70°", "weather.high" to "78°", "weather.low" to "55°",
            "weather.rain" to "40%", "weather.wind" to "9 mph", "weather.condition" to "Partly cloudy",
            "weather.icon" to "cloud", "weather.place" to "Austin",
            "weather.h1.time24" to "15:00", "weather.h1.time" to "3 PM", "weather.h1.temp" to "73°", "weather.h1.rain" to "10%", "weather.h1.icon" to "sun",
            "weather.h2.time24" to "16:00", "weather.h2.time" to "4 PM", "weather.h2.temp" to "74°", "weather.h2.rain" to "20%", "weather.h2.icon" to "cloud",
            "weather.h3.time24" to "17:00", "weather.h3.time" to "5 PM", "weather.h3.temp" to "71°", "weather.h3.rain" to "60%", "weather.h3.icon" to "rain",
            "weather.h4.time24" to "18:00", "weather.h4.time" to "6 PM", "weather.h4.temp" to "68°", "weather.h4.rain" to "80%", "weather.h4.icon" to "rain",
            "weather.h5.time24" to "19:00", "weather.h5.time" to "7 PM", "weather.h5.temp" to "64°", "weather.h5.rain" to "30%", "weather.h5.icon" to "moon",
            "weather.d1.day" to "Thu", "weather.d1.high" to "75°", "weather.d1.low" to "52°", "weather.d1.icon" to "sun",
            "weather.d2.day" to "Fri", "weather.d2.high" to "68°", "weather.d2.low" to "49°", "weather.d2.icon" to "storm",
            "weather.d3.day" to "Sat", "weather.d3.high" to "70°", "weather.d3.low" to "50°", "weather.d3.icon" to "cloud",
            "crypto.BTC.price" to "$97,412", "crypto.BTC.change" to "+2.4%",
            "crypto.ETH.price" to "$3,411", "crypto.ETH.change" to "-1.1%",
            "crypto.SOL.price" to "$212.40", "crypto.SOL.change" to "+5.8%",
            "crypto.XRP.price" to "$0.912345", "crypto.XRP.change" to "-0.4%",
            "traffic.commute" to "24 min", "traffic.delay" to "+6 min", "traffic.distance" to "12.3 mi", "traffic.to" to "Work",
            "news.1" to "City council approves new downtown park after years of debate", "news.1.source" to "KXAN",
            "news.2" to "Food truck festival returns to Zilker this weekend", "news.2.source" to "Austin Chronicle",
            "news.3" to "New rail line opening pushed to spring", "news.3.source" to "KVUE",
            "news.4" to "Local high school wins state robotics title", "news.4.source" to "Community Impact",
            "events.1" to "Austin FC vs. LA Galaxy", "events.1.when" to "Sat 7:30 PM", "events.1.venue" to "Q2 Stadium",
            "events.2" to "Jazz Night", "events.2.when" to "Today 8 PM", "events.2.venue" to "Elephant Room",
            "events.3" to "Comedy Showcase", "events.3.when" to "Fri 9 PM", "events.3.venue" to "Cap City Comedy",
            "events.4" to "Indie Rock Live", "events.4.when" to "Sun 7 PM", "events.4.venue" to "Mohawk",
            "calendar.1" to "Dentist", "calendar.1.when" to "Today 3 PM", "calendar.1.where" to "Smile Dental, 5th St",
            "calendar.2" to "Team standup", "calendar.2.when" to "Tomorrow 9 AM",
            "calendar.3" to "Mom's birthday", "calendar.3.when" to "Fri",
            "calendar.4" to "Soccer practice", "calendar.4.when" to "Sat 10 AM", "calendar.today" to "1 more today",
            "calendar.1.day" to "NOV 14", "calendar.1.heading" to "Today, Sat, Nov 14", "calendar.1.time" to "3:00 PM", "calendar.1.date" to "NOV 14",
            "calendar.2.day" to "NOV 15", "calendar.2.heading" to "Tomorrow, Sun, Nov 15", "calendar.2.time" to "9:00 AM", "calendar.2.date" to "NOV 15",
            "calendar.3.day" to "", "calendar.3.heading" to "", "calendar.3.time" to "All day", "calendar.3.date" to "NOV 15",
            "calendar.4.day" to "NOV 21", "calendar.4.heading" to "Sat, Nov 21", "calendar.4.time" to "10:00 AM", "calendar.4.date" to "NOV 21",
            "devices.count" to "4",
            "devices.1.name" to "Phone", "devices.1.level" to "92", "devices.1.pct" to "92%", "devices.1.icon" to "phone",
            "devices.2.name" to "Strap", "devices.2.level" to "53", "devices.2.pct" to "53%", "devices.2.icon" to "band",
            "devices.3.name" to "Galaxy Buds3", "devices.3.level" to "15", "devices.3.pct" to "15%", "devices.3.icon" to "headphones",
            "devices.4.name" to "Galaxy Watch", "devices.4.level" to "100", "devices.4.pct" to "100%", "devices.4.icon" to "watch",
            "weather.hours.temps" to "72,73,74,74,73,71,69,67,65,63,62,61,60",
            "noop.stress" to "1.4", "noop.stress.series" to "60,72,80,95,140,180,150,120,110,90,85,100,130,160,120,95,80,70", "noop.stress.start" to "6:00 AM", "noop.stress.end" to "2:30 PM", "noop.stress.peak" to "1.8", "noop.stress.avg" to "1.1", "noop.stress.label" to "Calm", "noop.stress.pct" to "47", "health.sleep.score" to "86",
            "weather.d0.day" to "Today", "weather.d0.high" to "74°", "weather.d0.low" to "55°", "weather.d0.icon" to "sun", "weather.d0.rain" to "10%",
            "weather.d1.rain" to "2%", "weather.d2.rain" to "92%", "weather.d3.rain" to "18%",
            "weather.d4.day" to "Sun", "weather.d4.high" to "64°", "weather.d4.low" to "48°", "weather.d4.icon" to "rain", "weather.d4.rain" to "56%",
            "weather.d5.day" to "Mon", "weather.d5.high" to "66°", "weather.d5.low" to "47°", "weather.d5.icon" to "cloud", "weather.d5.rain" to "20%",
            "weather.d6.day" to "Tue", "weather.d6.high" to "71°", "weather.d6.low" to "51°", "weather.d6.icon" to "sun", "weather.d6.rain" to "4%",
            "weather.days.highs" to "74,75,61,70,64,66,71", "weather.days.lows" to "55,52,57,50,48,47,51",
            "calendar.1.dayNum" to "14", "calendar.1.clock" to "3:00", "calendar.1.dayIso" to java.time.LocalDate.now().toString(), "calendar.1.startMs" to "${System.currentTimeMillis() + 45 * 60_000L}", "calendar.1.endMs" to "${System.currentTimeMillis() + 105 * 60_000L}",
            "calendar.tomorrow.startMs" to "${System.currentTimeMillis() + 14 * 3_600_000L}", "calendar.tomorrow.endMs" to "${System.currentTimeMillis() + 15 * 3_600_000L}",
            "calendar.d0.num" to "14", "calendar.d0.month" to "Nov", "calendar.d0.weekday" to "Sat", "calendar.d0.label" to "Today",
            "calendar.d0.1" to "Dentist", "calendar.d0.1.time" to "3:00 PM", "calendar.d0.1.where" to "Smile Dental, 5th St",
            "calendar.d0.2" to "Dinner with Sam", "calendar.d0.2.time" to "7:00 PM",
            "calendar.d1.num" to "15", "calendar.d1.month" to "Nov", "calendar.d1.weekday" to "Sun", "calendar.d1.label" to "Tomorrow",
            "calendar.d1.1" to "Team standup", "calendar.d1.1.time" to "9:00 AM", "calendar.d1.2" to "Mom's birthday", "calendar.d1.2.time" to "All day",
            "calendar.d2.num" to "16", "calendar.d2.month" to "Nov", "calendar.d2.weekday" to "Mon", "calendar.d2.label" to "Mon", "calendar.d2.none" to "No events",
            "calendar.d3.num" to "17", "calendar.d3.month" to "Nov", "calendar.d3.weekday" to "Tue", "calendar.d3.label" to "Tue",
            "calendar.d3.1" to "Soccer practice", "calendar.d3.1.time" to "10:00 AM",
            "calendar.days" to "2026-11-14,2026-11-15,2026-11-21,2026-12-02",
            "health.steps" to "3,508", "health.stepsPct" to "44", "health.stepGoal" to "8,000", "health.kcal" to "412",
            "health.heart" to "72", "health.effort" to "8.4", "health.workout" to "Run", "health.workout.duration" to "32 min",
            "health.workout.when" to "Today 7 AM", "health.sleep" to "7h 12m", "health.sleep.deep" to "1h 24m",
            "health.hrv" to "64 ms", "health.restingHeart" to "52", "health.spo2" to "97%", "health.respRate" to "14.8",
            "health.vo2max" to "48", "health.charge" to "78", "health.charge.label" to "Charged", "health.source" to "NOOP",
            "weather.outlook" to "Rain possible tonight",
            "health.stepsLeft" to "4,492", "health.stepsLeft.text" to "4,492 steps to go", "health.sleep.rem" to "1h 35m",
            "health.sleep.light" to "4h 10m", "health.sleep.awake" to "22m", "health.sleep.avg" to "6h 54m",
            "health.sleep.vsAvg" to "18m more than usual", "health.sleep.stages" to "A10,L40,D35,L50,R25,L45,D30,R30,A6,L60,R40,L30",
            "health.sleep.n1.day" to "Fri", "health.sleep.n1" to "6h 40m", "health.sleep.n1.pct" to "74", "health.sleep.n2.day" to "Sat", "health.sleep.n2" to "8h 5m", "health.sleep.n2.pct" to "90", "health.sleep.n3.day" to "Sun", "health.sleep.n3" to "7h 30m", "health.sleep.n3.pct" to "83", "health.sleep.n4.day" to "Mon", "health.sleep.n4" to "6h 10m", "health.sleep.n4.pct" to "69", "health.sleep.n5.day" to "Tue", "health.sleep.n5" to "7h 0m", "health.sleep.n5.pct" to "78", "health.sleep.n6.day" to "Wed", "health.sleep.n6" to "6h 54m", "health.sleep.n6.pct" to "77", "health.sleep.n7.day" to "Thu", "health.sleep.n7" to "7h 12m", "health.sleep.n7.pct" to "80", "health.sleep.bed" to "11:42 PM", "health.sleep.wake" to "7:05 AM",
            "health.heart.series" to "67,70,72,68,67,70,71,75,78,73,76,70,71,69,71,68,65,70,71,73,75,76,76,80,76,73,77,73,75,75,80,138,122,131,140,125,128,133,133,138,144,144,144,146,146,146,146,142,141,136,130,126,127,124,122,126,126,132,136,134,134,136,136,139,138,140,143,143,146,143,142,146,140,138,141,145,146,142,146,145,146,146,146,141,146,146,143,146,146,144,142,137,132,133,137,138", "health.heart.last" to "76", "health.heartMin" to "58",
            "health.heartMid" to "102", "health.heartMax" to "146", "health.heart.start" to "7:55 AM", "health.heart.mid" to "9:24 AM",
            "health.heart.end" to "10:54 AM", "health.effort.pct" to "45", "health.rest" to "91",
            "calendar.soon" to "yes", "calendar.soon.in" to "in 45 min", "calendar.tomorrow" to "Team standup", "calendar.tomorrow.when" to "9 AM",
            "countdown.1" to "Beach trip", "countdown.1.days" to "12", "countdown.1.unit" to "days", "countdown.1.text" to "12 days",
            "countdown.1.date" to "Nov 24", "countdown.2" to "Christmas", "countdown.2.text" to "43 days",
            "countdown.3" to "New Year", "countdown.3.text" to "50 days",
            "mq.hero" to "Aaron", "mq.level" to "23", "mq.steps" to "3,508", "mq.torches" to "4", "mq.sleep" to "7h 12m",
            "mq.eggs" to "3", "mq.eggs.ready" to "1",
            "mq.egg.1" to "Ember Pup", "mq.egg.1.progress" to "100", "mq.egg.1.left" to "Ready to hatch!",
            "mq.egg.2" to "Tide Sprite", "mq.egg.2.progress" to "62", "mq.egg.2.left" to "1.2 km to go",
            "mq.egg.3" to "Gale Finch", "mq.egg.3.progress" to "15", "mq.egg.3.left" to "4.3 km to go",
            "mq.adventures" to "2",
            "mq.adv.1" to "Clear the cellar", "mq.adv.1.team" to "Ember, Pip", "mq.adv.1.left" to "1 h 20 min left", "mq.adv.1.progress" to "40",
            "mq.adv.2" to "Scout the river", "mq.adv.2.team" to "Tide", "mq.adv.2.left" to "Done! Collect your loot", "mq.adv.2.progress" to "100",
            "mq.egg.1.hatch" to "mq-action:hatch:e1", "mq.adv.2.claim" to "mq-action:claim:a2",
            "mq.quests" to "6", "mq.quest.1" to "Write report", "mq.quest.1.when" to "Today 3 PM", "mq.quest.1.done" to "mq-action:complete:q1",
            "mq.quest.2" to "Water plants", "mq.quest.2.done" to "mq-action:complete:q2",
            "mq.quest.3" to "Call the bank", "mq.quest.3.when" to "Tomorrow", "mq.quest.3.done" to "mq-action:complete:q3",
            "mq.party.1" to "Ember", "mq.party.1.level" to "Lv 24", "mq.party.1.hp" to "52/60", "mq.party.1.hpPct" to "86",
            "mq.party.2" to "Pip", "mq.party.2.level" to "Lv 21", "mq.party.2.hp" to "18/55", "mq.party.2.hpPct" to "33",
            "mq.bounty.1" to "Walk 40,000 steps", "mq.bounty.1.progress" to "12,400 / 40,000", "mq.bounty.1.pct" to "31",
            "mq.bounty.2" to "Two 60-minute phone-free sessions", "mq.bounty.2.progress" to "1 / 2", "mq.bounty.2.pct" to "50",
            "mq.bounty.3" to "Complete 10 quests", "mq.bounty.3.progress" to "7 / 10", "mq.bounty.3.pct" to "70",
            "mq.torch.pct" to "48", "mq.torch.next" to "520 steps to the next torch",
            "mq.focus" to "Phone-free · 23 min left", "mq.focus.pct" to "62",
            "updated" to "3:12 PM",
        )
    }
}
