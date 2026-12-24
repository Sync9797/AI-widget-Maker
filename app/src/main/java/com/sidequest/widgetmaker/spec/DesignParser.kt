package com.sidequest.widgetmaker.spec

import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Reads and checks the designs Claude writes, and keeps them within what a widget can draw. */
object DesignParser {
    val json = Json {
        classDiscriminator = "type"
        ignoreUnknownKeys = true
        coerceInputValues = true
        isLenient = true
        encodeDefaults = true
    }

    /** Widgets get slow and launchers refuse them past a few dozen views: what new designs are asked to keep to. */
    const val MAX_NODES = 100

    /**
     * What a design may hold at most. Higher than [MAX_NODES], since parts hidden by their show rules (a scrolling
     * agenda's days and events that aren't there) are never drawn: only what shows costs anything.
     */
    const val HARD_MAX_NODES = 300
    const val MAX_DEPTH = 7

    class InvalidDesign(message: String) : Exception(message)

    /**
     * Pulls the JSON object out of a model reply (which may wrap it in a code
     * fence or a sentence), parses it and clamps sizes to sane ranges.
     */
    fun parse(reply: String): WidgetDesign {
        val start = reply.indexOf('{')
        val end = reply.lastIndexOf('}')
        if (start < 0 || end <= start) throw InvalidDesign("The reply had no JSON object in it.")
        val design = try {
            json.decodeFromString(WidgetDesign.serializer(), reply.substring(start, end + 1))
        } catch (e: SerializationException) {
            throw InvalidDesign("The JSON didn't match the widget format: ${e.message}")
        } catch (e: IllegalArgumentException) {
            throw InvalidDesign("The JSON didn't match the widget format: ${e.message}")
        }
        val count = countNodes(design.root)
        if (count > HARD_MAX_NODES) throw InvalidDesign("The design has $count elements; the limit is $MAX_NODES.")
        val depth = depth(design.root)
        if (depth > MAX_DEPTH) throw InvalidDesign("The design nests $depth levels deep; the limit is $MAX_DEPTH.")
        return sanitize(design)
    }

    fun encode(design: WidgetDesign): String = json.encodeToString(WidgetDesign.serializer(), design)

    private fun countNodes(node: Node): Int = 1 + children(node).sumOf { countNodes(it) }

    private fun depth(node: Node): Int = 1 + (children(node).maxOfOrNull { depth(it) } ?: 0)

    private fun children(node: Node): List<Node> = when (node) {
        is ColumnNode -> node.children
        is RowNode -> node.children
        else -> emptyList()
    }

    private fun sanitize(design: WidgetDesign) = design.copy(
        // Only drawings the app has: an unknown name would draw nothing, so it's dropped (the root still draws).
        drawn = design.drawn?.takeIf { it in com.sidequest.widgetmaker.widget.DrawnArt.NAMES },
        name = design.name.take(40).ifBlank { "My widget" },
        fill = sanitize(design.fill),
        background = Colors.orDefault(design.background, "#E61E1E2E"),
        cornerRadius = design.cornerRadius.coerceIn(0, 40),
        padding = design.padding.coerceIn(0, 32),
        backdrop = design.backdrop?.takeIf { it == "map" },
        root = sanitize(design.root),
    )

    private fun sanitize(show: Show?): Show? = show?.let {
        Show(
            minWidth = it.minWidth.coerceIn(0, 1000),
            minHeight = it.minHeight.coerceIn(0, 1000),
            maxWidth = it.maxWidth.coerceIn(0, 1000),
            maxHeight = it.maxHeight.coerceIn(0, 1000),
            ifSet = it.ifSet?.take(60),
            ifEmpty = it.ifEmpty?.take(80),
            round = it.round,
            family = it.family?.filter { f -> ShapeFamily.entries.any { e -> e.name == f } }?.take(4)?.ifEmpty { null },
            size = it.size?.filter { f -> SizeClass.entries.any { e -> e.name == f } }?.take(6)?.ifEmpty { null },
            // One level of "or" only, a few rules at most.
            anyOf = it.anyOf?.take(4)?.mapNotNull { rule -> sanitize(rule.copy(anyOf = null)) }?.ifEmpty { null },
        )
    }

