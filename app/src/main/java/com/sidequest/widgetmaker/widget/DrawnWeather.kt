package com.sidequest.widgetmaker.widget

import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import com.sidequest.widgetmaker.widget.DrawnArt.Pen
import com.sidequest.widgetmaker.widget.DrawnArt.Spec
import com.sidequest.widgetmaker.widget.DrawnArt.Weight
import com.sidequest.widgetmaker.widget.DrawnArt.v
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

/**
 * Drawn weather widgets (see [DrawnArt]): "Weather forecast" and "Weather gauge". Full-color weather pictures
 * (the Meteocons the app ships, as a still), the temperature as the hero, and the hours and days laid out like a
 * phone's own weather widget: a row of hours, and days as low-to-high bars on one shared scale.
 */
internal object DrawnWeather {
    /** Cool to warm, for temperature bars and the gauge, through a bright yellow so the middle never goes grey. */
    private const val COOL = 0xFF36C5F0.toInt()
    private const val MILD = 0xFFFFD23F.toInt()
    private const val WARM = 0xFFFF8C42.toInt()

    private fun warmth(x0: Float, x1: Float) = LinearGradient(x0, 0f, x1, 0f, intArrayOf(COOL, MILD, WARM), floatArrayOf(0f, 0.6f, 1f), Shader.TileMode.CLAMP)

    private fun pad(s: Spec) = if (s.wDp < 150 || s.hDp < 130) 16f else 20f

    private fun deg(text: String?) = text?.filter { it.isDigit() || it == '-' }?.toIntOrNull()

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

    /** The weather picture [mc] (a Meteocons name) [size] across with its top left at ([x], [y]). */
    private fun sky(c: Canvas, s: Spec, mc: String?, x: Float, y: Float, size: Float) {
        val bmp = mc?.let(s.picture) ?: s.picture("partly_cloudy_day") ?: return
        // The pictures have wide margins of their own: drawn a third bigger, centered on their slot.
        val grow = size * 0.17f
        c.drawBitmap(bmp, null, RectF(x - grow, y - grow, x + size + grow, y + size + grow), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
    }

    /** A pin, for the place. */
    private fun pin(c: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
        val r = size * 0.3f
        val p = android.graphics.Path().apply {
            addCircle(cx, cy - size * 0.12f, r, android.graphics.Path.Direction.CW)
            moveTo(cx - r * 0.85f, cy - size * 0.02f); lineTo(cx, cy + size * 0.45f); lineTo(cx + r * 0.85f, cy - size * 0.02f); close()
        }
        c.drawPath(p, fill(color))
        c.drawCircle(cx, cy - size * 0.12f, r * 0.4f, fill(0xFFFFFFFF.toInt()))
    }

    /** Hours as equal columns from [left] to [right]: time, picture, temperature. Returns the height used. */
    private fun hours(c: Canvas, s: Spec, pen: Pen, count: Int, left: Float, top: Float, right: Float): Float {
        val slot = (right - left) / count
        val icon = 30f
        (1..count).forEach { n ->
            val cx = left + slot * (n - 1) + slot / 2
            val time = s.v("weather.h$n.time") ?: return@forEach
            pen.textCenter(c, time, cx, top + pen.ascent(13f), 13f, s.sub, Weight.Regular)
            sky(c, s, s.v("weather.h$n.mc"), cx - icon / 2, top + pen.lineHeight(13f) + 2, icon)
            pen.textCenter(c, s.v("weather.h$n.temp") ?: "", cx, top + pen.lineHeight(13f) + icon + 4 + pen.ascent(15f), 15f, s.ink, Weight.Medium)
        }
        return pen.lineHeight(13f) + icon + 4 + pen.lineHeight(15f)
    }

    /** One day per row: name, picture, low, a bar from low to high on the days' shared scale, high. */
    private fun days(c: Canvas, s: Spec, pen: Pen, left: Float, top: Float, right: Float, bottom: Float) {
        val list = (1..6).mapNotNull { n ->
            val day = s.v("weather.d$n.day") ?: return@mapNotNull null
            Triple(day, s.v("weather.d$n.mc"), deg(s.v("weather.d$n.low")) to deg(s.v("weather.d$n.high")))
        }.filter { it.third.first != null && it.third.second != null }
        if (list.isEmpty()) return
        val rowH = 30f
        val shown = list.take(max(1, ((bottom - top) / rowH).toInt()))
        val lo = shown.minOf { it.third.first!! }
        val hi = max(lo + 1, shown.maxOf { it.third.second!! })
        val dayW = 44f
        val tempW = pen.width("100°", 15f, Weight.Medium)
        shown.forEachIndexed { i, (day, mc, range) ->
            val mid = top + rowH * i + rowH / 2
            val base = mid + pen.capHalf(15f, false)
            pen.text(c, day.take(3), left, base, 15f, s.ink, Weight.Medium)
            sky(c, s, mc, left + dayW, mid - 12, 24f)
            val barL = left + dayW + 32 + tempW
            val barR = right - tempW - 8
            if (barR - barL < 40) {
                // Too narrow for a bar: low and high side by side at the end.
                pen.textEnd(c, "${range.second}°", right, base, 15f, s.ink, Weight.Medium)
                pen.textEnd(c, "${range.first}°", right - tempW - 6, base, 15f, s.sub, Weight.Regular)
                return@forEachIndexed
            }
            pen.textEnd(c, "${range.first}°", barL - 8, base, 15f, s.sub, Weight.Regular)
            pen.text(c, "${range.second}°", barR + 8, base, 15f, s.ink, Weight.Medium)
            run {
                val r = RectF(barL, mid - 3, barR, mid + 3)
                c.drawRoundRect(r, 3f, 3f, fill(s.track))
                val a = barL + (barR - barL) * (range.first!! - lo) / (hi - lo)
                val b = barL + (barR - barL) * (range.second!! - lo) / (hi - lo)
                c.drawRoundRect(RectF(a, mid - 3, max(a + 6, b), mid + 3), 3f, 3f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    shader = warmth(barL, barR)
                })
            }
        }
    }

