package com.sidequest.widgetmaker

import com.sidequest.widgetmaker.feeds.FeedParsers
import com.sidequest.widgetmaker.feeds.Place
import com.sidequest.widgetmaker.spec.Tokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.util.Locale

/** Parses responses shaped like each service's real ones. */
class FeedParsersTest {
    private val austin = Place("Austin, Texas", 30.27, -97.74)

    @Test
    fun weather() {
        val body = """{"current":{"temperature_2m":71.6,"apparent_temperature":70.1,"weather_code":2,"is_day":1,
            "wind_speed_10m":8.7},"daily":{"temperature_2m_max":[78.2],"temperature_2m_min":[55.4],
            "precipitation_probability_max":[40]}}"""
        val v = FeedParsers.weather(body, austin, fahrenheit = true)
        assertEquals("72°", v["weather.temp"])
        assertEquals("78°", v["weather.high"])
        assertEquals("55°", v["weather.low"])
        assertEquals("40%", v["weather.rain"])
        assertEquals("9 mph", v["weather.wind"])
        assertEquals("Partly cloudy", v["weather.condition"])
        assertEquals("cloud", v["weather.icon"])
        assertEquals("Austin", v["weather.place"])
    }

    @Test
    fun forecast() {
        val body = """{"current":{"temperature_2m":60,"weather_code":0,"is_day":1},
            "hourly":{"time":["2026-11-11T14:00","2026-11-11T15:00","2026-11-11T16:00","2026-11-11T17:00",
              "2026-11-11T18:00","2026-11-11T19:00","2026-11-11T20:00"],
              "temperature_2m":[60,61.4,62,59,55,52,50],"weather_code":[0,0,3,61,61,0,0],"is_day":[1,1,1,1,0,0,0]},
            "daily":{"time":["2026-11-11","2026-11-12","2026-11-13","2026-11-14"],
              "temperature_2m_max":[70,72.6,65,80],"temperature_2m_min":[50,51,48,60],
              "precipitation_probability_max":[10,20,80,0],"weather_code":[0,3,63,95]}}"""
        val v = FeedParsers.weather(body, austin, fahrenheit = true)
        assertEquals("3 PM", v["weather.h1.time"])
        assertEquals("61°", v["weather.h1.temp"])
        assertEquals("sun", v["weather.h1.icon"])
        assertEquals("rain", v["weather.h3.icon"])
        assertEquals("moon", v["weather.h5.icon"])
        assertEquals("Thu", v["weather.d1.day"])
        assertEquals("73°", v["weather.d1.high"])
        assertEquals("rain", v["weather.d2.icon"])
        assertEquals("storm", v["weather.d3.icon"])
    }

    @Test
    fun liveIconsFollowTheirValue() {
        val tokens = Tokens(LocalDateTime.now(), null, false, feeds = mapOf("weather.icon" to "snow", "weather.h2.icon" to "rain"))
        val live = com.sidequest.widgetmaker.spec.IconNode(name = com.sidequest.widgetmaker.spec.IconName.sun, live = "{weather.h2.icon}")
        val current = com.sidequest.widgetmaker.spec.IconNode(name = com.sidequest.widgetmaker.spec.IconName.weather)
        val plain = com.sidequest.widgetmaker.spec.IconNode(name = com.sidequest.widgetmaker.spec.IconName.heart)
        val missing = com.sidequest.widgetmaker.spec.IconNode(name = com.sidequest.widgetmaker.spec.IconName.sun, live = "{weather.h9.icon}")
        assertEquals(com.sidequest.widgetmaker.R.drawable.icon_rain, com.sidequest.widgetmaker.widget.iconRes(live, tokens))
        assertEquals(com.sidequest.widgetmaker.R.drawable.icon_snow, com.sidequest.widgetmaker.widget.iconRes(current, tokens))
        assertEquals(com.sidequest.widgetmaker.R.drawable.icon_heart, com.sidequest.widgetmaker.widget.iconRes(plain, tokens))
        // No value yet: falls back to the current weather.
        assertEquals(com.sidequest.widgetmaker.R.drawable.icon_snow, com.sidequest.widgetmaker.widget.iconRes(missing, tokens))
    }

