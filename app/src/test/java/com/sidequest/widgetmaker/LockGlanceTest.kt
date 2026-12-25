package com.sidequest.widgetmaker

import com.sidequest.widgetmaker.spec.LockGlance
import org.junit.Assert.assertEquals
import org.junit.Test

class LockGlanceTest {
    private val base = mapOf("weather.temp" to "58°", "weather.condition" to "Partly cloudy", "weather.rain" to "10%", "battery" to "64", "charging" to "",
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
        assertEquals(LockGlance("cloud", "58°", "Partly cloudy", "58°", "weather"), LockGlance.pick(base))
    }

    @Test
    fun beforeAnyDataItShowsTheDay() {
        assertEquals(LockGlance("calendar", "24", "Thursday", "Thu 24 Dec", "calendar"),
            LockGlance.pick(mapOf("weather.temp" to "--", "battery" to "--", "day" to "Thursday", "date" to "Thu 24 Dec", "dayOfMonth" to "24")))
    }
}
