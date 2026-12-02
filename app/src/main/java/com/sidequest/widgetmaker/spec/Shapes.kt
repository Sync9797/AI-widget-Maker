package com.sidequest.widgetmaker.spec

import kotlinx.serialization.Serializable
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/** The outline of a widget's panel. */
enum class WidgetShape(val label: String) {
    rounded("Rounded"),
    /** Fully round ends, like a capsule. Made for 1-row widgets. */
    pill("Pill"),
    /** A circle (in the middle of a square-ish widget). */
    circle("Circle"),
    /** Softer, iOS/One UI-style rounded square. */
    squircle("Squircle"),
    /** Round top, square-ish bottom, like Material 3 Expressive photo widgets. */
    arch("Arch"),
    /** Material 3 Expressive's scalloped circle. */
    cookie("Cookie"),
    /** Material 3 Expressive's four-leaf clover: one bold value or icon. */
    clover("Clover"),
    /** Five round petals, one pointing up: bolder than the cookie's scallops. */
    flower("Flower"),
    /** A smooth, slightly lopsided river stone that fills its cell. */
    pebble("Pebble"),
    /** A rounded card with a half-circle notch in each side, like a ticket stub. */
    ticket("Ticket"),
    /** A capsule along the cell's longer side: tall in a 1×2 or 1×3, made for a single column. */
    stadium("Stadium"),
    /** Every corner its own size, like One UI's weather card: a big curve top right, nearly square bottom right. */
    leaf("Leaf"),
    /** Leaf flipped top to bottom, like One UI's countdown card: the big curve bottom right. */
    leafReverse("Reverse leaf"),
    /** A capsule slanting up to the right, two round ends on a diagonal, like Pixel's Material You weather. */
    sideCircle("Side circle"),
    /** Material 3 Expressive's gem: a rounded square turned on its point, like a soft diamond. */
    gem("Gem"),
    /** Eight soft scallops, Material 3 Expressive's "soft burst". */
    softBurst("Soft burst"),
    /** A rounded square with gently wavy, puffed-out sides. */
    puffy("Puffy"),
    /** Twelve small rounded rays, like a sun or a seal. */
    sunny("Sunny"),
    ;

    /**
     * A hero shape (a circle, cookie, flower and the like): the shape is the widget, so the Expressive style draws it
     * in a bold tone, where cards (rounded, squircle, pill and the like) get a soft one.
     */
    val bold: Boolean get() = this in setOf(circle, cookie, clover, flower, pebble, gem, softBurst, puffy, sunny, sideCircle)
}

/** How all widgets look, set in Settings → Widget look. */
@Serializable
data class Look(
    /** Corner radius for rounded shapes, in dp; null keeps each design's own. */
    val cornerRadius: Int? = null,
    /** The bright edge around a panel, in dp (0 for none). */
    val edge: Float = 1f,
    /** Space between the widget's cell and its panel, in dp: bigger makes the panel smaller. */
    val inset: Int = 0,
    /**
     * For 1-row widgets: turn them into ovals no taller than this many dp,
     * centered in their cell (like One UI's "Adjust height for 2x1 & 4x1"). Null is off.
     */
    val pillMaxHeight: Int? = null,
    /**
     * One UI proportions: a 2×2 (or 4×4) cell is often much taller than it is
     * wide in portrait, so its panel keeps the shape of One UI's own 2×2
     * widgets (a touch taller than wide), centered, instead of stretching.
     */
    val squareCells: Boolean = true,
    /** Bigger widgets (like on a foldable's inner screen) can grow their text and icons too. */
    val autoScale: AutoScale = AutoScale.more,
    /**
     * Premium finish: a soft sheen across the top of each panel and an edge that catches the light
     * at the top and fades toward the bottom, like polished glass, instead of a flat even outline.
     */
    val premium: Boolean = true,
    /** How weather icons look: the classic flat ones, Meteocons, or Meteocons with the current weather animated (always, or now and then). */
    val weatherIcons: WeatherIcons = WeatherIcons.calm,
    /** Weather widgets take the weather's color (sky blue, golden hour, rain, snow, clouds); at night they keep their look. */
    val weatherMoods: Boolean = true,
    /** Whether the frosted glass (One UI, Ambient) is light or dark: like the phone's dark mode, by default. */
    val glassTone: GlassTone = GlassTone.phone,
    /** How clear Liquid glass is: soft (fine while swiping between pages) or clear (sharper, but it slides awkwardly). */
    val liquidClarity: LiquidClarity = LiquidClarity.soft,
)

