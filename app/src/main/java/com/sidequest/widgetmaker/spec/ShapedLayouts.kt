package com.sidequest.widgetmaker.spec

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject

/**
 * The ready-made designs laid out for each shape family (see [ShapeFamily]). A design's own layout is its card
 * layout; here some get a round one (one thing in the middle, the rest sliding through one at a time inside the
 * shape) and a pill one (one line, sliding through). [apply] puts them side by side under the design's root, each
 * shown only on its family, so the widget picks the right one for the shape it's drawn in.
 */
internal object ShapedLayouts {
    private const val INK = "#FF0D2142"
    private const val SUB = "#B30D2142"
    private const val TILE = "#FFD6E3F7"
    private const val STRONG = "#FF2F5C9E"
    private const val POP = "#FFFF9E7A"

    /** Seconds each page shows before the next slides in. */
    private const val PAGE = 4

    // ---- Pieces ----

    /** A small label over a round layout, hidden on a round widget too small for it. */
    private fun label(text: String) =
        """{"type":"text","text":"$text","size":13,"color":"$SUB","weight":"medium","align":"center","maxLines":1,"show":{"minHeight":130}}"""

    private fun clockLabel(format: String) =
        """{"type":"clock","format":"$format","size":13,"color":"$SUB","weight":"medium","show":{"minHeight":130}}"""

    /** Pages that slide through one at a time. */
    private fun pages(vararg page: String) =
        """{"type":"column","cycle":$PAGE,"align":"center","verticalAlign":"center","children":[${page.joinToString(",")}]}"""

    /** A round layout: [top] over [middle], centered. */
    private fun round(top: String?, middle: String) =
        """{"type":"column","align":"center","verticalAlign":"center","children":[${listOfNotNull(top, middle).joinToString(""",{"type":"spacer","size":4,"show":{"minHeight":130}},""")}]}"""

    /** A pill layout: rows sliding through. */
    private fun pill(vararg row: String) =
        """{"type":"column","cycle":$PAGE,"verticalAlign":"center","children":[${row.joinToString(",")}]}"""

    private fun show(ifSet: String?) = if (ifSet == null) "" else ""","show":{"ifSet":"$ifSet"}"""

    /** A page with one big value and a line under it. */
    private fun big(value: String, under: String, size: Int = 30, ifSet: String? = null) = """
        {"type":"column","align":"center"${show(ifSet)},"children":[
         {"type":"text","text":"$value","size":$size,"color":"$INK","weight":"bold","align":"center","maxLines":1},
         {"type":"text","text":"$under","size":13,"color":"$SUB","align":"center","maxLines":1}]}"""

    /** A page led by a line of text that may take two lines, with a detail under it. */
    private fun item(title: String, under: String, ifSet: String? = null) = """
        {"type":"column","align":"center"${show(ifSet)},"children":[
         {"type":"text","text":"$title","size":17,"color":"$INK","weight":"bold","align":"center","maxLines":2},
         {"type":"text","text":"$under","size":13,"color":"$SUB","align":"center","maxLines":1}]}"""

    /** A page with an icon over a value. */
    private fun iconPage(icon: String, value: String, under: String? = null, ifSet: String? = null, live: String? = null) = """
        {"type":"column","align":"center"${show(ifSet)},"children":[
         {"type":"icon","name":"$icon"${if (live != null) ""","live":"$live"""" else ""},"size":34,"color":"$POP"},
         {"type":"text","text":"$value","size":26,"color":"$INK","weight":"bold","align":"center","maxLines":1}${if (under != null) """,
         {"type":"text","text":"$under","size":13,"color":"$SUB","align":"center","maxLines":1}""" else ""}]}"""

    /** A page with a ring. */
    private fun ringPage(value: String, text: String, under: String, ifSet: String? = null) = """
        {"type":"column","align":"center"${show(ifSet)},"children":[
         {"type":"ring","value":"$value","text":"$text","size":64,"thickness":8,"textSize":15,"color":"$POP","trackColor":"$TILE","textColor":"$INK"},
         {"type":"text","text":"$under","size":13,"color":"$SUB","align":"center","maxLines":1}]}"""