    @Test
    fun weatherIconsFollowDayAndNight() {
        assertEquals("sun", FeedParsers.weatherIcon(0, isDay = true))
        assertEquals("moon", FeedParsers.weatherIcon(0, isDay = false))
        assertEquals("rain", FeedParsers.weatherIcon(63, isDay = true))
        assertEquals("snow", FeedParsers.weatherIcon(73, isDay = true))
        assertEquals("storm", FeedParsers.weatherIcon(95, isDay = true))
    }

    @Test
    fun town() {
        val body = """{"results":[{"name":"Austin","latitude":30.26715,"longitude":-97.74306,"admin1":"Texas","country":"United States"}]}"""
        assertEquals(Place("Austin, Texas", 30.26715, -97.74306), FeedParsers.place(body))
        assertNull(FeedParsers.place("""{"generationtime_ms":0.5}"""))
    }

    @Test
    fun crypto() {
        val body = """{"bitcoin":{"usd":97412.33,"usd_24h_change":2.4417},"ethereum":{"usd":3410.5,"usd_24h_change":-1.06}}"""
        val v = FeedParsers.crypto(body, mapOf("BTC" to "bitcoin", "ETH" to "ethereum"), "usd")
        assertEquals("$97,412", v["crypto.BTC.price"])
        assertEquals("+2.4%", v["crypto.BTC.change"])
        assertEquals("$3,411", v["crypto.ETH.price"])
        assertEquals("-1.1%", v["crypto.ETH.change"])
        assertEquals("$0.1234", FeedParsers.money(0.12341, "usd"))
        assertEquals("€12.50", FeedParsers.money(12.5, "eur"))
    }

    @Test
    fun coinSearchMatchesTheExactSymbol() {
        val body = """{"coins":[{"id":"pepe-unchained","symbol":"PEPU"},{"id":"pepe","symbol":"PEPE"}]}"""
        assertEquals("pepe", FeedParsers.coinSearch(body, "pepe"))
        assertNull(FeedParsers.coinSearch(body, "NOPE"))
    }

    @Test
    fun traffic() {
        val body = """{"routes":[{"summary":{"lengthInMeters":19800,"travelTimeInSeconds":1460,"trafficDelayInSeconds":380}}]}"""
        val v = FeedParsers.traffic(body, to = "Work", miles = true)
        assertEquals("24 min", v["traffic.commute"])
        assertEquals("+6 min", v["traffic.delay"])
        assertEquals("12.3 mi", v["traffic.distance"])
        assertEquals("Work", v["traffic.to"])
        assertEquals("1 h 15 min", FeedParsers.duration(4500))
    }

    @Test
    fun tomtomAddress() {
        val body = """{"results":[{"address":{"freeformAddress":"500 Congress Ave, Austin, TX 78701"},"position":{"lat":30.2669,"lon":-97.7429}}]}"""
        assertEquals(Place("500 Congress Ave, Austin, TX 78701", 30.2669, -97.7429), FeedParsers.tomtomPlace(body))
    }

    @Test
    fun tomtomSuggestionsKeepOrderAndDropRepeatsAndGaps() {
        val body = """{"results":[
            {"address":{"freeformAddress":"500 Main St, Lynchburg, VA 24504"},"position":{"lat":37.41,"lon":-79.14}},
            {"address":{"freeformAddress":"500 Main St, Lynchburg, VA 24504"},"position":{"lat":37.41,"lon":-79.14}},
            {"address":{"freeformAddress":"No position"}},
            {"address":{"freeformAddress":"500 Main St, Bedford, VA 24523"},"position":{"lat":37.33,"lon":-79.52}}]}"""
        assertEquals(
            listOf(Place("500 Main St, Lynchburg, VA 24504", 37.41, -79.14), Place("500 Main St, Bedford, VA 24523", 37.33, -79.52)),
            FeedParsers.tomtomPlaces(body),
        )
        assertEquals(emptyList<Place>(), FeedParsers.tomtomPlaces("""{"summary":{}}"""))
    }

