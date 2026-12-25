package com.sidequest.widgetmaker.spec

/**
 * What the lock screen glance shows: the one thing that matters now, in order: the song playing, an event about to
 * start, rain on the way, a low or charging battery, else the weather (or the date before any weather has loaded).
 * [short] is the 1x1's value; [title] and [detail] are the 2x1's lines; [tap] is a tap as [Taps.resolve] reads it;
 * [ring], 0 to 1, is drawn as a gauge round the icon.
 */
data class LockGlance(val icon: String, val short: String, val title: String, val detail: String?, val tap: String?, val ring: Float? = null) {
    companion object {
        /** Rain at least this likely counts as worth a look. */
        const val RAIN = 30

        fun pick(values: Map<String, String>): LockGlance {
            fun v(key: String) = values[key]?.trim()?.takeIf { it.isNotEmpty() && it != "--" && it != "—" && '{' !in it }
            if (v("music.playing") != null) v("music.title")?.let { song ->
                return LockGlance("pause", "", song, v("music.artist") ?: v("music.app"), "music:toggle")
            }
            if (v("calendar.soon") != null) v("calendar.1")?.let { event ->
                val inText = v("calendar.soon.in") ?: "Soon"
                // "in 45 min" → "45m" for the 1x1.
                val short = Regex("(\\d+)\\s*min").find(inText)?.let { it.groupValues[1] + "m" } ?: inText.take(4)
                return LockGlance("calendar", short, event, inText, "{calendar.1.link}")
            }
            val rain = v("weather.rain")?.removeSuffix("%")?.trim()?.toIntOrNull()
            val weather = listOfNotNull(v("weather.temp"), v("weather.condition")).joinToString(" · ").ifEmpty { null }
            if (rain != null && rain >= RAIN) return LockGlance("umbrella", "$rain%", "$rain% rain", weather, TapKind.weather.name)
            val battery = v("battery")?.toIntOrNull()
            val charging = v("charging") != null
            if (battery != null && (charging || battery <= 20)) {
                return LockGlance(if (charging) "bolt" else "battery", "$battery%", if (charging) "Charging" else "Battery low", "$battery%", null)
            }
            v("weather.temp")?.let { temp ->
                return LockGlance(if ((v("weather.condition") ?: "").contains("cloud", ignoreCase = true)) "cloud" else "sun", temp, v("weather.condition") ?: temp,
                    v("weather.condition")?.let { temp }, TapKind.weather.name)
            }
            return LockGlance("calendar", v("dayOfMonth") ?: "", v("day") ?: "Today", v("date"), TapKind.calendar.name)
        }
    }
}
