package com.sidequest.widgetmaker.feeds

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.provider.CalendarContract
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import com.sidequest.widgetmaker.spec.DesignParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Data sources: where their settings and latest values are kept, and how
 * they're fetched. Weather (Open-Meteo), crypto (CoinGecko) and news (Google
 * News) need no account; traffic (TomTom) and events (Ticketmaster) need the
 * user's own free key.
 */
class Feeds(private val context: Context) {
    private val prefs = context.getSharedPreferences("feeds", Context.MODE_PRIVATE)
    private val snapshotFile = File(context.filesDir, "feeds.json")

    var settings: FeedSettings
        get() = prefs.getString("settings", null)
            ?.let { runCatching { DesignParser.json.decodeFromString(FeedSettings.serializer(), it) }.getOrNull() }
            ?: FeedSettings()
        set(value) = prefs.edit().putString("settings", DesignParser.json.encodeToString(FeedSettings.serializer(), value)).apply()

    fun snapshot(): FeedSnapshot = synchronized(LOCK) {
        if (!snapshotFile.exists()) return FeedSnapshot()
        runCatching { DesignParser.json.decodeFromString(FeedSnapshot.serializer(), snapshotFile.readText()) }
            .getOrDefault(FeedSnapshot())
    }

    private fun save(snapshot: FeedSnapshot) = synchronized(LOCK) {
        val tmp = File(snapshotFile.parentFile, snapshotFile.name + ".tmp")
        tmp.writeText(DesignParser.json.encodeToString(FeedSnapshot.serializer(), snapshot))
        tmp.renameTo(snapshotFile)
    }

