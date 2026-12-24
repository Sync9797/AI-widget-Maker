package com.sidequest.widgetmaker.widget

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.sidequest.widgetmaker.spec.SleepStages
import com.sidequest.widgetmaker.widget.DrawnArt.Pen
import com.sidequest.widgetmaker.widget.DrawnArt.Spec
import com.sidequest.widgetmaker.widget.DrawnArt.Weight
import com.sidequest.widgetmaker.widget.DrawnArt.v
import kotlin.math.max
import kotlin.math.min

/**
 * Drawn health widgets (see [DrawnArt]): Sleep, Stress and Activity. Laid out in dp on a canvas already scaled to
 * dp. Each keeps one quiet label, one hero and one shape that carries the data, and adds a layer as it grows.
 */
internal object DrawnHealth {
    /** Night violet, for sleep. */
    private const val NIGHT = 0xFF7C6CF2.toInt()

    /** Calm teal, for stress. */
    private const val CALM = 0xFF2BB8A3.toInt()

    /** Move green, for steps. */
    private const val MOVE = 0xFF34C759.toInt()

    private fun pad(s: Spec) = if (s.wDp < 150 || s.hDp < 130) 16f else 20f

    // ---- Shared parts ----

    /** A label at the top: a small shape drawn by [icon], then [text]; [end] at the right when it fits. Returns its baseline. */
    private fun label(c: Canvas, s: Spec, pen: Pen, text: String, end: String?, endColor: Int, icon: (cx: Float, cy: Float) -> Unit): Float {
        val p = pad(s)
        val base = p + pen.capHeight(15f, false)
        icon(p + 8, base - pen.capHeight(15f, false) / 2)
        pen.text(c, text, p + 22, base, 15f, s.sub, Weight.Medium)
        if (end != null) {
            val room = s.wDp - 2 * p - 22 - pen.width(text, 15f, Weight.Medium) - 12
            if (pen.width(end, 15f, Weight.Medium) <= room) pen.textEnd(c, end, s.wDp - p, base, 15f, endColor, Weight.Medium)
        }
        return base
    }

    /**
     * A hero like "7h 12m": the numbers at [size], bold, and the unit letters small and soft beside them, as display
     * type does. Returns how wide it was.
     */
    private fun hero(c: Canvas, s: Spec, pen: Pen, text: String, x: Float, base: Float, size: Float): Float {
        var at = x
        Regex("""(\d[\d.,:]*)|([^\d]+)""").findAll(text).forEach { m ->
            val part = m.value
            if (m.groupValues[1].isNotEmpty()) {
                pen.text(c, part, at, base, size, s.ink, Weight.Bold)
                at += pen.width(part, size, Weight.Bold)
            } else {
                val t = part.trimEnd()
                if (t.isBlank()) { at += 6; return@forEach }
                pen.text(c, t, at + 2, base, 15f, s.sub, Weight.Regular)
                at += 2 + pen.width(t, 15f, Weight.Regular) + if (part.endsWith(" ")) 8 else 0
            }
        }
        return at - x
    }

    /** A rounded bar from [left] to [right], [fraction] of it filled with [color]. */
    private fun bar(c: Canvas, s: Spec, left: Float, top: Float, right: Float, height: Float, fraction: Float, color: Int) {
        val r = height / 2
        c.drawRoundRect(RectF(left, top, right, top + height), r, r, fill(s.track))
        val f = fraction.coerceIn(0f, 1f)
        if (f > 0f) c.drawRoundRect(RectF(left, top, max(left + height, left + (right - left) * f), top + height), r, r, fill(color))
    }

    /** Up to three values on the ground, evenly across, as many as fit. */
    private fun stats(c: Canvas, s: Spec, pen: Pen, parts: List<Pair<String, String>>) {
        val p = pad(s)
        var shown = parts
        while (shown.size > 1 && shown.sumOf { (v, _) -> pen.width(v, 20f, Weight.Bold).toDouble() + 16 } > s.wDp - 2 * p) shown = shown.dropLast(1)
        if (shown.isEmpty()) return
        val col = (s.wDp - 2 * p) / shown.size
        shown.forEachIndexed { i, (v, label) ->
            val x = p + col * i
            pen.text(c, v, x, s.hDp - p - 18, 20f, s.ink, Weight.Bold)
            pen.text(c, label, x, s.hDp - p, 13f, s.sub, Weight.Regular)
        }
    }

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

