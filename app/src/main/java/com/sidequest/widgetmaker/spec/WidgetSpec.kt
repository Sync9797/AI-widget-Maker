package com.sidequest.widgetmaker.spec

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A widget design: what Claude writes and what the widget renders.
 *
 * Android widgets can't run downloaded code, so a design is a small tree of
 * building blocks (rows, columns, text, a live clock, icons, progress bars)
 * that the app knows how to draw on the home screen and the lock screen.
 */
/**
 * An element's emphasis, beyond the panel's own colors: [strong] is the deep tone of the phone's main color
 * (a filled tile, chip or bar), [pop] its second color (for what's happening now). A tile with a tone has its
 * text in the color that reads on it.
 */
@Serializable
enum class Tone { strong, pop }

@Serializable
data class WidgetDesign(
    val name: String = "My widget",
    /** Background color of the whole widget, "#RRGGBB" or "#AARRGGBB". */
    val background: String = "#E61E1E2E",
    val cornerRadius: Int = 24,
    val padding: Int = 14,
    /** The panel's outline: rounded, pill, circle, squircle, arch, cookie, clover, flower, pebble, ticket, stadium or leaf. */
    val shape: WidgetShape = WidgetShape.rounded,
    /** The whole widget fills up to a value, like a battery (see [Fill]). */
    val fill: Fill? = null,
    /** A picture behind everything, filling the panel and cut to its shape: "map" (the traffic map). */
    val backdrop: String? = null,
    /**
     * Drawn whole as one picture (see [com.sidequest.widgetmaker.widget.DrawnArt]), like "heartRate", on card
     * shapes; [root] is still the layout everywhere else (pills, round shapes) and the fallback.
     */
    val drawn: String? = null,
    val root: Node,
)

/**
 * The panel fills from left to right up to [value] (0-100, like "{battery}"),
 * in the theme's accent: the wallpaper color on One UI, the phone's primary
 * color on Material 3, frosted white on Glass, [color] in Original. While the
 * value is at or below [levelsUpTo], [levels] color it instead (orange, then red,
 * for a low battery).
 */
@Serializable
data class Fill(
    val value: String,
    val color: String = "#FFFFFFFF",
    val levels: List<Level>? = null,
    val levelsUpTo: Float? = null,
)

/** A saved design plus what it was made from. */
@Serializable
data class SavedDesign(
    val id: String,
    val prompt: String,
    val design: WidgetDesign,
    val createdAt: Long,
    /** Made with Claude (described, changed or pasted), not a ready-made design saved as is. Null in older saves. */
    val custom: Boolean? = null,
) {
    /** Whether you made it: older saves count as yours unless they're named after a ready-made design. */
    val madeByYou: Boolean get() = custom ?: Starters.all.none { it.title == prompt }

    /**
     * A ready-made design saved as is follows the app's latest version of it, so a widget placed before an update
     * (a new layout, a scrolling list) gets it too. Only the shape picked for it is kept. Designs you made or
     * changed with Claude stay exactly as saved.
     */
    fun latest(): SavedDesign {
        if (madeByYou) return this
        val starter = Starters.all.firstOrNull { it.title == prompt } ?: return this
        return if (starter.design == design) this else copy(design = starter.design.copy(shape = design.shape))
    }
}

enum class HAlign { start, center, end }
enum class VAlign { top, center, bottom }
enum class Weight { light, normal, medium, bold }

/**
 * Icons the widget can draw (each is a drawable in the app). "weather" is
 * live: it shows sun, moon, cloud, rain, snow or storm for the current weather.
 */
enum class IconName { star, heart, bolt, moon, sun, battery, calendar, music, cloud, rain, snow, storm, car, news, ticket, coin, umbrella, pin, flame, egg, paw, steps, check, play, pause, next, previous, weather, phone, watch, headphones, band, bluetooth, sparkle, bell, smile, memory, storage, thermometer }

@Serializable
sealed interface Node {
    /** In a row or column: take up the leftover space. */
    val grow: Boolean
    /** Sizes this element appears at; null means every size. */
    val show: Show?
    /** What tapping it does: an app kind ("weather") or a link value ("{news.1.link}"). See [Taps]. */
    val tap: String?
}

/**
 * Makes an element appear only at some widget sizes (in dp, the widget's
 * whole size), so a bigger widget shows more. 0 means no limit.
 */
