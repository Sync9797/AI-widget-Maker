package com.sidequest.widgetmaker.widget

import android.graphics.Canvas
import android.graphics.Paint
import com.sidequest.widgetmaker.widget.DrawnArt.Pen
import com.sidequest.widgetmaker.widget.DrawnArt.Spec
import com.sidequest.widgetmaker.widget.DrawnArt.Weight
import com.sidequest.widgetmaker.widget.DrawnArt.v
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Drawn day widgets (see [DrawnArt]): "Today's date" and "Daily briefing". What's coming as rows of a bold title over
 * a soft line, a thin accent rule after the first, and the day itself as a giant number with its weekday under it.
 */
internal object DrawnDay {
    /** One row: a bold title and a softer line under it. */
    private data class Row(val title: String, val sub: String?, val tap: String? = null)

    private fun pad(s: Spec) = if (s.wDp < 150 || s.hDp < 130) 16f else 20f

    /** Height of a row: title, gap, sub. */
    private fun rowHeight(pen: Pen, r: Row) = pen.lineHeight(17f) + if (r.sub != null) 4 + pen.lineHeight(15f) else 0f

    private const val RULE_GAP = 16f

    /** The next events, as rows: today's (or tomorrow's) title and when. */
    private fun events(s: Spec, count: Int): List<Row> = (1..count).mapNotNull { n ->
        s.v("calendar.$n")?.let { Row(it, s.v("calendar.$n.when"), "{calendar.$n.link}") }
    }.ifEmpty { listOfNotNull(s.v("calendar.tomorrow")?.let { Row(it, s.v("calendar.tomorrow.when")?.let { w -> "Tomorrow $w" }) }) }

    fun date(c: Canvas, s: Spec, pen: Pen) = draw(c, s, pen, events(s, 4).ifEmpty { listOf(Row("Nothing coming up", null)) })

    fun briefing(c: Canvas, s: Spec, pen: Pen) {
        val temp = s.v("weather.temp")
        val rows = buildList {
            addAll(events(s, 1).ifEmpty { listOf(Row("Nothing planned", null)) })
            s.v("traffic.commute")?.let { t ->
                val to = s.v("traffic.to")
                add(Row(if (to != null) "$t to $to" else "$t drive", s.v("traffic.delay")?.let { d -> if (d.startsWith("+")) "$d in traffic" else d } ?: "Clear roads", "commute"))
            }
            // Health in short words, so it fits a narrow column: "4,492 to go" over "Steps · Charge 78".
            val left = s.v("health.stepsLeft")
            val charge = s.v("health.charge")?.let { "Charge $it" }
            when {
                left != null -> add(Row("$left to go", listOfNotNull("Steps", charge).joinToString(" · "), "health"))
                s.v("health.steps") != null -> add(Row("${s.v("health.steps")} steps", charge))
                charge != null -> add(Row(charge, s.v("health.charge.label")))
            }
        }
        val hiLo = listOfNotNull(s.v("weather.high")?.let { "High $it" }, s.v("weather.low")?.let { "low $it" }).joinToString(", ")
        draw(c, s, pen, rows, maxSize = 96f, tail = temp, corner = temp?.let { it to (s.v("weather.outlook") ?: hiLo.ifEmpty { null }) })
    }

    /**
     * [tail] follows the weekday ("Thursday · 72°"); on a large widget [corner] stands instead at the right, as big as
     * the day, with its line under it.
     */
    private fun draw(c: Canvas, s: Spec, pen: Pen, rows: List<Row>, maxSize: Float = 120f, tail: String? = null, corner: Pair<String, String?>? = null) {
        val p = pad(s)
        val w = s.wDp.toFloat()
        val h = s.hDp.toFloat()
        val today = LocalDate.now()
        val day = today.dayOfMonth.toString()
        val weekday = today.dayOfWeek.getDisplayName(if (w >= 150) TextStyle.FULL else TextStyle.SHORT, Locale.getDefault())
        val month = today.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())

        if (h < 130) {
            // One row: the day, its weekday and month beside it, then the first row when there's room.
            val size = min(48f, h - 2 * p + 8)
            val base = h / 2 + pen.capHalf(size, true)
            pen.text(c, day, p, base, size, s.ink, Weight.Bold)
            val x = p + pen.width(day, size, Weight.Bold) + 12
            val mid = h / 2
            pen.text(c, weekday, x, mid - 2, 15f, s.ink, Weight.Bold)
            val month2 = listOfNotNull(month, tail).joinToString(" · ")
            pen.text(c, month2, x, mid + 4 + pen.capHeight(13f, false), 13f, s.sub, Weight.Regular)
            val left = x + max(pen.width(weekday, 15f, Weight.Bold), pen.width(month2, 13f, Weight.Regular)) + 20
            rows.firstOrNull()?.let { r -> if (w - p - left > 80) block(c, s, pen, r, left, mid - rowHeight(pen, r) / 2, w - p) }
            return
        }