    /** A crescent moon [size] across. */
    private fun moon(c: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
        val r = size / 2
        val whole = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
        val bite = Path().apply { addCircle(cx + r * 0.45f, cy - r * 0.35f, r * 0.8f, Path.Direction.CW) }
        whole.op(bite, Path.Op.DIFFERENCE)
        c.drawPath(whole, fill(color))
    }

    /** A little ring, [fraction] of it lit: the steps' mark. */
    private fun ring(c: Canvas, s: Spec, cx: Float, cy: Float, size: Float, stroke: Float, fraction: Float, color: Int) {
        val r = size / 2 - stroke / 2
        val oval = RectF(cx - r, cy - r, cx + r, cy + r)
        val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = stroke; strokeCap = Paint.Cap.ROUND }
        c.drawArc(oval, 0f, 360f, false, line.apply { this.color = s.track })
        val f = fraction.coerceIn(0f, 1f)
        if (f > 0f) c.drawArc(oval, -90f, max(4f, 360f * f), false, line.apply { this.color = color })
    }

    /** Four soft rays round a dot: stress's mark. */
    private fun calmMark(c: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
        c.drawCircle(cx, cy, size * 0.22f, fill(color))
        val ray = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; strokeWidth = size * 0.13f; strokeCap = Paint.Cap.ROUND }
        val a = size * 0.36f
        val b = size * 0.5f
        c.drawLine(cx, cy - a, cx, cy - b, ray); c.drawLine(cx, cy + a, cx, cy + b, ray)
        c.drawLine(cx - a, cy, cx - b, cy, ray); c.drawLine(cx + a, cy, cx + b, cy, ray)
    }

    /** Last night's stages as one rounded band, each as wide as it lasted. */
    private fun stages(c: Canvas, s: Spec, left: Float, top: Float, right: Float, height: Float) {
        val parts = SleepStages.decode(s.values["health.sleep.stages"])
        val r = height / 2
        val box = RectF(left, top, right, top + height)
        if (parts.isEmpty()) { c.drawRoundRect(box, r, r, fill(s.track)); return }
        c.save()
        c.clipPath(Path().apply { addRoundRect(box, r, r, Path.Direction.CW) })
        val total = parts.sumOf { it.minutes }.toFloat()
        var x = left
        parts.forEach { part ->
            val w = (right - left) * part.minutes / total
            c.drawRect(x, top, x + w + 0.5f, top + height, fill(SleepStages.color(part.stage)))
            x += w
        }
        c.restore()
    }

    // ---- Sleep ----

    fun sleep(c: Canvas, s: Spec, pen: Pen) {
        val p = pad(s)
        val w = s.wDp.toFloat()
        val h = s.hDp.toFloat()
        val total = s.v("health.sleep") ?: "—"
        val vsAvg = s.v("health.sleep.vsAvg")
        if (h < 130) {
            val mid = h / 2
            moon(c, p + 10, mid, 20f, NIGHT)
            val x = p + 28
            val width = hero(c, s, pen, total, x, mid + pen.capHalf(28f, true), 28f)
            val left = x + width + 16
            if (w - p - left > 48) stages(c, s, left, mid - 6, w - p, 12f)
            return
        }
        val labelBase = label(c, s, pen, "Last night", if (w >= 250) vsAvg else null, s.sub) { cx, cy -> moon(c, cx, cy, 15f, NIGHT) }
        val big = h >= 260
        val heroSize = if (h >= 170) 48f else 34f
        val heroBase = labelBase + 10 + pen.capHeight(heroSize, true)
        val nights = w >= 300
        val leftEnd = if (nights) w * 0.55f else w - p
        hero(c, s, pen, total, p, heroBase, heroSize)
        val bed = s.v("health.sleep.bed")
        val wake = s.v("health.sleep.wake")
        var y = heroBase + 22
        if (bed != null && wake != null) { pen.text(c, "$bed – $wake", p, y, 15f, s.sub, Weight.Regular); y += 8 }
        val statsH = if (big) 52f else 0f
        val bottom = h - p - statsH - if (big) 16 else 0
        // The stages near the bottom, with the two that matter most named under them.
        val legend = h >= 150
        val bandTop = bottom - (if (legend) 22f else 0f) - 14f
        if (bandTop > y + 4) {
            stages(c, s, p, bandTop, leftEnd, 14f)
            if (legend) {
                val base = bandTop + 14 + 20
                var x = p
                listOfNotNull(s.v("health.sleep.deep")?.let { 'D' to "Deep $it" }, s.v("health.sleep.rem")?.let { 'R' to "REM $it" }).forEach { (stage, text) ->
                    if (x + 10 + pen.width(text, 13f, Weight.Medium) > leftEnd) return@forEach
                    c.drawCircle(x + 4, base - pen.capHeight(13f, false) / 2, 4f, fill(SleepStages.color(stage)))
                    pen.text(c, text, x + 12, base, 13f, s.ink, Weight.Medium)
                    x += 12 + pen.width(text, 13f, Weight.Medium) + 14
                }
            }
        }
        // The last seven nights as soft columns, last night lit: beside the night when wide, under it when tall.
        val tallNights = !nights && h >= 300 && bandTop - y > 80
        if (nights || tallNights) {
            val left = if (nights) w * 0.55f + 20 else p
            val right = w - p
            val top = if (nights) heroBase - pen.capHeight(heroSize, true) else y + 16
            val bottom = if (nights) bottom else bandTop - 16
            val days = (7 downTo 1).map { n -> (s.v("health.sleep.n$n.pct")?.toFloatOrNull() ?: 0f) / 100f to (s.v("health.sleep.n$n.day") ?: "") }
            val slot = (right - left) / days.size
            val barW = min(14f, slot * 0.6f)
            val base = bottom
            val colBottom = base - 20
            days.forEachIndexed { i, (f, day) ->
                val cx = left + slot * i + slot / 2
                val rect = RectF(cx - barW / 2, top, cx + barW / 2, colBottom)
                c.drawRoundRect(rect, barW / 2, barW / 2, fill(s.track))
                if (f > 0f) {
                    val fTop = colBottom - (colBottom - top) * f.coerceIn(0.08f, 1f)
                    c.drawRoundRect(RectF(rect.left, fTop, rect.right, colBottom), barW / 2, barW / 2, fill(if (i == days.lastIndex) NIGHT else DrawnArt.withAlpha(NIGHT, 0x80)))
                }
                pen.textCenter(c, day.take(1), cx, base, 13f, if (i == days.lastIndex) s.ink else s.sub, Weight.Regular)
            }
        }
        if (big) stats(c, s, pen, listOfNotNull(s.v("health.hrv")?.let { it to "HRV" }, s.v("health.restingHeart")?.let { it to "resting" }, s.v("health.sleep.avg")?.let { it to "average" }))
    }

    // ---- Stress ----

    fun stress(c: Canvas, s: Spec, pen: Pen) {
        val p = pad(s)
        val w = s.wDp.toFloat()
        val h = s.hDp.toFloat()
        val value = s.v("noop.stress") ?: "—"
        val label = s.v("noop.stress.label")
        val pct = (s.v("noop.stress.pct")?.toFloatOrNull() ?: 0f) / 100f
        val series = DrawnArt.smooth(s.values["noop.stress.series"].orEmpty().split(',').mapNotNull { it.trim().toIntOrNull() }, 48)
        if (h < 130) {
            val mid = h / 2
            calmMark(c, p + 10, mid, 20f, CALM)
            val x = p + 28
            val base = mid + pen.capHalf(28f, true)
            pen.text(c, value, x, base, 28f, s.ink, Weight.Bold)
            var after = x + pen.width(value, 28f, Weight.Bold) + 8
            if (label != null) { pen.text(c, label, after, base, 15f, CALM, Weight.Medium); after += pen.width(label, 15f, Weight.Medium) }
            val left = after + 16
            if (w - p - left > 48) {
                if (series.size > 1) DrawnArt.curve(c, series, left, p, w - p, h - p, null, s, glowDot = true, color = CALM, range = 0f to 300f)
                else bar(c, s, left, mid - 4, w - p, 8f, pct, CALM)
            }
            return
        }
        val labelBase = label(c, s, pen, "Stress", label, CALM) { cx, cy -> calmMark(c, cx, cy, 15f, CALM) }
        val heroSize = if (h >= 170) 48f else 34f
        val heroBase = labelBase + 10 + pen.capHeight(heroSize, true)
        pen.text(c, value, p, heroBase, heroSize, s.ink, Weight.Bold)
        // Where today sits from calm to tense, beside the number.
        val gaugeLeft = p + pen.width(value, heroSize, Weight.Bold) + 16
        val gaugeRight = min(w - p, gaugeLeft + 120)
        if (gaugeRight - gaugeLeft > 40) bar(c, s, gaugeLeft, heroBase - pen.capHeight(heroSize, true) / 2 - 4, gaugeRight, 8f, pct, CALM)
        val big = h >= 250
        val statsH = if (big) 52f else 0f
        val times = h >= 170
        val top = heroBase + 16
        val bottom = h - p - statsH - (if (big) 16 else 0) - if (times) 20 else 0
        if (bottom - top > 24) {
            if (series.size > 1) DrawnArt.curve(c, series, p, top, w - p, bottom, null, s, glowDot = true, color = CALM, range = 0f to 300f)
            else DrawnArt.empty(c, p, w - p, bottom, s, pen)
            if (times) DrawnArt.timeLabels(c, s, pen, p, w - p, bottom + 18, key = "noop.stress")
        }
        if (big) stats(c, s, pen, listOfNotNull(s.v("noop.stress.peak")?.let { it to "peak" }, s.v("noop.stress.avg")?.let { it to "average" }))
    }

    // ---- Activity ----

    fun activity(c: Canvas, s: Spec, pen: Pen) {
        val p = pad(s)
        val w = s.wDp.toFloat()
        val h = s.hDp.toFloat()
        val steps = s.v("health.steps") ?: "0"
        val pct = (s.v("health.stepsPct")?.toFloatOrNull() ?: 0f) / 100f
        val goal = s.v("health.stepGoal")
        if (h < 130) {
            val mid = h / 2
            ring(c, s, p + 14, mid, 28f, 5f, pct, MOVE)
            val x = p + 38
            val base = mid + pen.capHalf(28f, true)
            pen.text(c, steps, x, base, 28f, s.ink, Weight.Bold)
            pen.text(c, "steps", x + pen.width(steps, 28f, Weight.Bold) + 4, base, 15f, s.sub, Weight.Regular)
            s.v("health.kcal")?.let { k -> if (w >= 250) pen.textEnd(c, "$k kcal", w - p, base, 15f, s.sub, Weight.Regular) }
            return
        }
        val workout = s.v("health.workout")?.let { wk -> listOfNotNull(wk, s.v("health.workout.duration")).joinToString(" · ") }
        val labelBase = label(c, s, pen, "Activity", if (w >= 250) workout else null, MOVE) { cx, cy -> ring(c, s, cx, cy, 15f, 3f, pct, MOVE) }
        // The big size only when the number and its word fit across.
        val heroSize = if (h >= 170 && pen.width(steps, 48f, Weight.Bold) + 4 + pen.width("steps", 15f, Weight.Regular) <= w - 2 * p) 48f else 34f
        val heroBase = labelBase + 10 + pen.capHeight(heroSize, true)
        pen.text(c, steps, p, heroBase, heroSize, s.ink, Weight.Bold)
        pen.text(c, "steps", p + pen.width(steps, heroSize, Weight.Bold) + 4, heroBase, 15f, s.sub, Weight.Regular)
        // The goal as a thick pill, with how far there is to go at its end.
        val barTop = heroBase + 14
        bar(c, s, p, barTop, w - p, 10f, pct, MOVE)
        if (goal != null && h >= 150) {
            val left = s.v("health.stepsLeft")
            val note = if (pct >= 1f) "Goal reached" else if (left != null) "$left to go" else "of $goal"
            pen.text(c, note, p, barTop + 10 + 20, 13f, s.sub, Weight.Regular)
            if (w >= 200) pen.textEnd(c, goal, w - p, barTop + 10 + 20, 13f, s.sub, Weight.Regular)
        }
        val big = h >= 280
        if (big) {
            // Last night under the day, in a soft box, above the stats.
            val boxBottom = h - p - 52 - 16
            val boxTop = boxBottom - 64
            if (boxTop > barTop + 44) {
                c.drawRoundRect(RectF(p - 4, boxTop, w - p + 4, boxBottom), 16f, 16f, fill(DrawnArt.withAlpha(s.ink, 0x0F)))
                val base = boxTop + 12 + pen.capHeight(15f, false)
                moon(c, p + 14, base - pen.capHeight(15f, false) / 2, 14f, NIGHT)
                pen.text(c, "Slept " + (s.v("health.sleep") ?: "—"), p + 28, base, 15f, s.ink, Weight.Medium)
                s.v("health.sleep.deep")?.let { if (w >= 250) pen.textEnd(c, "Deep $it", w - p - 8, base, 13f, s.sub, Weight.Regular) }
                stages(c, s, p + 8, boxBottom - 12 - 12, w - p - 8, 12f)
            }
        }
        if (h >= 210) stats(c, s, pen, listOfNotNull(s.v("health.kcal")?.let { it to "kcal" }, s.v("health.heart")?.let { it to "bpm" }, s.v("health.effort")?.let { it to "effort" }))
    }
}