@Serializable
data class Show(
    val minWidth: Int = 0,
    val minHeight: Int = 0,
    val maxWidth: Int = 0,
    val maxHeight: Int = 0,
    /** Only when this value has data, like "{mq.egg.4}" (so a list shows only the items there are). */
    val ifSet: String? = null,
    /** Only when these values are all empty, like "{calendar.soon}{music.playing}" (for "otherwise" parts). */
    val ifEmpty: String? = null,
    /** Only on round shapes (circle, cookie, flower...) when true, only on the others when false; null on both. */
    val round: Boolean? = null,
    /** Only on these shape families ("card", "round", "arch", "pill"; see [ShapeFamily]); null on all of them. */
    val family: List<String>? = null,
    /** Only at these sizes ("tiny", "row", "square", "tall", "wide", "large"; see [SizeClass]); null at all of them. */
    val size: List<String>? = null,
    /** Only when at least one of these rules fits too (an "or": cards at any size, or any shape at 4×4). */
    val anyOf: List<Show>? = null,
) {
    fun fits(width: Int, height: Int, family: ShapeFamily = ShapeFamily.card): Boolean =
        width >= minWidth && height >= minHeight &&
            (maxWidth == 0 || width <= maxWidth) && (maxHeight == 0 || height <= maxHeight) &&
            (round == null || round == (family == ShapeFamily.round)) &&
            (this.family == null || family.name in this.family) &&
            (size == null || SizeClass.of(width, height).name in size) &&
            (anyOf == null || anyOf.any { it.fits(width, height, family) })

    fun has(tokens: Tokens?): Boolean {
        tokens ?: return true
        if (ifSet != null && !set(tokens.fill(ifSet))) return false
        if (ifEmpty != null && set(tokens.fill(ifEmpty).replace("--", ""))) return false
        return true
    }

    private fun set(filled: String): Boolean {
        val value = filled.trim()
        return value.isNotEmpty() && value != "--" && !value.contains('{')
    }
}

/** Whether [node] appears in a widget this size (and, with [tokens], whether its data is there). */
fun visible(node: Node, width: Int, height: Int, tokens: Tokens? = null, family: ShapeFamily = ShapeFamily.card) =
    node.show?.let { it.fits(width, height, family) && it.has(tokens) } ?: true

/**
 * How a shape holds its content. Cards (rounded, squircle, leaf, ticket) use their corners and spread out; round
 * shapes (circle, cookie, flower, puffy...) keep one thing in the middle and let the rest take turns; the arch is a
 * card with a dome, its title curving along it; pills keep to one line.
 */
enum class ShapeFamily { card, round, arch, pill }

/** A widget's size as the grid sees it, worked out from its size in dp (after scaling; see [of]). */
enum class SizeClass {
    /** 1×1. */
    tiny,
    /** One row: 2×1, 4×1. */
    row,
    /** 2×2 and the like. */
    square,
    /** 2×4: narrow and tall. */
    tall,
    /** 4×2: wide and short. */
    wide,
    /** 4×4 and bigger. */
    large,
    ;

    companion object {
        fun of(width: Int, height: Int): SizeClass = when {
            height <= Shapes.ONE_ROW_MAX - 1 -> if (width <= Shapes.ONE_ROW_MAX - 1) tiny else row
            width < 250 -> if (height >= 250) tall else square
            height < 190 -> wide
            else -> large
        }
    }
}

@Serializable
@SerialName("column")
data class ColumnNode(
    val children: List<Node> = emptyList(),
    val align: HAlign = HAlign.start,
    val verticalAlign: VAlign = VAlign.top,
    val background: String? = null,
    val cornerRadius: Int = 0,
    val padding: Int = 0,
    /** A set height (dp), or 0 to fit its contents: rows of a scrolling list stay exactly this tall. */
    val height: Int = 0,
    /** Room (dp) left clear at its start and end, outside its background: set to keep a line inside a curved shape. */
    val indentStart: Int = 0,
    val indentEnd: Int = 0,
    /**
     * Scrolls when its children don't fit, like a list widget (a long Coach brief). Give it "grow" so
     * it takes the room that's left; each child is one row of the list. One per widget at most.
     */
    val scroll: Boolean = false,
    /**
     * Seconds between pages, or 0 for none: each child is then a page of its own, shown one at a time and sliding
     * on to the next by itself (a small widget showing a few things in turn). Give each page the same height.
     */
    val cycle: Int = 0,
    /** Expressive's emphasis: "strong" (the deep tone of the phone's main color) or "pop" (its second color). */
    val tone: Tone? = null,
    /** Its background's outline instead of a rounded rectangle: "cookie", "flower", "sunny", "circle"... (a badge). */
    val shape: WidgetShape? = null,
    override val grow: Boolean = false,
    override val show: Show? = null,
    override val tap: String? = null,
) : Node