    @Test
    fun photonSuggestionsReadAsOneLineAddresses() {
        val body = """{"type":"FeatureCollection","features":[
            {"geometry":{"type":"Point","coordinates":[-79.1422,37.4138]},"properties":{"housenumber":"1301","street":"Main Street","city":"Lynchburg","state":"Virginia","postcode":"24504"}},
            {"geometry":{"type":"Point","coordinates":[-79.18,37.38]},"properties":{"name":"Regents Parkway","city":"Lynchburg","state":"Virginia"}},
            {"geometry":{"type":"Point","coordinates":[]},"properties":{"name":"No position"}}]}"""
        assertEquals(
            listOf(
                Place("1301 Main Street, Lynchburg, Virginia 24504", 37.4138, -79.1422),
                Place("Regents Parkway, Lynchburg, Virginia", 37.38, -79.18),
            ),
            FeedParsers.photonPlaces(body),
        )
    }

    @Test
    fun news() {
        val body = """<?xml version="1.0" encoding="UTF-8"?><rss version="2.0"><channel><title>Austin - Google News</title>
            <item><title>City council approves new park - KXAN</title><link>https://news.google.com/articles/abc</link><source url="https://kxan.com">KXAN</source></item>
            <item><title>Food truck festival returns &amp; grows - Austin Chronicle</title><source url="https://x">Austin Chronicle</source></item>
            </channel></rss>"""
        val v = FeedParsers.news(body)
        assertEquals("City council approves new park", v["news.1"])
        assertEquals("KXAN", v["news.1.source"])
        assertEquals("https://news.google.com/articles/abc", v["news.1.link"])
        assertEquals("Food truck festival returns & grows", v["news.2"])
        assertNull(v["news.3"])
    }

    @Test
    fun eventsFromLocalNews() {
        val body = """<?xml version="1.0" encoding="UTF-8"?><rss version="2.0"><channel>
            <item><title>City budget vote delayed again - KXAN</title>
              <pubDate>Wed, 11 Nov 2026 15:00:00 GMT</pubDate><source url="https://a">KXAN</source></item>
            <item><title>10 things to do in Austin this weekend - Austin Chronicle</title>
              <pubDate>Wed, 11 Nov 2026 14:00:00 GMT</pubDate><source url="https://x">Austin Chronicle</source></item>
            <item><title>Police arrest suspect after downtown festival crash - KVUE</title>
              <pubDate>Wed, 11 Nov 2026 13:00:00 GMT</pubDate><source url="https://b">KVUE</source></item>
            <item><title>Old festival recap - KXAN</title>
              <pubDate>Mon, 05 Oct 2026 10:00:00 GMT</pubDate><source url="https://y">KXAN</source></item>
            <item><title>Holiday market opens downtown Saturday - KVUE</title>
              <pubDate>Mon, 09 Nov 2026 10:00:00 GMT</pubDate><source url="https://z">KVUE</source></item>
            </channel></rss>"""
        val v = FeedParsers.eventArticles(body, today = LocalDate.of(2026, 11, 11))
        // Event-like headlines first; crime news and month-old articles are dropped.
        assertEquals("10 things to do in Austin this weekend", v["events.1"])
        assertEquals("This weekend", v["events.1.when"])
        assertEquals("Austin Chronicle", v["events.1.venue"])
        assertEquals("Holiday market opens downtown Saturday", v["events.2"])
        assertEquals("Sat", v["events.2.when"])
        assertEquals("City budget vote delayed again", v["events.3"])
        assertEquals("New today", v["events.3.when"])
        assertNull(v["events.4"])
    }