/** Liquid glass's clarity (Settings → Widget style, with Liquid glass picked). */
enum class LiquidClarity(val label: String, val about: String) {
    soft("Soft", "Blurred about as much as One UI, so it looks right still and while you swipe between pages."),
    clear("Clear", "Sharper and more see-through when still. Widgets can't tell when pages move, so while you swipe its picture slides over the wallpaper."),
}

/** The frosted glass's tone (Settings → Widget look). */
enum class GlassTone(val label: String, val about: String) {
    phone("Match the phone", "Light glass in light mode, dark glass in dark mode, like Samsung's own widgets."),
    wallpaper("Match the wallpaper", "Light glass over a light wallpaper, dark over a dark one."),
    light("Always light", "Light glass with dark text."),
    dark("Always dark", "Dark glass with light text."),
    ;

    /** Light glass or dark; null when it goes by the wallpaper's brightness. */
    fun light(phoneDark: Boolean): Boolean? = when (this) {
        phone -> !phoneDark
        wallpaper -> null
        light -> true
        dark -> false
    }
}

/** The weather icons' style (Settings → Widget look). Meteocons are by Bas Milius, MIT licensed. */
enum class WeatherIcons(val label: String) {
    classic("Classic"),
    meteocons("Meteocons"),
    animated("Always animated"),
    /** Animated, but only now and then: it plays for a few seconds, then rests. */
    calm("Animated now and then"),
    ;

    /** Whether the current weather's icon moves at all. */
    val moves get() = this == animated || this == calm
}

/** How a widget grows when it's bigger than a standard 2×2 (an open foldable, a tablet, a 4×4). */
enum class AutoScale(val label: String, val about: String) {
    off("Off", "Text and icons stay the same size; bigger widgets show more."),
    scale("Scale with size", "Everything grows with the widget, like a bigger copy of the 2×2."),
    more("Scale and show more", "Grows a little and shows more, so big widgets aren't sparse."),
}

/** Where a widget's panel goes inside its cell, and how much room its content gets. */
/**
 * The inside of a widget's shape, in its content area's coordinates (dp, from the content's top left): for a band
 * from [y0] to [y1], the left and right x that the whole band spans inside the outline, or null if it doesn't fit.
 */
fun interface Outline {
    fun chord(y0: Float, y1: Float): Pair<Float, Float>?
}

data class Panel(val width: Int, val height: Int, val shape: WidgetShape, val radius: Int, val padH: Int, val padV: Int, val padTop: Int)

object Shapes {
    /** Widgets up to this tall count as one row (Samsung reports 2×1 cells up to about 125 dp tall). */
    const val ONE_ROW_MAX = 130

    /** The tallest a pill gets (unless set in Settings), and the shortest. */
    const val PILL_MAX = 72
    const val PILL_MIN = 40

    /** The shorter side of a standard 2×2 widget, in dp: bigger panels scale up from it. */
    const val BASE_SIDE = 165f

    /**
     * How much a panel's content grows: its shorter side against a standard
     * 2×2, up to 1.25× when it also shows more, up to 2× when it only scales.
     * One-row widgets and pills never scale.
     */
    fun scale(panel: Panel, look: Look): Float {
        if (panel.shape == WidgetShape.pill || panel.height <= ONE_ROW_MAX) return 1f
        val raw = minOf(panel.width, panel.height) / BASE_SIDE
        return when (look.autoScale) {
            AutoScale.off -> 1f
            AutoScale.scale -> raw.coerceIn(1f, 2f)
            AutoScale.more -> raw.coerceIn(1f, 1.25f)
        }
    }

    /**
     * Whether a widget drawn [width]×[height] dp is its landscape layout: the launcher hands over a size for each
     * way the screen can turn (portrait tall and narrow, landscape short and wide), all in [sizes]. A size much
     * wider for its height than the most upright of them is the landscape one. With one size, it's portrait.
     */
    fun isLandscape(width: Int, height: Int, sizes: List<Pair<Int, Int>>): Boolean {
        val upright = sizes.filter { it.first > 0 && it.second > 0 }.minOfOrNull { it.first.toFloat() / it.second } ?: return false
        return height > 0 && width.toFloat() / height > upright * 1.4f
    }

