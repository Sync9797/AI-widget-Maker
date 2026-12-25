package com.sidequest.widgetmaker.widget

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffColorFilter
import android.graphics.RectF
import android.graphics.Shader
import com.sidequest.widgetmaker.widget.DrawnArt.Pen
import com.sidequest.widgetmaker.widget.DrawnArt.Spec
import com.sidequest.widgetmaker.widget.DrawnArt.Weight
import com.sidequest.widgetmaker.widget.DrawnArt.v
import kotlin.math.max
import kotlin.math.min

/**
 * Drawn "Now playing", "Music mini" and "Missed notifications" (see [DrawnArt]). The players are the cover as a record
 * sleeve with its vinyl peeking out (or a soft
 * square with a note), the title bold over the artist, a thin progress line, and previous / play-pause / next with
 * the middle one a filled disc of the accent; each control is its own tap area and acts at once. Notifications are
 * rows of the app's icon beside who and what, each opening its message; with none, a big smile.
 */
internal object DrawnMedia {
    private fun fill(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color }

    /** How far toward "playing" the record is out: 1 playing, 0 paused, in between while a change animates. */
    private fun played(s: Spec): Float {
        val playing = s.v("music.playing") != null
        val raw = s.v("music.slide")?.toFloatOrNull()?.coerceIn(0f, 1f) ?: 1f
        // Eased out: quick at first, gliding to a stop.
        val t = 1 - (1 - raw) * (1 - raw) * (1 - raw)
        return if (playing) t else 1 - t
    }

    /** The play button pressing in during a change: smallest halfway. */
    private fun press(s: Spec): Float {
        val t = s.v("music.slide")?.toFloatOrNull() ?: return 1f
        return 1f - 0.14f * kotlin.math.sin(Math.PI * t.coerceIn(0f, 1f)).toFloat()
    }