    // ---- Forecast ----

    fun forecast(c: Canvas, s: Spec, pen: Pen) {
        val p = pad(s)
        val w = s.wDp.toFloat()
        val h = s.hDp.toFloat()
        val temp = s.v("weather.temp") ?: "—"
        val condition = s.v("weather.event") ?: s.v("weather.condition")
        val hiLo = listOfNotNull(s.v("weather.high")?.let { "H $it" }, s.v("weather.low")?.let { "L $it" }).joinToString("  ")
        val mc = s.v("weather.mc")
        if (h < 130) {
            val icon = min(44f, h - 2 * p + 12)
            sky(c, s, mc, p - 4, h / 2 - icon / 2, icon)
            val x = p + icon + 4
            val base = h / 2 + pen.capHalf(28f, true)
            pen.text(c, temp, x, base, 28f, s.ink, Weight.Bold)
            val after = x + pen.width(temp, 28f, Weight.Bold) + 12
            val endW = if (w >= 300 && hiLo.isNotEmpty()) pen.width(hiLo, 15f, Weight.Regular) + 12 else 0f
            condition?.let { if (w - p - after - endW >= 70) pen.text(c, pen.fit(it, w - p - after - endW, 15f, Weight.Regular), after, h / 2 + pen.capHalf(15f, false), 15f, s.sub, Weight.Regular) }
            if (endW > 0) pen.textEnd(c, hiLo, w - p, h / 2 + pen.capHalf(15f, false), 15f, s.sub, Weight.Regular)
            return
        }
        val wide = w >= 300
        // Top: the place, then the temperature big with the sky beside it.
        val labelBase = p + pen.capHeight(15f, false)
        pin(c, p + 6, labelBase - pen.capHeight(15f, false) / 2, 14f, s.sub)
        s.v("weather.place")?.let { pen.text(c, pen.fit(it, w / (if (wide) 2 else 1) - p - 20, 15f, Weight.Medium), p + 18, labelBase, 15f, s.sub, Weight.Medium) }
        val heroSize = if (h >= 170 || !wide) 48f else 34f
        val heroBase = labelBase + 10 + pen.capHeight(heroSize, true)
        pen.text(c, temp, p, heroBase, heroSize, s.ink, Weight.Bold)
        val skySize = if (wide) heroSize + 8 else 60f
        if (wide) sky(c, s, mc, p + pen.width(temp, heroSize, Weight.Bold) + 6, heroBase - pen.capHeight(heroSize, true) / 2 - skySize / 2, skySize)
        else sky(c, s, mc, w - p - skySize + 6, p - 6, skySize)
        var y = heroBase + 8
        val leftW = if (wide) w * 0.42f else w - 2 * p
        condition?.let { y += pen.lineHeight(15f); pen.text(c, pen.fit(it, leftW, 15f, Weight.Medium), p, y - pen.descent(15f), 15f, s.ink, Weight.Medium) }
        if (hiLo.isNotEmpty()) { y += pen.lineHeight(15f); pen.text(c, hiLo, p, y - pen.descent(15f), 15f, s.sub, Weight.Regular) }
        if (wide && h < 280) {
            // Wide: the next hours on the right.
            val left = w * 0.42f + p
            val used = hoursHeight(pen)
            hours(c, s, pen, if (w >= 420) 5 else 4, left, (h - used) / 2, w - p)
            return
        }
        // Tall and large: the hours, then the days as bars.
        var top = y + 16
        if (h - p - top >= hoursHeight(pen)) {
            top += hours(c, s, pen, if (wide) 5 else 3, p, top, w - p) + 12
        }
        if (h - p - top >= 30) days(c, s, pen, p, top, w - p, h - p)
    }