    @Test
    fun calendarEvents() {
        val now = LocalDateTime.of(2026, 11, 11, 14, 30) // Wednesday
        fun e(title: String, start: LocalDateTime, minutes: Long, allDay: Boolean = false, where: String = "") =
            FeedParsers.CalendarEvent(title, start, start.plusMinutes(minutes), allDay, where)
        val events = listOf(
            e("Over already", now.minusHours(2), 30),
            e("Holiday", LocalDateTime.of(2026, 11, 11, 0, 0), 24 * 60, allDay = true),
            e("Meeting", now.minusMinutes(10), 60, where = "Room 4"),
            e("Dentist", LocalDateTime.of(2026, 11, 11, 16, 0), 30),
            e("Standup", LocalDateTime.of(2026, 11, 12, 9, 15), 15),
            e("Soccer", LocalDateTime.of(2026, 11, 14, 10, 0), 90),
        )
        val v = FeedParsers.calendar(events, now)
        assertEquals("Holiday", v["calendar.1"])
        assertEquals("Today", v["calendar.1.when"])
        assertEquals("Meeting", v["calendar.2"])
        assertEquals("Now", v["calendar.2.when"])
        assertEquals("Room 4", v["calendar.2.where"])
        assertEquals("Today 4 PM", v["calendar.3.when"])
        assertEquals("Tomorrow 9:15 AM", v["calendar.4.when"])
        assertEquals("Sat 10 AM", v["calendar.5.when"])
        assertEquals("3 more today", v["calendar.today"])
    }

    @Test
    fun headlineDates() {
        val wed = LocalDate.of(2026, 11, 11)
        assertEquals("Nov 14", FeedParsers.headlineWhen("Lights festival returns Nov. 14", wed))
        assertEquals("Dec 3", FeedParsers.headlineWhen("Tree lighting set for December 3rd", wed))
        assertEquals("Tonight", FeedParsers.headlineWhen("Free jazz tonight at the park", wed))
        assertEquals("Today", FeedParsers.headlineWhen("Farmers market Wednesday downtown", wed))
        assertEquals(null, FeedParsers.headlineWhen("Council approves new park", wed))
        // "May" the verb isn't a date without a day number.
        assertEquals(null, FeedParsers.headlineWhen("Rain may cancel the parade", wed))
        assertEquals(-1, FeedParsers.eventScore("Man killed in crash"))
        assertTrue(FeedParsers.eventScore("Free family concert this weekend") >= 3)
    }

    @Test
    fun events() {
        val body = """{"_embedded":{"events":[
            {"name":"Austin FC vs. LA Galaxy","dates":{"start":{"localDate":"2026-11-14","localTime":"19:30:00"}},
             "_embedded":{"venues":[{"name":"Q2 Stadium"}]}},
            {"name":"Jazz Night","dates":{"start":{"localDate":"2026-11-11","localTime":"20:00:00"}},
             "_embedded":{"venues":[{"name":"Elephant Room"}]}}]}}"""
        val v = FeedParsers.events(body, today = LocalDate.of(2026, 11, 11))
        assertEquals("Austin FC vs. LA Galaxy", v["events.1"])
        assertEquals("Sat 7:30 PM", v["events.1.when"])
        assertEquals("Q2 Stadium", v["events.1.venue"])
        assertEquals("Today 8 PM", v["events.2.when"])
        assertEquals(emptyMap<String, String>(), FeedParsers.events("""{"page":{"totalElements":0}}""", LocalDate.now()))
    }

    @Test
    fun whenTextFarAway() {
        assertEquals("Dec 25 6 PM", FeedParsers.whenText(LocalDate.of(2026, 12, 25), LocalTime.of(18, 0), LocalDate.of(2026, 11, 11)))
    }

    @Test
    fun feedTokensFillAndTrend() {
        val tokens = Tokens(
            LocalDateTime.of(2026, 3, 4, 8, 15), battery = 50, charging = false, locale = Locale.US,
            feeds = mapOf("crypto.BTC.change" to "+2.4%", "crypto.ETH.change" to "-1.1%", "weather.temp" to "72°"),
        )
        assertEquals("72° · -- · {other.thing}", tokens.fill("{weather.temp} · {traffic.commute} · {other.thing}"))
        assertEquals(true, tokens.trend("{crypto.BTC.change}"))
        assertEquals(false, tokens.trend("{crypto.ETH.change}"))
        assertEquals(null, tokens.trend("{crypto.SOL.change}"))
    }