@Serializable
@SerialName("row")
data class RowNode(
    val children: List<Node> = emptyList(),
    val align: HAlign = HAlign.start,
    val verticalAlign: VAlign = VAlign.center,
    val background: String? = null,
    val cornerRadius: Int = 0,
    val padding: Int = 0,
    /** A set height (dp), or 0 to fit its contents: rows of a scrolling list stay exactly this tall. */
    val height: Int = 0,
    /** Room (dp) left clear at its start and end, outside its background: set to keep a line inside a curved shape. */
    val indentStart: Int = 0,
    val indentEnd: Int = 0,
    /** Its parts are as tall as the row, so tiles side by side end on one line (give the row "grow"). */
    val stretch: Boolean = false,
    /** Expressive's emphasis: "strong" (the deep tone of the phone's main color) or "pop" (its second color). */
    val tone: Tone? = null,
    /** Its background's outline instead of a rounded rectangle: "cookie", "flower", "sunny", "circle"... (a badge). */
    val shape: WidgetShape? = null,
    override val grow: Boolean = false,
    override val show: Show? = null,
    override val tap: String? = null,
) : Node

/** Text. May contain tokens like {date} or {battery}; see [Tokens]. */
@Serializable
@SerialName("text")
data class TextNode(
    val text: String,
    val size: Int = 14,
    val color: String = "#FFFFFFFF",
    val weight: Weight = Weight.normal,
    val align: HAlign = HAlign.start,
    val maxLines: Int = 2,
    /**
     * Colors the text by a value going up or down, like "{crypto.BTC.change}":
     * [upColor] when it starts with "+", [downColor] with "-", else [color].
     */
    val trendOf: String? = null,
    val upColor: String = "#FF4ADE80",
    val downColor: String = "#FFF87171",
    /** Colors it by a number's level, like "{health.charge}": see [Level]. Wins over [trendOf]. */
    val levelOf: String? = null,
    val levels: List<Level>? = null,
    /** Marked out, like today in a calendar: a small rounded block in the text's color, the text cut out of it. */
    val highlight: Boolean = false,
    /**
     * Set when fitting found the line too wide for its room: the home screen shrinks it to fit (from [size]
     * down), measuring it itself, so it's never cut short.
     */
    val autoFit: Boolean = false,
    /** A small pill behind the text, in the theme's container color: dates like "03", tags like "P.M.". */
    val chip: Boolean = false,
    /** Expressive's emphasis: "strong" (the deep tone of the phone's main color) or "pop" (its second color). */
    val tone: Tone? = null,
    /**
     * The typeface: "display" (the round, playful one big numbers use) or "system" (the phone's own). Left out,
     * one big line (24 sp and up) is display and the rest is system; see [Display].
     */
    val font: String? = null,
    override val grow: Boolean = false,
    override val show: Show? = null,
    override val tap: String? = null,
) : Node

/** Which text takes the playful display typeface (Fredoka), which a widget draws as a picture of the text. */
object Display {
    /** From this size up, a single line is a hero number or word and takes the display face. */
    const val MIN_SIZE = 24

    /** The display face runs a little wider than the phone's own. */
    const val WIDTH = 1.08f

    fun applies(node: TextNode): Boolean = when (node.font) {
        "display" -> !node.chip && !node.highlight
        "system" -> false
        else -> node.size >= MIN_SIZE && node.maxLines == 1 && !node.chip && !node.highlight && !node.autoFit
    }
}

/**
 * A month's calendar, like One UI's: the month's name, the days of the week, and its days in weeks, today
 * marked out and days with events from the phone's calendar in the accent color. [months] side by side (1 or 2,
 * this month first); [weekNumbers] down the left. Its weeks share out the height it gets ("grow" to fill).
 */
