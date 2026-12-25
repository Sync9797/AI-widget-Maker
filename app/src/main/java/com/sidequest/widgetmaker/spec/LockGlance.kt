package com.sidequest.widgetmaker.spec

/**
 * What the lock screen glance shows: the one thing that matters now, in order: the song playing, an event about to
 * start, rain on the way, a low or charging battery, else the weather (or the date before any weather has loaded).
 * [short] is the 1x1's value; [title] and [detail] are the 2x1's lines; [tap] is a tap as [Taps.resolve] reads it;
 * [ring], 0 to 1, is drawn as a gauge round the icon.
 */
data class LockGlance(val icon: String, val short: String, val title: String, val detail: String?, val tap: String?, val ring: Float? = null) {
    companion object {
        /** Rain at least this likely beats a low battery. */
        const val RAIN = 30

        /** Rain less likely than this isn't worth an umbrella: the glance shows the day's next most useful thing. */
        const val SOME_RAIN = 10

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
            // A warning beats everything weather, the most dangerous first.
            v("weather.tornado")?.let { warning ->
                return LockGlance("exit", "Tornado", warning, "Take shelter now", TapKind.weather.name)
            }
            v("weather.hurricane")?.let { warning ->
                return LockGlance("exit", "Hurricane", warning, "Follow local orders", TapKind.weather.name)
            }
            v("weather.flood")?.let { warning ->
                return LockGlance("flood", "Flood", warning, "Avoid flooded roads", TapKind.weather.name)
            }
            v("weather.storm")?.let { warning ->
                return LockGlance("lightning", "Storm", warning, "Get indoors", TapKind.weather.name)
            }
            v("weather.winter")?.let { warning ->
                return LockGlance("blizzard", "Snow", warning, "Avoid travel if you can", TapKind.weather.name)
            }
            val rain = v("weather.rain")?.removeSuffix("%")?.trim()?.toIntOrNull()
            val weather = listOfNotNull(v("weather.temp"), v("weather.condition")).joinToString(" · ").ifEmpty { null }
            if (rain != null && rain >= RAIN) return LockGlance("umbrella", "$rain%", "$rain% rain", weather, TapKind.weather.name)
            val battery = v("battery")?.toIntOrNull()
            val charging = v("charging") != null
            if (battery != null && (charging || battery <= 20)) {
                return LockGlance(if (charging) "bolt" else "battery", "$battery%", if (charging) "Charging" else "Battery low", "$battery%", null)
            }
            if (rain != null && rain >= SOME_RAIN) return LockGlance("umbrella", "$rain%", "$rain% rain", weather, TapKind.weather.name)
            weatherOfTheDay(::v)?.let { return it }
            return LockGlance("calendar", v("dayOfMonth") ?: "", v("day") ?: "Today", v("date"), TapKind.calendar.name)
        }

        /**
         * A dry day's most useful weather, for the day's hours (see FeedParsers.dayAhead): dress light (it will
         * feel 90° or more), a coat, hold onto your hat (strong gusts), a jacket, sunglasses (high UV, no rain),
         * else how warm it feels now. Null before any weather has loaded.
         */
        private fun weatherOfTheDay(v: (String) -> String?): LockGlance? {
            val temp = v("weather.temp") ?: return null
            val feels = v("weather.feelsLike") ?: temp
            val condition = v("weather.condition")
            val tap = TapKind.weather.name
            val wear = v("weather.wear")
            val low = v("weather.feelsLow")
            if (v("weather.scorching") != null) v("weather.feelsHigh")?.let { high ->
                return LockGlance("onfire", high, "Scorching", "Feels up to $high", tap)
            }
            if (v("weather.hot") != null) v("weather.feelsHigh")?.let { high ->
                return LockGlance("tanktop", high, "Hot day", "Feels up to $high", tap)
            }
            if (v("weather.frozen") != null && low != null) return LockGlance("frozen", low, "Frozen", "Feels as cold as $low", tap)
            if (wear == "coat" && low != null) return LockGlance("jacket", low, "Coat weather", "Feels as cold as $low", tap)
            if (v("weather.windy") != null) v("weather.gusts")?.let { gusts ->
                return LockGlance("wind", gusts.substringBefore(' '), "Windy today", "Gusts to $gusts", tap)
            }
            if (wear == "jacket" && low != null) return LockGlance("jacket", low, "Jacket weather", "Feels as cool as $low", tap)
            if (v("weather.sunglasses") != null) v("weather.uv")?.let { uv ->
                return LockGlance("sunglasses", "UV $uv", "Sunglasses day", "UV $uv · feels like $feels", tap)
            }
            val sky = when {
                condition == null -> "thermometer"
                condition.contains("snow", true) -> "snow"
                condition.contains("storm", true) || condition.contains("thunder", true) -> "storm"
                condition.contains("cloud", true) || condition.contains("overcast", true) || condition.contains("fog", true) -> "cloud"
                v("weather.isDay") == "0" -> "moon"
                else -> "sun"
            }
            return LockGlance(sky, feels, "Feels like $feels", listOfNotNull(condition, temp.takeIf { it != feels }).joinToString(" · ").ifEmpty { null }, tap)
        }
    }
}
