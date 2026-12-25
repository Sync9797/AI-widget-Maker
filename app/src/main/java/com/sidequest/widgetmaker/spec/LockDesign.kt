package com.sidequest.widgetmaker.spec

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject

/**
 * A lock screen widget's design: an icon, a short value for the 1x1, a bold title and a soft detail line for the 2x1,
 * and an optional ring (a 0-100 value drawn as a gauge round the icon). The text holds {tokens}, filled from the same
 * values as the home screen widgets. Small on purpose: One UI's lock row is 1 or 2 cells, in one tint.
 */
@Serializable
data class LockDesign(
    val id: String,
    val name: String,
    val icon: String = "sparkle",
    val short: String = "",
    val title: String = "",
    val detail: String = "",
    val ring: String = "",
    val tap: String = "",
    /** What it was made from, for a design Claude made. */
    val prompt: String = "",
    val custom: Boolean = false,
) {
    /** What it shows now. */
    fun show(values: Map<String, String>): LockGlance {
        if (id == GLANCE) return LockGlance.pick(values)
        val all = withExtras(values)
        // A missing value shows as "--" in the main lines; a detail line missing any of its values is left out.
        val title = fill(title, all) ?: dashes(title, all)
        val short = fill(short.ifBlank { title }, all) ?: dashes(short.ifBlank { title }, all)
        val ringValue = fill(ring, all)?.let { Regex("-?\\d+(\\.\\d+)?").find(it)?.value?.toFloatOrNull() }
        return LockGlance(
            icon = iconFor(all),
            short = short,
            title = title,
            // A quote on the lock screen goes without its author, so more of its words fit.
            detail = if ("{quote}" in this.title) null else fill(detail, all)?.ifBlank { null },
            tap = tap.ifBlank { null },
            ring = ringValue?.let { (it / 100f).coerceIn(0f, 1f) },
        )
    }

    private fun iconFor(values: Map<String, String>) =
        if (icon == "weather") weatherIcon(values["weather.condition"].orEmpty(), values["weather.rain"]) else icon

    companion object {
        const val GLANCE = "glance"

        /** The coins a design's values name ({crypto.XRP.price} → XRP), to fetch. */
        fun coins(design: LockDesign): Set<String> =
            Regex("\\{crypto\\.([A-Za-z0-9]+)\\.").findAll(listOf(design.short, design.title, design.detail, design.ring).joinToString(" "))
                .map { it.groupValues[1].uppercase() }.toSet()

        /** The icons a design can use; "weather" follows the weather. */
        val ICONS = listOf(
            "weather", "sun", "cloud", "rain", "umbrella", "snow", "storm", "heart", "flame", "bolt", "moon", "bell", "coin",
            "calendar", "music", "pause", "battery", "steps", "star", "sparkle", "smile", "phone", "car", "pin", "news", "ticket",
            "thermometer", "watch", "check", "quote", "jacket", "wind", "sunglasses", "tanktop", "onfire", "frozen", "flood", "lightning", "exit", "blizzard",
        )

        val PRESETS = listOf(
            LockDesign(GLANCE, "Glance", icon = "sparkle"),
            LockDesign("weather", "Weather", "weather", "{weather.temp}", "{weather.temp}  {weather.high}/{weather.low}", "{weather.condition}", tap = "weather"),
            LockDesign("xrp", "XRP price", "coin", "{crypto.XRP.price}", "XRP {crypto.XRP.price}", "{crypto.XRP.arrow} {crypto.XRP.change} today", tap = "crypto"),
            LockDesign("heart", "Heart rate", "heart", "{health.heart.last}", "{health.heart.last} bpm", "Heart rate", tap = "health"),
            LockDesign("stress", "Stress", "flame", "{noop.stress}", "Stress {noop.stress}", "{noop.stress.label}", ring = "{noop.stress.pct}", tap = "health"),
            LockDesign("charge", "Charge", "bolt", "{health.charge}", "Charge {health.charge}%", "{health.charge.label}", ring = "{health.charge}", tap = "health"),
            LockDesign("effort", "Effort", "steps", "{health.effort}", "Effort {health.effort}", "Today", ring = "{health.effort.pct}", tap = "health"),
            LockDesign("rest", "Rest", "moon", "{health.rest}", "Rest {health.rest}%", "{health.sleep} asleep", ring = "{health.rest}", tap = "health"),
            LockDesign("quote", "Reformed quote", "quote", "", "{quote}", ""),
            LockDesign("missed", "Missed notifications", "bell", "{notify.count} || 0", "{notify.new} || {notify.empty}", "{notify.1.line}", tap = "{notify.1.open}"),
        )

        /** Values a lock design can use beyond the usual ones: crypto.SYM.arrow is ▲ or ▼ by the day's change. */
        fun withExtras(values: Map<String, String>): Map<String, String> {
            val extra = values.keys.filter { it.startsWith("crypto.") && it.endsWith(".change") }.mapNotNull { key ->
                val change = values[key]?.trim().orEmpty()
                val arrow = when {
                    change.startsWith("-") || change.startsWith("−") -> "▼"
                    change.firstOrNull()?.isDigit() == true || change.startsWith("+") -> "▲"
                    else -> return@mapNotNull null
                }
                key.removeSuffix(".change") + ".arrow" to arrow
            }
            return values + extra
        }

        /**
         * [template] with its tokens filled, or null if any is missing. "a || b" falls back to b when a value in a is
         * missing.
         */
        fun fill(template: String, values: Map<String, String>): String? =
            template.split("||").firstNotNullOfOrNull { fillOne(it, values) }

        private fun fillOne(template: String, values: Map<String, String>): String? {
            var missing = false
            val out = Regex("\\{([A-Za-z0-9_.]+)\\}").replace(template) { m ->
                val v = values[m.groupValues[1]]?.trim()
                if (v.isNullOrEmpty() || v == "--" || v == "—") { missing = true; "" } else v
            }
            return if (missing) null else out.trim()
        }

        private fun dashes(template: String, values: Map<String, String>) =
            Regex("\\{([A-Za-z0-9_.]+)\\}").replace(template.substringBefore("||")) { m -> values[m.groupValues[1]]?.trim()?.takeIf { it.isNotEmpty() } ?: "--" }.trim()

        fun weatherIcon(condition: String, rain: String?): String {
            val c = condition.lowercase()
            return when {
                "thunder" in c || "storm" in c -> "storm"
                "snow" in c || "sleet" in c -> "snow"
                "rain" in c || "drizzle" in c || "shower" in c -> "rain"
                (rain?.removeSuffix("%")?.trim()?.toIntOrNull() ?: 0) >= LockGlance.RAIN -> "umbrella"
                "cloud" in c || "overcast" in c || "fog" in c -> "cloud"
                else -> "sun"
            }
        }

        class Invalid(message: String) : Exception(message)

        /** A design from Claude's reply (its JSON object, with or without other text around it). */
        fun parse(reply: String, id: String, prompt: String): LockDesign {
            val start = reply.indexOf('{')
            val end = reply.lastIndexOf('}')
            if (start < 0 || end <= start) throw Invalid("There's no design (a JSON object) in that reply.")
            val obj: JsonObject = try {
                DesignParser.json.parseToJsonElement(reply.substring(start, end + 1)).jsonObject
            } catch (e: Exception) {
                throw Invalid("The design isn't valid JSON.")
            }
            fun s(key: String) = (obj[key] as? kotlinx.serialization.json.JsonPrimitive)?.takeIf { it.isString }?.content?.trim().orEmpty()
            val name = s("name").take(40).ifBlank { throw Invalid("The design has no name.") }
            val title = s("title").take(80).ifBlank { throw Invalid("The design has no title.") }
            val icon = s("icon").lowercase().ifBlank { "sparkle" }
            if (icon !in ICONS) throw Invalid("\"$icon\" isn't one of the icons (${ICONS.joinToString(", ")}).")
            val tap = s("tap")
            if (tap.isNotEmpty() && !tap.startsWith("{") && tap !in TapKind.entries.map { it.name } && !tap.startsWith("app:") && !tap.startsWith("music:"))
                throw Invalid("\"$tap\" isn't a tap the widget understands.")
            return LockDesign(id, name, icon, s("short").take(12).ifBlank { title.take(12) }, title, s("detail").take(80), s("ring").take(60), tap, prompt.take(500), custom = true)
        }
    }
}