    private fun hoursHeight(pen: Pen) = pen.lineHeight(13f) + 28 + 4 + pen.lineHeight(15f)

    // ---- Gauge ----

    fun gauge(c: Canvas, s: Spec, pen: Pen) {
        val p = pad(s)
        val w = s.wDp.toFloat()
        val h = s.hDp.toFloat()
        val temp = s.v("weather.temp") ?: "—"
        val now = deg(temp)
        val lo = deg(s.v("weather.low"))
        val hi = deg(s.v("weather.high"))
        val f = if (now != null && lo != null && hi != null && hi > lo) ((now - lo).toFloat() / (hi - lo)).coerceIn(0f, 1f) else 0.5f
        if (h < 130) {
            val d = h - 2 * p + 8
            arc(c, s, p + d / 2, h / 2 + 2, d, 6f, f)
            val x = p + d + 12
            pen.text(c, temp, x, h / 2 - 2, 28f, s.ink, Weight.Bold)
            s.v("weather.condition")?.let { pen.text(c, pen.fit(it, w - p - x, 13f, Weight.Regular), x, h / 2 + 4 + pen.ascent(13f), 13f, s.sub, Weight.Regular) }
            return
        }
        val labelBase = p + pen.capHeight(15f, false)
        sky(c, s, s.v("weather.mc"), p - 4, labelBase - 13, 22f)
        s.v("weather.condition")?.let { pen.text(c, pen.fit(it, w - 2 * p - 22, 15f, Weight.Medium), p + 22, labelBase, 15f, s.sub, Weight.Medium) }
        s.v("weather.rain")?.let { r -> if (w >= 250) pen.textEnd(c, "Rain $r", w - p, labelBase, 15f, s.sub, Weight.Regular) }
        val wide = w >= 300 && h < 280
        val hoursH = if (h >= 250 && !wide) hoursHeight(pen) + 16 else 0f
        val top = labelBase + 12
        val bottom = h - p - hoursH
        // The gauge as big as fits, open at the bottom where the low and high sit; wide, the hours beside it.
        val gaugeW = if (wide) w * 0.45f - p else w - 2 * p
        val d = min(min(gaugeW, (bottom - top) * 1.2f), 200f)
        val cx = if (wide) p + gaugeW / 2 else w / 2
        if (wide) hours(c, s, pen, if (w >= 420) 5 else 4, w * 0.45f + 8, top + (bottom - top - hoursHeight(pen)) / 2, w - p)
        val cy = top + d / 2
        val stroke = max(10f, d * 0.09f)
        arc(c, s, cx, cy, d, stroke, f)
        val size = if (d >= 150) 48f else 34f
        pen.textCenter(c, temp, cx + size * 0.08f, cy + pen.capHalf(size, true), size, s.ink, Weight.Bold)
        // Low and high under the arc's open ends.
        val endY = cy + d / 2 * sin(Math.toRadians(30.0)).toFloat() + stroke + pen.capHeight(13f, false) + 4
        val endX = d / 2 * cos(Math.toRadians(30.0)).toFloat()
        s.v("weather.low")?.let { pen.textCenter(c, it, cx - endX, min(endY, bottom), 13f, s.sub, Weight.Regular) }
        s.v("weather.high")?.let { pen.textCenter(c, it, cx + endX, min(endY, bottom), 13f, s.sub, Weight.Regular) }
        if (hoursH > 0) hours(c, s, pen, if (w >= 250) 5 else 3, p, h - p - hoursHeight(pen), w - p)
    }

    /** A 240° arc [d] across centered on ([cx], [cy]): the track, cool to warm up to [f], and a dot at now. */
    private fun arc(c: Canvas, s: Spec, cx: Float, cy: Float, d: Float, stroke: Float, f: Float) {
        val r = d / 2 - stroke / 2
        val oval = RectF(cx - r, cy - r, cx + r, cy + r)
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = stroke; strokeCap = Paint.Cap.ROUND }
        c.drawArc(oval, 150f, 240f, false, line.apply { color = s.track })
        c.drawArc(oval, 150f, max(1f, 240f * f), false, Paint(line).apply {
            // Opaque, so the gradient isn't faded by the track's see-through color.
            color = 0xFFFFFFFF.toInt()
            shader = warmth(cx - r, cx + r)
        })
        val a = Math.toRadians((150 + 240 * f).toDouble())
        val dx = cx + r * cos(a).toFloat()
        val dy = cy + r * sin(a).toFloat()
        c.drawCircle(dx, dy, stroke * 0.75f, fill(0xFFFFFFFF.toInt()))
        c.drawCircle(dx, dy, stroke * 0.45f, fill(if (f > 0.5f) WARM else COOL))
    }
}