    /** A pill row: an icon, a value and a short detail. */
    private fun line(icon: String?, value: String, under: String = "", ifSet: String? = null, live: String? = null) = """
        {"type":"row","verticalAlign":"center"${show(ifSet)},"children":[
         ${if (icon != null) """{"type":"icon","name":"$icon"${if (live != null) ""","live":"$live"""" else ""},"size":20,"color":"$POP"},{"type":"spacer","size":8},""" else ""}
         {"type":"text","text":"$value","size":16,"color":"$INK","weight":"bold","maxLines":1,"grow":true},
         {"type":"text","text":" $under","size":13,"color":"$SUB","maxLines":1}]}"""

    private fun events(count: Int, page: (Int) -> String) = (1..count).map(page).toTypedArray()

    // ---- The layouts, by design title: round, then pill (null keeps the design's own) ----

    private val LAYOUTS: Map<String, Pair<String?, String?>> = mapOf(
        "Daily briefing" to (round(label("{greeting}"), pages(
            iconPage("weather", "{weather.temp}", "{weather.condition}"),
            item("{calendar.1}", "{calendar.1.in}", "{calendar.1}"),
            ringPage("{health.stepsPct}", "{health.stepsPct}%", "{health.stepsLeft.text}", "{health.steps}"),
            iconPage("car", "{traffic.commute}", "to {traffic.to}", "{traffic.commute}"),
        )) to pill(
            line("weather", "{weather.temp}", "{weather.condition}"),
            line("calendar", "{calendar.1}", "{calendar.1.in}", "{calendar.1}"),
            line("steps", "{health.steps}", "steps", "{health.steps}"),
            line("car", "{traffic.commute}", "{traffic.delay}", "{traffic.commute}"),
        )),
        "Briefing list" to (round(label("{greeting}"), pages(
            item("{calendar.1}", "{calendar.1.in}", "{calendar.1}"),
            iconPage("weather", "{weather.temp}", "{weather.outlook}"),
            iconPage("car", "{traffic.commute}", "{traffic.delay}", "{traffic.commute}"),
            big("{health.charge}", "Charge · {health.charge.label}", ifSet = "{health.charge}"),
            item("{health.stepsLeft.text}", "steps", "{health.stepsLeft.text}"),
        )) to pill(
            line("calendar", "{calendar.1}", "{calendar.1.in}", "{calendar.1}"),
            line("weather", "{weather.temp}", "{weather.outlook}"),
            line("car", "{traffic.commute}", "{traffic.delay}", "{traffic.commute}"),
            line("bolt", "Charge {health.charge}", "{health.charge.label}", "{health.charge}"),
        )),
        "Smart stack" to (round(null, """
            {"type":"column","align":"center","children":[
             ${item("{calendar.1}", "{calendar.soon.in}", "{calendar.soon}")},
             {"type":"column","align":"center","show":{"ifSet":"{music.playing}","ifEmpty":"{calendar.soon}"},"children":[
              {"type":"art","size":44,"cornerRadius":22,"show":{"minHeight":120}},
              {"type":"text","text":"{music.title}","size":13,"color":"$INK","weight":"bold","align":"center","maxLines":1},
              {"type":"spacer","size":4},
              {"type":"row","align":"center","verticalAlign":"center","show":{"minWidth":120},"children":[${StarterDesigns.musicButtons(small = true, tiny = true)}]},
              {"type":"row","align":"center","verticalAlign":"center","show":{"maxWidth":119},"children":[${StarterDesigns.musicButtons(small = true, tiny = true, noRestart = true)}]}]},
             {"type":"column","align":"center","show":{"ifEmpty":"{calendar.soon}{music.playing}"},"children":[
              ${iconPage("weather", "{weather.temp}", "{weather.outlook}")}]}]}""") to null),
        "Countdown" to (round(null, pages(
            *events(3) { n -> """
            {"type":"column","align":"center","show":{"ifSet":"{countdown.$n.days}"},"children":[
             {"type":"text","text":"{countdown.$n}","size":13,"color":"$SUB","weight":"medium","align":"center","maxLines":1,"show":{"minHeight":130}},
             {"type":"text","text":"{countdown.$n.days}","size":48,"color":"$INK","weight":"bold","align":"center","maxLines":1,"show":{"minHeight":130}},
             {"type":"text","text":"{countdown.$n.days}","size":28,"color":"$INK","weight":"bold","align":"center","maxLines":1,"show":{"maxHeight":129}},
             {"type":"text","text":"{countdown.$n.unit}","size":13,"color":"$SUB","align":"center","maxLines":1,"show":{"minHeight":100}}]}""" },
        )) to pill(*events(3) { n -> line(null, "{countdown.$n.days} {countdown.$n.unit}", "{countdown.$n}", "{countdown.$n.days}") })),
        "Upcoming events" to (round(clockLabel("EEE d MMM"), pages(
            *events(4) { n -> item("{calendar.$n}", "{calendar.$n.when}", "{calendar.$n}") },
            """{"type":"text","text":"No events","size":15,"color":"$INK","weight":"bold","align":"center","show":{"ifEmpty":"{calendar.1}"}}""",
        )) to pill(
            *events(4) { n -> line("calendar", "{calendar.$n}", "{calendar.$n.when}", "{calendar.$n}") },
            """{"type":"text","text":"No events today","size":15,"color":"$INK","weight":"bold","show":{"ifEmpty":"{calendar.1}"}}""",
        )),
        "Today's date" to (round(clockLabel("EEEE"), """
            {"type":"column","align":"center","children":[
             {"type":"clock","format":"d","size":46,"color":"$INK","weight":"bold"},
             {"type":"clock","format":"MMMM","size":13,"color":"$SUB","weight":"medium"}]}""") to null),
        "Month and agenda" to (round(clockLabel("EEEE"), pages(
            """{"type":"column","align":"center","children":[{"type":"clock","format":"d","size":46,"color":"$INK","weight":"bold"},{"type":"clock","format":"MMMM","size":13,"color":"$SUB","weight":"medium"}]}""",
            *events(3) { n -> item("{calendar.$n}", "{calendar.$n.when}", "{calendar.$n}") },
        )) to null),
        "Month" to (round(clockLabel("EEEE"), """
            {"type":"column","align":"center","children":[
             {"type":"clock","format":"d","size":46,"color":"$INK","weight":"bold"},
             {"type":"clock","format":"MMMM yyyy","size":13,"color":"$SUB","weight":"medium"}]}""") to null),
        "Big clock" to (round(null, """
            {"type":"column","align":"center","children":[
             {"type":"analog","size":96,"handColor":"$INK","accent":"$POP","dialColor":"$STRONG"},
             {"type":"clock","format":"EEE d","size":13,"color":"$SUB","weight":"medium","show":{"minHeight":150}}]}""") to null),
        "Clock and weather" to (round(clockLabel("EEE d"), pages(
            """{"type":"row","verticalAlign":"center","children":[
             {"type":"clock","format":"hh","size":32,"color":"$INK","weight":"bold"},
             {"type":"spacer","size":6},
             {"type":"clock","format":"mm","size":32,"color":"$INK","weight":"bold"}]}""",
            iconPage("weather", "{weather.temp}", "{weather.condition}"),
            big("{weather.h1.temp}", "{weather.h1.time}"),
        )) to pill(
            """{"type":"row","verticalAlign":"center","children":[{"type":"clock","format":"h:mm","size":22,"color":"$INK","weight":"bold"},{"type":"spacer","grow":true},{"type":"icon","name":"weather","size":20,"color":"$POP"},{"type":"text","text":" {weather.temp}","size":16,"color":"$INK","weight":"bold","maxLines":1}]}""",
            line("weather", "{weather.condition}", "H {weather.high} L {weather.low}"),
        )),
        "Weather gauge" to (round(null, """
            {"type":"column","align":"center","children":[
             {"type":"ring","value":"{weather.temp}","min":"{weather.low}","max":"{weather.high}","sweep":240,"text":"{weather.temp}","size":96,"thickness":13,"textSize":26,"color":"$POP","trackColor":"$TILE","textColor":"$INK"},
             {"type":"text","text":"{weather.low} – {weather.high}","size":13,"color":"$SUB","weight":"medium","align":"center","maxLines":1,"show":{"minHeight":150}}]}""") to null),
        "Missed notifications" to (round(null, """
            {"type":"column","align":"center","children":[
             {"type":"column","align":"center","show":{"ifEmpty":"{notify.count}"},"children":[
              {"type":"icon","name":"smile","size":52,"color":"$STRONG","tone":"strong"},
              {"type":"text","text":"{notify.phrase}","size":13,"color":"$SUB","weight":"medium","align":"center","maxLines":1,"show":{"minHeight":130}}]},
             {"type":"column","align":"center","show":{"ifSet":"{notify.count}"},"children":[
              {"type":"text","text":"{notify.count}","size":46,"color":"$INK","weight":"bold","align":"center","maxLines":1},
              {"type":"text","text":"{notify.1.who}","size":13,"color":"$SUB","weight":"medium","align":"center","maxLines":1,"show":{"minHeight":130}}]}]}""") to """
            {"type":"column","verticalAlign":"center","children":[
             {"type":"row","verticalAlign":"center","show":{"ifEmpty":"{notify.count}"},"children":[
              {"type":"icon","name":"smile","size":26,"color":"$STRONG","tone":"strong"},
              {"type":"spacer","size":10},
              {"type":"text","text":"{notify.phrase}","size":17,"color":"$INK","weight":"bold","grow":true,"maxLines":1}]},
             {"type":"row","verticalAlign":"center","show":{"ifSet":"{notify.count}"},"children":[
              {"type":"appicon","packageName":"{notify.1.package}","size":24},
              {"type":"spacer","size":10},
              {"type":"text","text":"{notify.1.line}","size":15,"color":"$INK","weight":"medium","grow":true,"maxLines":1},
              {"type":"spacer","size":8},
              {"type":"text","text":"{notify.count}","size":13,"color":"#FF3A1608","weight":"bold","chip":true,"tone":"pop"}]}]}"""),
        "Phone health" to (round(null, pages(
            ringPage("{phone.ramPct}", "{phone.ramPct}%", "Memory"),
            ringPage("{phone.storagePct}", "{phone.storagePct}%", "Storage"),
            iconPage("thermometer", "{battery.temp}", "{battery.tempState}"),
        )) to pill(
            line("memory", "{phone.ramPct}%", "memory"),
            line("storage", "{phone.storageFree}", ""),
            line("thermometer", "{battery.temp}", "{battery.tempState}"),
        )),
        "Weather forecast" to (round(label("{weather.place}"), pages(
            iconPage("weather", "{weather.temp}", "{weather.condition}"),
            *events(3) { n -> iconPage("sun", "{weather.d$n.high} / {weather.d$n.low}", "{weather.d$n.day}", live = "{weather.d$n.icon}") },
        )) to pill(
            line("weather", "{weather.temp}", "{weather.condition}"),
            *events(3) { n -> line("sun", "{weather.d$n.day}  {weather.d$n.high} / {weather.d$n.low}", "", live = "{weather.d$n.icon}") },
        )),
    )

    /**
     * Designs whose own layout stays at 4×4 on every shape, round ones too (a full list reads better there than one
     * item at a time); below that, round shapes get their round layout.
     */
    private val OWN_AT_LARGE = setOf("Upcoming events")

    private val json = Json { ignoreUnknownKeys = true }

    /** Whether [title] has layouts of its own for some shapes. */
    fun has(title: String) = title in LAYOUTS

    /**
     * [design] (a design's JSON) with its round and pill layouts beside its own, each kept to its shape family.
     */
    fun apply(title: String, design: String): String {
        val (roundLayout, pillLayout) = LAYOUTS[title] ?: return design
        val obj = json.parseToJsonElement(design).jsonObject
        val root = obj["root"]?.jsonObject ?: return design
        val own = buildList {
            add("card"); add("arch")
            if (roundLayout == null) add("round")
            if (pillLayout == null) add("pill")
        }
        val ownAtLarge = title in OWN_AT_LARGE
        fun strings(values: List<String>) = JsonArray(values.map(::JsonPrimitive))
        fun withShow(node: JsonObject, families: List<String>, grow: Boolean): JsonObject {
            val rule: Map<String, kotlinx.serialization.json.JsonElement> = when {
                // Its own layout: on its families at any size, or on any shape at 4×4.
                ownAtLarge && families == own -> mapOf("anyOf" to JsonArray(listOf(
                    JsonObject(mapOf("family" to strings(families))),
                    JsonObject(mapOf("size" to strings(listOf(SizeClass.large.name)))),
                )))
                // The round layout: below 4×4 only.
                ownAtLarge && families == listOf("round") -> mapOf(
                    "family" to strings(families),
                    "size" to strings(SizeClass.entries.filter { it != SizeClass.large }.map { it.name }),
                )
                else -> mapOf("family" to strings(families))
            }
            val show = (node["show"] as? JsonObject).orEmpty() + rule
            val shown = node + ("show" to JsonObject(show))
            return JsonObject(if (grow) shown + ("grow" to JsonPrimitive(true)) else shown)
        }
        val extra = buildList {
            roundLayout?.let { add(withShow(json.parseToJsonElement(it).jsonObject, listOf("round"), true)) }
            pillLayout?.let { add(withShow(json.parseToJsonElement(it).jsonObject, listOf("pill"), true)) }
        }
        // The new layouts go beside the root's own parts, each part kept to the families it's for: no level of
        // nesting is added (widgets can only nest so deep). A root that isn't a column gets one around it.
        val newRoot = if ((root["type"] as? JsonPrimitive)?.content == "column") {
            val kids = (root["children"] as? JsonArray).orEmpty().map { withShow(it.jsonObject, own, false) }
            JsonObject(root + ("children" to JsonArray(kids + extra)))
        } else {
            JsonObject(buildMap {
                put("type", JsonPrimitive("column"))
                root["tap"]?.let { put("tap", it) }
                put("children", JsonArray(listOf(withShow(JsonObject(root - "tap"), own, true)) + extra))
            })
        }
        return JsonObject(obj + ("root" to newRoot)).toString()
    }
}
