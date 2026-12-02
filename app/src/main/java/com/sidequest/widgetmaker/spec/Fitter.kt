package com.sidequest.widgetmaker.spec

import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min

/**
 * Makes a design fit inside its panel before it's drawn, so nothing runs off the edge or out of the shape:
 *
 * - When the content is taller than the room inside the panel, everything shrinks together (down to
 *   [MIN_SHRINK] of its size), rather than the bottom being cut off.
 * - Text too wide for its line gets smaller (down to [MIN_TEXT] of its size); in a row too wide for its room,
 *   the widest texts shrink first, then take the room that's left and end in "…", rather than pushing the
 *   rest off the side.
 *
 * Sizes are estimated (a widget can't measure its text before the launcher lays it out), from each
 * character's typical width, erring on the wide side. Pure, so the widget and the preview fit the same way.
 */
object Fitter {
    /** The smallest a design shrinks to, as a part of its size. */
    const val MIN_SHRINK = 0.62f

    /** The smallest a single text gets to fit its line, as a part of its size, before it's cut short with "…". */
    const val MIN_TEXT = 0.5f

    /** The smallest a text sharing a row's room gets (a title beside a time) before it ends in "…". */
    const val MIN_SHARED = 0.85f

    data class Result(val root: Node, val k: Float)

    /**
     * [root] fitted into [width]×[height] dp (the room inside the panel's padding) at scale [k]. [shows] says
     * which elements appear at this size (size rules and "ifSet").
     */
    /**
     * How wide text is, in dp, at a text size in sp. On the phone it's measured with the font the home screen
     * draws with, at the phone's font size setting; [Estimate] guesses from typical character widths (tests).
     */
    /** The narrowest a list row may be (a share of the list's width) where a curved shape closes in. */
    const val MIN_ROW_WIDTH = 0.55f

    /** How much taller than measured a scrolling list's rows are counted when working out which fit whole. */
    const val ROW_ALLOWANCE = 1.08f

    /** Room (dp, before scaling) a scrolling list's last whole row keeps below it, for text a touch taller than measured. */
    const val FIT_SLACK = 6

    /** How far (dp, before scaling) past the bottom edge a scrolling list's first hidden row starts. */
    const val HIDE_MARGIN = 16

    /** Rows of a scrolling list the widget is sized to show at once (the rest scroll into view). */
    const val SCROLL_ROWS = 3

    fun interface TextMeasure {
        fun width(text: String, sizeSp: Float, weight: Weight): Float

        /** How tall [lines] lines of text [sizeSp] sp are, in dp, before the font size setting. */
        fun height(sizeSp: Float, lines: Int): Float = lines * sizeSp * 1.18f
    }

    /** Typical character widths, erring wide. */
    val Estimate = TextMeasure { text, size, weight -> textWidth(text, size, weight) }

    fun fit(
        root: Node, width: Float, height: Float, k: Float, tokens: Tokens,
        measure: TextMeasure = Estimate, fontScale: Float = 1f, shows: (Node) -> Boolean,
        outline: Outline? = null,
    ): Result {
        val m = Measure(tokens, shows, measure, fontScale, outline)
        var scale = k
        repeat(3) {
            val natural = m.height(root, width, scale)
            if (natural <= height + 0.5f) return Result(m.spaced(m.rows(root, width, scale), 0f, 0f, width, height, scale), scale)
            scale = max(k * MIN_SHRINK, scale * (height / natural))
        }
        return Result(m.spaced(m.rows(root, width, scale), 0f, 0f, width, height, scale), scale)
    }

    /** How wide [text] is at [size] sp, in dp, roughly (from typical character widths). */
    fun textWidth(text: String, size: Float, weight: Weight = Weight.normal): Float {
        var em = 0f
        for (c in text) em += when {
            c.isDigit() -> 0.58f
            c == ' ' -> 0.28f
            c.isUpperCase() -> 0.68f
            c.isLowerCase() -> 0.53f
            c in ".,:;'|!il" -> 0.28f
            c in "%@MW" -> 0.85f
            c.code > 0x2000 -> 1.0f // Symbols and emoji.
            else -> 0.6f
        }
        return em * size * (if (weight == Weight.bold) 1.06f else 1f)
    }