    /** Screens at least this wide on their shorter side (dp) are big screens: a tablet or a foldable's inner screen. */
    const val LARGE_SCREEN = 600

    /**
     * Whether a widget fills the height its cell gives it, as One UI's own do on a big screen
     * ([smallestScreenWidthDp] of [LARGE_SCREEN] or more, either way up) and in [landscape]. Only on a
     * phone-sized screen held upright do they sit [ONE_UI_MARGIN] inside it.
     */
    fun fillsHeight(landscape: Boolean, smallestScreenWidthDp: Int): Boolean = landscape || smallestScreenWidthDp >= LARGE_SCREEN

    /** Whether [root] holds a scrolling list (a column with "scroll") among the parts [shows] lets through. */
    fun hasScroll(root: Node, shows: (Node) -> Boolean = { true }): Boolean = shows(root) && when (root) {
        is ColumnNode -> root.scroll || root.children.any { hasScroll(it, shows) }
        is RowNode -> root.children.any { hasScroll(it, shows) }
        else -> false
    }

    /**
     * Whether this design's scrolling list, as shown, runs down to [panel]'s bottom edge. Its rows then follow the
     * shape's outline (see [Outline]), so it never pokes out of a curve, a point or a star.
     */
    @Suppress("UNUSED_PARAMETER")
    fun listFlows(root: Node, panel: Panel, shows: (Node) -> Boolean = { true }): Boolean = hasScroll(root, shows)

    /**
     * [root] for a panel whose list runs down to the bottom edge: only the list goes there. What sits beside it
     * in a row (a big date, a "+" button) keeps [pad] of room below it, as if the panel's padding were still there.
     */
    fun keepBesideList(root: Node, pad: Int, shows: (Node) -> Boolean = { true }): Node = when {
        pad <= 0 || !hasScroll(root, shows) -> root
        root is ColumnNode -> if (root.scroll) root else root.copy(children = root.children.map { keepBesideList(it, pad, shows) })
        root is RowNode -> root.copy(children = root.children.map { c ->
            when {
                !shows(c) || hasScroll(c, shows) -> keepBesideList(c, pad, shows)
                c is SpacerNode -> c
                c is ColumnNode -> c.copy(children = c.children + SpacerNode(size = pad))
                else -> ColumnNode(children = listOf(c, SpacerNode(size = pad)), grow = c.grow, show = c.show)
            }
        })
        else -> root
    }

    /** A pill's height for its width, like One UI's oval widgets. */
    const val PILL_RATIO = 0.32

    /**
     * The room One UI's own widgets leave above and below them, in dp, at two rows or more: the same whatever their
     * height. Measured beside Samsung's widgets on a Galaxy home screen: a 2×2 and a 3×2 both sit about 33 dp inside
     * the height a launcher gives a two-row widget, and a 2×3 spans exactly a 2×1 and a 2×2 stacked beside it.
     * Only on a phone-sized screen held upright: on a big screen (a tablet, a foldable's inner screen) and in
     * landscape, One UI's widgets fill the height they're given, so ours do too (see [fillsHeight]).
     */
    const val ONE_UI_MARGIN = 33

    // The arch isn't here: it fills its cell's height, since its round top takes room from the content.
    /** Shapes kept to One UI's height (the default rounded panel among them), so they line up with Samsung's widgets. */
    private val SQUARE_SHAPES = setOf(
        WidgetShape.rounded, WidgetShape.squircle, WidgetShape.ticket, WidgetShape.leaf, WidgetShape.leafReverse,
        // Puffy stretches with its box, so it takes the same box as the rounded panel beside it.
        WidgetShape.puffy,
    )

    /**
     * A [WidgetShape.leaf]'s corner radii as parts of its shorter side, clockwise from the top left
     * (top left, top right, bottom right, bottom left), measured off One UI's weather card (the small ones a touch rounder, so the home screen's
     * own corner rounding doesn't cut into them).
     */
    val LEAF_CORNERS = floatArrayOf(0.11f, 0.25f, 0.065f, 0.14f)

    /** [LEAF_CORNERS] flipped top to bottom: top left, top right, bottom right, bottom left. */
    val LEAF_REVERSE_CORNERS = floatArrayOf(LEAF_CORNERS[3], LEAF_CORNERS[2], LEAF_CORNERS[1], LEAF_CORNERS[0])