    private fun tinted(c: Canvas, bmp: Bitmap?, color: Int, cx: Float, cy: Float, size: Float) {
        bmp ?: return
        c.drawBitmap(bmp, null, RectF(cx - size / 2, cy - size / 2, cx + size / 2, cy + size / 2), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            colorFilter = PorterDuffColorFilter(color, PorterDuff.Mode.SRC_IN)
        })
    }

    /** Black or white, whichever reads on [color]. */
    private fun on(color: Int): Int {
        val r = (color shr 16 and 0xFF) / 255f
        val g = (color shr 8 and 0xFF) / 255f
        val b = (color and 0xFF) / 255f
        return if (0.299f * r + 0.587f * g + 0.114f * b > 0.6f) 0xFF111114.toInt() else 0xFFFFFFFF.toInt()
    }

    /** [bmp] cropped to a square and rounded by [radius] into [box]. */
    private fun rounded(c: Canvas, bmp: Bitmap, box: RectF, radius: Float) {
        val side = min(bmp.width, bmp.height).toFloat()
        val scale = box.width() / side
        val m = Matrix().apply {
            setTranslate(-(bmp.width - side) / 2, -(bmp.height - side) / 2)
            postScale(scale, scale)
            postTranslate(box.left, box.top)
        }
        c.drawRoundRect(box, radius, radius, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            shader = BitmapShader(bmp, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(m) }
        })
    }

    // ---- Music ----

    /** The cover in [box], or a soft square of the accent with a note when there's none. */
    /** Covers are a record sleeve with the vinyl sliding out of it: out while playing, tucked in when stored. */
    private const val vinyl = true

    private fun cover(c: Canvas, s: Spec, box0: RectF) {
        var box = box0
        val sleeve = vinyl && s.art() != null
        if (sleeve) {
            // The sleeve keeps one size; the record slides out of it to the right while playing and back in when paused.
            val out = 0.03f + 0.39f * played(s)
            val side = min(box0.height(), box0.width() / 1.42f)
            box = RectF(box0.left, box0.centerY() - side / 2, box0.left + side, box0.centerY() + side / 2)
            val r = side * 0.47f
            val cx = box.centerX() + side * out
            val cy = box.centerY()
            c.drawCircle(cx, cy, r, fill(0xFF141417.toInt()))
            val groove = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 0.8f; color = 0x22FFFFFF }
            var g = r * 0.92f
            while (g > r * 0.42f) { c.drawCircle(cx, cy, g, groove); g -= r * 0.07f }
            // A shine across the grooves.
            c.drawArc(RectF(cx - r * 0.85f, cy - r * 0.85f, cx + r * 0.85f, cy + r * 0.85f), -60f, 35f, false,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = r * 0.25f; color = 0x14FFFFFF })
            c.drawCircle(cx, cy, r * 0.34f, fill(s.accent))
            c.drawCircle(cx, cy, r * 0.05f, fill(0xFF141417.toInt()))
        }
        val radius = if (sleeve) min(6f, box.width() * 0.06f) else min(16f, box.width() * 0.22f)
        val art = s.art()
        if (art != null) { rounded(c, art, box, radius); return }
        c.drawRoundRect(box, radius, radius, fill(DrawnArt.withAlpha(s.accent, 0x2E)))
        tinted(c, s.icon("music"), s.accent, box.centerX(), box.centerY(), box.width() * 0.42f)
    }

    /**
     * Previous, play/pause and next centered on [cx] at [cy], the middle a disc of [disc] across. Each gets a tap area
     * at least 44 across. Returns the row's width.
     */
    private fun controls(c: Canvas, s: Spec, cx: Float, cy: Float, disc: Float, maxW: Float = Float.MAX_VALUE): Float {
        val side = disc * 0.5f
        // Spread out, but never wider than the room given (the side icons stay inside it).
        val gap = min(max(disc * 0.95f, 40f), (maxW - side) / 2)
        val playing = s.v("music.playing") != null
        c.drawCircle(cx, cy, disc / 2 * press(s), fill(s.accent))
        tinted(c, s.icon(if (playing) "pause" else "play"), on(s.accent), cx, cy, disc * 0.48f)
        tinted(c, s.icon("previous"), s.ink, cx - gap, cy, side)
        tinted(c, s.icon("next"), s.ink, cx + gap, cy, side)
        val hit = max(44f, disc) / 2
        s.tap(RectF(cx - hit, cy - hit, cx + hit, cy + hit), "music:toggle")
        val sideHit = max(10f, min(22f, gap - hit))
        s.tap(RectF(cx - gap - sideHit, cy - 22, cx - gap + sideHit, cy + 22), "music:prev")
        s.tap(RectF(cx + gap - sideHit, cy - 22, cx + gap + sideHit, cy + 22), "music:next")
        return gap * 2 + side
    }

    /** The progress line from [left] to [right] at [y], with the times under it when [times]. Returns its height. */
    private fun progress(c: Canvas, s: Spec, pen: Pen, left: Float, right: Float, y: Float, times: Boolean): Float {
        val pct = (s.v("music.progress")?.toFloatOrNull() ?: return 0f) / 100f
        val track = 4f
        c.drawRoundRect(left, y - track / 2, right, y + track / 2, 2f, 2f, fill(s.track))
        val x = left + (right - left) * pct.coerceIn(0f, 1f)
        c.drawRoundRect(left, y - track / 2, max(left + track, x), y + track / 2, 2f, 2f, fill(s.accent))
        c.drawCircle(x, y, 5f, fill(s.accent))
        if (!times) return 8f
        val base = y + 8 + pen.ascent(13f)
        s.v("music.elapsed")?.let { pen.text(c, it, left, base, 13f, s.sub, Weight.Regular) }
        s.v("music.length")?.let { pen.textEnd(c, it, right, base, 13f, s.sub, Weight.Regular) }
        return 8 + pen.lineHeight(13f)
    }

    /** The title bold over the artist from ([x], [top]) within [width]; centered on [x] when [center]. Returns the bottom. */
    private fun titles(c: Canvas, s: Spec, pen: Pen, x: Float, top: Float, width: Float, title: Float, center: Boolean = false): Float {
        val name = s.v("music.title") ?: "Nothing playing"
        var y = top + pen.lineHeight(title)
        val t = pen.fit(name, width, title, Weight.Bold)
        if (center) pen.textCenter(c, t, x, y - pen.descent(title), title, s.ink, Weight.Bold) else pen.text(c, t, x, y - pen.descent(title), title, s.ink, Weight.Bold)
        val sub = title - 2
        val artist = s.v("music.artist") ?: s.v("music.app")
        artist?.let {
            y += 2 + pen.lineHeight(sub)
            val a = pen.fit(it, width, sub, Weight.Regular)
            if (center) pen.textCenter(c, a, x, y - pen.descent(sub), sub, s.sub, Weight.Regular) else pen.text(c, a, x, y - pen.descent(sub), sub, s.sub, Weight.Regular)
        }
        return y
    }

    /** A filled pill of the accent with play and "Resume", playing the last song again. */
    private fun resumePill(c: Canvas, s: Spec, pen: Pen, box: RectF) {
        c.drawRoundRect(box, box.height() / 2, box.height() / 2, fill(s.accent))
        val ink = on(s.accent)
        val label = "Resume"
        val iconSize = 18f
        val tw = pen.width(label, 15f, Weight.Bold)
        val showText = box.width() >= tw + iconSize + 40
        val x0 = if (showText) box.centerX() - (iconSize + 8 + tw) / 2 else box.centerX() - iconSize / 2
        tinted(c, s.icon("play"), ink, x0 + iconSize / 2, box.centerY(), iconSize)
        if (showText) pen.text(c, label, x0 + iconSize + 8, box.centerY() + pen.capHalf(15f, true), 15f, ink, Weight.Bold)
        val grow = max(0f, (44 - box.height()) / 2)
        s.tap(RectF(box.left, box.top - grow, box.right, box.bottom + grow), "music:resume")
    }

    /**
     * When the music app has closed: the last song's cover and name under "Last played", and a Resume pill. The cover
     * and titles open that app.
     */
    private fun lastPlayed(c: Canvas, s: Spec, pen: Pen) {
        val w = s.wDp.toFloat()
        val h = s.hDp.toFloat()
        val p = if (w < 150 || h < 130) 16f else 20f
        val open = s.v("music.last.package")?.let { "app:$it" }
        val label = "Last played"
        if (h < 130) {
            // One strip: the cover, "Last played" over the title, a play disc at the end.
            val art = min(h - 2 * p, 48f)
            val showArt = w >= 230
            if (showArt) cover(c, s, RectF(p, h / 2 - art / 2, p + art, h / 2 + art / 2))
            val disc = 44f
            val dx = w - p - disc / 2
            c.drawCircle(dx, h / 2, disc / 2, fill(s.accent))
            tinted(c, s.icon("play"), on(s.accent), dx, h / 2, disc * 0.45f)
            s.tap(RectF(dx - disc / 2, h / 2 - disc / 2, dx + disc / 2, h / 2 + disc / 2), "music:resume")
            val tx = if (showArt) p + art + 12 else p
            val tw = dx - disc / 2 - 10 - tx
            val th = pen.lineHeight(13f) + 2 + pen.lineHeight(15f)
            val top = h / 2 - th / 2
            pen.text(c, pen.fit(label, tw, 13f, Weight.Bold), tx, top + pen.lineHeight(13f) - pen.descent(13f), 13f, s.accent, Weight.Bold)
            pen.text(c, pen.fit(s.v("music.title") ?: "", tw, 15f, Weight.Bold), tx, top + th - pen.descent(15f), 15f, s.ink, Weight.Bold)
            open?.let { s.tap(RectF(p - 4, 4f, dx - disc / 2 - 6, h - 4), it) }
            return
        }
        val wide = w >= 300
        val pillH = if (w >= 300 && h >= 280) 44f else 40f
        val title = s.v("music.title") ?: ""
        val artist = s.v("music.artist") ?: s.v("music.app")
        if (!wide) {
            // Narrow: the cover on top (big when tall), then the title, "Last played", the artist, and the pill at the bottom.
            val pillTop = h - p - pillH
            val textH = pen.lineHeight(17f) + 4 + pen.lineHeight(13f)
            val tall = h >= 280
            val art = if (tall) min(w - 2 * p, pillTop - 12 - textH - 8 - pen.lineHeight(15f) - 12 - p) else min(48f, pillTop - 12 - textH - 10 - p)
            var y = p
            if (art >= 32) {
                val left = if (tall) (w - art) / 2 else p
                sleeveCover(c, s, RectF(left, p, left + art, p + art))
                y = p + art + 10
            }
            y += pen.lineHeight(17f); pen.text(c, pen.fit(title, w - 2 * p, 17f, Weight.Bold), p, y - pen.descent(17f), 17f, s.ink, Weight.Bold)
            val state = if (!tall && artist != null && pen.width("$label · $artist", 13f, Weight.Bold) <= w - 2 * p) "$label · $artist" else label
            y += 4 + pen.lineHeight(13f); pen.text(c, pen.fit(state, w - 2 * p, 13f, Weight.Bold), p, y - pen.descent(13f), 13f, s.accent, Weight.Bold)
            if (tall) artist?.let { y += 4 + pen.lineHeight(15f); pen.text(c, pen.fit(it, w - 2 * p, 15f, Weight.Regular), p, y - pen.descent(15f), 15f, s.sub, Weight.Regular) }
            open?.let { s.tap(RectF(p - 4, p - 4, w - p + 4, min(y + 4, pillTop - 6)), it) }
            resumePill(c, s, pen, RectF(p, pillTop, w - p, pillTop + pillH))
            return
        }
        val art = min(h - 2 * p, w * 0.4f)
        val tx = p + art + 14
        val tw = w - p - tx
        val titleSize = if (h >= 200) 20f else 17f
        val lines = if (h >= 200) 2 else 1
        val shown = DrawnCalendar.wrap(pen, title, tw, titleSize, lines)
        val textH = pen.capHeight(13f, true) + 6 + shown.size * pen.lineHeight(titleSize) + (if (artist != null) 2 + pen.lineHeight(15f) else 0f) + 12 + pillH
        // The cover and the words beside it, centered in the height together.
        val top = max(p, (h - max(art, textH)) / 2)
        sleeveCover(c, s, RectF(p, top, p + art, top + art))
        var y = top + pen.capHeight(13f, true)
        pen.text(c, pen.fit(label, tw, 13f, Weight.Bold), tx, y, 13f, s.accent, Weight.Bold)
        y += 6
        shown.forEach { line -> y += pen.lineHeight(titleSize); pen.text(c, line, tx, y - pen.descent(titleSize), titleSize, s.ink, Weight.Bold) }
        artist?.let { y += 2 + pen.lineHeight(15f); pen.text(c, pen.fit(it, tw, 15f, Weight.Regular), tx, y - pen.descent(15f), 15f, s.sub, Weight.Regular) }
        open?.let { s.tap(RectF(p - 4, top - 4, w - p + 4, y + 4), it) }
        val pillTop = max(top + art - pillH, y + 12)
        resumePill(c, s, pen, RectF(tx, pillTop, min(w - p, tx + 170), pillTop + pillH))
    }

    /** The last song's cover, softened a little: it's not playing. */
    private fun sleeveCover(c: Canvas, s: Spec, box: RectF) {
        cover(c, s, box)
        if (!vinyl || s.art() == null) c.drawRoundRect(box, min(16f, box.width() * 0.22f), min(16f, box.width() * 0.22f), fill(DrawnArt.withAlpha(0xFFFFFFFF.toInt(), 0x33)))
    }

    /**
     * A 2x2 with album art: the whole widget is the record's sleeve (the art itself), with the vinyl peeking into a
     * gap on the right (further out while playing). The title and controls sit on a dark fade at the bottom of the art;
     * the last song shows "Last played" there with a play disc in the sleeve's top corner.
     */
    private fun fullSleeve(c: Canvas, s: Spec, pen: Pen, art: Bitmap) {
        val w = s.wDp.toFloat()
        val h = s.hDp.toFloat()
        val last = s.v("music.last") != null
        val p = 12f
        val gap = if (last) 18f else 30f
        val sleeve = RectF(p, p, w - p - gap, h - p)
        // The record behind, its edge in the gap.
        // Small enough to hide inside the sleeve when paused.
        val r = min(sleeve.height() * 0.46f, sleeve.width() * 0.48f)
        // Out to the widget's edge while playing; paused, it slides mostly back into the sleeve.
        val cx = if (last) w - 6 - r else (sleeve.right - r - 2) + ((w - 6 - r) - (sleeve.right - r - 2)) * played(s)
        val cy = sleeve.centerY()
        c.drawCircle(cx, cy, r, fill(0xFF141417.toInt()))
        val groove = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = 0.8f; color = 0x22FFFFFF }
        var g = r * 0.95f
        while (g > r * 0.45f) { c.drawCircle(cx, cy, g, groove); g -= r * 0.06f }
        // The sleeve: the art, cropped to fill it.
        val scale = max(sleeve.width() / art.width, sleeve.height() / art.height)
        val m = Matrix().apply {
            setScale(scale, scale)
            postTranslate(sleeve.centerX() - art.width * scale / 2, sleeve.centerY() - art.height * scale / 2)
        }
        c.drawRoundRect(sleeve, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            shader = BitmapShader(art, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP).apply { setLocalMatrix(m) }
        })
        // A dark fade at the bottom for the words, and soft white on it.
        val fadeTop = sleeve.bottom - min(if (last) 104f else 92f, sleeve.height() * 0.7f)
        c.save()
        c.clipRect(sleeve.left, fadeTop, sleeve.right, sleeve.bottom)
        c.drawRoundRect(sleeve, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, fadeTop, 0f, sleeve.bottom, intArrayOf(0x00000000, 0x8C000000.toInt(), 0xCC000000.toInt()), floatArrayOf(0f, 0.4f, 1f), Shader.TileMode.CLAMP)
        })
        c.restore()
        val white = 0xFFFFFFFF.toInt()
        val soft = 0xD9FFFFFF.toInt()
        val dark = 0xFF111114.toInt()
        val tx = sleeve.left + 12
        val tw = sleeve.width() - 24
        val title = s.v("music.title") ?: ""
        if (!last) {
            val cyb = sleeve.bottom - 22f
            pen.text(c, pen.fit(title, tw, 15f, Weight.Bold), tx, cyb - 24, 15f, white, Weight.Bold)
            val playing = s.v("music.playing") != null
            c.drawCircle(sleeve.centerX(), cyb, 16f * press(s), fill(white))
            tinted(c, s.icon(if (playing) "pause" else "play"), dark, sleeve.centerX(), cyb, 14f)
            val gapX = min(38f, sleeve.width() / 2 - 14)
            tinted(c, s.icon("previous"), white, sleeve.centerX() - gapX, cyb, 16f)
            tinted(c, s.icon("next"), white, sleeve.centerX() + gapX, cyb, 16f)
            s.tap(RectF(sleeve.centerX() - 22, cyb - 22, sleeve.centerX() + 22, cyb + 22), "music:toggle")
            val side = max(10f, min(22f, gapX - 22))
            s.tap(RectF(sleeve.centerX() - gapX - side, cyb - 22, sleeve.centerX() - gapX + side, cyb + 22), "music:prev")
            s.tap(RectF(sleeve.centerX() + gapX - side, cyb - 22, sleeve.centerX() + gapX + side, cyb + 22), "music:next")
        } else {
            pen.text(c, "Last played", tx, sleeve.bottom - 54, 13f, soft, Weight.Bold)
            pen.text(c, pen.fit(title, tw, 15f, Weight.Bold), tx, sleeve.bottom - 34, 15f, white, Weight.Bold)
            (s.v("music.artist") ?: s.v("music.app"))?.let { pen.text(c, pen.fit(it, tw, 13f, Weight.Regular), tx, sleeve.bottom - 16, 13f, soft, Weight.Regular) }
            val d = 36f
            val dx = sleeve.right - 10 - d / 2
            val dy = sleeve.top + 10 + d / 2
            c.drawCircle(dx, dy, d / 2, fill(white))
            tinted(c, s.icon("play"), dark, dx, dy, 16f)
            s.tap(RectF(dx - 22, dy - 22, dx + 22, dy + 22), "music:resume")
            s.v("music.last.package")?.let { s.tap(RectF(sleeve.left, sleeve.bottom - 66, sleeve.right, sleeve.bottom), "app:$it") }
        }
    }

    fun nowPlaying(c: Canvas, s: Spec, pen: Pen, mini: Boolean = false) {
        val w = s.wDp.toFloat()
        val h = s.hDp.toFloat()
        // A 2x2 with artwork: the whole widget is the sleeve.
        if (w < 300 && h >= 130 && h < 280 && w >= 140) s.art()?.let { fullSleeve(c, s, pen, it); return }
        if (s.v("music.last") != null) { lastPlayed(c, s, pen); return }
        val p = if (w < 150 || h < 130) 16f else 20f
        when {
            h < 130 -> {
                // One strip: the cover, the titles, the controls at the end (under the titles when narrow).
                if (w >= 230) {
                    val art = min(h - 2 * p, 48f)
                    cover(c, s, RectF(p, h / 2 - art / 2, p + art, h / 2 + art / 2))
                    val disc = 40f
                    val cw = max(disc * 0.95f, 40f) * 2 + disc * 0.5f
                    val ctrlX = w - p - cw / 2
                    controls(c, s, ctrlX, h / 2, disc)
                    val tx = p + art + 12
                    val tw = ctrlX - cw / 2 - 8 - tx
                    val th = pen.lineHeight(15f) + 2 + pen.lineHeight(13f)
                    titles(c, s, pen, tx, h / 2 - th / 2, tw, 15f)
                } else {
                    // Narrow: the title alone over the controls (the artist would run into them).
                    val name = pen.fit(s.v("music.title") ?: "Nothing playing", w - 2 * p, 15f, Weight.Bold)
                    pen.textCenter(c, name, w / 2, p + pen.capHeight(15f, true), 15f, s.ink, Weight.Bold)
                    controls(c, s, w / 2, h - 28, 32f)
                }
            }
            w >= 300 && h < 280 -> {
                if (h >= 200) {
                    // Wide and fairly tall (a 3x2): the controls across the bottom, the cover and titles above them.
                    val disc = 48f
                    val cy = h - p - disc / 2
                    val art = min(cy - disc / 2 - 12 - p, w * 0.45f)
                    cover(c, s, RectF(p, p, p + art, p + art))
                    val left = p + art + 16
                    val bottom = titles(c, s, pen, left, p - 2, w - p - left, if (mini) 15f else 17f)
                    if (p + art - bottom > 16) progress(c, s, pen, left, w - p, p + art - 4, times = false)
                    controls(c, s, w / 2, cy, disc, maxW = w - 2 * p)
                    return
                }
                // Wide: a big cover on the left (no more than 40% of the width), the titles, progress and controls beside it.
                val art = min(h - 2 * p, w * 0.4f)
                cover(c, s, RectF(p, p, p + art, p + art))
                val left = p + art + 16
                val right = w - p
                val bottom = titles(c, s, pen, left, p - 2, right - left, if (mini) 15f else 17f)
                val disc = if (h >= 170 && right - left >= 170) 48f else 40f
                val cy = h - p - disc / 2
                controls(c, s, (left + right) / 2, cy, disc, maxW = right - left)
                val mid = (bottom + cy - disc / 2) / 2
                if (cy - disc / 2 - bottom > 20) progress(c, s, pen, left, right, mid, times = false)
            }
            else -> {
                // Square and tall: the cover on top (as big as fits when tall), then the titles, progress, controls.
                val disc = if (w >= 230) 52f else 44f
                val cy = h - p - disc / 2
                val titleSize = if (w >= 230) 17f else 15f
                val textH = pen.lineHeight(titleSize) + 2 + pen.lineHeight(titleSize - 2)
                val tall = h >= 300
                val progH = if (tall) 8 + pen.lineHeight(13f) + 16 else 14f
                val coverMax = cy - disc / 2 - 12 - progH - textH - 12 - p
                val art = if (!tall) min(56f, coverMax) else min(if (mini) 120f else w - 2 * p, coverMax)
                if (art >= 36) {
                    val left = if (tall) (w - art) / 2 else p
                    cover(c, s, RectF(left, p, left + art, p + art))
                }
                val top = if (art >= 36) p + art + 12 else p
                val bottom = titles(c, s, pen, p, top, w - 2 * p, titleSize)
                if (cy - disc / 2 - bottom > 18) progress(c, s, pen, p, w - p, bottom + 14, times = tall)
                controls(c, s, w / 2, cy, disc)
            }
        }
    }

    // ---- Notifications ----

    private data class Note(val n: Int, val who: String, val text: String?, val ago: String?, val pkg: String?, val initial: String?, val open: String?)

    private fun notes(s: Spec) = (1..6).mapNotNull { n ->
        s.v("notify.$n.who")?.let { Note(n, it, s.v("notify.$n.text"), s.v("notify.$n.ago"), s.v("notify.$n.package"), s.v("notify.$n.initial"), s.v("notify.$n.open")) }
    }

    /** The app's icon in a circle of [d], or its initial on a soft disc. */
    private fun appMark(c: Canvas, s: Spec, pen: Pen, note: Note, cx: Float, cy: Float, d: Float) {
        val icon = note.pkg?.let { s.appIcon(it) }
        if (icon != null) {
            c.drawBitmap(icon, null, RectF(cx - d / 2, cy - d / 2, cx + d / 2, cy + d / 2), Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG))
            return
        }
        c.drawCircle(cx, cy, d / 2, fill(DrawnArt.withAlpha(s.accent, 0x2E)))
        pen.textCenter(c, (note.initial ?: note.who.take(1)).uppercase(), cx, cy + pen.capHalf(15f, true), 15f, s.accent, Weight.Bold)
    }

    fun notifications(c: Canvas, s: Spec, pen: Pen) {
        val w = s.wDp.toFloat()
        val h = s.hDp.toFloat()
        val p = if (w < 150 || h < 130) 16f else 20f
        val list = notes(s)
        if (list.isEmpty()) {
            // Nothing missed: a big smile, calm.
            if (h < 130) {
                val d = 34f
                tinted(c, s.icon("smile"), s.accent, p + d / 2, h / 2, d)
                pen.text(c, pen.fit(s.v("notify.phrase") ?: "All good", w - 2 * p - d - 12, 17f, Weight.Bold), p + d + 12, h / 2 + pen.capHalf(17f, true), 17f, s.ink, Weight.Bold)
                return
            }
            val labelBase = p + pen.capHeight(15f, false)
            pen.text(c, "Notifications", p, labelBase, 15f, s.sub, Weight.Medium)
            val textBase = h - p - pen.descent(15f)
            val d = min(if (h >= 170) 72f else 48f, textBase - labelBase - 40)
            val cy = (labelBase + textBase - pen.lineHeight(15f)) / 2
            c.drawCircle(w / 2, cy, d * 0.72f, fill(DrawnArt.withAlpha(s.accent, 0x24)))
            tinted(c, s.icon("smile"), s.accent, w / 2, cy, d)
            pen.textCenter(c, pen.fit(s.v("notify.empty") ?: s.v("notify.phrase") ?: "Nothing new", w - 2 * p, 15f, Weight.Medium), w / 2, textBase, 15f, s.ink, Weight.Medium)
            return
        }
        val count = s.v("notify.count")
        if (h < 130) {
            // One strip: the latest, with the count at the end.
            val first = list.first()
            val d = 30f
            appMark(c, s, pen, first, p + d / 2, h / 2, d)
            val chip = count?.let { pen.width(it, 13f, Weight.Bold) + 16 } ?: 0f
            if (count != null) {
                val r = RectF(w - p - chip, h / 2 - 12, w - p, h / 2 + 12)
                c.drawRoundRect(r, 12f, 12f, fill(s.accent))
                pen.textCenter(c, count, r.centerX(), h / 2 + pen.capHalf(13f, true), 13f, on(s.accent), Weight.Bold)
            }
            val tx = p + d + 10
            val tw = w - p - chip - 8 - tx
            pen.text(c, pen.fit(first.who, tw, 15f, Weight.Bold), tx, h / 2 - 2, 15f, s.ink, Weight.Bold)
            first.text?.let { pen.text(c, pen.fit(it, tw, 13f, Weight.Regular), tx, h / 2 + 2 + pen.ascent(13f), 13f, s.sub, Weight.Regular) }
            s.tap(RectF(0f, 0f, w, h), first.open)
            return
        }
        // A header: the count big on narrow sizes, beside the label when wide.
        val labelBase = p + pen.capHeight(15f, false)
        pen.text(c, "Missed", p, labelBase, 15f, s.sub, Weight.Medium)
        var y = labelBase
        val wide = w >= 250
        val new = s.v("notify.new") ?: count?.let { "$it new" }
        if (new != null) {
            if (wide) pen.textEnd(c, new, w - p, labelBase, 15f, s.accent, Weight.Bold)
            else {
                y += 6 + pen.lineHeight(28f)
                pen.text(c, pen.fit(new, w - 2 * p, 28f, Weight.Bold), p, y - pen.descent(28f), 28f, s.ink, Weight.Bold)
            }
        }
        y += 16
        val d = 32f
        val rowH = max(d, pen.lineHeight(15f) + 2 + pen.lineHeight(13f))
        val gap = 12f
        for (note in list) {
            if (y + rowH > h - p + 2) break
            val cy = y + rowH / 2
            appMark(c, s, pen, note, p + d / 2, cy, d)
            val tx = p + d + 12
            val agoW = if (wide && note.ago != null) pen.width(note.ago, 13f, Weight.Regular) + 8 else 0f
            val tw = w - p - agoW - tx
            pen.text(c, pen.fit(note.who, tw, 15f, Weight.Bold), tx, cy - 1, 15f, s.ink, Weight.Bold)
            note.text?.let { pen.text(c, pen.fit(it, w - p - tx, 13f, Weight.Regular), tx, cy + 3 + pen.ascent(13f), 13f, s.sub, Weight.Regular) }
            if (agoW > 0) pen.textEnd(c, note.ago!!, w - p, cy - 1, 13f, s.sub, Weight.Regular)
            s.tap(RectF(p - 4, y - 4, w - p + 4, y + rowH + 4), note.open)
            y += rowH + gap
        }
    }
}
