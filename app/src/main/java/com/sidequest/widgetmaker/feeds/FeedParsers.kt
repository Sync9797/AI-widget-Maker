package com.sidequest.widgetmaker.feeds

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.math.RoundingMode
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Turns each service's response into token values. Kept free of Android and
 * networking so it can be unit tested with saved responses.
 */
object FeedParsers {
    private val json = Json { ignoreUnknownKeys = true }

    // ---- Weather (Open-Meteo) ----

    fun weather(body: String, place: Place, fahrenheit: Boolean): Map<String, String> {
        val root = json.parseToJsonElement(body).obj()
        val current = root["current"].obj()
        val daily = root["daily"].obj()
        val code = current["weather_code"].int() ?: 0
        val isDay = (current["is_day"].int() ?: 1) == 1
        val unit = if (fahrenheit) "mph" else "km/h"
        return forecast(root) + dayAhead(root, fahrenheit, isDay) + mapOf(
            "weather.temp" to degrees(current["temperature_2m"].double()),
            "weather.feelsLike" to degrees(current["apparent_temperature"].double()),
            "weather.high" to degrees(daily["temperature_2m_max"].first()),
            "weather.low" to degrees(daily["temperature_2m_min"].first()),
            // The chance of rain from now on (the next 12 hours), not the day's highest, which counts hours gone by.
            "weather.rain" to (rainAhead(root) ?: daily["precipitation_probability_max"].first())?.roundToInt()?.let { "$it%" }.orEmpty().ifEmpty { "--" },
            "weather.wind" to (current["wind_speed_10m"].double()?.roundToInt()?.let { "$it $unit" } ?: "--"),
            "weather.condition" to condition(code),
            "weather.icon" to weatherIcon(code, isDay),
            "weather.mc" to meteocon(code, isDay),
            // For the weather moods (WeatherMood): the code, and today's sunrise and sunset as instants.
            "weather.code" to code.toString(),
            "weather.isDay" to if (isDay) "1" else "0",
            "weather.sunrise" to instant(daily["sunrise"].firstText(), root["utc_offset_seconds"].int()),
            "weather.sunset" to instant(daily["sunset"].firstText(), root["utc_offset_seconds"].int()),
            "weather.place" to place.name.substringBefore(","),
        )
    }

    /** The day's hours that count for what to wear (7 AM to 9 PM); from 6 PM, tomorrow's. */
    private const val DAY_FROM = 7
    private const val DAY_TO = 21
    private const val TOMORROW_AT = 18

    /**
     * What to wear over the day's hours, and what else to bring. Feels-like thresholds in °F, then °C:
     * coat under 43 (6), jacket under 55 (13), sweater under 66 (19), else a tee; a day whose warmest hour feels
     * 75 (24) or more goes one lighter. Hot from 90 (32). Windy with gusts of 34 mph (55 km/h). Sunglasses with
     * UV 5 or more and no wet hours.
     */
    internal fun garment(low: Double, high: Double, fahrenheit: Boolean): String {
        fun f(fValue: Int, cValue: Int) = if (fahrenheit) fValue.toDouble() else cValue.toDouble()
        val order = listOf("coat", "jacket", "sweater", "tee")
        var i = when {
            low < f(43, 6) -> 0
            low < f(55, 13) -> 1
            low < f(66, 19) -> 2
            else -> 3
        }
        if (high >= f(75, 24) && i < 3) i++
        return order[i]
    }