    private fun sanitize(fill: Fill?): Fill? = fill?.let {
        Fill(
            value = it.value.take(60),
            color = Colors.orDefault(it.color, "#FFFFFFFF"),
            levels = sanitize(it.levels),
            levelsUpTo = it.levelsUpTo?.coerceIn(0f, 100f),
        )
    }

    private fun sanitize(levels: List<Level>?): List<Level>? =
        levels?.filter { Colors.parseOrNull(it.color) != null }?.take(6)?.takeIf { it.isNotEmpty() }

    private fun sanitize(node: Node): Node = when (node) {
        is ColumnNode -> node.copy(
            show = sanitize(node.show),
            tap = node.tap?.take(80),
            children = node.children.map { sanitize(it) },
            background = node.background?.let { Colors.parseOrNull(it)?.let { _ -> it } },
            cornerRadius = node.cornerRadius.coerceIn(0, 40),
            padding = node.padding.coerceIn(0, 32),
            height = node.height.coerceIn(0, 400),
            indentStart = node.indentStart.coerceIn(0, 200),
            indentEnd = node.indentEnd.coerceIn(0, 200),
            // A page at least two seconds, so it can be read.
            cycle = if (node.cycle <= 0) 0 else node.cycle.coerceIn(2, 60),
        )
        is RowNode -> node.copy(
            show = sanitize(node.show),
            tap = node.tap?.take(80),
            children = node.children.map { sanitize(it) },
            background = node.background?.let { Colors.parseOrNull(it)?.let { _ -> it } },
            cornerRadius = node.cornerRadius.coerceIn(0, 40),
            padding = node.padding.coerceIn(0, 32),
            height = node.height.coerceIn(0, 400),
            indentStart = node.indentStart.coerceIn(0, 200),
            indentEnd = node.indentEnd.coerceIn(0, 200),
        )
        is TextNode -> node.copy(
            show = sanitize(node.show),
            levelOf = node.levelOf?.take(60),
            levels = sanitize(node.levels),
            tap = node.tap?.take(80),
            text = node.text.take(200),
            font = node.font?.takeIf { it == "display" || it == "system" },
            size = node.size.coerceIn(8, 72),
            color = Colors.orDefault(node.color, "#FFFFFFFF"),
            maxLines = node.maxLines.coerceIn(1, 20),
            trendOf = node.trendOf?.take(60),
            upColor = Colors.orDefault(node.upColor, "#FF4ADE80"),
            downColor = Colors.orDefault(node.downColor, "#FFF87171"),
        )
        is ClockNode -> node.copy(
            show = sanitize(node.show),
            tap = node.tap?.take(80),
            format = node.format.take(30).ifBlank { "h:mm" },
            size = node.size.coerceIn(10, 96),
            color = Colors.orDefault(node.color, "#FFFFFFFF"),
        )
        is IconNode -> node.copy(
            show = sanitize(node.show),
            levelOf = node.levelOf?.take(60),
            levels = sanitize(node.levels),
            tap = node.tap?.take(80),
            live = node.live?.take(60),
            size = node.size.coerceIn(10, 64),
            color = Colors.orDefault(node.color, "#FFFFFFFF"),
        )
        is ProgressNode -> node.copy(
            show = sanitize(node.show),
            levelOf = node.levelOf?.take(60),
            levels = sanitize(node.levels),
            tap = node.tap?.take(80),
            color = Colors.orDefault(node.color, "#FF7CF29C"),
            trackColor = Colors.orDefault(node.trackColor, "#33FFFFFF"),
            iconLive = node.iconLive?.take(60),
            text = node.text?.take(60),
            textSize = node.textSize.coerceIn(8, 32),
            textColor = Colors.orDefault(node.textColor, "#FFFFFFFF"),
            segments = if (node.segments <= 0) 0 else node.segments.coerceIn(2, 10),
            height = if (node.vertical) node.height.coerceIn(20, 240) else node.height.coerceIn(2, if (node.pill) 64 else 24),
        )
        is DividerNode -> node.copy(
            show = sanitize(node.show),
            tap = node.tap?.take(80),
            color = Colors.orDefault(node.color, "#26FFFFFF"),
            thickness = node.thickness.coerceIn(1, 4),
        )
        is TimerNode -> node.copy(
            show = sanitize(node.show),
            tap = node.tap?.take(80),
            of = node.of.take(20),
            size = node.size.coerceIn(8, 48),
            color = Colors.orDefault(node.color, "#B3FFFFFF"),
        )
        is ChartNode -> node.copy(
            show = sanitize(node.show),
            tap = node.tap?.take(80),
            series = node.series.take(60),
            low = node.low?.take(60),
            count = node.count.coerceIn(0, 60),
            height = node.height.coerceIn(20, 240),
            color = Colors.orDefault(node.color, "#FFD2542A"),
        )
        is RingNode -> node.copy(
            show = sanitize(node.show),
            tap = node.tap?.take(80),
            value = node.value.take(60),
            text = node.text.take(40),
            size = node.size.coerceIn(24, 200),
            thickness = node.thickness.coerceIn(2, 30),
            textSize = node.textSize.coerceIn(8, 60),
            sweep = node.sweep.coerceIn(90, 360),
            min = node.min?.take(60),
            max = node.max?.take(60),
            color = Colors.orDefault(node.color, "#FFD9A33B"),
            trackColor = Colors.orDefault(node.trackColor, "#33FFFFFF"),
            textColor = Colors.orDefault(node.textColor, "#FFFFFFFF"),
            levelOf = node.levelOf?.take(60),
            levels = sanitize(node.levels),
        )
        is SleepNode -> node.copy(show = sanitize(node.show), tap = node.tap?.take(80), height = node.height.coerceIn(4, 48))
        is AppIconNode -> node.copy(
            show = sanitize(node.show),
            tap = node.tap?.take(120),
            packageName = node.packageName.take(100),
            size = node.size.coerceIn(16, 160),
        )
        is MapNode -> node.copy(
            show = sanitize(node.show),
            tap = node.tap?.take(80),
            height = node.height.coerceIn(40, 400),
            cornerRadius = node.cornerRadius.coerceIn(0, 60),
        )
        is AnalogNode -> node.copy(
            show = sanitize(node.show),
            tap = node.tap?.take(80),
            size = node.size.coerceIn(40, 300),
            handColor = Colors.orDefault(node.handColor, "#FFFFFFFF"),
            accent = Colors.orDefault(node.accent, "#FF2FA7B8"),
            dialColor = Colors.orDefault(node.dialColor, "#59FFFFFF"),
        )
        is ScaleNode -> node.copy(
            show = sanitize(node.show),
            tap = node.tap?.take(80),
            value = node.value.take(60), min = node.min.take(60), max = node.max.take(60),
            length = if (node.length <= 0) 0 else node.length.coerceIn(30, 400),
            ticks = node.ticks.coerceIn(3, 60),
            color = Colors.orDefault(node.color, "#FF2FA7B8"),
            tickColor = Colors.orDefault(node.tickColor, "#66FFFFFF"),
        )
        is MonthNode -> node.copy(
            show = sanitize(node.show),
            tap = node.tap?.take(80),
            months = node.months.coerceIn(1, 2),
            size = node.size.coerceIn(8, 28),
            color = Colors.orDefault(node.color, "#FFFFFFFF"),
            accent = Colors.orDefault(node.accent, "#FF8AB4F8"),
            firstDay = if (node.firstDay.equals("monday", ignoreCase = true)) "monday" else "sunday",
        )
        is ArtNode -> node.copy(
            show = sanitize(node.show),
            tap = node.tap?.take(80),
            size = node.size.coerceIn(24, 200),
            cornerRadius = node.cornerRadius.coerceIn(0, 100),
        )
        is SpacerNode -> node.copy(
            show = sanitize(node.show),
            tap = node.tap?.take(80),size = node.size.coerceIn(0, 64))
    }
}

/** "#RGB", "#RRGGBB" or "#AARRGGBB" to an ARGB int. */
object Colors {
    fun parseOrNull(value: String): Int? {
        val hex = value.trim().removePrefix("#")
        val full = when (hex.length) {
            3 -> "FF" + hex.map { "$it$it" }.joinToString("")
            6 -> "FF$hex"
            8 -> hex
            else -> return null
        }
        return full.toLongOrNull(16)?.toInt()
    }

    fun orDefault(value: String, fallback: String): String = if (parseOrNull(value) != null) value else fallback

    fun argb(value: String?, fallback: Int = 0xFFFFFFFF.toInt()): Int = value?.let { parseOrNull(it) } ?: fallback
}