    @Test
    fun cryptoHistoryIsAWeekForACharts() {
        val body = """{"prices":[[1,0.80],[2,0.70],[3,0.75],[4,0.78],[5,0.82],[6,0.79],[7,0.81],[8,0.88]]}"""
        val out = FeedParsers.cryptoHistory(body, "XRP")
        // The last 7, oldest first, as parts of the highest (0.88).
        org.junit.Assert.assertEquals("7955,8523,8864,9318,8977,9205,10000", out["crypto.XRP.days"])
        org.junit.Assert.assertEquals("+10.0%", out["crypto.XRP.week"])
        org.junit.Assert.assertEquals(emptyMap<String, String>(), FeedParsers.cryptoHistory("""{"prices":[]}""", "XRP"))
    }

    @Test
    fun photonReverseGivesTheTown() {
        val body = """{"features":[{"properties":{"name":"Main St","city":"Lynchburg","state":"Virginia"}}]}"""
        org.junit.Assert.assertEquals("Lynchburg", FeedParsers.photonTown(body))
        org.junit.Assert.assertNull(FeedParsers.photonTown("""{"features":[]}"""))
    }

    @Test
    fun whatToWearFollowsTheDaysFeelsLike() {
        org.junit.Assert.assertEquals("coat", FeedParsers.garment(38.0, 50.0, true))
        org.junit.Assert.assertEquals("jacket", FeedParsers.garment(50.0, 60.0, true))
        org.junit.Assert.assertEquals("sweater", FeedParsers.garment(60.0, 70.0, true))
        org.junit.Assert.assertEquals("tee", FeedParsers.garment(70.0, 85.0, true))
        // A warm afternoon goes one lighter: a cold morning but 78° later is a jacket, not a coat.
        org.junit.Assert.assertEquals("jacket", FeedParsers.garment(40.0, 78.0, true))
        org.junit.Assert.assertEquals("coat", FeedParsers.garment(4.0, 10.0, false))
    }

    @Test
    fun nwsAlertsNameTheWorstAndAnyFloodWarning() {
        val body = """{"features":[{"properties":{"event":"Flood Watch","severity":"Moderate"}},
            {"properties":{"event":"Flash Flood Warning","severity":"Severe"}},{"properties":{"event":"Wind Advisory","severity":"Minor"}}]}"""
        val out = FeedParsers.nwsAlerts(body)
        org.junit.Assert.assertEquals("Flash Flood Warning", out["weather.alert"])
        org.junit.Assert.assertEquals("Flash Flood Warning", out["weather.flood"])
        org.junit.Assert.assertEquals("", out["weather.storm"])
        val many = FeedParsers.nwsAlerts("""{"features":[{"properties":{"event":"Tornado Warning","severity":"Extreme"}},
            {"properties":{"event":"Winter Storm Warning","severity":"Severe"}},{"properties":{"event":"Hurricane Watch","severity":"Severe"}}]}""")
        org.junit.Assert.assertEquals("Tornado Warning", many["weather.tornado"])
        org.junit.Assert.assertEquals("Winter Storm Warning", many["weather.winter"])
        org.junit.Assert.assertEquals("", many["weather.hurricane"])
        org.junit.Assert.assertEquals("Severe Thunderstorm Warning",
            FeedParsers.nwsAlerts("""{"features":[{"properties":{"event":"Severe Thunderstorm Warning","severity":"Severe"}}]}""")["weather.storm"])
        val watchOnly = FeedParsers.nwsAlerts("""{"features":[{"properties":{"event":"Flood Watch","severity":"Moderate"}}]}""")
        org.junit.Assert.assertEquals("", watchOnly["weather.flood"])
        org.junit.Assert.assertEquals("", FeedParsers.nwsAlerts("""{"features":[]}""")["weather.alert"])
    }
}
