package com.sidequest.widgetmaker.widget

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import com.sidequest.widgetmaker.widget.DrawnArt.Pen
import com.sidequest.widgetmaker.widget.DrawnArt.Spec
import com.sidequest.widgetmaker.widget.DrawnArt.Weight
import com.sidequest.widgetmaker.widget.DrawnArt.v
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Drawn "Briefing list" and "Smart stack" (see [DrawnArt]). The list is the day as rows, each a small tinted icon
 * in a soft disc beside a bold title over a quiet line, each opening what it shows. The stack shows the one thing that
 * matters now: an event about to start, big, or the weather as the forecast draws it. (With music playing the stack
 * isn't drawn: its own layout keeps the music buttons.)
 */
internal object DrawnBriefs {
    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

    /** A row; [short] is its title when the whole one doesn't fit. */
    private data class Line(val icon: String, val mc: String?, val title: String, val sub: String?, val tap: String?, val short: String? = null)

    private fun greeting(hour: Int) = when (hour) {
        in 5..11 -> "Good morning"
        in 12..16 -> "Good afternoon"
        in 17..21 -> "Good evening"
        else -> "Good night"
    }

    private fun lines(s: Spec): List<Line> = buildList {
        s.v("weather.temp")?.let { add(Line("sun", s.v("weather.mc"), "$it · ${s.v("weather.condition") ?: ""}".trimEnd(' ', '·'), s.v("weather.outlook"), "weather", short = it)) }
        if (s.v("calendar.later") != null) s.v("calendar.1")?.let { add(Line("calendar", null, it, s.v("calendar.1.when"), "{calendar.1.link}")) }
        else s.v("calendar.tomorrow")?.let { add(Line("calendar", null, it, "Tomorrow " + (s.v("calendar.tomorrow.when") ?: ""), "calendar")) }
        s.v("traffic.commute")?.let { t ->
            val to = s.v("traffic.to")
            add(Line("car", null, if (to != null) "$t to $to" else "$t drive", s.v("traffic.delay")?.let { d -> if (d.startsWith("+")) "$d in traffic" else d } ?: "Clear roads", "commute"))
        }
        s.v("health.charge")?.let { add(Line("bolt", null, "Charge $it", s.v("health.charge.label"), "health")) }
        s.v("health.stepsLeft.text")?.let { add(Line("steps", null, it, s.v("health.steps")?.let { n -> "$n steps so far" }, "health")) }
        s.v("calendar.2")?.let { add(Line("calendar", null, it, s.v("calendar.2.when"), "{calendar.2.link}")) }
    }

    /** A line's icon: the weather picture, or a tinted icon in a soft disc of the accent. */
    private fun mark(c: Canvas, s: Spec, line: Line, cx: Float, cy: Float, r: Float) {
        line.mc?.let { mc ->
            s.picture(mc)?.let { bmp ->
                val size = r * 2.6f
                c.drawBitmap(bmp, null, RectF(cx - size / 2, cy - size / 2, cx + size / 2, cy + size / 2), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
                return
            }
        }
        c.drawCircle(cx, cy, r, fill(DrawnArt.withAlpha(s.accent, 0x2E)))
        s.icon(line.icon)?.let { bmp ->
            val size = r * 1.1f
            c.drawBitmap(bmp, null, RectF(cx - size / 2, cy - size / 2, cx + size / 2, cy + size / 2), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = PorterDuffColorFilter(s.accent, PorterDuff.Mode.SRC_IN)
            })
        }
    }

    fun briefingList(c: Canvas, s: Spec, pen: Pen) {
        val w = s.wDp.toFloat()
        val h = s.hDp.toFloat()
        val p = if (w < 150 || h < 130) 16f else 20f
        val list = lines(s)
        if (h < 130) {
            // One strip: the weather, then the next thing.
            val temp = s.v("weather.temp") ?: "--"
            val sky = 40f
            s.v("weather.mc")?.let { mc -> s.picture(mc)?.let { c.drawBitmap(it, null, RectF(p - 6, h / 2 - sky / 2, p - 6 + sky, h / 2 + sky / 2), Paint(Paint.FILTER_BITMAP_FLAG)) } }
            val x = p + sky - 2
            pen.text(c, temp, x, h / 2 + pen.capHalf(28f, true), 28f, s.ink, Weight.Bold)
            val after = x + pen.width(temp, 28f, Weight.Bold) + 12
            val next = list.firstOrNull { it.icon != "sun" }
            val text = next?.title ?: s.v("weather.outlook")
            if (text != null && w - p - after > 50) pen.text(c, pen.fit(text, w - p - after, 15f, Weight.Medium), after, h / 2 + pen.capHalf(15f, false), 15f, s.sub, Weight.Medium)
            return
        }
        val now = LocalDateTime.now()
        // The giant day number top left, the weekday and the greeting beside it, on its baseline.
        val big = if (h >= 300 && w >= 250) 72f else 56f
        val day = now.dayOfMonth.toString()
        val bigBase = p + pen.capHeight(big, true)
        pen.text(c, day, p - 2, bigBase, big, s.ink, Weight.Bold)
        val bx = p - 2 + pen.width(day, big, Weight.Bold) + 12
        val bw = w - p - bx
        pen.text(c, pen.fit(now.format(DateTimeFormatter.ofPattern(if (bw >= 90) "EEEE" else "EEE", Locale.getDefault())), bw, 17f, Weight.Bold), bx, bigBase - pen.lineHeight(15f) - 2, 17f, s.ink, Weight.Bold)
        // "Good evening", or just "Evening" when that doesn't fit.
        val hello = greeting(now.hour).let { g -> if (pen.width(g, 15f, Weight.Regular) <= bw) g else g.substringAfter(' ').replaceFirstChar { it.uppercase() } }
        pen.text(c, pen.fit(hello, bw, 15f, Weight.Regular), bx, bigBase, 15f, s.sub, Weight.Regular)
        var y = bigBase + 20
        // The rows: two columns when wide and short, else one.
        val twoCols = w >= 300 && h < 280
        val r = 16f
        val rowH = maxOf(2 * r, pen.lineHeight(15f) + 2 + pen.lineHeight(13f))
        val gap = 12f
        val colW = if (twoCols) (w - 2 * p - 16) / 2 else w - 2 * p
        val perCol = maxOf(0, ((h - p - y + gap) / (rowH + gap)).toInt())
        list.take(perCol * (if (twoCols) 2 else 1)).forEachIndexed { i, line ->
            val col = if (twoCols) i / perCol else 0
            val row = if (twoCols) i % perCol else i
            val left = p + col * (colW + 16)
            val top = y + row * (rowH + gap)
            val cy = top + rowH / 2
            mark(c, s, line, left + r, cy, r)
            val tx = left + 2 * r + 10
            val tw = left + colW - tx
            val title = if (line.short != null && pen.width(line.title, 15f, Weight.Bold) > tw) line.short else line.title
            if (line.sub != null) {
                val titleBase = cy - 1
                pen.text(c, pen.fit(title, tw, 15f, Weight.Bold), tx, titleBase, 15f, s.ink, Weight.Bold)
                pen.text(c, pen.fit(line.sub, tw, 13f, Weight.Regular), tx, titleBase + 3 + pen.ascent(13f), 13f, s.sub, Weight.Regular)
            } else pen.text(c, pen.fit(title, tw, 15f, Weight.Bold), tx, cy + pen.capHalf(15f, true), 15f, s.ink, Weight.Bold)
            s.tap(RectF(left - 4, top - 4, left + colW + 4, top + rowH + 4), line.tap)
        }
    }

    /** False when the stack shouldn't be drawn now (music playing with no event soon: its own layout has the buttons). */
    fun drawsSmartStack(s: Spec) = !(s.v("music.playing") != null && s.v("calendar.soon") == null)

    fun smartStack(c: Canvas, s: Spec, pen: Pen) {
        if (s.v("calendar.soon") == null) {
            DrawnWeather.forecast(c, s, pen)
            return
        }
        val w = s.wDp.toFloat()
        val h = s.hDp.toFloat()
        val p = if (w < 150 || h < 130) 16f else 20f
        val title = s.v("calendar.1") ?: "Next event"
        // Wide and short: the event on the left, what comes after it on the right.
        val wide = w >= 300 && h < 280
        val colR = if (wide) w * 0.55f - 8 else w - p
        val labelBase = p + pen.capHeight(15f, false)
        // "in 25 min" in the accent, with a dot that says it's coming up.
        c.drawCircle(p + 5, labelBase - pen.capHeight(15f, false) / 2, 5f, fill(s.accent))
        pen.text(c, s.v("calendar.soon.in") ?: "Soon", p + 16, labelBase, 15f, s.accent, Weight.Bold)
        var y = labelBase + 10
        val size = if (h < 130) 17f else 20f
        val lines = if (h >= 150) 2 else 1
        var rest = title
        repeat(lines) { n ->
            if (rest.isEmpty()) return@repeat
            val fitted = if (n == lines - 1) pen.fit(rest, colR - p, size, Weight.Bold) else {
                val words = rest.split(' ')
                var k = words.size
                while (k > 1 && pen.width(words.take(k).joinToString(" "), size, Weight.Bold) > colR - p) k--
                pen.fit(words.take(k).joinToString(" "), colR - p, size, Weight.Bold)
            }
            y += pen.lineHeight(size)
            pen.text(c, fitted, p, y - pen.descent(size), size, s.ink, Weight.Bold)
            rest = rest.removePrefix(fitted).trim().takeIf { !fitted.endsWith("…") } ?: ""
        }
        val where = s.v("calendar.1.where")
        val time = s.v("calendar.1.time") ?: s.v("calendar.1.when")
        listOfNotNull(time, where).take(if (h >= 130) 2 else 1).forEach {
            y += 2 + pen.lineHeight(15f)
            pen.text(c, pen.fit(it, colR - p, 15f, Weight.Regular), p, y - pen.descent(15f), 15f, s.sub, Weight.Regular)
        }
        s.tap(RectF(0f, 0f, colR + 4, y + 8), "{calendar.1.link}")
        // Tall: what comes after.
        if (wide) DrawnCalendar.after(c, s, pen, w * 0.55f + 8, p + 4, w - p, h - p, rule = false)
        else if (h >= 300) {
            // Tall: the giant date at the bottom, and what comes after the event above it when there's room.
            val big = 72f
            val now = LocalDateTime.now()
            val dayBase = h - p - pen.lineHeight(15f) - 4
            pen.text(c, now.dayOfMonth.toString(), p - 2, dayBase, big, s.ink, Weight.Bold)
            pen.text(c, now.format(DateTimeFormatter.ofPattern("EEEE", Locale.getDefault())), p, h - p - pen.descent(15f), 15f, s.ink, Weight.Bold)
            val dateTop = dayBase - pen.capHeight(big, true) - 16
            if (dateTop - y > 70) DrawnCalendar.after(c, s, pen, p, y + 20, w - p, dateTop)
        } else if (h - p - y > 70) DrawnCalendar.after(c, s, pen, p, y + 20, w - p, h - p)
    }
}