    /** Round shapes: as big as their box allows, never stretched, centered in their cell. */
    val ROUND_SHAPES = setOf(
        WidgetShape.circle, WidgetShape.cookie, WidgetShape.clover, WidgetShape.flower, WidgetShape.sideCircle,
        WidgetShape.gem, WidgetShape.softBurst, WidgetShape.sunny,
    )

    /** The boxier shapes: the only ones a wide 4×2 takes (see [isWide]). */
    val BOXY_SHAPES = setOf(WidgetShape.rounded, WidgetShape.squircle, WidgetShape.leaf, WidgetShape.leafReverse, WidgetShape.ticket)

    /** [shape]'s family: how it holds its content (see [ShapeFamily]). */
    fun family(shape: WidgetShape): ShapeFamily = when (shape) {
        WidgetShape.pill, WidgetShape.stadium -> ShapeFamily.pill
        WidgetShape.arch -> ShapeFamily.arch
        WidgetShape.puffy, WidgetShape.pebble -> ShapeFamily.round
        in ROUND_SHAPES -> ShapeFamily.round
        else -> ShapeFamily.card
    }

    /**
     * Whether a widget's cell of [width]×[height] dp is a wide 4×2: two rows or so (taller than one row, short of
     * three), and clearly wider than it is tall. One UI's 4×2 cells are about 360×260; its 3×2 and 4×3 aren't wide.
     */
    fun isWide(width: Int, height: Int): Boolean = height > ONE_ROW_MAX && height < 330 && width >= 300 && width >= height * 1.3f

    /** A [WidgetShape.sideCircle]'s round ends: their radius as a part of its side (their centers sit that far in from the corners). */
    const val SIDE_CIRCLE_END = 0.36f

    /** The notch radius of a [WidgetShape.ticket] [w]×[h] across (the same unit in, same unit out). */
    fun ticketNotch(w: Float, h: Float): Float = min(h * 0.12f, w * 0.07f)