@Serializable
@SerialName("month")
data class MonthNode(
    val months: Int = 1,
    /** Shows the month's name above it ("NOV"). */
    val header: Boolean = true,
    val weekNumbers: Boolean = false,
    /** "sunday" or "monday". */
    val firstDay: String = "sunday",
    /** The days' text size; the name is a little bigger. */
    val size: Int = 12,
    val color: String = "#FFFFFFFF",
    /** Days with events in the accent color (needs Your calendar in Data sources). */
    val events: Boolean = true,
    val accent: String = "#FF8AB4F8",
    override val grow: Boolean = false,
    override val show: Show? = null,
    override val tap: String? = null,
) : Node

/**
 * A live clock or date that the system keeps up to date every minute.
 * [format] is an Android date pattern, like "h:mm", "HH:mm" or "EEE d MMM".
 */
@Serializable
@SerialName("clock")
data class ClockNode(
    val format: String = "h:mm",
    val size: Int = 40,
    val color: String = "#FFFFFFFF",
    val weight: Weight = Weight.light,
    /** In the theme's accent color rather than its text color (an hour picked out, a weekday). */
    val accent: Boolean = false,
    /** Expressive's emphasis: "strong" (the deep tone of the phone's main color) or "pop" (its second color). */
    val tone: Tone? = null,
    override val grow: Boolean = false,
    override val show: Show? = null,
    override val tap: String? = null,
) : Node

@Serializable
@SerialName("icon")
data class IconNode(
    val name: IconName = IconName.star,
    /** A value holding an icon name, like "{weather.h1.icon}": the icon follows it. */
    val live: String? = null,
    val size: Int = 20,
    val color: String = "#FFFFFFFF",
    /** Colors it by a number's level, like "{battery}": see [Level]. */
    val levelOf: String? = null,
    val levels: List<Level>? = null,
    /** Expressive's emphasis: "strong" (the deep tone of the phone's main color) or "pop" (its second color). */
    val tone: Tone? = null,
    override val grow: Boolean = false,
    override val show: Show? = null,
    override val tap: String? = null,
) : Node

/** A bar from 0 to 100. [value] is a number or "{battery}". */
@Serializable
@SerialName("progress")
data class ProgressNode(
    val value: String = "{battery}",
    val color: String = "#FF7CF29C",
    val trackColor: String = "#33FFFFFF",
    val height: Int = 6,
    /** Colors it by a number's level, like "{battery}": see [Level]. */
    val levelOf: String? = null,
    val levels: List<Level>? = null,
    /**
     * A pill like One UI's battery bars: with [icon] (or [iconLive], an icon name value like
     * "{devices.1.icon}") at its start and [text] (like "{battery}%") at its end, inside the bar. Give it
     * a height of about 32; it's fully rounded.
     */
    val icon: IconName? = null,
    val iconLive: String? = null,
    val text: String? = null,
    val textSize: Int = 15,
    val textColor: String = "#FFFFFFFF",
    /**
     * Blocks instead of a bar: this many (2 to 10) that fill up with the value, like a level meter.
     * [vertical] stacks them bottom to top, [height] tall; otherwise they run left to right.
     * [vertical] without segments is a capsule [height] tall that fills from the bottom,
     * with [text] (like "{battery}") in a small pill at its top.
     */
    val segments: Int = 0,
    val vertical: Boolean = false,
    /** Expressive's emphasis: "strong" (the deep tone of the phone's main color) or "pop" (its second color). */
    val tone: Tone? = null,
    override val grow: Boolean = false,
    override val show: Show? = null,
    override val tap: String? = null,
) : Node {
    /** Drawn as a labeled pill rather than a thin bar. */
    val pill get() = !capsule && (icon != null || iconLive != null || text != null)

    /** Drawn as an upright capsule that fills from the bottom. */
    val capsule get() = vertical && segments <= 0
}

/** A thin line between rows, [thickness] dp. */
@Serializable
@SerialName("divider")
data class DividerNode(
    val color: String = "#26FFFFFF",
    val thickness: Int = 1,
    override val grow: Boolean = false,
    override val show: Show? = null,
    override val tap: String? = null,
) : Node

/** The album art of what's playing (a music note when there's none), [size] dp square. */
@Serializable
@SerialName("art")
data class ArtNode(
    val size: Int = 56,
    val cornerRadius: Int = 12,
    override val grow: Boolean = false,
    override val show: Show? = null,
    override val tap: String? = null,
) : Node

