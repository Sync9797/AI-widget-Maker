package com.sidequest.widgetmaker.widget

import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import com.sidequest.widgetmaker.widget.DrawnArt.Pen
import com.sidequest.widgetmaker.widget.DrawnArt.Spec
import com.sidequest.widgetmaker.widget.DrawnArt.Weight
import com.sidequest.widgetmaker.widget.DrawnArt.v
import kotlin.math.max
import kotlin.math.min

/**
 * Drawn "Crypto ticker", "Commute", "Local news" and "Nearby events" (see [DrawnArt]). Each starts with a quiet
 * label and its icon, then its one big thing (the price, the minutes, the lead headline or event), then rows. Up and
 * down are green and red with an arrow, not color alone; a drive's lane goes green, amber or red with its delay.
 */
internal object DrawnFeeds {
    private const val UP = 0xFF1FA463.toInt()
    private const val DOWN = 0xFFE5484D.toInt()
    private const val AMBER = 0xFFF2A100.toInt()

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    private fun pad(s: Spec) = if (s.wDp < 150 || s.hDp < 130) 16f else 20f

    /** The label: a tinted icon and words, top left. Returns the baseline. */
    private fun label(c: Canvas, s: Spec, pen: Pen, icon: String, text: String, p: Float, width: Float): Float {
        val base = p + pen.capHeight(15f, false)
        val mid = base - pen.capHeight(15f, false) / 2
        s.icon(icon)?.let { bmp ->
            c.drawBitmap(bmp, null, RectF(p, mid - 9, p + 18, mid + 9), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = PorterDuffColorFilter(s.accent, PorterDuff.Mode.SRC_IN)
            })
        }
        pen.text(c, pen.fit(text, width - 24, 15f, Weight.Medium), p + 24, base, 15f, s.sub, Weight.Medium)
        return base
    }

    private fun trend(text: String?) = when {
        text == null -> null
        Regex("^\\s*\\+\\d").containsMatchIn(text) -> true
        Regex("^\\s*[-−]\\d").containsMatchIn(text) -> false
        else -> null
    }

    /** A change like "+2.4%" with an arrow, green or red; ends at [right]. Returns its width. */
    private fun change(c: Canvas, s: Spec, pen: Pen, text: String, right: Float, base: Float, size: Float): Float {
        val up = trend(text)
        val color = when (up) { true -> UP; false -> DOWN; null -> s.sub }
        val shown = (if (up == true) "▲ " else if (up == false) "▼ " else "") + text.trimStart('+', '-', '−')
        pen.textEnd(c, shown, right, base, size, color, Weight.Bold)
        return pen.width(shown, size, Weight.Bold)
    }

    // ---- Crypto ----

    fun crypto(c: Canvas, s: Spec, pen: Pen) {
        val w = s.wDp.toFloat()
        val h = s.hDp.toFloat()
        val p = pad(s)
        val price = s.v("crypto.BTC.price") ?: "--"
        val ch = s.v("crypto.BTC.change")
        if (h < 130) {
            // One strip: "BTC" and the change on top, the price under it, as wide as it likes.
            val top = h / 2 - 10
            pen.text(c, "BTC", p, top, 13f, s.sub, Weight.Bold)
            ch?.let { change(c, s, pen, it, w - p, top, 13f) }
            pen.text(c, pen.fit(price, w - 2 * p, 28f, Weight.Bold), p - 1, top + 6 + pen.capHeight(28f, true), 28f, s.ink, Weight.Bold)
            return
        }
        val wide = w >= 300 && h < 280
        val leftW = if (wide) w * 0.5f - p else w - 2 * p
        val labelBase = label(c, s, pen, "coin", "Bitcoin", p, leftW)
        ch?.let { change(c, s, pen, it, p + leftW, labelBase, 15f) }
        val hero = if (pen.width(price, 48f, Weight.Bold) <= leftW && h >= 150) 48f else 34f
        val heroBase = labelBase + 10 + pen.capHeight(hero, true)
        pen.text(c, pen.fit(price, leftW, hero, Weight.Bold), p - 1, heroBase, hero, s.ink, Weight.Bold)
        val others = listOf("ETH" to "Ethereum", "SOL" to "Solana", "XRP" to "XRP").mapNotNull { (sym, name) -> s.v("crypto.$sym.price")?.let { Triple(sym, name, it) } }
        val left = if (wide) w * 0.5f + 12 else p
        var y = if (wide) p else heroBase + 22
        val rowH = 34f
        for ((sym, name, pr) in others) {
            if (y + rowH > h - p + 6) break
            if (!wide || y > p) c.drawRect(left, y, w - p, y + 1f, fill(s.track))
            val base = y + rowH / 2 + pen.capHalf(15f, true) + 1
            val label = if (w - p - left >= 200) name else sym
            pen.text(c, label, left, base, 15f, s.ink, Weight.Bold)
            val cw = s.v("crypto.$sym.change")?.let { change(c, s, pen, it, w - p, base, 13f) } ?: 0f
            // The price between them, only when it fits with room to spare.
            val room = w - p - cw - 12 - (left + pen.width(label, 15f, Weight.Bold) + 10)
            if (pen.width(pr, 15f, Weight.Medium) <= room) pen.textEnd(c, pr, w - p - cw - 12, base, 15f, s.sub, Weight.Medium)
            y += rowH
        }
    }

    // ---- Commute ----

    fun commute(c: Canvas, s: Spec, pen: Pen) {
        val w = s.wDp.toFloat()
        val h = s.hDp.toFloat()
        val p = pad(s)
        val time = s.v("traffic.commute")
        val delay = s.v("traffic.delay")
        val late = delay?.let { Regex("\\d+").find(it)?.value?.toIntOrNull() } ?: 0
        val lane = when { time == null -> s.track; late >= 15 -> DOWN; late > 0 -> AMBER; else -> UP }
        val status = when { time == null -> "Set your trip in Settings"; delay != null && delay.startsWith("+") -> "$delay in traffic"; delay != null -> delay; else -> "Clear roads" }
        if (h < 130) {
            pen.text(c, time ?: "--", p, h / 2 + pen.capHalf(28f, true), 28f, s.ink, Weight.Bold)
            val x = p + pen.width(time ?: "--", 28f, Weight.Bold) + 12
            pen.text(c, pen.fit(s.v("traffic.to")?.let { "to $it" } ?: "", w - p - x, 15f, Weight.Medium), x, h / 2 - 4, 15f, s.sub, Weight.Medium)
            pen.text(c, pen.fit(status, w - p - x, 13f, Weight.Bold), x, h / 2 + 4 + pen.ascent(13f), 13f, if (lane == s.track) s.sub else lane, Weight.Bold)
            return
        }
        val to = s.v("traffic.to")
        val labelBase = label(c, s, pen, "car", if (to != null) "To $to" else "Drive", p, w - 2 * p - if (w >= 250) 60 else 0)
        s.v("traffic.distance")?.let { if (w >= 250) pen.textEnd(c, it, w - p, labelBase, 15f, s.sub, Weight.Regular) }
        val hero = 48f
        val heroBase = labelBase + 10 + pen.capHeight(hero, true)
        val heroText = time ?: "--"
        // "24 min": the number big, the unit smaller beside it.
        val num = heroText.substringBefore(' ')
        val unit = heroText.substringAfter(' ', "")
        val numSize = if (pen.width(heroText, hero, Weight.Bold) > w - 2 * p) 34f else hero
        pen.text(c, num, p - 1, heroBase, numSize, s.ink, Weight.Bold)
        if (unit.isNotEmpty()) pen.text(c, pen.fit(unit, w - p - (p + pen.width(num, numSize, Weight.Bold) + 6), 20f, Weight.Bold), p + pen.width(num, numSize, Weight.Bold) + 6, heroBase, 20f, s.sub, Weight.Bold)
        var y = heroBase + 8 + pen.lineHeight(15f)
        pen.text(c, pen.fit(status, w - 2 * p, 15f, Weight.Bold), p, y - pen.descent(15f), 15f, if (lane == s.track) s.sub else lane, Weight.Bold)
        // The lane: from a dot (here) to a pin (there), colored by the traffic.
        if (h - p - y >= 30) {
            val ly = y + 18
            val l = p + 6
            val r = w - p - 6
            c.drawRoundRect(l, ly - 3, r, ly + 3, 3f, 3f, fill(DrawnArt.withAlpha(lane, 0x55)))
            c.drawRoundRect(l, ly - 3, l + (r - l) * 0.72f, ly + 3, 3f, 3f, fill(lane))
            c.drawLine(l + (r - l) * 0.72f, ly, r, ly, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = lane; strokeWidth = 2f; pathEffect = DashPathEffect(floatArrayOf(4f, 4f), 0f) })
            c.drawCircle(l, ly, 6f, fill(s.ink))
            c.drawCircle(l, ly, 3f, fill(0xFFFFFFFF.toInt()))
            c.drawCircle(r, ly, 7f, fill(s.accent))
            s.icon("pin")?.let { bmp ->
                c.drawBitmap(bmp, null, RectF(r - 5, ly - 5, r + 5, ly + 5), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                    colorFilter = PorterDuffColorFilter(0xFFFFFFFF.toInt(), PorterDuff.Mode.SRC_IN)
                })
            }
            y = ly + 16
        }
        // Tall: the next event, then the weather.
        if (h - p - y > 60) {
            s.v("calendar.1")?.let { ev ->
                y += 12
                c.drawRect(p, y, w - p, y + 1f, fill(s.track))
                y += 12
                val tb = y + pen.ascent(15f)
                pen.text(c, pen.fit(ev, w - 2 * p, 15f, Weight.Bold), p, tb, 15f, s.ink, Weight.Bold)
                s.v("calendar.1.when")?.let { pen.text(c, pen.fit(it, w - 2 * p, 13f, Weight.Regular), p, tb + pen.descent(15f) + 2 + pen.ascent(13f), 13f, s.sub, Weight.Regular) }
                s.tap(RectF(p - 4, y - 4, w - p + 4, y + pen.lineHeight(15f) + pen.lineHeight(13f) + 6), "{calendar.1.link}")
                y += pen.lineHeight(15f) + 2 + pen.lineHeight(13f)
            }
        }
        if (h - p - y > 50) {
            s.v("weather.temp")?.let { t ->
                y += 12
                c.drawRect(p, y, w - p, y + 1f, fill(s.track))
                y += 10
                val sky = 32f
                s.v("weather.mc")?.let { mc -> s.picture(mc)?.let { c.drawBitmap(it, null, RectF(p - 4, y, p - 4 + sky, y + sky), Paint(Paint.FILTER_BITMAP_FLAG)) } }
                val base = y + sky / 2 + pen.capHalf(15f, true)
                pen.text(c, pen.fit("$t · ${s.v("weather.condition") ?: ""}".trimEnd(' ', '·'), w - 2 * p - sky, 15f, Weight.Bold), p + sky + 4, base, 15f, s.ink, Weight.Bold)
                s.tap(RectF(p - 4, y - 4, w - p + 4, y + sky + 4), "weather")
            }
        }
    }

    // ---- Headlines and events ----

    private data class Item(val title: String, val meta: String?, val extra: String?, val link: String)

    private fun items(s: Spec, key: String) = (1..6).mapNotNull { n ->
        s.v("$key.$n")?.let {
            if (key == "news") Item(it, s.v("news.$n.source"), null, "{news.$n.link}")
            else Item(it, s.v("events.$n.when"), s.v("events.$n.venue"), "{events.$n.link}")
        }
    }

    /** A small tile with the first word of when ("Sat", "Today"), for event rows. */
    private fun dayTile(c: Canvas, s: Spec, pen: Pen, whenText: String?, x: Float, cy: Float, size: Float) {
        val word = whenText?.substringBefore(' ')?.take(5) ?: return
        val r = RectF(x, cy - size / 2, x + size, cy + size / 2)
        c.drawRoundRect(r, 10f, 10f, fill(DrawnArt.withAlpha(s.accent, 0x2E)))
        val ts = if (word.length > 3) 11f else 13f
        pen.textCenter(c, word, r.centerX(), cy + pen.capHalf(ts, true), ts, s.accent, Weight.Bold)
    }

    private fun list(c: Canvas, s: Spec, pen: Pen, key: String, icon: String, title: String, empty: String) {
        val w = s.wDp.toFloat()
        val h = s.hDp.toFloat()
        val p = pad(s)
        val all = items(s, key)
        val events = key == "events"
        if (h < 130) {
            val first = all.firstOrNull()
            val tile = if (events && first != null) 40f else 0f
            if (tile > 0) dayTile(c, s, pen, first?.meta, p, h / 2, tile)
            val tx = p + if (tile > 0) tile + 12 else 0f
            pen.text(c, pen.fit(first?.title ?: empty, w - p - tx, 15f, Weight.Bold), tx, h / 2 - 2, 15f, if (first != null) s.ink else s.sub, Weight.Bold)
            first?.meta?.let { pen.text(c, pen.fit(it, w - p - tx, 13f, Weight.Medium), tx, h / 2 + 2 + pen.ascent(13f), 13f, s.accent, Weight.Medium) }
            first?.let { s.tap(RectF(0f, 0f, w, h), it.link) }
            return
        }
        val labelBase = label(c, s, pen, icon, title, p, w - 2 * p)
        if (all.isEmpty()) {
            pen.text(c, empty, p, labelBase + 30, 15f, s.sub, Weight.Regular)
            return
        }
        val wide = w >= 300 && h < 280
        val leadW = if (wide) w * 0.52f - p else w - 2 * p
        // The lead: big and bold, its meta in the accent, then the extra (a venue) soft.
        val lead = all.first()
        val size = if (events) 20f else 17f
        var y = labelBase + 12
        val lines = when { h < 150 -> 1; h >= 300 || wide -> 3; else -> 2 }
        DrawnCalendar.wrap(pen, lead.title, leadW, size, lines).forEach { line -> y += pen.lineHeight(size); pen.text(c, line, p, y - pen.descent(size), size, s.ink, Weight.Bold) }
        lead.meta?.let { y += 4 + pen.lineHeight(15f); pen.text(c, pen.fit(it, leadW, 15f, Weight.Medium), p, y - pen.descent(15f), 15f, s.accent, Weight.Medium) }
        lead.extra?.takeIf { h >= 170 }?.let { y += 2 + pen.lineHeight(15f); pen.text(c, pen.fit(it, leadW, 15f, Weight.Regular), p, y - pen.descent(15f), 15f, s.sub, Weight.Regular) }
        s.tap(RectF(p - 4, labelBase + 8, p + leadW + 4, y + 6), lead.link)
        // The rest: beside the lead when wide, else under it, ruled.
        val left = if (wide) w * 0.52f + 12 else p
        var top = if (wide) labelBase + 12 else y + 16
        val tile = if (events) 40f else 0f
        val rowH = max(tile, pen.lineHeight(15f) + 2 + pen.lineHeight(13f))
        for ((i, item) in all.drop(1).withIndex()) {
            val rule = if (!wide || i > 0) 12f else 0f
            if (top + rule + rowH > h - p + 2) break
            if (rule > 0) { c.drawRect(left, top, w - p, top + 1f, fill(s.track)); top += rule }
            val cy = top + rowH / 2
            if (tile > 0) dayTile(c, s, pen, item.meta, left, cy, tile)
            val tx = left + if (tile > 0) tile + 12 else 0f
            val tw = w - p - tx
            pen.text(c, pen.fit(item.title, tw, 15f, Weight.Bold), tx, cy - 1, 15f, s.ink, Weight.Bold)
            val meta = if (events) listOfNotNull(item.meta?.substringAfter(' ', "")?.takeIf { it.isNotBlank() }, item.extra).joinToString(" · ") else item.meta
            meta?.takeIf { it.isNotBlank() }?.let { pen.text(c, pen.fit(it, tw, 13f, Weight.Regular), tx, cy + 3 + pen.ascent(13f), 13f, s.sub, Weight.Regular) }
            s.tap(RectF(left - 4, top - 4, w - p + 4, top + rowH + 4), item.link)
            top += rowH + 12
        }
    }

    fun news(c: Canvas, s: Spec, pen: Pen) = list(c, s, pen, "news", "news", "Local news", "No headlines yet")

    fun events(c: Canvas, s: Spec, pen: Pen) = list(c, s, pen, "events", "ticket", "Near you", "Nothing nearby yet")
}