        val wide = w >= 300 && h < 280
        val weekdayH = pen.lineHeight(15f) + 6
        val gap = if (rows.size > 2) 12f else RULE_GAP
        fun rowsH(k: Int) = rows.take(k).sumOf { rowHeight(pen, it).toDouble() }.toFloat() + (k - 1) * (2 * gap + 1.5f)
        // The date block: the giant number as big as the room left by the rows allows, the weekday under it.
        val dateW = if (wide) w * 0.42f - p else w - 2 * p
        val widthCap = dateW / (0.62f * day.length)
        val cap = 0.72f
        val (size, k) = if (wide) {
            min(min(h - 2 * p - weekdayH, 112f / cap) * cap / cap, widthCap).coerceAtMost(112f) to rows.size
        } else {
            val most = if (h >= 280) maxSize else 72f
            // As many rows as leave the number at least [least] big, the number filling what's left.
            val least = if (h >= 280) 64f else 48f
            val fits = (rows.size downTo 1).firstOrNull { (h - 2 * p - weekdayH - rowsH(it) - 20) / cap >= least } ?: 0
            val room = (h - 2 * p - weekdayH - (if (fits > 0) rowsH(fits) + 20 else 0f)) / cap
            min(min(room, most), widthCap).coerceAtLeast(40f) to fits
        }
        val dayBase = h - p - weekdayH
        pen.text(c, day, p - size * 0.04f, dayBase, size, s.ink, Weight.Bold)
        val big = corner != null && !wide && w >= 300
        if (big) {
            // The corner value (the temperature) as big as the day, right-aligned, its line under it.
            val (value, line) = corner!!
            pen.textEnd(c, value, w - p, dayBase, size, s.ink, Weight.Bold)
            line?.let { pen.textEnd(c, pen.fit(it, w / 2 - p, 15f, Weight.Medium), w - p, h - p, 15f, s.sub, Weight.Medium) }
            pen.text(c, weekday, p, h - p, 15f, s.ink, Weight.Bold)
        } else {
            pen.text(c, weekday, p, h - p, 15f, s.ink, Weight.Bold)
            tail?.let { t -> pen.text(c, " · $t", p + pen.width(weekday, 15f, Weight.Bold), h - p, 15f, s.sub, Weight.Medium) }
        }

        // The rows: on the right when wide (as many as fit, centered), else above the date.
        val left = if (wide) w * 0.42f + 8 else p
        val right = w - p
        val shown = if (wide) rows.take((rows.size downTo 1).firstOrNull { rowsH(it) <= h - 2 * p } ?: 0) else rows.take(k)
        if (shown.isEmpty()) {
            // No room for a row: the month at the top instead, so the day still says when.
            if (!wide) pen.text(c, today.month.getDisplayName(TextStyle.FULL, Locale.getDefault()), p, p + pen.capHeight(17f, false), 17f, s.ink, Weight.Bold)
            return
        }
        var y = if (wide) (h - rowsH(shown.size)) / 2 else p
        shown.forEachIndexed { i, r ->
            if (i > 0) {
                y += gap
                c.drawRoundRect(left, y, left + min(right - left, 140f), y + 1.5f, 1f, 1f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = DrawnArt.withAlpha(s.accent, 0x99) })
                y += 1.5f + gap
            }
            block(c, s, pen, r, left, y, right)
            // Each row opens what it shows (its event, the drive, health).
            s.tap(android.graphics.RectF(left - 4, y - 4, right + 4, y + rowHeight(pen, r) + 4), r.tap)
            y += rowHeight(pen, r)
        }
    }

    /** A row at ([left], [top]): its title bold over its soft line, each cut short with "…" to fit. */
    private fun block(c: Canvas, s: Spec, pen: Pen, r: Row, left: Float, top: Float, right: Float) {
        val titleBase = top + pen.ascent(17f)
        pen.text(c, pen.fit(r.title, right - left, 17f, Weight.Bold), left, titleBase, 17f, s.ink, Weight.Bold)
        r.sub?.let { pen.text(c, pen.fit(it, right - left, 15f, Weight.Medium), left, titleBase + pen.descent(17f) + 4 + pen.ascent(15f), 15f, s.sub, Weight.Medium) }
    }
}
