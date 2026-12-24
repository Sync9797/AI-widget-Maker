package com.sidequest.widgetmaker.widget

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import com.sidequest.widgetmaker.widget.DrawnArt.Pen
import com.sidequest.widgetmaker.widget.DrawnArt.Spec
import com.sidequest.widgetmaker.widget.DrawnArt.Weight
import com.sidequest.widgetmaker.widget.DrawnArt.v
import java.time.LocalDate
import java.time.format.TextStyle
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Drawn calendar widgets (see [DrawnArt]): "Upcoming events", "Month and agenda" and "Month". Events are rows of a
 * bold title over a soft line with a thin accent rule between them, each its own tap area, so it opens itself; the
 * month is a quiet grid with today in a filled disc and event days dotted. A "+" disc starts a new event.
 */
internal object DrawnCalendar {
    private fun pad(s: Spec) = if (s.wDp < 150 || s.hDp < 130) 16f else 20f

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

    /** Black or white, whichever reads on [color]. */
    private fun on(color: Int): Int {
        val r = (color shr 16 and 0xFF) / 255f
        val g = (color shr 8 and 0xFF) / 255f
        val b = (color and 0xFF) / 255f
        return if (0.299f * r + 0.587f * g + 0.114f * b > 0.6f) 0xFF111114.toInt() else 0xFFFFFFFF.toInt()
    }

    private data class Event(val n: Int, val title: String, val time: String?)

    private fun events(s: Spec) = (1..8).mapNotNull { n -> s.v("calendar.$n")?.let { Event(n, it, s.v("calendar.$n.when")) } }