    /**
     * The day ahead, from the hourly forecast (7 AM to 9 PM; from 6 PM, tomorrow's): weather.feelsLow (the
     * average of the three coldest hours' feels-like), weather.feelsHigh, weather.gusts (the strongest),
     * weather.uv (the day's highest UV index), weather.wear ("coat", "jacket", "sweater" or "tee"), and flags
     * ("1" or ""): weather.hot, weather.windy, weather.sunglasses.
     */
    private fun dayAhead(root: JsonObject, fahrenheit: Boolean, isDay: Boolean): Map<String, String> {
        val hourly = root["hourly"].obj()
        val times = (hourly["time"] as? JsonArray)?.map { t -> t.str()?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() } }.orEmpty()
        val now = times.firstOrNull() ?: return emptyMap()
        val day = if (now.hour >= TOMORROW_AT) now.toLocalDate().plusDays(1) else now.toLocalDate()
        val hours = times.indices.filter { i -> times[i]?.let { it.toLocalDate() == day && it.hour in DAY_FROM..DAY_TO } == true }
        fun series(name: String) = (hourly[name] as? JsonArray).let { arr -> hours.mapNotNull { arr?.at(it) } }
        val feels = series("apparent_temperature")
        if (feels.isEmpty()) return emptyMap()
        val low = feels.sorted().take(3).average()
        val high = feels.max()
        val gust = series("wind_gusts_10m").maxOrNull()
        val codes = hourly["weather_code"] as? JsonArray
        val chances = hourly["precipitation_probability"] as? JsonArray
        // Wet: rain or snow 50% likely, or 25% when the hour's forecast calls for it (drizzle doesn't count).
        val wet = hours.any { i ->
            val chance = chances?.at(i) ?: 0.0
            val code = codes?.at(i)?.roundToInt() ?: 0
            chance >= 50 || (chance >= 25 && (code in 61..67 || code in 71..77 || code in 80..86 || code >= 95))
        }
        val dailyUv = root["daily"].obj()["uv_index_max"] as? JsonArray
        val uv = dailyUv?.at(if (day == now.toLocalDate()) 0 else 1)
        fun f(fValue: Int, cValue: Int) = if (fahrenheit) fValue.toDouble() else cValue.toDouble()
        val unit = if (fahrenheit) "mph" else "km/h"
        return mapOf(
            "weather.feelsLow" to degrees(low),
            "weather.feelsHigh" to degrees(high),
            "weather.gusts" to (gust?.roundToInt()?.let { "$it $unit" } ?: "--"),
            "weather.uv" to (uv?.roundToInt()?.toString() ?: "--"),
            "weather.wear" to garment(low, high, fahrenheit),
            "weather.hot" to if (high >= f(90, 32)) "1" else "",
            "weather.scorching" to if (high >= f(100, 38)) "1" else "",
            "weather.frozen" to if (low < f(5, -15)) "1" else "",
            "weather.windy" to if (gust != null && gust >= f(34, 55)) "1" else "",
            // Today's sun only matters while it's up; tomorrow's always does.
            "weather.sunglasses" to if (!wet && uv != null && uv >= 5 && (isDay || day != now.toLocalDate())) "1" else "",
        )
    }

    /** The highest chance of rain over the next 12 hours (and now); null without one. */
    private fun rainAhead(root: kotlinx.serialization.json.JsonObject): Double? =
        (root["hourly"].obj()["precipitation_probability"] as? JsonArray)?.take(13)?.mapNotNull { it.double() }?.maxOrNull()

    /** A local time like "2026-11-14T06:58" at [offsetSeconds] from UTC, as epoch milliseconds ("" if unknown). */
    private fun instant(local: String?, offsetSeconds: Int?): String {
        val time = local?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() } ?: return ""
        return time.toEpochSecond(java.time.ZoneOffset.ofTotalSeconds(offsetSeconds ?: 0)).times(1000).toString()
    }

    private fun kotlinx.serialization.json.JsonElement?.firstText(): String? =
        (this as? JsonArray)?.firstOrNull()?.let { (it as? kotlinx.serialization.json.JsonPrimitive)?.content }

    private fun degrees(value: Double?) = value?.let { "${it.roundToInt()}°" } ?: "--"

    /**
     * The next hours (weather.h1 to h5: time, temp, icon) and the next days
     * (weather.d1 to d6: day, high, low, rain chance, icon; d0 is today), for bigger widgets, and the days' highs and
     * lows as series for a forecast chart (weather.days.highs and .lows, today first).
     */
    private fun forecast(root: JsonObject): Map<String, String> {
        val out = mutableMapOf<String, String>()
        val hourly = root["hourly"].obj()
        val times = (hourly["time"] as? JsonArray)?.mapNotNull { it.str() }.orEmpty()
        val temps = hourly["temperature_2m"] as? JsonArray
        val codes = hourly["weather_code"] as? JsonArray
        val days = hourly["is_day"] as? JsonArray
        val rain = hourly["precipitation_probability"] as? JsonArray
        // The first hour returned is the current one; the forecast starts at the next.
        for (i in 1..5) {
            val time = times.getOrNull(i)?.let { runCatching { LocalDateTime.parse(it) }.getOrNull() } ?: break
            out["weather.h$i.time"] = time.format(DateTimeFormatter.ofPattern("h a", Locale.US))
            out["weather.h$i.time24"] = time.format(DateTimeFormatter.ofPattern("HH:mm", Locale.US))
            out["weather.h$i.temp"] = degrees(temps?.at(i))
            out["weather.h$i.rain"] = rain?.at(i)?.roundToInt()?.let { "$it%" } ?: "--"
            out["weather.h$i.icon"] = weatherIcon(codes?.at(i)?.roundToInt() ?: 0, (days?.at(i) ?: 1.0) >= 1.0)
            out["weather.h$i.mc"] = meteocon(codes?.at(i)?.roundToInt() ?: 0, (days?.at(i) ?: 1.0) >= 1.0)
        }
        // The next 12 hours' temperatures as numbers, for charts ("48,49,51,...").
        (0..12).mapNotNull { temps?.at(it)?.roundToInt() }.takeIf { it.size > 1 }?.let { out["weather.hours.temps"] = it.joinToString(",") }
        outlook(times, codes, rain)?.let {
            out["weather.outlook"] = it
            // Only something worth saying: rain, snow or storms coming. Empty on a dry day.
            out["weather.event"] = if (it.startsWith("Dry")) "" else it
        }
        val daily = root["daily"].obj()
        val dates = (daily["time"] as? JsonArray)?.mapNotNull { it.str() }.orEmpty()
        val highs = daily["temperature_2m_max"] as? JsonArray
        val lows = daily["temperature_2m_min"] as? JsonArray
        for (i in 0..FORECAST_DAYS) {
            val date = dates.getOrNull(i)?.let { runCatching { LocalDate.parse(it) }.getOrNull() } ?: break
            out["weather.d$i.day"] = if (i == 0) "Today" else date.format(DateTimeFormatter.ofPattern("EEE", Locale.US))
            out["weather.d$i.high"] = degrees(highs?.at(i))
            out["weather.d$i.low"] = degrees(lows?.at(i))
            out["weather.d$i.rain"] = (daily["precipitation_probability_max"] as? JsonArray)?.at(i)?.roundToInt()?.let { "$it%" } ?: "--"
            out["weather.d$i.icon"] = weatherIcon((daily["weather_code"] as? JsonArray)?.at(i)?.roundToInt() ?: 0, true)
            out["weather.d$i.mc"] = meteocon((daily["weather_code"] as? JsonArray)?.at(i)?.roundToInt() ?: 0, true)
        }
        // Only days with both a high and a low, so the two lines stay in step.
        val ranges = (0..FORECAST_DAYS).map { highs?.at(it)?.roundToInt() to lows?.at(it)?.roundToInt() }
            .takeWhile { (h, l) -> h != null && l != null }
        if (ranges.size > 1) {
            out["weather.days.highs"] = ranges.joinToString(",") { it.first.toString() }
            out["weather.days.lows"] = ranges.joinToString(",") { it.second.toString() }
        }
        return out
    }

    /** How many days ahead the forecast tokens reach (the request asks for one more, today). */
    const val FORECAST_DAYS = 6

    /**
     * A line about the next 12 hours, like a weather app's: "Rain possible
     * tonight", "Snow likely this afternoon" or "Dry for the next 12 hours".
     */
    private fun outlook(times: List<String>, codes: JsonArray?, rain: JsonArray?): String? {
        if (times.size < 2) return null
        val start = runCatching { LocalDateTime.parse(times[0]) }.getOrNull() ?: return null
        var best = -1
        var bestChance = -1.0
        for (i in 1 until minOf(times.size, 13)) {
            val chance = rain?.at(i) ?: continue
            if (chance > bestChance) { bestChance = chance; best = i }
        }
        if (best < 0) return null
        val snow = (1 until minOf(times.size, 13)).any { (codes?.at(it)?.roundToInt() ?: 0) in setOf(71, 73, 75, 77, 85, 86) }
        val storm = (1 until minOf(times.size, 13)).any { (codes?.at(it)?.roundToInt() ?: 0) >= 95 }
        val what = when { storm -> "Storms"; snow -> "Snow"; else -> "Rain" }
        val time = runCatching { LocalDateTime.parse(times[best]) }.getOrNull() ?: return null
        return when {
            bestChance >= 60 -> "$what likely ${period(start, time)}"
            bestChance >= 25 -> "$what possible ${period(start, time)}"
            else -> "Dry for the next 12 hours"
        }
    }

    /** "this afternoon", "tonight", "tomorrow morning"... for a time soon after [now]. */
    fun period(now: LocalDateTime, time: LocalDateTime): String {
        val tomorrow = time.toLocalDate().isAfter(now.toLocalDate())
        val h = time.hour
        return when {
            tomorrow && h < 5 -> "tonight"
            tomorrow && h < 12 -> "tomorrow morning"
            tomorrow -> "tomorrow"
            h < 5 -> "overnight"
            h < 12 -> "this morning"
            h < 17 -> "this afternoon"
            h < 21 -> "this evening"
            else -> "tonight"
        }
    }

    private fun JsonArray.at(i: Int): Double? = (getOrNull(i) as? JsonPrimitive)?.doubleOrNull

    /** WMO weather codes, as Open-Meteo reports them. */
    fun condition(code: Int) = when (code) {
        0 -> "Clear"
        1 -> "Mostly clear"
        2 -> "Partly cloudy"
        3 -> "Cloudy"
        45, 48 -> "Fog"
        in 51..57 -> "Drizzle"
        in 61..67 -> "Rain"
        in 71..77 -> "Snow"
        in 80..82 -> "Showers"
        85, 86 -> "Snow showers"
        in 95..99 -> "Thunderstorm"
        else -> "--"
    }

    /** Which icon a "weather" icon element shows. */
    /**
     * The Meteocon (by Bas Milius, MIT) for a WMO weather code, by day or night: its name in
     * res/drawable-nodpi, like "partly_cloudy_night_rain" for mc_partly_cloudy_night_rain_00.
     */
    fun meteocon(code: Int, isDay: Boolean): String {
        val dn = if (isDay) "day" else "night"
        return when (code) {
            0 -> "clear_$dn"
            1, 2 -> "partly_cloudy_$dn"
            3 -> "overcast_$dn"
            45, 48 -> "fog_$dn"
            51, 53, 55 -> "drizzle"
            56, 57, 66, 67 -> "sleet"
            61, 63, 65 -> "rain"
            71, 73, 75, 77 -> "snow"
            80, 81, 82 -> "partly_cloudy_${dn}_rain"
            85, 86 -> "partly_cloudy_${dn}_snow"
            95 -> "thunderstorms_${dn}_rain"
            96, 99 -> "thunderstorms_hail"
            else -> "overcast_$dn"
        }
    }

    fun weatherIcon(code: Int, isDay: Boolean) = when (code) {
        0, 1 -> if (isDay) "sun" else "moon"
        2, 3, 45, 48 -> "cloud"
        in 51..67, in 80..82 -> "rain"
        in 71..77, 85, 86 -> "snow"
        in 95..99 -> "storm"
        else -> "cloud"
    }

    /** Open-Meteo geocoding: a town name to a place. */
    fun place(body: String): Place? {
        val first = (json.parseToJsonElement(body).obj()["results"] as? JsonArray)?.firstOrNull().obj()
        val lat = first["latitude"].double() ?: return null
        val lon = first["longitude"].double() ?: return null
        val name = listOfNotNull(first["name"].str(), first["admin1"].str() ?: first["country"].str())
            .distinct().joinToString(", ")
        return Place(name, lat, lon)
    }

    // ---- Crypto (CoinGecko) ----

    /** Common symbols to CoinGecko ids; anything else is looked up with [coinSearch]. */
    val KNOWN_COINS = mapOf(
        "BTC" to "bitcoin", "ETH" to "ethereum", "SOL" to "solana", "XRP" to "ripple",
        "DOGE" to "dogecoin", "ADA" to "cardano", "BNB" to "binancecoin", "LTC" to "litecoin",
        "DOT" to "polkadot", "AVAX" to "avalanche-2", "LINK" to "chainlink", "SHIB" to "shiba-inu",
        "TRX" to "tron", "XLM" to "stellar", "USDT" to "tether", "USDC" to "usd-coin",
    )

    /** CoinGecko search: the id of the coin with this exact symbol, if any. */
    fun coinSearch(body: String, symbol: String): String? =
        (json.parseToJsonElement(body).obj()["coins"] as? JsonArray)
            ?.map { it.obj() }
            ?.firstOrNull { it["symbol"].str().equals(symbol, ignoreCase = true) }
            ?.get("id").str()

    /** CoinGecko simple/price for [ids] (symbol → id). */
    fun crypto(body: String, ids: Map<String, String>, currency: String): Map<String, String> {
        val root = json.parseToJsonElement(body).obj()
        val out = mutableMapOf<String, String>()
        ids.forEach { (symbol, id) ->
            val coin = root[id].obj()
            val price = coin[currency].double()
            val change = coin["${currency}_24h_change"].double()
            out["crypto.$symbol.price"] = price?.let { money(it, currency) } ?: "--"
            out["crypto.$symbol.change"] = change?.let { signed(it) + "%" } ?: "--"
            out["crypto.$symbol.name"] = symbol
        }
        return out
    }

    /**
     * A coin's past week from CoinGecko's market_chart (daily): crypto.SYMBOL.days, the last 7 daily prices oldest
     * first for a chart (whole numbers, as charts take them: each price as parts in 10,000 of the week's highest, so
     * a $0.82 coin keeps its shape), and crypto.SYMBOL.week, the change over the week ("+5.1%").
     */
    fun cryptoHistory(body: String, symbol: String): Map<String, String> {
        val prices = (json.parseToJsonElement(body).obj()["prices"] as? JsonArray)
            ?.mapNotNull { point -> (point as? JsonArray)?.at(1) }
            ?: return emptyMap()
        // The last point is now; the ones before are the past days' closes.
        val days = prices.takeLast(7)
        if (days.size < 2) return emptyMap()
        val first = prices[maxOf(0, prices.size - 8)]
        return mapOf(
            "crypto.$symbol.days" to days.max().let { top -> days.joinToString(",") { if (top > 0) (it / top * 10_000).roundToInt().toString() else "0" } },
            "crypto.$symbol.week" to (if (first > 0) signed((days.last() - first) / first * 100) + "%" else "--"),
        )
    }

    fun money(value: Double, currency: String): String {
        val pattern = when {
            value >= 1000 -> "#,##0"
            value >= 1 -> "#,##0.00"
            else -> "0.0000"
        }
        val number = DecimalFormat(pattern, DecimalFormatSymbols(Locale.US))
            .apply { roundingMode = RoundingMode.HALF_UP }
            .format(value)
        return when (currency.lowercase()) {
            "usd", "cad", "aud", "nzd" -> "$$number"
            "eur" -> "€$number"
            "gbp" -> "£$number"
            "jpy" -> "¥$number"
            "inr" -> "₹$number"
            else -> "$number ${currency.uppercase()}"
        }
    }

    fun signed(value: Double): String {
        val text = DecimalFormat("0.0", DecimalFormatSymbols(Locale.US))
            .apply { roundingMode = RoundingMode.HALF_UP }
            .format(abs(value))
        return if (value < 0) "-$text" else "+$text"
    }

    // ---- Traffic (TomTom) ----

    /** TomTom geocode: an address to a place. */
    fun tomtomPlace(body: String): Place? {
        val first = (json.parseToJsonElement(body).obj()["results"] as? JsonArray)?.firstOrNull().obj()
        val position = first["position"].obj()
        val lat = position["lat"].double() ?: return null
        val lon = position["lon"].double() ?: return null
        return Place(first["address"].obj()["freeformAddress"].str() ?: "$lat,$lon", lat, lon)
    }

    /** Every place in a TomTom search answer, best first (for address suggestions as you type). */
    fun tomtomPlaces(body: String): List<Place> =
        ((json.parseToJsonElement(body).obj()["results"] as? JsonArray) ?: JsonArray(emptyList())).mapNotNull { r ->
            val position = r.obj()["position"].obj()
            val lat = position["lat"].double() ?: return@mapNotNull null
            val lon = position["lon"].double() ?: return@mapNotNull null
            val name = r.obj()["address"].obj()["freeformAddress"].str() ?: return@mapNotNull null
            Place(name, lat, lon)
        }.distinctBy { it.name }

    /**
     * Every place in a Photon (OpenStreetMap) search answer, as one-line addresses: "12 Elm St, Lynchburg, VA 24501"
     * (house number and street, or the place's name, then town, state and postcode).
     */
    /**
     * The National Weather Service's active alerts for a point: weather.alert (the most severe one's name, like
     * "Flood Warning", or "" with none), and the name of each kind of warning that matters ("" with none):
     * weather.tornado, weather.hurricane (or typhoon), weather.flood, weather.storm (severe thunderstorm) and
     * weather.winter (winter storm, blizzard or ice storm). Watches and advisories haven't happened yet, so only
     * warnings count.
     */
    fun nwsAlerts(body: String): Map<String, String> {
        val events = ((json.parseToJsonElement(body).obj()["features"] as? JsonArray) ?: JsonArray(emptyList()))
            .mapNotNull { f -> f.obj()["properties"].obj().let { p -> p["event"].str()?.let { it to (p["severity"].str() ?: "") } } }
        val rank = listOf("Extreme", "Severe", "Moderate", "Minor")
        val worst = events.minByOrNull { (_, severity) -> rank.indexOf(severity).let { if (it < 0) rank.size else it } }?.first
        fun warning(vararg kinds: String) = events.map { it.first }
            .firstOrNull { e -> e.contains("Warning", true) && kinds.any { e.contains(it, true) } }.orEmpty()
        return mapOf(
            "weather.alert" to (worst ?: ""),
            "weather.tornado" to warning("Tornado"),
            "weather.hurricane" to warning("Hurricane", "Typhoon"),
            "weather.flood" to warning("Flood"),
            "weather.storm" to warning("Thunderstorm"),
            "weather.winter" to warning("Winter Storm", "Blizzard", "Ice Storm"),
        )
    }

    /** The town in a Photon reverse lookup ("Lynchburg"); null if it names none. */
    fun photonTown(body: String): String? {
        val p = ((json.parseToJsonElement(body).obj()["features"] as? JsonArray)?.firstOrNull() ?: return null).obj()["properties"].obj()
        return p["city"].str() ?: p["town"].str() ?: p["village"].str() ?: p["county"].str() ?: p["name"].str()
    }

    fun photonPlaces(body: String): List<Place> =
        ((json.parseToJsonElement(body).obj()["features"] as? JsonArray) ?: JsonArray(emptyList())).mapNotNull { f ->
            val coords = f.obj()["geometry"].obj()["coordinates"] as? JsonArray ?: return@mapNotNull null
            val lon = coords.getOrNull(0).double() ?: return@mapNotNull null
            val lat = coords.getOrNull(1).double() ?: return@mapNotNull null
            val p = f.obj()["properties"].obj()
            val street = listOfNotNull(p["housenumber"].str(), p["street"].str()).joinToString(" ").ifBlank { null }
            val first = street ?: p["name"].str() ?: return@mapNotNull null
            val town = p["city"].str() ?: p["town"].str() ?: p["village"].str() ?: p["county"].str()
            val region = listOfNotNull(p["state"].str(), p["postcode"].str()).joinToString(" ").ifBlank { null }
            Place(listOfNotNull(first, town?.takeIf { it != first }, region).joinToString(", "), lat, lon)
        }.distinctBy { it.name }

    /** TomTom route summary. [to] names where the trip goes ("Home" or "Work"). */
    fun traffic(body: String, to: String, miles: Boolean): Map<String, String> {
        val route = (json.parseToJsonElement(body).obj()["routes"] as? JsonArray)?.firstOrNull().obj()
        val summary = route["summary"].obj()
        val seconds = summary["travelTimeInSeconds"].int() ?: return emptyMap()
        val delay = summary["trafficDelayInSeconds"].int() ?: 0
        val meters = summary["lengthInMeters"].int() ?: 0
        val distance = if (miles) "%.1f mi".format(Locale.US, meters / 1609.34) else "%.1f km".format(Locale.US, meters / 1000.0)
        return mapOf(
            "traffic.commute" to duration(seconds),
            "traffic.delay" to if (delay >= 60) "+${duration(delay)}" else "No delays",
            "traffic.distance" to distance,
            "traffic.to" to to,
        )
    }

    fun duration(seconds: Int): String {
        val minutes = (seconds / 60.0).roundToInt()
        return when {
            minutes < 60 -> "$minutes min"
            minutes % 60 == 0 -> "${minutes / 60} h"
            else -> "${minutes / 60} h ${minutes % 60} min"
        }
    }

    // ---- News (Google News RSS) ----

    /** A Google News RSS item. */
    data class Headline(val title: String, val source: String, val published: LocalDate?, val link: String = "")

    private val DOCTYPE = Regex("<!DOCTYPE(?:[^\\[>]|\\[[^\\]]*\\])*>", RegexOption.IGNORE_CASE)

    fun headlines(body: String): List<Headline> {
        val factory = DocumentBuilderFactory.newInstance().apply {
            // External entities off: the feed is remote content. Android's parser doesn't know this
            // feature (it throws, which broke news and events on phones), and doesn't fetch external
            // entities anyway, so it's set only where it exists; the DOCTYPE is dropped below either way.
            runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
            isExpandEntityReferences = false
        }
        // An RSS feed never needs a DOCTYPE; without one, no entity can be declared.
        val safe = DOCTYPE.replace(body, "")
        val doc = factory.newDocumentBuilder().parse(ByteArrayInputStream(safe.toByteArray()))
        val items = doc.getElementsByTagName("item")
        return (0 until items.length).map { i ->
            val item = items.item(i) as Element
            fun text(tag: String) = item.getElementsByTagName(tag).item(0)?.textContent?.trim().orEmpty()
            val source = text("source")
            // Google appends " - Source" to each title.
            val title = if (source.isNotEmpty()) text("title").removeSuffix(" - $source") else text("title")
            val published = runCatching {
                java.time.ZonedDateTime.parse(text("pubDate"), DateTimeFormatter.RFC_1123_DATE_TIME).toLocalDate()
            }.getOrNull()
            Headline(title, source, published, text("link"))
        }
    }

    fun news(body: String, count: Int = 5, hideObituaries: Boolean = true, muted: List<String> = emptyList()): Map<String, String> {
        val out = mutableMapOf<String, String>()
        headlines(body).filter { keep(it, hideObituaries, muted) }.take(count).forEachIndexed { i, h ->
            out["news.${i + 1}"] = h.title
            out["news.${i + 1}.source"] = h.source
            out["news.${i + 1}.link"] = h.link
        }
        return out
    }

    /**
     * Events without an account: recent local articles about things to do,
     * from Google News. Headlines that look like events come first, crime and
     * accident news is dropped, and articles older than two weeks are skipped.
     * events.N is the headline, events.N.when the day it names ("This weekend",
     * "Sat", "Nov 14") or else when it was posted, events.N.venue the publication.
     */
    fun eventArticles(
        body: String,
        today: LocalDate,
        count: Int = 5,
        hideObituaries: Boolean = true,
        muted: List<String> = emptyList(),
    ): Map<String, String> {
        val recent = headlines(body)
            .filter { keep(it, hideObituaries, muted) }
            .filter { it.published == null || !it.published.isBefore(today.minusDays(14)) }
            .filter { eventScore(it.title) >= 0 }
        // Event-like headlines first (most event words first), then the rest, each in the feed's order.
        val ranked = recent.sortedByDescending { minOf(eventScore(it.title), 3) }
        val out = mutableMapOf<String, String>()
        ranked.take(count).forEachIndexed { i, h ->
            out["events.${i + 1}"] = h.title
            out["events.${i + 1}.when"] = headlineWhen(h.title, today)
                ?: if (h.published == today) "New today" else "Posted ${whenText(h.published, null, today)}".trim()
            out["events.${i + 1}.venue"] = h.source
            out["events.${i + 1}.link"] = h.link
        }
        return out
    }

    /** Words that mark a death notice, in the headline. */
    private val OBITUARY_WORDS = listOf(
        "obituar", "obit:", "obit -", " obit ", "passed away", "passes away", "in loving memory", "funeral",
        "memorial service", "celebration of life", "laid to rest", "visitation for", "remembering ",
        "in memoriam", "rest in peace", "survived by", "dies at", "died at", "condolence",
    )

    /** Sites that publish death notices. */
    private val OBITUARY_SOURCES = listOf("legacy", "echovita", "tribute", "funeral", "obituar", "dignity memorial", "everloved")

    /** Whether a headline reads like an obituary or death notice. */
    fun isObituary(h: Headline): Boolean {
        val t = " ${h.title.lowercase()} "
        val src = h.source.lowercase()
        return OBITUARY_WORDS.any { t.contains(it) } || OBITUARY_SOURCES.any { src.contains(it) } ||
            h.link.lowercase().let { "obituar" in it || "legacy.com" in it }
    }

    /** Whether to show a headline: not an obituary (when hidden), and none of the user's muted words. */
    fun keep(h: Headline, hideObituaries: Boolean, muted: List<String>): Boolean {
        if (hideObituaries && isObituary(h)) return false
        val t = h.title.lowercase()
        return muted.none { w -> w.isNotBlank() && t.contains(w.trim().lowercase()) }
    }

    private val EVENT_WORDS = listOf(
        "things to do", "this weekend", "weekend", "event", "concert", "festival", "fest ", "fair", "market",
        "parade", "live music", "show", "performance", "exhibit", "museum", "tickets", "tour", "comedy",
        "theater", "theatre", "celebrat", "holiday", "fireworks", "marathon", "5k", "game day", "opening",
        "tonight", "free ", "family", "kids", "food truck", "brewery", "art walk",
    )

    private val SKIP_WORDS = listOf(
        "police", "shooting", " shot", "killed", "kills", " dies", " died", " dead", "death", "crash", "arrest",
        "charged", "lawsuit", "murder", "stabb", "injur", "missing", "sentenced", "court", "suspect", "robbery",
    )

    /** How event-like a headline is: the number of event words, or -1 for crime and accident news. */
    fun eventScore(title: String): Int {
        val t = " ${title.lowercase()} "
        if (SKIP_WORDS.any { t.contains(it) }) return -1
        return EVENT_WORDS.count { t.contains(it) }
    }

    private val WEEKDAYS = listOf("monday", "tuesday", "wednesday", "thursday", "friday", "saturday", "sunday")
    private val MONTH_DAY = Regex(
        "\\b(jan|feb|mar|apr|may|jun|jul|aug|sep|sept|oct|nov|dec)[a-z]*\\.?\\s+(\\d{1,2})(?:st|nd|rd|th)?\\b",
        RegexOption.IGNORE_CASE,
    )

    /** The day a headline names, if any: "Tonight", "This weekend", "Sat", "Nov 14". */
    fun headlineWhen(title: String, today: LocalDate): String? {
        val t = title.lowercase()
        if ("tonight" in t) return "Tonight"
        if ("this weekend" in t) return "This weekend"
        if ("next weekend" in t) return "Next weekend"
        MONTH_DAY.find(title)?.let { m ->
            val month = m.groupValues[1].lowercase().take(3)
            val day = m.groupValues[2].toInt()
            if (day in 1..31) return month.replaceFirstChar { it.uppercase() } + " " + day
        }
        WEEKDAYS.firstOrNull { Regex("\\b$it\\b").containsMatchIn(t) }?.let { name ->
            val day = java.time.DayOfWeek.valueOf(name.uppercase())
            return if (day == today.dayOfWeek) "Today" else name.take(3).replaceFirstChar { it.uppercase() }
        }
        return null
    }

    // ---- Your calendar (on the phone) ----

    /** An event title on one line: line breaks (some calendars put notes after one) become spaces. */
    private fun oneLine(title: String) = title.replace(Regex("\\s*[\\r\\n]+\\s*"), " ").trim()

    /** Days in the scrolling agenda: today and the [AGENDA_DAYS] - 1 after it. */
    const val AGENDA_DAYS = 4

    /** Events listed under each agenda day. */
    const val AGENDA_PER_DAY = 6

    /**
     * Day by day, for a scrolling agenda: for day K (0 is today, up to [AGENDA_DAYS] - 1) calendar.dK.num ("23"),
     * calendar.dK.month ("Nov"), calendar.dK.weekday ("Mon"), calendar.dK.label ("Today", "Tomorrow", "Wed"),
     * and its events calendar.dK.N (title, N from 1 to [AGENDA_PER_DAY]) with .time, .where and .link, or
     * calendar.dK.none ("No events") when it has none. An event that started before now and hasn't ended is
     * today's; an event is listed on the day it starts.
     */
    private fun agenda(upcoming: List<CalendarEvent>, now: LocalDateTime): Map<String, String> {
        val today = now.toLocalDate()
        val out = mutableMapOf<String, String>()
        val byDay = upcoming.groupBy { e -> if (e.allDay || !e.start.isBefore(now)) e.start.toLocalDate() else today }
        for (k in 0 until AGENDA_DAYS) {
            val day = today.plusDays(k.toLong())
            val key = "calendar.d$k"
            out["$key.num"] = day.dayOfMonth.toString()
            out["$key.month"] = day.format(DateTimeFormatter.ofPattern("MMM", Locale.US))
            out["$key.weekday"] = day.format(DateTimeFormatter.ofPattern("EEE", Locale.US))
            out["$key.label"] = when (k) { 0 -> "Today"; 1 -> "Tomorrow"; else -> out["$key.weekday"]!! }
            val events = byDay[day].orEmpty().take(AGENDA_PER_DAY)
            if (events.isEmpty()) out["$key.none"] = "No events"
            events.forEachIndexed { i, e ->
                val n = "$key.${i + 1}"
                out[n] = oneLine(e.title).ifBlank { "(No title)" }
                out["$n.time"] = when {
                    e.allDay -> "All day"
                    !e.start.isAfter(now) -> "Now"
                    else -> e.start.toLocalTime().format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))
                }
                out["$n.where"] = e.location
                if (e.id > 0) out["$n.link"] = "calendar-event:${e.id}:${e.beginMs}:${e.endMs}"
            }
        }
        return out
    }

    /** An upcoming event from the phone's calendar. */
    data class CalendarEvent(
        val title: String,
        val start: LocalDateTime,
        val end: LocalDateTime,
        val allDay: Boolean,
        val location: String,
        /** The calendar's event id and this occurrence's times, to open it on tap. */
        val id: Long = 0,
        val beginMs: Long = 0,
        val endMs: Long = 0,
    )

    /**
     * calendar.N (title), calendar.N.when ("Now", "Today 3 PM", "Tomorrow",
     * "Sat 9 AM"), calendar.N.where, calendar.N.date ("NOV 14"), calendar.N.time ("7:00 AM", "All day"),
     * calendar.N.day and calendar.N.heading (the date, or "Today, Sat, Nov 14", on each day's first event only),
     * calendar.today ("2 more today") and calendar.days (dates with events, from [busyDays]).
     * [events] must be in start order; ones that have ended are skipped.
     */
    fun calendar(events: List<CalendarEvent>, now: LocalDateTime, count: Int = 5, busyDays: Set<LocalDate> = emptySet()): Map<String, String> {
        val today = now.toLocalDate()
        val upcoming = events.filter { it.end.isAfter(now) }
        val out = mutableMapOf<String, String>()
        // Days with events (this month and next), for month calendars.
        out["calendar.days"] = busyDays.sorted().joinToString(",")
        var lastDay: LocalDate? = null
        upcoming.take(count).forEachIndexed { i, e ->
            out["calendar.${i + 1}"] = oneLine(e.title).ifBlank { "(No title)" }
            // For agendas grouped by day: the day's heading on its first event only.
            val day = if (e.allDay || !e.start.isBefore(now)) e.start.toLocalDate() else today
            val first = day != lastDay
            lastDay = day
            out["calendar.${i + 1}.date"] = day.format(DateTimeFormatter.ofPattern("MMM d", Locale.US)).uppercase(Locale.US)
            // The day it's on, for telling when the widget draws whether it's still today.
            out["calendar.${i + 1}.dayIso"] = day.toString()
            out["calendar.${i + 1}.time"] = if (e.allDay) "All day" else e.start.toLocalTime().format(DateTimeFormatter.ofPattern("h:mm a", Locale.US))
            // For date chips: the day of the month ("03") and the start time without AM/PM ("3:30").
            out["calendar.${i + 1}.dayNum"] = day.format(DateTimeFormatter.ofPattern("dd", Locale.US))
            out["calendar.${i + 1}.clock"] = if (e.allDay) "All day" else e.start.toLocalTime().format(DateTimeFormatter.ofPattern("h:mm", Locale.US))
            out["calendar.${i + 1}.day"] = if (first) out["calendar.${i + 1}.date"]!! else ""
            out["calendar.${i + 1}.heading"] = if (!first) "" else {
                val name = day.format(DateTimeFormatter.ofPattern("EEE, MMM d", Locale.US))
                when (day) {
                    today -> "Today, $name"
                    today.plusDays(1) -> "Tomorrow, $name"
                    else -> name
                }
            }
            out["calendar.${i + 1}.when"] = when {
                e.allDay -> whenText(e.start.toLocalDate(), null, today).ifBlank { "All day" }
                !e.start.isAfter(now) -> "Now"
                else -> whenText(e.start.toLocalDate(), e.start.toLocalTime(), today)
            }
            out["calendar.${i + 1}.where"] = e.location
            if (e.id > 0) out["calendar.${i + 1}.link"] = "calendar-event:${e.id}:${e.beginMs}:${e.endMs}"
            // For "starts soon" (worked out when the widget draws): timed events only.
            if (!e.allDay && e.beginMs > 0) {
                out["calendar.${i + 1}.startMs"] = e.beginMs.toString()
                out["calendar.${i + 1}.endMs"] = e.endMs.toString()
            }
        }
        agenda(upcoming, now).forEach { (k, v) -> out[k] = v }
        // Tomorrow's first event, for evening briefings.
        upcoming.firstOrNull { it.start.toLocalDate() == today.plusDays(1) }?.let { e ->
            out["calendar.tomorrow"] = oneLine(e.title).ifBlank { "(No title)" }
            out["calendar.tomorrow.when"] = if (e.allDay) "All day" else e.start.toLocalTime().format(DateTimeFormatter.ofPattern("h:mm a", Locale.US)).replace(":00", "")
            if (e.id > 0) out["calendar.tomorrow.link"] = "calendar-event:${e.id}:${e.beginMs}:${e.endMs}"
            // For "in 14 hr" (worked out when the widget draws): timed events only.
            if (!e.allDay && e.beginMs > 0) {
                out["calendar.tomorrow.startMs"] = e.beginMs.toString()
                out["calendar.tomorrow.endMs"] = e.endMs.toString()
            }
        }
        val leftToday = upcoming.count { it.start.toLocalDate() == today || (it.allDay && it.start.toLocalDate() == today) }
        out["calendar.today"] = when (leftToday) {
            0 -> "Nothing else today"
            1 -> "1 more today"
            else -> "$leftToday more today"
        }
        return out
    }

    // ---- Events (Ticketmaster Discovery) ----

    fun events(body: String, today: LocalDate, count: Int = 5): Map<String, String> {
        val events = (json.parseToJsonElement(body).obj()["_embedded"].obj()["events"] as? JsonArray) ?: return emptyMap()
        val out = mutableMapOf<String, String>()
        events.take(count).forEachIndexed { i, element ->
            val event = element.obj()
            val start = event["dates"].obj()["start"].obj()
            val date = start["localDate"].str()?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val time = start["localTime"].str()?.let { runCatching { LocalTime.parse(it) }.getOrNull() }
            val venue = (event["_embedded"].obj()["venues"] as? JsonArray)?.firstOrNull().obj()["name"].str()
            out["events.${i + 1}"] = event["name"].str().orEmpty()
            out["events.${i + 1}.link"] = event["url"].str().orEmpty()
            out["events.${i + 1}.when"] = whenText(date, time, today)
            out["events.${i + 1}.venue"] = venue.orEmpty()
        }
        return out
    }

    fun whenText(date: LocalDate?, time: LocalTime?, today: LocalDate): String {
        val day = when {
            date == null -> ""
            date == today -> "Today"
            date == today.plusDays(1) -> "Tomorrow"
            date.isBefore(today.plusDays(7)) -> date.format(DateTimeFormatter.ofPattern("EEE", Locale.US))
            else -> date.format(DateTimeFormatter.ofPattern("MMM d", Locale.US))
        }
        val clock = time?.let {
            LocalDateTime.of(today, it).format(DateTimeFormatter.ofPattern(if (it.minute == 0) "h a" else "h:mm a", Locale.US))
        }
        return listOfNotNull(day.ifBlank { null }, clock).joinToString(" ")
    }

    // ---- JSON helpers ----

    private fun JsonElement?.obj(): JsonObject = this as? JsonObject ?: JsonObject(emptyMap())
    private fun JsonElement?.str(): String? = (this as? JsonPrimitive)?.takeIf { it.isString }?.content
    private fun JsonElement?.double(): Double? = (this as? JsonPrimitive)?.doubleOrNull
    private fun JsonElement?.int(): Int? = (this as? JsonPrimitive)?.let { it.intOrNull ?: it.doubleOrNull?.roundToInt() }
    private fun JsonElement?.first(): Double? = ((this as? JsonArray)?.firstOrNull() as? JsonPrimitive)?.doubleOrNull
}