    /**
     * The panel for a widget of [width]×[height] dp: its size after the inset
     * and the 1-row oval setting, its final shape and corner radius, and the
     * padding its content needs to stay inside the shape.
     */
    fun panel(width: Int, height: Int, design: WidgetDesign, look: Look, shapeOverride: WidgetShape? = null, fillHeight: Boolean = false): Panel {
        var w = max(24, width - 2 * look.inset)
        var h = max(24, height - 2 * look.inset)
        var shape = shapeOverride ?: design.shape
        val maxH = look.pillMaxHeight
        if (maxH != null && height <= ONE_ROW_MAX) shape = WidgetShape.pill
        // A wide 4×2 keeps to the boxier shapes: anything else draws as the rounded rectangle at this size.
        if (isWide(width, height) && shape !in BOXY_SHAPES) shape = WidgetShape.rounded
        // A widget of two rows or more is as tall as One UI's own beside it: the height it's given less One UI's
        // margin above and below, centered (never so short that it would pass for one row). Its width is its cell's.
        if (look.squareCells && !fillHeight && shape in SQUARE_SHAPES && height > ONE_ROW_MAX) {
            h = max(min(h, ONE_ROW_MAX + 1), h - 2 * ONE_UI_MARGIN)
        }
        // A pill is a slim oval, centered in its cell like One UI's: about a third as tall as it is wide,
        // or the height set in Settings → Widget look (which applies to every pill, whatever its cell).
        if (shape == WidgetShape.pill) h = min(h, maxH ?: (w * PILL_RATIO).roundToInt().coerceIn(PILL_MIN, PILL_MAX))
        // A circle or cookie is as big as the shorter side allows.
        // A round shape is as big as fits in the rounded panel's box (One UI's height, so it lines up with Samsung's
        // widgets), and never stretched: a circle stays a circle, a flower keeps its petals even.
        if (shape in ROUND_SHAPES) {
            if (look.squareCells && !fillHeight && height > ONE_ROW_MAX) h = max(min(h, ONE_ROW_MAX + 1), h - 2 * ONE_UI_MARGIN)
            w = min(w, h)
            h = w
        }
        val radius = when (shape) {
            WidgetShape.rounded -> look.cornerRadius ?: design.cornerRadius
            WidgetShape.squircle -> (look.cornerRadius ?: design.cornerRadius) * 3 / 2
            WidgetShape.pill -> min(w, h) / 2
            WidgetShape.arch -> w / 2
            WidgetShape.circle, WidgetShape.cookie, WidgetShape.clover, WidgetShape.flower, WidgetShape.sideCircle,
            WidgetShape.gem, WidgetShape.softBurst, WidgetShape.puffy, WidgetShape.sunny -> w / 2
            WidgetShape.pebble, WidgetShape.stadium -> min(w, h) / 2
            WidgetShape.ticket -> look.cornerRadius ?: design.cornerRadius
            WidgetShape.leaf, WidgetShape.leafReverse -> (min(w, h) * LEAF_CORNERS.max()).roundToInt()
        }.coerceIn(0, min(w, h) / 2)
        val p = design.padding
        return when (shape) {
            WidgetShape.rounded, WidgetShape.squircle -> Panel(w, h, shape, radius, p, p, p)
            // Keep content off the round ends (on a squarish widget a pill is nearly a circle).
            WidgetShape.pill -> if (w >= h * 1.6) {
                Panel(w, h, shape, radius, max(p, (h * 0.42).roundToInt()), min(p, max(4, h / 6)), min(p, max(4, h / 6)))
            } else {
                (min(w, h) * 0.13).roundToInt().let { Panel(w, h, shape, radius, max(p / 2, it), max(p / 2, it), max(p / 2, it)) }
            }
            // The round top needs more room above the content.
            WidgetShape.arch -> Panel(w, h, shape, radius, max(p, w / 10), p, max(p, (w * 0.22).roundToInt()))
            // Content sits in the square inside the circle.
            WidgetShape.circle -> (w * 0.13).roundToInt().let { Panel(w, h, shape, radius, max(p / 2, it), max(p / 2, it), max(p / 2, it)) }
            WidgetShape.cookie -> (w * 0.13).roundToInt().let { Panel(w, h, shape, radius, max(p / 2, it), max(p / 2, it), max(p / 2, it)) }
            // The clover's leaves dip deeper between them, so content keeps further in.
            WidgetShape.clover -> (w * 0.17).roundToInt().let { Panel(w, h, shape, radius, max(p / 2, it), max(p / 2, it), max(p / 2, it)) }
            WidgetShape.flower -> (w * 0.18).roundToInt().let { Panel(w, h, shape, radius, max(p / 2, it), max(p / 2, it), max(p / 2, it)) }
            // The slant's middle is widest: content keeps to the square that fits across it.
            WidgetShape.sideCircle -> (w * 0.22).roundToInt().let { Panel(w, h, shape, radius, max(p / 2, it), max(p / 2, it), max(p / 2, it)) }
            // A gem's points leave the least room: content keeps to the square inside it.
            WidgetShape.gem -> (w * 0.22).roundToInt().let { Panel(w, h, shape, radius, max(p / 2, it), max(p / 2, it), max(p / 2, it)) }
            WidgetShape.softBurst, WidgetShape.sunny -> (w * 0.16).roundToInt().let { Panel(w, h, shape, radius, max(p / 2, it), max(p / 2, it), max(p / 2, it)) }
            WidgetShape.puffy -> (w * 0.1).roundToInt().let { Panel(w, h, shape, radius, max(p / 2, it), max(p / 2, it), max(p / 2, it)) }
            WidgetShape.pebble -> Panel(w, h, shape, radius, max(p / 2, (w * 0.13).roundToInt()), max(p / 2, (h * 0.13).roundToInt()), max(p / 2, (h * 0.13).roundToInt()))
            WidgetShape.leaf, WidgetShape.leafReverse -> Panel(w, h, shape, radius, p, p, p)
            // Content clears the notches in the sides.
            WidgetShape.ticket -> Panel(w, h, shape, radius, max(p, ticketNotch(w.toFloat(), h.toFloat()).roundToInt() + 6), p, p)
            // A tall capsule keeps content off its round ends; a wide one is a pill.
            WidgetShape.stadium -> when {
                h >= w * 1.6 -> Panel(w, h, shape, radius, min(p, max(4, w / 6)), max(p, (w * 0.42).roundToInt()), max(p, (w * 0.42).roundToInt()))
                w >= h * 1.6 -> Panel(w, h, shape, radius, max(p, (h * 0.42).roundToInt()), min(p, max(4, h / 6)), min(p, max(4, h / 6)))
                else -> (min(w, h) * 0.13).roundToInt().let { Panel(w, h, shape, radius, max(p / 2, it), max(p / 2, it), max(p / 2, it)) }
            }
        }
    }
}