/**
 * One step of a color scale: the color for values from [from] up (to the next
 * step). For example Charge: 0 red, 34 yellow, 67 green.
 */
@Serializable
data class Level(val from: Float, val color: String)

/** How full a [Fill] is (0-1), and its color: a level color (role Level) or its accent. */
fun fillLevel(fill: Fill, tokens: Tokens): Pair<Float, Pair<Role, String>> {
    val fraction = tokens.progress(fill.value)
    val upTo = fill.levelsUpTo
    val low = if (upTo == null || fraction * 100 <= upTo) levelColor(fill.value, fill.levels, tokens) else null
    return fraction to (low?.let { Role.Level to it } ?: (Role.Accent to fill.color))
}

/** The color for [value] on [levels]: the highest step it reaches, or null (no number, or no steps). */
fun levelColor(value: String?, levels: List<Level>?, tokens: Tokens): String? {
    if (value == null || levels.isNullOrEmpty()) return null
    val number = Regex("-?[0-9]+(\\.[0-9]+)?").find(tokens.fill(value).replace(",", ""))?.value?.toFloatOrNull() ?: return null
    return levels.sortedBy { it.from }.lastOrNull { number >= it.from }?.color ?: levels.minByOrNull { it.from }?.color
}

/**
 * Time counting live, kept up to date by the system without redrawing:
 * "music" is how far into the song you are (it stops while paused).
 */
@Serializable
@SerialName("timer")
data class TimerNode(
    val of: String = "music",
    val size: Int = 12,
    val color: String = "#B3FFFFFF",
    val weight: Weight = Weight.normal,
    override val grow: Boolean = false,
    override val show: Show? = null,
    override val tap: String? = null,
) : Node

/**
 * A line chart of a series of numbers, like today's heart rate
 * ("{health.heart.series}"), with a soft fill under the line.
 */
@Serializable
@SerialName("chart")
data class ChartNode(
    val series: String = "{health.heart.series}",
    val height: Int = 90,
    val color: String = "#FFD2542A",
    /** Fixed bottom and top of the scale (like 0 and 300 for stress); null fits the series. */
    val min: Int? = null,
    val max: Int? = null,
    /**
     * "line" (a line with a fading fill), "ticks" (fine bars, like a sound meter) or "range" (a band from [low] up
     * to [series], like a forecast's daily highs and lows, each value centered in its own equal slot).
     */
    val style: String = "line",
    /** For "range": the lower line's series, like "{weather.days.lows}". */
    val low: String? = null,
    /** Only the first this many values (0: all), to match the day columns shown above the chart. */
    val count: Int = 0,
    override val grow: Boolean = false,
    override val show: Show? = null,
    override val tap: String? = null,
) : Node {
    /** [values] cut to [count], when it's set. */
    fun counted(values: List<Int>) = if (count > 0) values.take(count) else values
}

/**
 * A ruler of tick marks, like a thermometer: [value] marked in [color] on a scale from [min] to [max] (numbers or
 * values like "{weather.low}"). [vertical] runs it bottom to top, [length] dp long (0: as long as the room there is).
 */
@Serializable
@SerialName("scale")
data class ScaleNode(
    val value: String,
    val min: String = "0",
    val max: String = "100",
    val vertical: Boolean = true,
    val length: Int = 110,
    val ticks: Int = 21,
    val color: String = "#FF2FA7B8",
    val tickColor: String = "#66FFFFFF",
    override val grow: Boolean = false,
    override val show: Show? = null,
    override val tap: String? = null,
) : Node {
    /** Where [value] sits from 0 (min) to 1 (max), or null without data. */
    fun fraction(tokens: Tokens): Float? {
        fun num(s: String) = Regex("-?[0-9]+(\\.[0-9]+)?").find(tokens.fill(s).replace(",", ""))?.value?.toFloatOrNull()
        val v = num(value) ?: return null
        val lo = num(min) ?: return null
        val hi = num(max) ?: return null
        if (hi <= lo) return 0.5f
        return ((v - lo) / (hi - lo)).coerceIn(0f, 1f)
    }
}

/**
 * A ring filled to [value] (0-100), like NOOP's Charge, Effort and Rest,
 * with [text] in the middle.
 */
