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
import kotlin.math.max
import kotlin.math.min

/**
 * Drawn "Battery", "Device batteries", "Device batteries (circles)" and "Phone health" (see [DrawnArt]). A level is
 * drawn in the accent, amber from 30% down and red from 15% down, always beside its number; charging adds a bolt.
 * (Battery fill keeps its own layout.)
 */
internal object DrawnPower {
    private const val AMBER = 0xFFF2A100.toInt()
    private const val RED = 0xFFE5484D.toInt()

    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }
    private fun pad(s: Spec) = if (s.wDp < 150 || s.hDp < 130) 16f else 20f

    /** A battery level's color. */
    private fun levelColor(s: Spec, level: Int?) = when {
        level == null -> s.track
        level <= 15 -> RED
        level <= 30 -> AMBER
        else -> s.accent
    }

    /** A gauge where fuller is worse (memory, storage, heat): amber from 75%, red from 90%. */
    private fun loadColor(s: Spec, pct: Int?) = when {
        pct == null -> s.track
        pct >= 90 -> RED
        pct >= 75 -> AMBER
        else -> s.accent
    }

    private fun num(text: String?) = text?.let { Regex("\\d+").find(it)?.value?.toIntOrNull() }

    private fun icon(c: Canvas, s: Spec, name: String, cx: Float, cy: Float, size: Float, color: Int) {
        s.icon(name)?.let { bmp ->
            c.drawBitmap(bmp, null, RectF(cx - size / 2, cy - size / 2, cx + size / 2, cy + size / 2), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN)
            })
        }
    }

    /** The label: a tinted icon and words, top left, and an optional note at the right. Returns the baseline. */
    private fun label(c: Canvas, s: Spec, pen: Pen, iconName: String, text: String, p: Float, right: Float, note: String? = null): Float {
        val base = p + pen.capHeight(15f, false)
        icon(c, s, iconName, p + 9, base - pen.capHeight(15f, false) / 2, 18f, s.accent)
        val noteW = note?.let { min(pen.width(it, 15f, Weight.Regular), (right - p) * 0.45f) } ?: 0f
        note?.let { pen.textEnd(c, pen.fit(it, noteW, 15f, Weight.Regular), right, base, 15f, s.sub, Weight.Regular) }
        pen.text(c, pen.fit(text, right - p - 24 - noteW - 8, 15f, Weight.Medium), p + 24, base, 15f, s.sub, Weight.Medium)
        return base
    }

    /** A battery cell: a rounded body with a nub, filled to [level], a bolt inside when charging. */
    private fun cell(c: Canvas, s: Spec, box: RectF, level: Int?, charging: Boolean) {
        val nub = max(3f, box.height() * 0.12f)
        val body = RectF(box.left, box.top, box.right - nub - 2, box.bottom)
        val r = min(body.height() * 0.3f, 10f)
        val line = max(1.5f, body.height() * 0.07f)
        c.drawRoundRect(body, r, r, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = s.sub; style = Paint.Style.STROKE; strokeWidth = line })
        c.drawRoundRect(body.right + 2, body.centerY() - body.height() * 0.22f, box.right, body.centerY() + body.height() * 0.22f, nub / 2, nub / 2, fill(s.sub))
        val inset = line + max(1.5f, body.height() * 0.08f)
        val inner = RectF(body.left + inset, body.top + inset, body.right - inset, body.bottom - inset)
        val f = ((level ?: 0) / 100f).coerceIn(0f, 1f)
        if (level != null && f > 0f) {
            val ir = max(1f, r - inset)
            c.drawRoundRect(inner.left, inner.top, inner.left + max(ir * 2, inner.width() * f), inner.bottom, ir, ir, fill(levelColor(s, level)))
        }
        if (charging) {
            val size = body.height() * 0.8f
            // On the fill, the bolt is the ground's ink; past it, the plain ink.
            val cx = body.centerX()
            val onFill = inner.left + inner.width() * f > cx
            icon(c, s, "bolt", cx, body.centerY(), size, if (onFill) DrawnArt.withAlpha(0xFF000000.toInt(), 0xCC) else s.ink)
        }
    }

    /** A thin bar of [pct], in [color], on the track. */
    private fun bar(c: Canvas, s: Spec, left: Float, right: Float, y: Float, pct: Int?, color: Int, height: Float = 6f) {
        c.drawRoundRect(left, y, right, y + height, height / 2, height / 2, fill(s.track))
        if (pct != null && pct > 0) c.drawRoundRect(left, y, left + max(height, (right - left) * pct.coerceIn(0, 100) / 100f), y + height, height / 2, height / 2, fill(color))
    }

    // ---- Battery ----

    fun battery(c: Canvas, s: Spec, pen: Pen) {
        val w = s.wDp.toFloat()
        val h = s.hDp.toFloat()
        val p = pad(s)
        val level = s.v("battery")?.toIntOrNull()
        val charging = s.v("charging") != null
        val hero = level?.let { "$it%" } ?: "--%"
        val left = s.v("battery.left")
        if (h < 130) {
            // One strip: the cell, the number beside it, and the time left after.
            val cellH = min(26f, h * 0.32f)
            val cellW = cellH * 1.9f
            cell(c, s, RectF(p, h / 2 - cellH / 2, p + cellW, h / 2 + cellH / 2), level, charging)
            val x = p + cellW + 12
            val size = if (w < 200) 28f else 34f
            pen.text(c, hero, x, h / 2 + pen.capHalf(size, true), size, s.ink, Weight.Bold)
            val after = x + pen.width(hero, size, Weight.Bold) + 12
            left?.let { if (w - p - after >= 60) pen.text(c, pen.fit(it, w - p - after, 15f, Weight.Medium), after, h / 2 + pen.capHalf(15f, false), 15f, s.sub, Weight.Medium) }
            return
        }
        val labelBase = label(c, s, pen, "battery", "Battery", p, w - p, if (w >= 250) s.v("battery.temp") else null)
        val size = if (h >= 280 || (h >= 170 && w >= 250)) 48f else 34f
        val heroBase = labelBase + 12 + pen.capHeight(size, true)
        pen.text(c, hero, p - 1, heroBase, size, s.ink, Weight.Bold)
        var y = heroBase
        if (left != null && h >= 150) {
            y += 6 + pen.lineHeight(15f)
            pen.text(c, pen.fit(left, w - 2 * p, 15f, Weight.Medium), p, y - pen.descent(15f), 15f, if (charging) s.ink else s.sub, Weight.Medium)
        }
        // The cell: as wide as the widget, at the bottom (under the hero when tall, with the phone's other gauges).
        val cellH = if (h >= 200) 34f else 26f
        val cellTop = if (h >= 280) y + 16 else max(y + 12, h - p - cellH)
        if (cellTop + cellH > h - p + 2) return
        cell(c, s, RectF(p, cellTop, w - p, cellTop + cellH), level, charging)
        if (h < 280) return
        var rowTop = cellTop + cellH + 20
        val rows = listOf(
            Triple("memory", "Memory", s.v("phone.ramPct")?.let { "$it%" } to num(s.v("phone.ramPct"))),
            Triple("storage", "Storage", s.v("phone.storagePct")?.let { "$it%" } to num(s.v("phone.storagePct"))),
            Triple("thermometer", "Heat", s.v("battery.temp") to num(s.v("battery.tempPct"))),
        )
        for ((ic, name, v) in rows) {
            if (rowTop + 34 > h - p + 4) break
            stat(c, s, pen, ic, name, v.first, v.second, p, w - p, rowTop)
            rowTop += 38
        }
    }

    /** A row: icon, name and value over a thin bar of how full it is. 30 high. */
    private fun stat(c: Canvas, s: Spec, pen: Pen, ic: String, name: String, value: String?, pct: Int?, left: Float, right: Float, top: Float) {
        val base = top + pen.capHeight(15f, false)
        icon(c, s, ic, left + 8, base - pen.capHalf(15f, false), 16f, s.sub)
        val vw = value?.let { pen.width(it, 15f, Weight.Bold) } ?: 0f
        value?.let { pen.textEnd(c, it, right, base, 15f, s.ink, Weight.Bold) }
        pen.text(c, pen.fit(name, right - left - 24 - vw - 8, 15f, Weight.Medium), left + 24, base, 15f, s.ink, Weight.Medium)
        bar(c, s, left + 24, right, base + 9, pct, loadColor(s, pct), 5f)
    }

    // ---- Device batteries ----

    private class Device(val name: String, val level: Int?, val icon: String, val charging: Boolean)

    private fun devices(s: Spec): List<Device> = (1..(s.v("devices.count")?.toIntOrNull() ?: 0).coerceAtMost(8)).mapNotNull { n ->
        val name = s.v("devices.$n.name") ?: return@mapNotNull null
        Device(name, s.v("devices.$n.level")?.toIntOrNull(), s.v("devices.$n.icon") ?: "bluetooth", s.v("devices.$n.charging") != null)
    }

    /** No devices yet: the phone's own battery, so there is always one. */
    private fun devicesOrPhone(s: Spec) = devices(s).ifEmpty {
        listOf(Device("Phone", s.v("battery")?.toIntOrNull(), "phone", s.v("charging") != null))
    }

    fun deviceList(c: Canvas, s: Spec, pen: Pen) {
        val w = s.wDp.toFloat()
        val h = s.hDp.toFloat()
        val p = pad(s)
        val all = devicesOrPhone(s)
        if (h < 130) {
            // One strip: each device as its icon and number, side by side.
            val fit = max(1, ((w - 2 * p + 8) / 68).toInt()).coerceAtMost(all.size)
            val slot = (w - 2 * p) / fit
            all.take(fit).forEachIndexed { i, d ->
                val x = p + i * slot
                icon(c, s, d.icon, x + 9, h / 2, 18f, levelColor(s, d.level).takeIf { d.level != null && d.level <= 30 } ?: s.sub)
                val t = d.level?.let { "$it%" } ?: "--"
                pen.text(c, pen.fit(t, slot - 26, 17f, Weight.Bold), x + 22, h / 2 + pen.capHalf(17f, true), 17f, s.ink, Weight.Bold)
            }
            return
        }
        val labelBase = label(c, s, pen, "battery", "Batteries", p, w - p)
        val wide = w >= 300
        val cols = if (wide && h < 280 && all.size > 3) 2 else 1
        val gap = 20f
        val colW = (w - 2 * p - (cols - 1) * gap) / cols
        val top = labelBase + 14
        val rowH = 44f
        val perCol = max(1, ((h - p - top + 6) / rowH).toInt())
        all.take(perCol * cols).forEachIndexed { i, d ->
            val col = i / perCol
            val row = i % perCol
            val x = p + col * (colW + gap)
            val y = top + row * rowH
            val base = y + pen.capHeight(15f, false) + 2
            icon(c, s, d.icon, x + 9, base - pen.capHalf(15f, false), 18f, s.sub)
            val pct = d.level?.let { "$it%" } ?: "--"
            val pw = pen.width(pct, 15f, Weight.Bold)
            pen.textEnd(c, pct, x + colW, base, 15f, if (d.level != null && d.level <= 15) RED else s.ink, Weight.Bold)
            val boltW = if (d.charging) 16f else 0f
            if (d.charging) icon(c, s, "bolt", x + colW - pw - 10, base - pen.capHalf(15f, true), 14f, s.accent)
            pen.text(c, pen.fit(d.name, colW - 26 - pw - boltW - 8, 15f, Weight.Medium), x + 26, base, 15f, s.ink, Weight.Medium)
            bar(c, s, x + 26, x + colW, base + 9, d.level, levelColor(s, d.level), 6f)
        }
    }

    // ---- Device batteries (circles) ----

    fun deviceRings(c: Canvas, s: Spec, pen: Pen) {
        val w = s.wDp.toFloat()
        val h = s.hDp.toFloat()
        val p = pad(s)
        val all = devicesOrPhone(s)
        val strip = h < 130
        val top0 = if (h >= 250) label(c, s, pen, "battery", "Batteries", p, w - p) + 12 else p
        // As many rings as fit, each with room for its name under it (not in the flat strip).
        val nameH = if (strip) 0f else 6 + pen.lineHeight(13f)
        val cols = when { w >= 300 -> 4; w >= 200 -> 3; else -> 2 }.coerceAtMost(max(1, all.size)).let { if (strip) min(it + 1, all.size) else it }
        val cellW = (w - 2 * p) / cols
        val ringD = min(cellW - 12, if (strip) h - 2 * p else if (h >= 280) 80f else 64f).coerceAtLeast(28f)
        val rowH = ringD + nameH + 12
        val rows = if (strip) 1 else max(1, ((h - p - top0 + 12) / rowH).toInt())
        val shown = all.take(cols * rows)
        val usedRows = (shown.size + cols - 1) / cols
        val top = if (strip) (h - ringD) / 2 else top0 + max(0f, (h - p - top0 - (usedRows * rowH - 12)) / 2)
        shown.forEachIndexed { i, d ->
            val cx = p + cellW * (i % cols) + cellW / 2
            val y = top + (i / cols) * rowH
            val cy = y + ringD / 2
            val stroke = max(4f, ringD * 0.1f)
            val box = RectF(cx - ringD / 2 + stroke / 2, y + stroke / 2, cx + ringD / 2 - stroke / 2, y + ringD - stroke / 2)
            val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = stroke; strokeCap = Paint.Cap.ROUND }
            line.color = s.track
            c.drawOval(box, line)
            d.level?.let { lv ->
                line.color = levelColor(s, lv)
                if (lv > 0) c.drawArc(box, -90f, 360f * lv.coerceIn(2, 100) / 100f, false, line)
            }
            // Inside: the number (with its icon above it when the ring is big enough).
            val t = d.level?.toString() ?: "--"
            val ts = if (ringD >= 56) 17f else 13f
            if (ringD >= 56) {
                icon(c, s, if (d.charging) "bolt" else d.icon, cx, cy - 8, 16f, if (d.charging) s.accent else s.sub)
                pen.textCenter(c, t, cx, cy + 6 + pen.capHalf(ts, true), ts, s.ink, Weight.Bold)
            } else {
                // A small ring: the number alone (the name under it says whose).
                val small = if (ringD >= 40) 15f else 13f
                pen.textCenter(c, t, cx, cy + pen.capHalf(small, true), small, s.ink, Weight.Bold)
            }
            if (!strip) pen.textCenter(c, pen.fit(d.name, cellW - 6, 13f, Weight.Medium), cx, y + ringD + 6 + pen.ascent(13f), 13f, s.sub, Weight.Medium)
        }
    }

    // ---- Phone health ----

    fun phoneHealth(c: Canvas, s: Spec, pen: Pen) {
        val w = s.wDp.toFloat()
        val h = s.hDp.toFloat()
        val p = pad(s)
        val memPct = num(s.v("phone.ramPct"))
        val storePct = num(s.v("phone.storagePct"))
        val heatPct = num(s.v("battery.tempPct"))
        val level = s.v("battery")?.toIntOrNull()
        val rows = listOf(
            Triple("memory", "Memory", Triple(memPct?.let { "$it%" }, memPct, loadColor(s, memPct))),
            Triple("storage", "Storage", Triple((if (w >= 250 && h >= 130) s.v("phone.storageFree") else null) ?: storePct?.let { "$it%" }, storePct, loadColor(s, storePct))),
            Triple("thermometer", "Heat", Triple(s.v("battery.temp"), heatPct, loadColor(s, heatPct?.let { it + 13 }))),
            Triple("battery", "Battery", Triple(level?.let { "$it%" }, level, levelColor(s, level))),
        )
        if (h < 130) {
            // One strip: each gauge as its icon and number.
            val fit = if (w >= 250) 3 else 2
            val slot = (w - 2 * p) / fit
            rows.take(fit).forEachIndexed { i, (ic, _, v) ->
                val x = p + i * slot
                icon(c, s, ic, x + 10, h / 2, 20f, if (v.third == RED || v.third == AMBER) v.third else s.sub)
                pen.text(c, pen.fit(v.first ?: "--", slot - 30, 20f, Weight.Bold), x + 26, h / 2 + pen.capHalf(20f, true), 20f, s.ink, Weight.Bold)
            }
            return
        }
        val state = s.v("battery.tempState")
        val labelBase = label(c, s, pen, "phone", "Phone", p, w - p, state)
        // Wide and short: the gauges as rings in a row; otherwise rows with bars.
        if (w >= 300 && h < 230) {
            val top = labelBase + 14
            // In a ring, storage reads as how full it is.
            val shown = rows.take(if (w >= 340) 4 else 3).map { if (it.first == "storage") Triple(it.first, it.second, Triple(storePct?.let { p -> "$p%" }, storePct, it.third.third)) else it }
            val cellW = (w - 2 * p) / shown.size
            val nameH = 6 + pen.lineHeight(13f)
            val ringD = min(cellW - 16, h - p - top - nameH).coerceAtLeast(30f)
            shown.forEachIndexed { i, (ic, name, v) ->
                val cx = p + cellW * i + cellW / 2
                val stroke = max(4f, ringD * 0.1f)
                val box = RectF(cx - ringD / 2 + stroke / 2, top + stroke / 2, cx + ringD / 2 - stroke / 2, top + ringD - stroke / 2)
                val line = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = stroke; strokeCap = Paint.Cap.ROUND; color = s.track }
                c.drawOval(box, line)
                v.second?.let { if (it > 0) { line.color = v.third; c.drawArc(box, -90f, 360f * it.coerceIn(2, 100) / 100f, false, line) } }
                val cy = top + ringD / 2
                if (ringD >= 56) {
                    icon(c, s, ic, cx, cy - 8, 16f, s.sub)
                    pen.textCenter(c, pen.fit(v.first ?: "--", ringD - 2 * stroke - 4, 15f, Weight.Bold), cx, cy + 6 + pen.capHalf(15f, true), 15f, s.ink, Weight.Bold)
                } else icon(c, s, ic, cx, cy, ringD * 0.4f, s.ink)
                pen.textCenter(c, pen.fit(name, cellW - 6, 13f, Weight.Medium), cx, top + ringD + 6 + pen.ascent(13f), 13f, s.sub, Weight.Medium)
            }
            return
        }
        var top = labelBase + 16
        val rowH = if (h >= 280) 46f else 40f
        for ((ic, name, v) in rows) {
            if (top + 30 > h - p + 4) break
            stat(c, s, pen, ic, name, v.first, v.second, p, w - p, top)
            top += rowH
        }
    }
}
