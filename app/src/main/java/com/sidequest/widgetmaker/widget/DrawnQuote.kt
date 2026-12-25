package com.sidequest.widgetmaker.widget

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.sidequest.widgetmaker.widget.DrawnArt.Pen
import com.sidequest.widgetmaker.widget.DrawnArt.Spec
import com.sidequest.widgetmaker.widget.DrawnArt.Weight
import com.sidequest.widgetmaker.widget.DrawnArt.v

/**
 * Drawn "Reformed quote" (see [DrawnArt]): the hour's quote in a speech bubble of the accent's tint, as large as
 * the bubble allows, and who said it under the bubble's tail.
 */
internal object DrawnQuote {
    private fun pad(s: Spec) = if (s.wDp < 150 || s.hDp < 130) 16f else 20f

    fun quote(c: Canvas, s: Spec, pen: Pen) {
        val p = pad(s)
        val w = s.wDp.toFloat()
        val h = s.hDp.toFloat()
        val quote = s.v("quote") ?: return
        // A strip: no room for the author under the bubble, so the quote gets it all.
        val author = s.v("quote.author")?.takeIf { h >= 100 }
        val authorSize = if (h < 130) 13f else 15f
        val tail = if (h < 130) 8f else 12f
        // The bubble fills all but the author's line; its tail points down at the author.
        val bubble = RectF(p - 6, p - 6, w - p + 6, if (author == null) h - p + 6 else h - p - pen.lineHeight(authorSize) - tail - 4)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = DrawnArt.withAlpha(s.accent, 0x33) }
        c.drawRoundRect(bubble, 20f, 20f, fill)
        if (author != null) c.drawPath(Path().apply {
            moveTo(bubble.left + 22, bubble.bottom - 1)
            lineTo(bubble.left + 22, bubble.bottom + tail)
            lineTo(bubble.left + 22 + tail * 1.6f, bubble.bottom - 1)
            close()
        }, fill)
        // The biggest size whose lines fit the bubble.
        val inner = RectF(bubble.left + 12, bubble.top + 10, bubble.right - 12, bubble.bottom - 10)
        val big = when {
            w >= 250 && h >= 280 -> 34f
            h >= 280 -> 28f
            w >= 250 -> 24f
            else -> 22f
        }
        var size = big
        var lines = wrap(pen, quote, inner.width(), size)
        while (size > 11f && (lines.size * pen.lineHeight(size) * 1.08f > inner.height() || lines.any { pen.width(it, size, Weight.Bold) > inner.width() })) {
            size -= 1f
            lines = wrap(pen, quote, inner.width(), size)
        }
        val lineH = pen.lineHeight(size) * 1.08f
        val fits = (inner.height() / lineH).toInt().coerceAtLeast(1)
        val shown = if (lines.size <= fits) lines else lines.take(fits).let { it.dropLast(1) + pen.fit(it.last() + " …", inner.width(), size, Weight.Bold) }
        // Centered in the bubble, top to bottom.
        var y = inner.top + (inner.height() - shown.size * lineH) / 2 + pen.ascent(size)
        shown.forEach { line ->
            pen.text(c, line, inner.left, y, size, s.ink, Weight.Bold)
            y += lineH
        }
        author?.let {
            val x = bubble.left + 22 + tail * 1.6f + 6
            pen.text(c, pen.fit(it, w - p - x, authorSize, Weight.Medium), x, h - p - pen.descent(authorSize), authorSize, s.sub, Weight.Medium)
        }
    }

    /** [text] broken into lines no wider than [max] at [size], between words. */
    internal fun wrap(pen: Pen, text: String, max: Float, size: Float): List<String> {
        val out = mutableListOf<String>()
        var line = ""
        text.split(' ').filter { it.isNotEmpty() }.forEach { word ->
            val next = if (line.isEmpty()) word else "$line $word"
            if (line.isNotEmpty() && pen.width(next, size, Weight.Bold) > max) {
                out += line
                line = word
            } else line = next
        }
        if (line.isNotEmpty()) out += line
        return out
    }
}
