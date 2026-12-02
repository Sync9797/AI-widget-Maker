package com.sidequest.widgetmaker.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.LruCache
import com.sidequest.widgetmaker.spec.Outline
import com.sidequest.widgetmaker.spec.Panel
import com.sidequest.widgetmaker.spec.ShapeFamily
import com.sidequest.widgetmaker.spec.Shapes
import com.sidequest.widgetmaker.spec.WidgetShape
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min

/**
 * The inside of a panel's shape, read off the very outline it's drawn with: for each height, how far it reaches
 * left and right. A scrolling list uses it to keep each row inside a circle, a puffy square or a star.
 */
object ShapeOutline {
    /** Samples per dp: fine enough to follow a curve, small enough to read quickly. */
    private const val SCALE = 2f

    /** The shape's left and right edge (dp) on each sampled line; a negative right means the line is outside it. */
    private class Edges(val left: FloatArray, val right: FloatArray)

    private val cache = LruCache<Panel, Edges>(16)

    // Keyed by what the outline depends on (shape, size, corners), not the padding.
    private fun edges(panel: Panel): Edges = panel.copy(padH = 0, padV = 0, padTop = 0).let { key -> cache.get(key) ?: edgesOf(key) }

    private fun edgesOf(panel: Panel): Edges = run {
        val w = max(1, ceil(panel.width * SCALE).toInt())
        val h = max(1, ceil(panel.height * SCALE).toInt())
        val mask = Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8)
        Canvas(mask).apply {
            scale(SCALE, SCALE)
            drawPath(
                ShapePainter.path(panel.shape, panel.width.toFloat(), panel.height.toFloat(), panel.radius.toFloat()),
                Paint(Paint.ANTI_ALIAS_FLAG),
            )
        }
        val row = IntArray(w)
        val left = FloatArray(h)
        val right = FloatArray(h)
        for (y in 0 until h) {
            mask.getPixels(row, 0, w, 0, y, w, 1)
            // Mostly covered pixels only, so the edge counts as inside the shape, not its soft antialiased rim.
            val first = row.indexOfFirst { (it ushr 24) >= 0x80 }
            val last = row.indexOfLast { (it ushr 24) >= 0x80 }
            left[y] = if (first < 0) 0f else first / SCALE
            right[y] = if (first < 0) -1f else (last + 1) / SCALE
        }
        mask.recycle()
        Edges(left, right).also { cache.put(panel, it) }
    }

    /**
     * [panel] with its padding taken from its own outline, for the round shapes (circle, cookie, flower, puffy...):
     * the content gets the biggest box centered in the shape that stays [margin] dp clear of it everywhere, so text
     * and rings never spill over a petal or a scallop, however deep its dips. Other shapes are returned as they are.
     * The box may be wider than tall (a line of text wants width), but no more than [MAX_ASPECT] times.
     */
    fun safe(panel: Panel, margin: Float = 5f): Panel {
        if (Shapes.family(panel.shape) != ShapeFamily.round || panel.shape == WidgetShape.sideCircle) return panel
        val e = edges(panel)
        val rows = e.left.size
        val cx = panel.width * SCALE / 2f
        val cy = rows / 2f
        var best = 0f
        var bestHw = 0f
        var bestHh = 0f
        var hw = Float.MAX_VALUE
        var hh = 0
        // Grow the box a line at a time up and down from the middle; its width is what the narrowest line allows.
        while (hh < rows / 2) {
            hh++
            val top = (cy - hh).toInt()
            val bottom = (cy + hh).toInt().coerceAtMost(rows - 1)
            for (y in intArrayOf(top, bottom)) {
                if (e.right[y] < 0f) { hw = 0f; break }
                hw = min(hw, min(cx - e.left[y] * SCALE, e.right[y] * SCALE - cx))
            }
            if (hw <= 0f) break
            val w = min(hw, hh * MAX_ASPECT)
            if (w * hh > best) { best = w * hh; bestHw = w; bestHh = hh.toFloat() }
        }
        if (best <= 0f) return panel
        val padH = ceil((cx - bestHw) / SCALE + margin).toInt()
        val padTop = ceil((cy - bestHh) / SCALE + margin).toInt()
        return panel.copy(padH = padH, padTop = padTop, padV = padTop)
    }

    /** The widest a round shape's content box gets for its height. */
    private const val MAX_ASPECT = 1.5f

    /**
     * [panel]'s inside in its content area's coordinates: the content starts [left] dp in and [top] dp down, and
     * each line keeps [margin] dp clear of the outline.
     */
    fun of(panel: Panel, left: Float, top: Float, margin: Float): Outline {
        val e = edges(panel)
        return Outline { y0, y1 ->
            val from = floor((y0 + top) * SCALE).toInt()
            val to = ceil((y1 + top) * SCALE).toInt() - 1
            if (from < 0 || to >= e.left.size || to < from) return@Outline null
            var l = 0f
            var r = Float.MAX_VALUE
            for (y in from..to) {
                if (e.right[y] < 0f) return@Outline null
                l = max(l, e.left[y])
                r = min(r, e.right[y])
            }
            val inL = l - left + margin
            val inR = r - left - margin
            if (inR <= inL) null else inL to inR
        }
    }
}