    /**
     * Fetches every feed that's set up, in parallel, and saves what came back.
     * [only] limits it to some feeds (the rest keep their last values).
     */
    suspend fun refresh(only: Set<String>? = null): FeedSnapshot = withContext(Dispatchers.IO) {
        val s = settings
        val previous = snapshot()
        // Where the phone is, for traffic that follows you: read once a refresh, as cheaply as can be.
        val wantHere = (s.followLocation && s.trafficReady && (only == null || "traffic" in only || "map" in only)) ||
            (s.weatherHere && s.weatherReady && (only == null || "weather" in only))
        val here = if (wantHere) {
            runCatching { Here.where(context, maxAgeMillis = s.refreshMinutes * 60_000L) }.getOrNull()
        } else null
        coroutineScope {
            val jobs = listOfNotNull(
                if (s.weatherReady) "weather" to async { runCatching { weather(s, here.takeIf { s.weatherHere }) } } else null,
                if (s.cryptoReady) "crypto" to async { runCatching { crypto(s) } } else null,
                if (s.trafficReady) "traffic" to async { runCatching { traffic(s, here) } } else null,
                if (TrafficMap.ready(s)) "map" to async { runCatching { TrafficMap.refresh(context, s, http, here) } } else null,
                if (s.newsReady) "news" to async { runCatching { news(s) } } else null,
                if (s.eventsReady) "events" to async { runCatching { events(s) } } else null,
                if (s.calendarReady) "calendar" to async { runCatching { calendar() } } else null,
                if (s.healthReady) "health" to async { runCatching { Health.read(context, s.stepGoal) } } else null,
                if (s.monsterQuest && MonsterQuest.installed(context)) "mq" to async { runCatching { MonsterQuest.read(context) } } else null,
            ).filter { only == null || it.first in only }
            // Feeds not refreshed this time keep their last values.
            val values = if (only == null) mutableMapOf() else previous.values.filterKeys { k -> only.none { k.startsWith("$it.") } }.toMutableMap()
            val errors = mutableMapOf<String, String>()
            jobs.forEach { (name, job) ->
                job.await()
                    .onSuccess { values.putAll(it) }
                    .onFailure { e ->
                        errors[name] = e.message ?: e.javaClass.simpleName
                        // Keep showing the last good values for a feed that failed this time.
                        values.putAll(previous.values.filterKeys { it.startsWith("$name.") })
                    }
            }
            values["updated"] = LocalTime.now().format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))
            FeedSnapshot(values, System.currentTimeMillis(), errors).also { save(it) }
        }
    }

    // ---- Lookups used by the settings screen ----

    /** A town by name, for weather, news and events. */
    suspend fun findTown(name: String): Place? = withContext(Dispatchers.IO) {
        val url = "https://geocoding-api.open-meteo.com/v1/search".toHttpUrl().newBuilder()
            .addQueryParameter("name", name.trim())
            .addQueryParameter("count", "1")
            .addQueryParameter("language", "en")
            .build()
        FeedParsers.place(get(url))
    }

    /**
     * Addresses that start like [text], for suggestions as you type: TomTom's typeahead search, nearest to [near]
     * (your town or home) first when it's known. Up to [limit].
     */
    suspend fun suggestAddresses(text: String, tomtomKey: String, near: Place?, limit: Int = 5): List<Place> = withContext(Dispatchers.IO) {
        val url = HttpUrl.Builder().scheme("https").host("api.tomtom.com")
            .addPathSegments("search/2/search")
            .addPathSegment(text.trim() + ".json")
            .addQueryParameter("key", tomtomKey.trim())
            .addQueryParameter("typeahead", "true")
            .addQueryParameter("limit", limit.toString())
            .addQueryParameter("idxSet", "PAD,Addr,Str,POI")
            .apply { near?.let { addQueryParameter("lat", it.lat.toString()); addQueryParameter("lon", it.lon.toString()) } }
            .build()
        FeedParsers.tomtomPlaces(get(url))
    }

    /**
     * Addresses that start like [text] from Photon (OpenStreetMap; free, no key), nearest to [near] first when it's
     * known: the suggestions when TomTom has none to give.
     */
    suspend fun suggestAddressesFree(text: String, near: Place?, limit: Int = 5): List<Place> = withContext(Dispatchers.IO) {
        val url = "https://photon.komoot.io/api/".toHttpUrl().newBuilder()
            .addQueryParameter("q", text.trim())
            .addQueryParameter("limit", limit.toString())
            .addQueryParameter("lang", "en")
            .apply { near?.let { addQueryParameter("lat", it.lat.toString()); addQueryParameter("lon", it.lon.toString()) } }
            .build()
        FeedParsers.photonPlaces(get(url))
    }

    /** A street address, for traffic. */
    suspend fun findAddress(address: String, tomtomKey: String): Place? = withContext(Dispatchers.IO) {
        val url = HttpUrl.Builder().scheme("https").host("api.tomtom.com")
            .addPathSegments("search/2/geocode")
            .addPathSegment(address.trim() + ".json")
            .addQueryParameter("key", tomtomKey.trim())
            .addQueryParameter("limit", "1")
            .build()
        FeedParsers.tomtomPlace(get(url))
    }

    // ---- Each feed ----

    /** The town at [here], from Photon, kept while the phone stays within a few km; null if it can't tell. */
    private fun townAt(here: Place): String? {
        val key = "%.2f,%.2f".format(java.util.Locale.US, here.lat, here.lon)
        townCache?.let { (k, town) -> if (k == key) return town }
        val url = "https://photon.komoot.io/reverse".toHttpUrl().newBuilder()
            .addQueryParameter("lat", here.lat.toString())
            .addQueryParameter("lon", here.lon.toString())
            .addQueryParameter("lang", "en")
            .build()
        val town = runCatching { FeedParsers.photonTown(get(url)) }.getOrNull() ?: return null
        townCache = key to town
        return town
    }

    private fun weather(s: FeedSettings, here: Place? = null): Map<String, String> {
        val place = here?.let { Place(townAt(it) ?: s.place!!.name, it.lat, it.lon) } ?: s.place!!
        val url = "https://api.open-meteo.com/v1/forecast".toHttpUrl().newBuilder()
            .addQueryParameter("latitude", place.lat.toString())
            .addQueryParameter("longitude", place.lon.toString())
            .addQueryParameter("current", "temperature_2m,apparent_temperature,weather_code,is_day,wind_speed_10m")
            .addQueryParameter("hourly", "temperature_2m,weather_code,is_day,precipitation_probability,apparent_temperature,wind_gusts_10m")
            // 40: the next 12 hours, and all of tomorrow's daytime from the evening on (for what to wear).
            .addQueryParameter("forecast_hours", "40")
            .addQueryParameter("daily", "temperature_2m_max,temperature_2m_min,precipitation_probability_max,weather_code,sunrise,sunset,uv_index_max")
            .addQueryParameter("timezone", "auto")
            .addQueryParameter("forecast_days", (FeedParsers.FORECAST_DAYS + 1).toString())
            .addQueryParameter("temperature_unit", if (s.fahrenheit) "fahrenheit" else "celsius")
            .addQueryParameter("wind_speed_unit", if (s.fahrenheit) "mph" else "kmh")
            .build()
        val alerts = runCatching { alerts(place) }.getOrDefault(emptyMap())
        return FeedParsers.weather(get(url), place, s.fahrenheit) + alerts
    }

    /**
     * Weather warnings for [place] from the US National Weather Service (weather.alert, weather.flood). Only the
     * US has them; anywhere else the request fails and there are none.
     */
    private fun alerts(place: Place): Map<String, String> {
        val url = "https://api.weather.gov/alerts/active".toHttpUrl().newBuilder()
            .addQueryParameter("point", "%.4f,%.4f".format(java.util.Locale.US, place.lat, place.lon))
            .build()
        return FeedParsers.nwsAlerts(get(url))
    }

    private fun crypto(s: FeedSettings): Map<String, String> {
        val ids = s.coins.map { it.uppercase() }.distinct().associateWith { symbol ->
            FeedParsers.KNOWN_COINS[symbol] ?: coinIds.getOrPut(symbol) {
                val url = "https://api.coingecko.com/api/v3/search".toHttpUrl().newBuilder()
                    .addQueryParameter("query", symbol).build()
                FeedParsers.coinSearch(get(url), symbol) ?: throw IOException("No coin with the symbol $symbol")
            }
        }
        val url = "https://api.coingecko.com/api/v3/simple/price".toHttpUrl().newBuilder()
            .addQueryParameter("ids", ids.values.joinToString(","))
            .addQueryParameter("vs_currencies", s.currency.lowercase())
            .addQueryParameter("include_24hr_change", "true")
            .build()
        val out = FeedParsers.crypto(get(url), ids, s.currency.lowercase()).toMutableMap()
        // The past week, day by day, for charts: one request a coin, so only the first few coins; a coin whose
        // history fails just has none. It changes once a day, so it's fetched every 6 hours and kept in between.
        val historyKey = "history|${s.currency}|${ids.keys.take(HISTORY_COINS)}"
        val historyAt = prefs.getLong(historyKey, 0L)
        if (System.currentTimeMillis() - historyAt < 6 * 3_600_000L) {
            val kept = snapshot().values
            ids.keys.take(HISTORY_COINS).forEach { symbol ->
                kept.filterKeys { it == "crypto.$symbol.days" || it == "crypto.$symbol.week" }.let(out::putAll)
            }
            if (ids.keys.take(HISTORY_COINS).all { "crypto.$it.days" in out }) return out
        }
        prefs.edit().putLong(historyKey, System.currentTimeMillis()).apply()
        ids.entries.take(HISTORY_COINS).forEach { (symbol, id) ->
            runCatching {
                val history = "https://api.coingecko.com/api/v3/coins/$id/market_chart".toHttpUrl().newBuilder()
                    .addQueryParameter("vs_currency", s.currency.lowercase())
                    .addQueryParameter("days", "7")
                    .addQueryParameter("interval", "daily")
                    .build()
                out += FeedParsers.cryptoHistory(get(history), symbol)
            }
        }
        return out
    }

    private fun traffic(s: FeedSettings, here: Place?): Map<String, String> {
        // From where you are when that's known (to work when home, else home); else by the time of day.
        val trip = Trips.plan(here, s.home, s.work, LocalTime.now().hour) ?: return emptyMap()
        val (from, to) = trip.from to trip.to
        val url = HttpUrl.Builder().scheme("https").host("api.tomtom.com")
            .addPathSegments("routing/1/calculateRoute")
            .addPathSegment("${from.lat},${from.lon}:${to.lat},${to.lon}")
            .addPathSegment("json")
            .addQueryParameter("key", s.tomtomKey.trim())
            .addQueryParameter("traffic", "true")
            .addQueryParameter("travelMode", "car")
            .build()
        return FeedParsers.traffic(get(url), trip.label, miles = s.fahrenheit)
    }

    private fun news(s: FeedSettings): Map<String, String> {
        val query = s.newsTopic.ifBlank { s.place!!.name.substringBefore(",") }
        // Google News can leave death notices out itself; anything that slips through is caught below.
        val search = if (s.hideObituaries) "$query -obituary -obituaries" else query
        return FeedParsers.news(get(newsUrl(search)), hideObituaries = s.hideObituaries, muted = s.mutedWords)
    }

    /** A Google News search feed in the phone's language and country. */
    private fun newsUrl(query: String): HttpUrl {
        val locale = Locale.getDefault()
        val country = locale.country.ifBlank { "US" }
        val language = locale.language.ifBlank { "en" }
        return "https://news.google.com/rss/search".toHttpUrl().newBuilder()
            .addQueryParameter("q", query)
            .addQueryParameter("hl", "$language-$country")
            .addQueryParameter("gl", country)
            .addQueryParameter("ceid", "$country:$language")
            .build()
    }

    private fun events(s: FeedSettings): Map<String, String> {
        val place = s.place!!
        if (s.ticketmasterKey.isBlank()) {
            // No account: recent local articles about things to do, from Google News.
            val town = place.name.substringBefore(",")
            val url = newsUrl("(events OR concerts OR festival OR \"things to do\") \"$town\" when:14d")
            return FeedParsers.eventArticles(get(url), LocalDate.now(), hideObituaries = s.hideObituaries, muted = s.mutedWords)
        }
        val url = "https://app.ticketmaster.com/discovery/v2/events.json".toHttpUrl().newBuilder()
            .addQueryParameter("apikey", s.ticketmasterKey.trim())
            .addQueryParameter("latlong", "${place.lat},${place.lon}")
            .addQueryParameter("radius", s.eventsRadiusMiles.toString())
            .addQueryParameter("unit", "miles")
            .addQueryParameter("sort", "date,asc")
            .addQueryParameter("size", "5")
            .build()
        return FeedParsers.events(get(url), LocalDate.now())
    }

    /** Whether the user allowed reading the calendar. */
    fun canReadCalendar() =
        context.checkSelfPermission(Manifest.permission.READ_CALENDAR) == PackageManager.PERMISSION_GRANTED

    /** Which events to read: those on calendars shown in the phone's calendar app, less any turned off in Settings. */
    private fun shownCalendars(): String {
        val hidden = settings.hiddenCalendars
        val visible = "${CalendarContract.Instances.VISIBLE} = 1"
        return if (hidden.isEmpty()) visible else "$visible AND ${CalendarContract.Instances.CALENDAR_ID} NOT IN (${hidden.joinToString(",")})"
    }

    /** The calendars on the phone (those its calendar app shows), for choosing which ones widgets use. */
    fun phoneCalendars(): List<PhoneCalendar> {
        if (!canReadCalendar()) return emptyList()
        val out = mutableListOf<PhoneCalendar>()
        runCatching {
            context.contentResolver.query(
                CalendarContract.Calendars.CONTENT_URI,
                arrayOf(
                    CalendarContract.Calendars._ID,
                    CalendarContract.Calendars.CALENDAR_DISPLAY_NAME,
                    CalendarContract.Calendars.ACCOUNT_NAME,
                    CalendarContract.Calendars.CALENDAR_COLOR,
                ),
                "${CalendarContract.Calendars.VISIBLE} = 1", null, "${CalendarContract.Calendars.ACCOUNT_NAME} ASC",
            )?.use { c ->
                while (c.moveToNext()) {
                    out += PhoneCalendar(c.getLong(0), c.getString(1).orEmpty().ifBlank { "Calendar" }, c.getString(2).orEmpty(), c.getInt(3))
                }
            }
        }
        return out
    }

    /** Upcoming events for countdowns: one per title, soonest first (empty without calendar access). */
    fun upcomingEvents(days: Int): List<Countdown> {
        if (!canReadCalendar()) return emptyList()
        val now = System.currentTimeMillis()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, now)
            ContentUris.appendId(it, now + days * 24 * 3600_000L)
        }.build()
        val out = LinkedHashMap<String, Countdown>()
        runCatching {
            context.contentResolver.query(
                uri, arrayOf(CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.ALL_DAY),
                shownCalendars(), null, "${CalendarContract.Instances.BEGIN} ASC",
            )?.use { c ->
                while (c.moveToNext() && out.size < 60) {
                    val title = c.getString(0).orEmpty().ifBlank { continue }
                    val zone = if (c.getInt(2) == 1) ZoneOffset.UTC else ZoneId.systemDefault()
                    val date = Instant.ofEpochMilli(c.getLong(1)).atZone(zone).toLocalDate()
                    out.putIfAbsent(title, Countdown(title, date.toString()))
                }
            }
        }
        return out.values.toList()
    }

    private fun calendar(): Map<String, String> {
        if (!canReadCalendar()) throw IOException("Calendar permission is off. Turn it on in Settings.")
        val now = System.currentTimeMillis()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, now - 24 * 3600_000L)
            ContentUris.appendId(it, now + 7 * 24 * 3600_000L)
        }.build()
        val columns = arrayOf(
            CalendarContract.Instances.TITLE,
            CalendarContract.Instances.BEGIN,
            CalendarContract.Instances.END,
            CalendarContract.Instances.ALL_DAY,
            CalendarContract.Instances.EVENT_LOCATION,
            CalendarContract.Instances.EVENT_ID,
        )
        val local = ZoneId.systemDefault()
        val events = mutableListOf<FeedParsers.CalendarEvent>()
        context.contentResolver.query(
            uri, columns, shownCalendars(), null, "${CalendarContract.Instances.BEGIN} ASC",
        )?.use { c ->
            while (c.moveToNext() && events.size < 50) {
                val allDay = c.getInt(3) == 1
                // All-day events are stored at midnight UTC.
                val zone = if (allDay) ZoneOffset.UTC else local
                fun time(ms: Long) = LocalDateTime.ofInstant(Instant.ofEpochMilli(ms), zone)
                events += FeedParsers.CalendarEvent(
                    title = c.getString(0).orEmpty(),
                    start = time(c.getLong(1)),
                    end = time(c.getLong(2)),
                    allDay = allDay,
                    location = c.getString(4).orEmpty(),
                    id = c.getLong(5),
                    beginMs = c.getLong(1),
                    endMs = c.getLong(2),
                )
            }
        }
        return FeedParsers.calendar(events.sortedBy { it.start }, LocalDateTime.now(), busyDays = busyDays())
    }

    /** The days with events from the start of this month to the end of next month, for month calendars. */
    private fun busyDays(): Set<LocalDate> {
        val local = ZoneId.systemDefault()
        val month = java.time.YearMonth.now()
        val from = month.atDay(1).atStartOfDay(local).toInstant().toEpochMilli()
        val to = month.plusMonths(1).atEndOfMonth().plusDays(1).atStartOfDay(local).toInstant().toEpochMilli()
        val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
            ContentUris.appendId(it, from)
            ContentUris.appendId(it, to)
        }.build()
        val out = mutableSetOf<LocalDate>()
        runCatching {
            context.contentResolver.query(
                uri, arrayOf(CalendarContract.Instances.BEGIN, CalendarContract.Instances.END, CalendarContract.Instances.ALL_DAY),
                shownCalendars(), null, null,
            )?.use { c ->
                var rows = 0
                while (c.moveToNext() && rows++ < 1000) {
                    // All-day events are stored at midnight UTC, and end at the next midnight.
                    val allDay = c.getInt(2) == 1
                    val zone = if (allDay) ZoneOffset.UTC else local
                    val start = Instant.ofEpochMilli(c.getLong(0)).atZone(zone).toLocalDate()
                    val endMs = maxOf(c.getLong(1), c.getLong(0))
                    val end = Instant.ofEpochMilli(if (allDay) endMs - 1 else endMs).atZone(zone).toLocalDate()
                    var day = start
                    var n = 0
                    while (!day.isAfter(end) && n++ < 62) { out += day; day = day.plusDays(1) }
                }
            }
        }
        return out
    }

    private fun get(url: HttpUrl): String {
        val request = Request.Builder().url(url).header("User-Agent", "AIWidgetMaker/0.2 (Android)").build()
        http.newCall(request).execute().use { response ->
            if (response.code == 401 || response.code == 403) throw IOException("The API key wasn't accepted (${url.host})")
            if (response.code == 429) throw IOException("Too many requests to ${url.host}; it will retry later")
            if (!response.isSuccessful) throw IOException("${url.host} answered ${response.code}")
            return response.body?.string() ?: throw IOException("${url.host} sent nothing back")
        }
    }

    private companion object {
        val LOCK = Any()
        val http: OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
        /** Coin symbols looked up this run of the app. */
        val coinIds = mutableMapOf<String, String>()
    }
}

/** How many coins get their past week fetched (one request each). */
private const val HISTORY_COINS = 4

/** The last place name looked up for where the phone is: rounded coordinates to the town. */
@Volatile private var townCache: Pair<String, String>? = null