@Serializable
@SerialName("ring")
data class RingNode(
    val value: String = "{health.charge}",
    val text: String = "{health.charge}",
    val size: Int = 72,
    val thickness: Int = 8,
    val textSize: Int = 22,
    val color: String = "#FFD9A33B",
    val trackColor: String = "#33FFFFFF",
    val textColor: String = "#FFFFFFFF",
    val levelOf: String? = null,
    val levels: List<Level>? = null,
    /**
     * How far round the ring goes, in degrees: 360 is a full ring; less is a gauge, open at the bottom (240 is a
     * speedometer-like arc).
     */
    val sweep: Int = 360,
    /** With both: [value] is placed between them (like a temperature between today's low and high) rather than 0-100. */
    val min: String? = null,
    val max: String? = null,
    /** Expressive's emphasis: "strong" (the deep tone of the phone's main color) or "pop" (its second color). */
    val tone: Tone? = null,
    override val grow: Boolean = false,
    override val show: Show? = null,
    override val tap: String? = null,
) : Node {
    /** How full the ring is, 0 to 1: [value] out of 100, or between [min] and [max] when they're given. */
    fun fraction(tokens: Tokens): Float {
        if (min == null || max == null) return tokens.progress(value)
        fun num(s: String) = Regex("-?[0-9]+(\\.[0-9]+)?").find(tokens.fill(s).replace(",", ""))?.value?.toFloatOrNull()
        val v = num(value) ?: return 0f
        val lo = num(min) ?: return 0f
        val hi = num(max) ?: return 0f
        if (hi <= lo) return 0.5f
        return ((v - lo) / (hi - lo)).coerceIn(0f, 1f)
    }

    /**
     * This ring shrunk to fit [room] (the height there is, in dp before scaling), with its line and
     * text in proportion, so a ring in a slim pill isn't cut off. Never grows it.
     */
    fun fitted(room: Int): RingNode {
        if (room >= size || room <= 0) return this
        val r = maxOf(room, 16).toFloat() / size
        return copy(size = maxOf(room, 16), thickness = maxOf(2, (thickness * r).toInt()), textSize = maxOf(8, (textSize * r).toInt()))
    }
}

/**
 * The Nearby traffic map (TomTom's map with live traffic, centered on home, needs a TomTom key): [height] dp
 * tall, or all the room there is with "grow". Its picture is cropped to fit, keeping the middle.
 */
@Serializable
@SerialName("map")
data class MapNode(
    val height: Int = 120,
    val cornerRadius: Int = 16,
    override val grow: Boolean = false,
    override val show: Show? = null,
    override val tap: String? = null,
) : Node

/**
 * An installed app's own icon (from the phone, by its [packageName]), [size] dp; a sparkle when it isn't
 * installed. Pair it with "tap":"app:<package>" for a shortcut that opens the app.
 */
@Serializable
@SerialName("appicon")
data class AppIconNode(
    val packageName: String,
    val size: Int = 48,
    /** One color, like text: the app's monochrome (themed) icon in the panel's text color, light by day, dark by night. */
    val mono: Boolean = false,
    override val grow: Boolean = false,
    override val show: Show? = null,
    override val tap: String? = null,
) : Node

/**
 * A live analog clock, [size] dp across: a dial of ticks in [dialColor], the hour hand in [handColor], the
 * minute hand in [accent]. The system turns the hands, so it keeps time without the widget redrawing.
 */
@Serializable
@SerialName("analog")
data class AnalogNode(
    val size: Int = 110,
    val handColor: String = "#FFFFFFFF",
    val accent: String = "#FF2FA7B8",
    val dialColor: String = "#59FFFFFF",
    override val grow: Boolean = false,
    override val show: Show? = null,
    override val tap: String? = null,
) : Node

/** Last night's sleep as a bar of stages (awake, light, deep, REM), [height] dp tall. */
@Serializable
@SerialName("sleep")
data class SleepNode(
    val height: Int = 14,
    override val grow: Boolean = false,
    override val show: Show? = null,
    override val tap: String? = null,
) : Node

/** Empty space: [size] dp, or all the leftover space when [grow] is set. */
@Serializable
@SerialName("spacer")
data class SpacerNode(
    val size: Int = 8,
    override val grow: Boolean = false,
    override val show: Show? = null,
    override val tap: String? = null,
) : Node
