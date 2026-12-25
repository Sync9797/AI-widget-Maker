package com.sidequest.widgetmaker

import com.sidequest.widgetmaker.spec.LockGlance
import org.junit.Assert.assertEquals
import org.junit.Test

class LockGlanceTest {
    private val base = mapOf("weather.temp" to "58°", "weather.condition" to "Partly cloudy", "weather.rain" to "5%", "battery" to "64", "charging" to "",
        "day" to "Thursday", "date" to "Thu 24 Dec", "dayOfMonth" to "24")

    @Test
    fun playingMusicComesFirst() {
        val g = LockGlance.pick(base + mapOf("music.playing" to "yes", "music.title" to "Midnight City", "music.artist" to "M83", "calendar.soon" to "yes", "calendar.1" to "Dentist"))
        assertEquals(LockGlance("pause", "", "Midnight City", "M83", "music:toggle"), g)
    }

    @Test
    fun anEventSoonThenRainThenBatteryThenWeather() {
        assertEquals(LockGlance("calendar", "45m", "Dentist", "in 45 min", "{calendar.1.link}"),
            LockGlance.pick(base + mapOf("calendar.soon" to "yes", "calendar.1" to "Dentist", "calendar.soon.in" to "in 45 min")))
        assertEquals(LockGlance("umbrella", "65%", "65% rain", "58° · Partly cloudy", "weather"), LockGlance.pick(base + ("weather.rain" to "65%")))
        assertEquals(LockGlance("bolt", "64%", "Charging", "64%", null), LockGlance.pick(base + ("charging" to "Charging")))
        assertEquals(LockGlance("battery", "15%", "Battery low", "15%", null), LockGlance.pick(base + ("battery" to "15")))
        assertEquals(LockGlance("cloud", "58°", "Feels like 58°", "Partly cloudy", "weather"), LockGlance.pick(base))
        // 10% or more is worth an umbrella (below a low battery); under 10%, the day's next most useful thing.
        assertEquals("umbrella", LockGlance.pick(base + ("weather.rain" to "10%")).icon)
        assertEquals("cloud", LockGlance.pick(base + ("weather.rain" to "9%")).icon)
        assertEquals(LockGlance("cloud", "52°", "Feels like 52°", "Partly cloudy · 58°", "weather"), LockGlance.pick(base + ("weather.feelsLike" to "52°")))
        val cold = mapOf("weather.wear" to "coat", "weather.feelsLow" to "34°")
        val windy = mapOf("weather.windy" to "1", "weather.gusts" to "35 mph")
        val bright = mapOf("weather.sunglasses" to "1", "weather.uv" to "8", "weather.feelsLike" to "75°")
        assertEquals(LockGlance("jacket", "34°", "Coat weather", "Feels as cold as 34°", "weather"), LockGlance.pick(base + cold + windy))
        assertEquals(LockGlance("tanktop", "94°", "Hot day", "Feels up to 94°", "weather"), LockGlance.pick(base + mapOf("weather.hot" to "1", "weather.feelsHigh" to "94°") + bright))
        assertEquals(LockGlance("onfire", "104°", "Scorching", "Feels up to 104°", "weather"),
            LockGlance.pick(base + mapOf("weather.hot" to "1", "weather.scorching" to "1", "weather.feelsHigh" to "104°")))
        assertEquals(LockGlance("frozen", "-3°", "Frozen", "Feels as cold as -3°", "weather"),
            LockGlance.pick(base + mapOf("weather.frozen" to "1", "weather.wear" to "coat", "weather.feelsLow" to "-3°")))
        assertEquals(LockGlance("flood", "Flood", "Flash Flood Warning", "Avoid flooded roads", "weather"),
            LockGlance.pick(base + mapOf("weather.flood" to "Flash Flood Warning", "weather.rain" to "90%")))
        assertEquals(LockGlance("lightning", "Storm", "Severe Thunderstorm Warning", "Get indoors", "weather"),
            LockGlance.pick(base + ("weather.storm" to "Severe Thunderstorm Warning")))
        // Warnings, the most dangerous first.
        val all = mapOf("weather.tornado" to "Tornado Warning", "weather.hurricane" to "Hurricane Warning", "weather.flood" to "Flood Warning",
            "weather.storm" to "Severe Thunderstorm Warning", "weather.winter" to "Blizzard Warning")
        assertEquals(LockGlance("exit", "Tornado", "Tornado Warning", "Take shelter now", "weather"), LockGlance.pick(base + all))
        assertEquals("Hurricane Warning", LockGlance.pick(base + all - "weather.tornado").title)
        assertEquals(LockGlance("blizzard", "Snow", "Blizzard Warning", "Avoid travel if you can", "weather"),
            LockGlance.pick(base + ("weather.winter" to "Blizzard Warning")))
        val cool = mapOf("weather.wear" to "jacket", "weather.feelsLow" to "50°")
        assertEquals("wind", LockGlance.pick(base + cool + windy).icon)
        assertEquals(LockGlance("jacket", "50°", "Jacket weather", "Feels as cool as 50°", "weather"), LockGlance.pick(base + cool + bright))
        assertEquals("sunglasses", LockGlance.pick(base + ("weather.wear" to "sweater") + bright).icon)
        assertEquals(LockGlance("wind", "35", "Windy today", "Gusts to 35 mph", "weather"), LockGlance.pick(base + windy + bright))
        assertEquals(LockGlance("sunglasses", "UV 8", "Sunglasses day", "UV 8 · feels like 75°", "weather"), LockGlance.pick(base + bright))
        // Rain worth an umbrella still comes first.
        assertEquals("umbrella", LockGlance.pick(base + cold + ("weather.rain" to "40%")).icon)
    }

    @Test
    fun beforeAnyDataItShowsTheDay() {
        assertEquals(LockGlance("calendar", "24", "Thursday", "Thu 24 Dec", "calendar"),
            LockGlance.pick(mapOf("weather.temp" to "--", "battery" to "--", "day" to "Thursday", "date" to "Thu 24 Dec", "dayOfMonth" to "24")))
    }
}