    /** The "+" disc, top right, that starts a new event. Returns its left edge. */
    private fun addButton(c: Canvas, s: Spec, right: Float, cy: Float): Float {
        val r = 16f
        val cx = right - r
        c.drawCircle(cx, cy, r, fill(s.accent))
        val ink = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = on(s.accent); strokeWidth = 2.5f; strokeCap = Paint.Cap.ROUND }
        c.drawLine(cx - 6, cy, cx + 6, cy, ink)
        c.drawLine(cx, cy - 6, cx, cy + 6, ink)
        // A generous tap area: at least 44 across.
        s.tap(RectF(cx - 22, cy - 22, cx + 22, cy + 22), "calendar-new")
        return cx - r
    }

    /**
     * Event rows from [top] down to [bottom] between [left] and [right], as many as fit whole, ruled between. Each is
     * its own tap area. Returns how many it drew.
     */
    private fun rows(c: Canvas, s: Spec, pen: Pen, list: List<Event>, left: Float, top: Float, right: Float, bottom: Float, gap: Float = 12f): Int {
        val rowH = pen.lineHeight(15f) + 2 + pen.lineHeight(13f)
        var y = top
        var drawn = 0
        for ((i, e) in list.withIndex()) {
            val need = (if (i > 0) gap * 2 + 1.5f else 0f) + rowH
            if (y + need > bottom) break
            if (i > 0) {
                y += gap
                c.drawRoundRect(left, y, left + min(right - left, 140f), y + 1.5f, 1f, 1f, fill(DrawnArt.withAlpha(s.accent, 0x99)))
                y += 1.5f + gap
            }
            val titleBase = y + pen.ascent(15f)
            pen.text(c, pen.fit(e.title, right - left, 15f, Weight.Bold), left, titleBase, 15f, s.ink, Weight.Bold)
            e.time?.let { pen.text(c, pen.fit(it, right - left, 13f, Weight.Medium), left, titleBase + pen.descent(15f) + 2 + pen.ascent(13f), 13f, s.sub, Weight.Medium) }
            s.tap(RectF(left - 4, y - 4, right + 4, y + rowH + 4), "{calendar.${e.n}.link}")
            y += rowH
            drawn++
        }
        return drawn
    }

    /** What to say with nothing coming: set up the calendar first, or a calm "Nothing coming up". */
    private fun empty(s: Spec) = if (s.v("calendar.d0.num") == null) "Turn on Your calendar in Settings" else "Nothing coming up"

    /** The events after the next one as rows, under a soft rule, in the box (for the Smart stack). */
    fun after(c: Canvas, s: Spec, pen: Pen, left: Float, top: Float, right: Float, bottom: Float, rule: Boolean = true) {
        val list = events(s).drop(1)
        if (list.isEmpty()) return
        if (rule) c.drawRoundRect(left, top, right, top + 1.5f, 1f, 1f, fill(s.track))
        rows(c, s, pen, list, left, top + if (rule) 16 else 0, right, bottom, gap = 10f)
    }

    // ---- Upcoming events ----

    fun upcoming(c: Canvas, s: Spec, pen: Pen) {
        val p = pad(s)
        val w = s.wDp.toFloat()
        val h = s.hDp.toFloat()
        val today = LocalDate.now()
        val list = events(s)
        if (h < 130) {
            // One strip: the next event and its time, the "+" at the end.
            val plus = if (w >= 150) addButton(c, s, w - p + 4, h / 2) - 12 else w - p
            val first = list.firstOrNull()
            val titleBase = h / 2 - 2
            pen.text(c, pen.fit(first?.title ?: empty(s), plus - p, 17f, Weight.Bold), p, titleBase, 17f, s.ink, Weight.Bold)
            pen.text(c, pen.fit(first?.time ?: label(today), plus - p, 15f, Weight.Medium), p, titleBase + 6 + pen.ascent(15f), 15f, if (first != null) s.accent else s.sub, Weight.Medium)
            first?.let { s.tap(RectF(0f, 0f, plus, h), "{calendar.${it.n}.link}") }
            return
        }
        val labelBase = p + pen.capHeight(15f, false)
        val labelMid = labelBase - pen.capHeight(15f, false) / 2
        val plusLeft = if (h >= 100) addButton(c, s, w - p + 4, labelMid) else w - p
        pen.text(c, label(today), p, labelBase, 15f, s.sub, Weight.Medium)
        if (list.isEmpty()) {
            pen.text(c, pen.fit(empty(s), w - 2 * p, 15f, Weight.Regular), p, labelBase + 28, 15f, s.sub, Weight.Regular)
            return
        }
        // The next event big: its title in 20 bold, its time in the accent.
        val first = list.first()
        var y = labelBase + 16
        val heroW = w - 2 * p
        val lines = wrap(pen, first.title, heroW, 20f, if (h >= 150) 2 else 1)
        lines.forEach { line -> y += pen.lineHeight(20f); pen.text(c, line, p, y - pen.descent(20f), 20f, s.ink, Weight.Bold) }
        first.time?.let { y += 4 + pen.lineHeight(15f); pen.text(c, pen.fit(it, heroW, 15f, Weight.Medium), p, y - pen.descent(15f), 15f, s.accent, Weight.Medium) }
        s.tap(RectF(p - 4, labelBase + 12, max(plusLeft - 8, p + 40), y + 4), "{calendar.${first.n}.link}")
        // The rest as rows, as many as fit.
        if (h - p - y > 40) rows(c, s, pen, list.drop(1), p, y + 20, w - p, h - p)
    }

    private fun label(today: LocalDate) = today.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()) + " " + today.dayOfMonth + " " +
        today.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())

    /** [text] in up to [max] lines no wider than [width], the last cut short with "…". */
    internal fun wrap(pen: Pen, text: String, width: Float, size: Float, max: Int): List<String> {
        val out = mutableListOf<String>()
        var rest = text.trim()
        while (rest.isNotEmpty() && out.size < max) {
            if (out.size == max - 1 || pen.width(rest, size, Weight.Bold) <= width) { out += pen.fit(rest, width, size, Weight.Bold); break }
            val words = rest.split(' ')
            var n = words.size
            while (n > 1 && pen.width(words.take(n).joinToString(" "), size, Weight.Bold) > width) n--
            out += pen.fit(words.take(n).joinToString(" "), width, size, Weight.Bold)
            rest = words.drop(n).joinToString(" ")
        }
        return out
    }

    // ---- The month ----

    /**
     * [month]'s grid in the box: weekday initials, then its weeks; today in a filled disc of the accent, days with
     * events dotted under their number, other months' days left out. [header] adds the month's name above it.
     */
    private fun month(c: Canvas, s: Spec, pen: Pen, month: LocalDate, left: Float, top: Float, right: Float, bottom: Float, header: Boolean): Float {
        val today = LocalDate.now()
        val first = month.withDayOfMonth(1)
        val wf = WeekFields.of(Locale.getDefault())
        val lead = ((first.dayOfWeek.value - wf.firstDayOfWeek.value) + 7) % 7
        val weeks = (lead + first.lengthOfMonth() + 6) / 7
        val marked = s.values["calendar.days"].orEmpty().split(',').mapNotNull { runCatching { LocalDate.parse(it.trim()) }.getOrNull() }.toSet()
        var y = top
        if (header) {
            val name = month.month.getDisplayName(TextStyle.FULL, Locale.getDefault()) + if (month.year != today.year) " ${month.year}" else ""
            y += pen.ascent(15f)
            pen.text(c, name, left, y, 15f, s.ink, Weight.Bold)
            y += pen.descent(15f) + 8
        }
        val col = (right - left) / 7
        // Weekday initials, softer.
        y += pen.ascent(13f)
        (0 until 7).forEach { i ->
            val day = wf.firstDayOfWeek.plus(i.toLong()).getDisplayName(TextStyle.NARROW, Locale.getDefault())
            pen.textCenter(c, day, left + col * i + col / 2, y, 13f, s.sub, Weight.Medium)
        }
        y += pen.descent(13f) + 4
        // Rows no taller than a bit over a column is wide, so a narrow month stays a tidy grid at the top.
        val rowH = min((bottom - y) / weeks, max(col * 1.15f, 22f))
        // Two digits must fit their column with a gap between.
        val size = min(min(17f, col * 0.62f), max(11f, rowH * 0.42f))
        val disc = min(col, rowH) * 0.42f
        (1..first.lengthOfMonth()).forEach { d ->
            val cell = lead + d - 1
            val cx = left + col * (cell % 7) + col / 2
            val cy = y + rowH * (cell / 7) + rowH / 2
            val date = first.withDayOfMonth(d)
            val isToday = date == today
            if (isToday) c.drawCircle(cx, cy, disc, fill(s.accent))
            pen.textCenter(c, d.toString(), cx, cy + pen.capHalf(size, isToday), size, if (isToday) on(s.accent) else s.ink, if (isToday) Weight.Bold else Weight.Regular)
            if (date in marked && !isToday) c.drawCircle(cx, cy + disc * 0.95f, 2f, fill(s.accent))
        }
        return y + rowH * weeks
    }

    /** The month at the top and, under it when there's room, the next events as rows. */
    private fun monthThenEvents(c: Canvas, s: Spec, pen: Pen, p: Float) {
        val w = s.wDp.toFloat()
        val h = s.hDp.toFloat()
        val end = month(c, s, pen, LocalDate.now(), p, p, w - p, h - p, header = true)
        val list = events(s)
        if (list.isNotEmpty() && h - p - end > 60) {
            val top = end + 12
            c.drawRoundRect(p, top, w - p, top + 1.5f, 1f, 1f, fill(s.track))
            rows(c, s, pen, list, p + 4, top + 16, w - p, h - p, gap = 10f)
        }
    }

    fun monthOnly(c: Canvas, s: Spec, pen: Pen) {
        val p = 16f
        val w = s.wDp.toFloat()
        val h = s.hDp.toFloat()
        val today = LocalDate.now()
        if (h < 130) {
            flat(c, s, pen, today)
            return
        }
        if (w >= 300 && h < 300) {
            // Wide: this month and the next, side by side.
            val mid = w / 2
            month(c, s, pen, today, p, p, mid - 10, h - p, header = true)
            month(c, s, pen, today.plusMonths(1), mid + 10, p, w - p, h - p, header = true)
        } else if (w < 300) monthThenEvents(c, s, pen, p)
        else month(c, s, pen, today, p, p, w - p, h - p, header = true)
    }

    /** One row: the day in the accent, the month, and the weekday at the end when there's room. */
    private fun flat(c: Canvas, s: Spec, pen: Pen, today: LocalDate) {
        val p = 16f
        val w = s.wDp.toFloat()
        val h = s.hDp.toFloat()
        val base = h / 2 + pen.capHalf(34f, true)
        val day = today.dayOfMonth.toString()
        pen.text(c, day, p + 4, base, 34f, s.accent, Weight.Bold)
        val x = p + 4 + pen.width(day, 34f, Weight.Bold) + 12
        pen.text(c, today.month.getDisplayName(TextStyle.FULL, Locale.getDefault()), x, h / 2 + pen.capHalf(20f, true), 20f, s.ink, Weight.Bold)
        if (w >= 250) pen.textEnd(c, today.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()), w - p - 4, h / 2 + pen.capHalf(15f, false), 15f, s.sub, Weight.Regular)
    }

    // ---- Month and agenda ----

    fun monthAgenda(c: Canvas, s: Spec, pen: Pen) {
        val p = 16f
        val w = s.wDp.toFloat()
        val h = s.hDp.toFloat()
        val today = LocalDate.now()
        when {
            h < 130 -> {
                // One row: the day, its weekday, and the next event under it.
                val base = h / 2 + pen.capHalf(40f, true)
                val day = today.dayOfMonth.toString()
                pen.text(c, day, p + 4, base, 40f, s.ink, Weight.Bold)
                val x = p + 4 + pen.width(day, 40f, Weight.Bold) + 12
                pen.text(c, today.dayOfWeek.getDisplayName(if (w >= 200) TextStyle.FULL else TextStyle.SHORT, Locale.getDefault()), x, h / 2 - 2, 15f, s.ink, Weight.Bold)
                val next = events(s).firstOrNull()
                pen.text(c, pen.fit(next?.title ?: "Nothing coming up", w - p - x, 13f, Weight.Regular), x, h / 2 + 4 + pen.ascent(13f), 13f, s.sub, Weight.Regular)
                next?.let { s.tap(RectF(x - 4, 0f, w, h), "{calendar.${it.n}.link}") }
            }
            w >= 300 -> {
                // Wide: the month on the left, the date and events on the right with the "+" disc.
                val mid = w * 0.5f
                month(c, s, pen, today, p, p, mid - 8, h - p, header = false)
                val left = mid + 12
                val labelBase = p + pen.capHeight(15f, false)
                addButton(c, s, w - p + 4, labelBase - pen.capHeight(15f, false) / 2)
                val label = today.month.getDisplayName(TextStyle.FULL, Locale.getDefault()) + " " + today.dayOfMonth
                pen.text(c, label, left, labelBase, 15f, s.ink, Weight.Bold)
                val list = events(s)
                if (list.isEmpty()) pen.text(c, pen.fit(empty(s), w - p - left, 15f, Weight.Regular), left, labelBase + 28, 15f, s.sub, Weight.Regular)
                else rows(c, s, pen, list, left, labelBase + 16, w - p, h - p, gap = 10f)
            }
            h >= 300 -> monthThenEvents(c, s, pen, p)
            // Small and tall: the date block with the events, as Today's date draws it.
            else -> DrawnDay.date(c, s, pen)
        }
    }
}