    private class Measure(
        val tokens: Tokens, val shows: (Node) -> Boolean, val measure: TextMeasure, val fontScale: Float,
        val outline: Outline? = null,
    ) {
        /** [text]'s width at [size] sp, in dp, with a little to spare (fonts differ a bit from phone to phone). */
        fun textWidth(text: String, size: Float, weight: Weight = Weight.normal) = measure.width(text, size, weight) * 1.04f

        /** A line of text [size] sp tall, in dp, at the phone's font size setting. */
        fun line(size: Float, lines: Int = 1) = measure.height(size, lines) * fontScale

        fun kids(node: Node) = when (node) {
            is ColumnNode -> node.children.filter(shows)
            is RowNode -> node.children.filter(shows)
            else -> emptyList()
        }

        fun clockText(node: ClockNode) = runCatching {
            DateTimeFormatter.ofPattern(node.format, Locale.getDefault()).format(tokens.now)
        }.getOrElse { "00:00" }

        /** The width a node takes when nothing squeezes it, in dp. */
        fun width(node: Node, k: Float): Float = when (node) {
            is TextNode -> textWidth(tokens.fill(node.text), node.size * k, node.weight) * (if (Display.applies(node)) Display.WIDTH else 1f) +
                if (node.highlight) 4 * k else if (node.chip) 18 * k else 0f
            is ClockNode -> textWidth(clockText(node), node.size * k, node.weight)
            is IconNode -> node.size * k * 1.12f
            is RingNode -> node.size * k
            is ArtNode -> node.size * k
            is AppIconNode -> node.size * k
            is AnalogNode -> node.size * k
            is ScaleNode -> if (node.vertical) 30 * k else 0f
            is TimerNode -> textWidth("00:00", node.size * k)
            is SpacerNode -> if (node.grow) 0f else node.size * k
            is RowNode -> kids(node).sumOf { width(it, k).toDouble() }.toFloat() + 2 * node.padding * k + (node.indentStart + node.indentEnd) * k
            is ColumnNode -> (kids(node).maxOfOrNull { width(it, k) } ?: 0f) + 2 * node.padding * k + (node.indentStart + node.indentEnd) * k
            else -> 0f // Bars, lines, charts, maps and months take the width they're given.
        }

        /** The height a node needs at [avail] dp wide, in dp. */
        fun height(node: Node, avail: Float, k: Float): Float = when {
            // A set height is exact.
            node is ColumnNode && node.height > 0 -> node.height * k
            node is RowNode && node.height > 0 -> node.height * k
            else -> naturalHeight(node, avail, k)
        }

        private fun naturalHeight(node: Node, avail: Float, k: Float): Float = when (node) {
            is TextNode -> {
                val w = textWidth(tokens.fill(node.text), node.size * k, node.weight)
                val lines = min(node.maxLines, max(1, ceil(w / max(1f, avail)).toInt()))
                line(node.size * k, lines) + if (node.highlight) 2 * k else if (node.chip) 8 * k else 0f
            }
            is ClockNode -> line(node.size * k)
            is IconNode -> node.size * k
            is RingNode -> node.size * k
            is ArtNode -> node.size * k
            is AppIconNode -> node.size * k
            is AnalogNode -> node.size * k
            // A flat ruler, with room for its taller marker tick.
            is ScaleNode -> if (!node.vertical) 26 * k else if (node.grow || node.length <= 0) 40 * k else node.length * k
            is TimerNode -> line(node.size * k)
            is ProgressNode -> node.height * k
            is DividerNode -> node.thickness * k
            is ChartNode -> node.height * k
            is SleepNode -> node.height * k
            is SpacerNode -> if (node.grow) 0f else node.size * k
            // A map that grows can be small; a fixed one is as tall as it says.
            is MapNode -> if (node.grow) 40 * k else node.height * k
            is MonthNode -> {
                val weeks = MonthGrid.weeks(java.time.YearMonth.from(tokens.now), MonthGrid.firstDay(node)).size
                val header = if (node.header) line((node.size + 4) * k) + max(2, node.size / 3) * k else 0f
                header + (weeks + 1) * node.size * k * 1.3f
            }
            is ColumnNode -> {
                val inner = avail - 2 * node.padding * k
                // A scrolling list is sized for its first few rows: the rest scroll into view instead of shrinking it all.
                val counted = if (node.scroll) kids(node).take(SCROLL_ROWS) else kids(node)
                // Pages shown one at a time take the room of the tallest.
                val content = if (node.cycle > 0) counted.maxOfOrNull { height(it, inner, k) } ?: 0f
                else counted.sumOf { height(it, inner, k).toDouble() }.toFloat()
                content + 2 * node.padding * k
            }
            is RowNode -> {
                val inner = avail - 2 * node.padding * k
                val widths = shares(node, inner, k)
                (kids(node).mapIndexed { i, c -> height(c, widths[i], k) }.maxOrNull() ?: 0f) + 2 * node.padding * k
            }
        }

        /** The width each visible child of a row gets: its own, and the growing ones share what's left. */
        fun shares(node: RowNode, inner: Float, k: Float): List<Float> {
            val children = kids(node)
            val fixed = children.filter { !it.grow }.sumOf { width(it, k).toDouble() }.toFloat()
            val growing = children.count { it.grow }
            val left = max(0f, inner - fixed)
            return children.map { if (it.grow) left / max(1, growing) else min(width(it, k), inner) }
        }

        /**
         * [node] with each row that's too wide for its room fixed: its widest texts take the leftover room (and
         * end in "…") until the rest fits.
         */
        /**
         * [text] at a smaller size when its one line is wider than [avail] dp: just small enough to fit, but no
         * smaller than [MIN_TEXT] of its size. Text that may wrap onto more lines is left as it is.
         */
        fun shrunk(text: TextNode, avail: Float, k: Float): TextNode {
            if (text.maxLines > 1 && tokens.fill(text.text).trim().contains(' ')) return text
            val w = width(text, k)
            if (w <= avail + 0.5f || w <= 0f) return text
            val size = max(ceil(text.size * MIN_TEXT).toInt(), (text.size * avail / w).toInt())
            // One line: the home screen also shrinks it to fit itself, as its measure is the real one.
            return text.copy(size = min(size, text.size), autoFit = text.maxLines == 1 || !tokens.fill(text.text).trim().contains(' '))
        }

        /**
         * A text sharing a row's leftover room (a title beside a time or a value): only a little smaller, then
         * cut short with "…" as usual, rather than shrinking to a size next to its neighbours.
         */
        fun eased(text: TextNode, avail: Float, k: Float): TextNode {
            val w = width(text, k)
            if (w <= avail + 0.5f || w <= 0f) return text
            val size = max(ceil(text.size * MIN_SHARED).toInt(), (text.size * avail / w).toInt())
            return if (size < text.size) text.copy(size = size) else text
        }

        /**
         * [node] laid out in [w]×[h] dp at ([x], [y]) in the content area, with each scrolling list's gaps opened up so
         * it shows only whole rows: the rows that fit entirely share out the room left below them, and the next one
         * starts past the bottom edge, ready to scroll in, instead of showing cut in half. With an [outline] (a
         * curved or pointed shape), each line is also indented to sit inside the shape at its height, and a list
         * ends where the shape gets too narrow, so nothing pokes out of it.
         */
        fun spaced(node: Node, x: Float, y: Float, w: Float, h: Float, k: Float): Node = when (node) {
            is ColumnNode -> {
                val pad = node.padding * k
                val innerW = w - 2 * pad - (node.indentStart + node.indentEnd) * k
                val innerH = h - 2 * pad
                val innerX = x + pad + node.indentStart * k
                if (node.scroll) spreadRows(node, innerX, y + pad, innerW, innerH, k)
                // Pages each have the whole room, one at a time.
                else if (node.cycle > 0) node.copy(children = node.children.map { c -> if (!shows(c)) c else spaced(c, innerX, y + pad, innerW, innerH, k) })
                else {
                    val shown = kids(node)
                    val fixed = shown.filter { !it.grow }.sumOf { height(it, innerW, k).toDouble() }.toFloat()
                    val growH = max(0f, innerH - fixed) / max(1, shown.count { it.grow })
                    var cy = y + pad
                    node.copy(children = node.children.map { c ->
                        if (!shows(c)) c else {
                            val ch = if (c.grow) growH else height(c, innerW, k)
                            val laid = spaced(c, innerX, cy, innerW, ch, k)
                            // A line (a row of things, not one that grows to fill the room) keeps inside the shape at its height.
                            val out = if (laid is RowNode && !c.grow) indented(laid, innerX, innerW, cy, cy + ch, k) else laid
                            cy += ch
                            out
                        }
                    })
                }
            }
            is RowNode -> {
                val pad = node.padding * k
                val inner = w - 2 * pad - (node.indentStart + node.indentEnd) * k
                val innerH = h - 2 * pad
                val widths = shares(node, inner, k)
                var i = 0
                var cx = x + pad + node.indentStart * k
                node.copy(children = node.children.map { c ->
                    if (!shows(c)) c else {
                        val cw = widths[i++]
                        val laid = spaced(c, cx, y + pad, cw, innerH, k)
                        cx += cw
                        laid
                    }
                })
            }
            else -> node
        }

        /** How far in from [x] and from [x] + [w] the shape's inside is across the band [y0]..[y1] (dp), or null. */
        private fun insets(x: Float, w: Float, y0: Float, y1: Float): Pair<Float, Float>? {
            val (l, r) = outline?.chord(y0, y1) ?: return null
            return max(0f, l - x) to max(0f, (x + w) - r)
        }

        /** [node] indented (in design units) to stay inside the shape across the band [y0]..[y1]. */
        private fun <T : Node> indented(node: T, x: Float, w: Float, y0: Float, y1: Float, k: Float, at: Pair<Float, Float>? = null): T {
            if (outline == null) return node
            // Where the shape doesn't reach at all, the line keeps its place rather than vanishing.
            val (s, e) = at ?: insets(x, w, y0, y1) ?: return node
            val start = kotlin.math.ceil(s / k).toInt()
            val end = kotlin.math.ceil(e / k).toInt()
            @Suppress("UNCHECKED_CAST")
            return when (node) {
                is RowNode -> node.copy(indentStart = max(node.indentStart, start), indentEnd = max(node.indentEnd, end)) as T
                is ColumnNode -> node.copy(indentStart = max(node.indentStart, start), indentEnd = max(node.indentEnd, end)) as T
                else -> node
            }
        }

        private fun spreadRows(list: ColumnNode, x: Float, y: Float, w: Float, h: Float, k: Float): ColumnNode {
            val shown = kids(list)
            var used = 0f
            var whole = 0
            var narrows = false
            // Rows with a set height are exact; others are measured, and real text runs a few percent taller or
            // shorter than measured, so they're counted a touch tall, with a few dp to spare at the bottom.
            fun set(row: Node) = (row is ColumnNode && row.height > 0) || (row is RowNode && row.height > 0)
            val slack = if (shown.all(::set)) 0f else FIT_SLACK * k
            for (row in shown) {
                val rowH = height(row, w, k) * (if (set(row)) 1f else ROW_ALLOWANCE)
                if (used + rowH > h - slack + 0.5f) break
                // In a curved shape, a row fits only where the shape is still wide enough for it.
                if (outline != null) {
                    val ins = insets(x, w, y + used, y + used + rowH)
                    if (ins == null || w - ins.first - ins.second < w * MIN_ROW_WIDTH) { narrows = true; break }
                }
                used += rowH
                whole++
            }
            if (whole == 0) return list
            if (outline != null) {
                // In a shape, the list ends right below its last whole row (no gaps pushing rows down into a narrowing
                // curve), so nothing scrolls through the narrow part, and each row keeps inside the shape where it sits.
                // Rows that scroll in take the indent of the lowest whole row (the narrowest place they pass).
                var cy = y
                var last: Pair<Float, Float>? = null
                var seen = 0
                val out = list.children.map { c ->
                    if (!shows(c)) c else {
                        val rowH = height(c, w, k)
                        val placed = if (seen < whole) {
                            val ins = insets(x, w, cy, cy + rowH)
                            last = ins
                            cy += rowH
                            if (ins == null) c else indented(c, x, w, 0f, 0f, k, ins)
                        } else last?.let { indented(c, x, w, 0f, 0f, k, it) } ?: c
                        seen++
                        placed
                    }
                }
                return list.copy(children = out, height = (used / k).toInt(), grow = false)
            }
            // Everything fits (nothing to scroll): only the indents.
            if (whole == shown.size) return withIndents(list, x, y, w, k, emptyList(), whole, h)
            // The room left, in the design's units, shared by the gaps above rows 2 to whole + 1.
            val left = ((h - used) / k).toInt()
            if (left <= 0) return withIndents(list, x, y, w, k, emptyList(), whole, h)
            // The last gap (above the first row that doesn't fit) gets a little more, pushing that row past the edge,
            // so text a few dp shorter on the phone than measured here doesn't let it peek in.
            val gaps = List(whole) { left / whole + (if (it < left % whole) 1 else 0) + (if (it == whole - 1) HIDE_MARGIN else 0) }
            return withIndents(list, x, y, w, k, gaps, whole, h)
        }

        /**
         * [list] with [gaps] opened above rows 2 to whole + 1, and, in a curved shape, each row indented to stay
         * inside it where it sits; rows that scroll in take the indent at the bottom of the list's room.
         */
        private fun withIndents(list: ColumnNode, x: Float, y: Float, w: Float, k: Float, gaps: List<Int>, whole: Int, h: Float): ColumnNode {
            val out = mutableListOf<Node>()
            var seen = 0
            var cy = y
            var deepest: Pair<Float, Float>? = null
            for (c in list.children) {
                if (!shows(c)) { out += c; continue }
                if (seen in 1..gaps.size && gaps[seen - 1] > 0) {
                    out += SpacerNode(size = gaps[seen - 1])
                    cy += gaps[seen - 1] * k
                }
                val rowH = height(c, w, k)
                out += if (outline == null) c
                else if (seen < whole) {
                    val ins = insets(x, w, cy, cy + rowH)
                    if (ins != null) deepest = deepest?.let { max(it.first, ins.first) to max(it.second, ins.second) } ?: ins
                    if (ins == null) c else indented(c, x, w, 0f, 0f, k, ins)
                } else {
                    // Rows that scroll in pass the list's bottom first: they keep as far in as any whole row, or
                    // as far as the shape is at the bottom of the list's room, whichever is further.
                    val bottom = insets(x, w, y + h - rowH, y + h)
                    val far = listOfNotNull(deepest, bottom).reduceOrNull { a, b -> max(a.first, b.first) to max(a.second, b.second) }
                    far?.let { indented(c, x, w, 0f, 0f, k, it) } ?: c
                }
                cy += rowH
                seen++
            }
            return list.copy(children = out)
        }

        fun rows(node: Node, avail: Float, k: Float): Node = when (node) {
            is ColumnNode -> {
                val inner = avail - 2 * node.padding * k
                node.copy(children = node.children.map { c ->
                    when {
                        !shows(c) -> c
                        c is TextNode -> shrunk(c, inner, k)
                        else -> rows(c, inner, k)
                    }
                })
            }
            is RowNode -> {
                val inner = avail - 2 * node.padding * k
                var children = node.children
                fun fixedWidth() = children.filter { shows(it) && !it.grow }.sumOf { width(it, k).toDouble() }.toFloat()
                fun texts() = children.withIndex().filter { (_, c) -> shows(c) && !c.grow && c is TextNode }.sortedByDescending { (_, c) -> width(c, k) }
                // First the widest texts get smaller (to MIN_TEXT of their size), then, if it still doesn't fit,
                // they take the room that's left and end in "...".
                for ((i, c) in texts()) {
                    val over = fixedWidth() - inner
                    if (over <= 0.5f) break
                    children = children.toMutableList().also { it[i] = shrunk(c as TextNode, width(c, k) - over, k) }
                }
                for ((i, _) in texts()) {
                    if (fixedWidth() <= inner + 0.5f) break
                    children = children.toMutableList().also { it[i] = (it[i] as TextNode).copy(grow = true, maxLines = 1, autoFit = true) }
                }
                val fitted = node.copy(children = children)
                val widths = shares(fitted, inner, k)
                var w = 0
                // Texts that share the leftover room shrink to fit their share too.
                fitted.copy(children = fitted.children.map { c ->
                    if (!shows(c)) c else {
                        val share = widths[w++]
                        if (c is TextNode) (if (c.grow && node.children.count { shows(it) } > 1) eased(c, share, k) else shrunk(c, share, k)) else rows(c, share, k)
                    }
                })
            }
            else -> node
        }
    }
}
