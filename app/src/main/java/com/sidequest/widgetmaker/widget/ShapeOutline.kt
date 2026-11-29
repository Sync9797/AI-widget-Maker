package com.sidequest.widgetmaker.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.LruCache
import com.sidequest.widgetmaker.spec.Outline
import com.sidequest.widgetmaker.spec.Panel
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

    private fun edges(panel: Panel): Edges = cache.get(panel) ?: run {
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
