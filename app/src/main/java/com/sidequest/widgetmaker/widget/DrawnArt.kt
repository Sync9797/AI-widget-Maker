package com.sidequest.widgetmaker.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * Widgets drawn whole as one picture, the way Claude's own widgets are: free curves, soft fills and exact type,
 * which a home screen's building blocks can't do. Our data and permissions, a drawn look. A design opts in with
 * "drawn" (see [com.sidequest.widgetmaker.spec.WidgetDesign.drawn]); its own root stays as the fallback.
 *
 * Sizes are in dp and sp like the rest of the widget, turned into pixels by [density] and [fontScale].
 */
object DrawnArt {
    /** What a drawn widget needs: its size, the screen, its colors and its values. */
    class Spec(
        val wDp: Int,
        val hDp: Int,
        val density: Float,
        val fontScale: Float,
        /** Main text. */
        val ink: Int,
        /** Soft text. */
        val sub: Int,
        /** Faint lines and tracks. */
        val track: Int,
        val values: Map<String, String>,
        /** The theme's accent, for rules and marks that don't carry a meaning of their own. */
        val accent: Int = ink,
        /** A full-color weather picture by its Meteocons name ("clear_day"), as a still; null if there's none. */
        val picture: (String) -> Bitmap? = { null },
        /** One of the app's icons by name ("calendar"), white on clear, to be tinted when drawn; null if there's none. */
        val icon: (String) -> Bitmap? = { null },
        /** The album art of what's playing, if any. */
        val art: () -> Bitmap? = { null },
        /** An installed app's icon by package name, if it's there. */
        val appIcon: (String) -> Bitmap? = { null },
    ) {
        /** Tap areas the drawing asks for, in dp from the panel's top left, each with its tap ("{calendar.1.link}"). */
        val taps = mutableListOf<Tap>()

        /** Asks for a tap area: [tap] (a design tap, filled from the values when it's used) over [area]. */
        fun tap(area: android.graphics.RectF, tap: String?) {
            if (!tap.isNullOrBlank()) taps += Tap(android.graphics.RectF(area), tap)
        }
    }

    /** A tap area over a drawn widget. */
    data class Tap(val area: android.graphics.RectF, val tap: String)

    /** A drawn widget: its picture, and the parts of it that open something of their own. */
    class Drawn(val bitmap: Bitmap, val taps: List<Tap>)

    /**
     * [design]'s drawn picture for a panel [wDp]×[hDp] of [shape], in [styler]'s colors, or null when it isn't
     * drawn there (no drawing, or a pill or round shape, which keep the design's own layout).
     */
    fun forPanel(
        context: android.content.Context, design: com.sidequest.widgetmaker.spec.WidgetDesign, shape: com.sidequest.widgetmaker.spec.WidgetShape,
        wDp: Int, hDp: Int, styler: com.sidequest.widgetmaker.spec.Styler, values: Map<String, String>, dark: Boolean,
    ): Drawn? {
        val name = design.drawn ?: return null
        if (com.sidequest.widgetmaker.spec.Shapes.family(shape) != com.sidequest.widgetmaker.spec.ShapeFamily.card) return null
        val role = com.sidequest.widgetmaker.spec.Role.Text
        val res = context.resources
        val spec = Spec(
            wDp, hDp, res.displayMetrics.density, res.configuration.fontScale,
            ink = styler.argb(role, "#FF0D2142", dark),
            sub = styler.argb(role, "#B30D2142", dark),
            track = (styler.argb(role, "#FF0D2142", dark) and 0x00FFFFFF) or (0x33 shl 24),
            values = values,
            accent = styler.argb(com.sidequest.widgetmaker.spec.Role.Strong, "#FF6B5BD6", dark),
            picture = { mc -> stillOf(context, mc) },
            icon = { name -> iconOf(context, name) },
            art = { if (name in MEDIA) com.sidequest.widgetmaker.music.Music.art(context) else null },
            appIcon = { pkg -> AppIcons.bitmap(context, pkg, (40 * res.displayMetrics.density).roundToInt()) },
        )
        return draw(name, spec)?.let { Drawn(it, spec.taps.toList()) }
    }

    /** The names a design's "drawn" can take, and what each is (told to Claude, see Prompts). */
    val ABOUT = linkedMapOf(
        "heartRate" to "heart rate now with today's curve",
        "sleep" to "last night's sleep, its stages and the week",
        "stress" to "today's stress with its curve",
        "activity" to "steps to the goal, with kcal and heart rate",
        "date" to "today's date as a giant day number under the next events",
        "briefing" to "the day: next event, drive time and health over a giant day number, with the temperature",
        "forecast" to "the weather now with the next hours and the days ahead as low-to-high bars",
        "weatherGauge" to "the temperature on a gauge from today's low to high",
        "upcoming" to "the next event big with its time, then the events after it, and a + to add one",
        "monthAgenda" to "this month's grid beside the next events (a big date on small sizes)",
        "month" to "this month's grid with today marked and event days dotted (two months when wide)",
        "briefingList" to "a greeting over the day as icon rows: weather, next event, drive, charge, steps",
        "smartStack" to "the one thing that matters now: an event about to start, else the weather (music keeps its own layout)",
        "nowPlaying" to "what's playing: the cover, title and artist, progress, and previous / play-pause / next",
        "musicMini" to "a compact player: a small cover, title and artist, and the three controls",
        "notifications" to "missed messages as rows of app icon, who and what; a big smile when there are none",
        "crypto" to "Bitcoin's price big with its change, then other coins as rows",
        "commute" to "the drive time big, a lane colored by traffic, then the next event and the weather when tall",
        "news" to "the lead local headline big, then more headlines as rows",
        "quote" to "the hour's Reformed quote ({quote}) big in a speech bubble, who said it ({quote.author}) under the tail",
        "events" to "the next event nearby big with when and where, then more as rows with day tiles",
        "battery" to "the phone's battery big with a battery cell filled to it, time left, and memory, storage and heat when tall",
        "deviceRings" to "each device's battery as a ring with its icon and % inside and its name under it",
        "phoneHealth" to "memory, storage, heat and battery as rows with bars (rings when wide and short)",
    )

    /** Drawings that show the album art. */
    private val MEDIA = setOf("nowPlaying", "musicMini")

    /** The first frame of a Meteocons picture, kept once loaded (they're small, and the same few come up again). */
    private val icons = java.util.concurrent.ConcurrentHashMap<String, Bitmap>()

    /** The app's icon [name] (icon_<name>) drawn white at 64 px, cached; null if there's none. */
    internal fun iconOf(context: android.content.Context, name: String): Bitmap? = icons[name] ?: run {
        val id = context.resources.getIdentifier("icon_$name", "drawable", context.packageName)
        if (id == 0) return null
        val d = androidx.core.content.ContextCompat.getDrawable(context, id) ?: return null
        val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, 64, 64)
        d.setTint(0xFFFFFFFF.toInt())
        d.draw(Canvas(bmp))
        icons[name] = bmp
        bmp
    }

    private val stills = java.util.concurrent.ConcurrentHashMap<String, Bitmap>()

    private fun stillOf(context: android.content.Context, mc: String): Bitmap? = stills[mc] ?: run {
        val id = context.resources.getIdentifier("mc_%s_00".format(mc), "drawable", context.packageName)
        if (id == 0) null else android.graphics.BitmapFactory.decodeResource(context.resources, id)?.also { stills[mc] = it }
    }
    val NAMES: Set<String> get() = ABOUT.keys

    /** [name]'s picture, or null if there's no such drawing. Kept to about a million pixels (widget updates are limited). */
    fun draw(name: String, spec: Spec): Bitmap? {
        if (name !in NAMES) return null
        if (name == "smartStack" && !DrawnBriefs.drawsSmartStack(spec)) return null
        val scale = min(spec.density, kotlin.math.sqrt(1_200_000f / max(1, spec.wDp * spec.hDp)))
        val out = Bitmap.createBitmap((spec.wDp * scale).roundToInt().coerceAtLeast(8), (spec.hDp * scale).roundToInt().coerceAtLeast(8), Bitmap.Config.ARGB_8888)
        val c = Canvas(out)
        c.scale(scale, scale)
        // Everything below is laid out in dp.
        val pen = Pen(spec)
        when (name) {
            "heartRate" -> heartRate(c, spec, pen)
            "sleep" -> DrawnHealth.sleep(c, spec, pen)
            "stress" -> DrawnHealth.stress(c, spec, pen)
            "activity" -> DrawnHealth.activity(c, spec, pen)
            "date" -> DrawnDay.date(c, spec, pen)
            "briefing" -> DrawnDay.briefing(c, spec, pen)
            "forecast" -> DrawnWeather.forecast(c, spec, pen)
            "weatherGauge" -> DrawnWeather.gauge(c, spec, pen)
            "upcoming" -> DrawnCalendar.upcoming(c, spec, pen)
            "monthAgenda" -> DrawnCalendar.monthAgenda(c, spec, pen)
            "month" -> DrawnCalendar.monthOnly(c, spec, pen)
            "briefingList" -> DrawnBriefs.briefingList(c, spec, pen)
            "smartStack" -> DrawnBriefs.smartStack(c, spec, pen)
            "nowPlaying" -> DrawnMedia.nowPlaying(c, spec, pen)
            "musicMini" -> DrawnMedia.nowPlaying(c, spec, pen, mini = true)
            "notifications" -> DrawnMedia.notifications(c, spec, pen)
            "crypto" -> DrawnFeeds.crypto(c, spec, pen)
            "commute" -> DrawnFeeds.commute(c, spec, pen)
            "news" -> DrawnFeeds.news(c, spec, pen)
            "events" -> DrawnFeeds.events(c, spec, pen)
            "quote" -> DrawnQuote.quote(c, spec, pen)
            "battery" -> DrawnPower.battery(c, spec, pen)
            "deviceRings" -> DrawnPower.deviceRings(c, spec, pen)
            "phoneHealth" -> DrawnPower.phoneHealth(c, spec, pen)
        }
        return out
    }

    /** [key]'s value, or null when it's missing, blank or a placeholder. */
    internal fun Spec.v(key: String): String? = values[key]?.trim()?.takeIf { it.isNotEmpty() && it != "--" && it != "—" && '{' !in it }

    // ---- Heart rate ----

    /** Heart red: a color that means something, kept in every theme. */
    private const val HEART = 0xFFFF4D6A.toInt()

    private fun heartRate(c: Canvas, s: Spec, pen: Pen) {
        val w = s.wDp.toFloat()
        val h = s.hDp.toFloat()
        val pad = if (s.wDp < 150 || s.hDp < 130) 16f else 20f
        val series = smooth(s.values["health.heart.series"].orEmpty().split(',').mapNotNull { it.trim().toIntOrNull() }, 48)
        val last = s.values["health.heart.last"]?.takeIf { it.isNotBlank() && it != "--" }
        val hero = last ?: "—"
        val lo = s.values["health.heartMin"]
        val hi = s.values["health.heartMax"]
        val resting = s.values["health.restingHeart"]?.filter { it.isDigit() }?.toIntOrNull()
        val range = if (lo != null && hi != null) "$lo–$hi" else null

        // One row: the heart, the number, and a little line of the day beside it.
        if (h < 130) {
            val mid = h / 2
            heart(c, pad + 11, mid, 22f, HEART)
            val x = pad + 30
            val heroSize = 34f
            val base = mid + pen.capHalf(heroSize, bold = true)
            pen.text(c, hero, x, base, heroSize, s.ink, Weight.Bold)
            val after = x + pen.width(hero, heroSize, Weight.Bold) + 4
            pen.text(c, "bpm", after, base, 15f, s.sub, Weight.Regular)
            val chartLeft = after + pen.width("bpm", 15f, Weight.Regular) + 16
            if (w - pad - chartLeft > 40 && series.size > 1) {
                curve(c, series, chartLeft, pad, w - pad, h - pad, null, s, glowDot = true)
            }
            return
        }

        val wide = w >= 250 && h < 280
        val big = h >= 280
        // Label: the heart and its name, top left; today's range at the end when there's room.
        val labelBase = pad + pen.capHeight(15f, bold = false)
        heart(c, pad + 8, labelBase - pen.capHeight(15f, false) / 2, 16f, HEART)
        pen.text(c, "Heart rate", pad + 22, labelBase, 15f, s.sub, Weight.Medium)
        if (range != null && w >= 200 && !wide) pen.textEnd(c, range, w - pad, labelBase, 15f, s.sub, Weight.Regular)

        if (wide) {
            // Wide: the number on the left, the day's line on the right.
            val leftW = min(160f, w * 0.42f)
            val heroSize = if (h >= 170) 48f else 34f
            val heroBase = labelBase + 10 + pen.capHeight(heroSize, true)
            pen.text(c, hero, pad, heroBase, heroSize, s.ink, Weight.Bold)
            pen.text(c, "bpm", pad + pen.width(hero, heroSize, Weight.Bold) + 4, heroBase, 15f, s.sub, Weight.Regular)
            var y = heroBase + 22
            if (range != null && y < h - pad) { pen.text(c, "Today $range", pad, y, 15f, s.sub, Weight.Regular); y += 20 }
            if (resting != null && y < h - pad) pen.text(c, "Resting $resting", pad, y, 15f, s.sub, Weight.Regular)
            val left = pad + leftW + 8
            val times = h >= 150
            val bottom = h - pad - if (times) 20 else 0
            if (series.size > 1) curve(c, series, left, pad + 4, w - pad, bottom, resting, s, glowDot = true) else empty(c, left, w - pad, bottom, s, pen)
            if (times) timeLabels(c, s, pen, left, w - pad, h - pad)
            return
        }

        // Small, tall and large: the number under the label, the line under it.
        val heroSize = if (big) 48f else if (h >= 170) 48f else 34f
        val heroBase = labelBase + 10 + pen.capHeight(heroSize, true)
        pen.text(c, hero, pad, heroBase, heroSize, s.ink, Weight.Bold)
        pen.text(c, "bpm", pad + pen.width(hero, heroSize, Weight.Bold) + 4, heroBase, 15f, s.sub, Weight.Regular)
        val stats = big && w >= 150
        val statsH = if (stats) 52f else 0f
        val times = h >= 170
        val chartTop = heroBase + 14
        val chartBottom = h - pad - statsH - if (times) 20 else 0
        if (chartBottom - chartTop > 24) {
            if (series.size > 1) curve(c, series, pad, chartTop, w - pad, chartBottom, if (big) resting else null, s, glowDot = true)
            else empty(c, pad, w - pad, chartBottom, s, pen)
            if (times) timeLabels(c, s, pen, pad, w - pad, chartBottom + 18)
        }
        if (stats) {
            // Three values on the ground, evenly across: resting, HRV and the day's peak.
            val parts = listOfNotNull(
                resting?.let { "$it" to "resting" },
                s.values["health.hrv"]?.takeIf { it.isNotBlank() && it != "--" }?.let { it to "HRV" },
                hi?.let { it to "peak" },
            ).let { all ->
                // Only as many as fit side by side, widest first to go.
                var shown = all
                while (shown.size > 1 && shown.sumOf { (v, _) -> pen.width(v, 20f, Weight.Bold).toDouble() + 16 } > w - 2 * pad) shown = shown.dropLast(1)
                shown
            }
            val col = (w - 2 * pad) / max(1, parts.size)
            val valueBase = h - pad - 18
            parts.forEachIndexed { i, (v, label) ->
                val x = pad + col * i
                pen.text(c, v, x, valueBase, 20f, s.ink, Weight.Bold)
                pen.text(c, label, x, h - pad, 13f, s.sub, Weight.Regular)
            }
        }
    }

    /** The day's first, middle (when wide) and latest times under a line from [left] to [right]. */
    internal fun timeLabels(c: Canvas, s: Spec, pen: Pen, left: Float, right: Float, base: Float, key: String = "health.heart") {
        s.values["$key.start"]?.let { pen.text(c, it, left, base, 13f, s.sub, Weight.Regular) }
        if (right - left >= 230) s.values["$key.mid"]?.let { pen.textCenter(c, it, (left + right) / 2, base, 13f, s.sub, Weight.Regular) }
        s.values["$key.end"]?.let { pen.textEnd(c, it, right, base, 13f, s.sub, Weight.Regular) }
    }

    /** No readings yet: a dotted line where the day's would be, and what it waits for. */
    internal fun empty(c: Canvas, left: Float, right: Float, bottom: Float, s: Spec, pen: Pen) {
        val y = bottom - 12
        c.drawLine(left, y, right, y, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = s.track; strokeWidth = 2f; strokeCap = Paint.Cap.ROUND; pathEffect = DashPathEffect(floatArrayOf(2f, 6f), 0f)
        })
        pen.text(c, "Waiting for readings", left, y - 10, 13f, s.sub, Weight.Regular)
    }

    /**
     * The day's line inside the box: a smooth curve in heart red over a fill that fades away, a dashed line at
     * [resting] when given, and the latest reading as a dot with a soft halo.
     */
    internal fun curve(c: Canvas, values: List<Float>, left: Float, top: Float, right: Float, bottom: Float, resting: Int?, s: Spec, glowDot: Boolean, color: Int = HEART, range: Pair<Float, Float>? = null) {
        val halo = 7f
        val lo = range?.first ?: (min(values.min(), resting?.toFloat() ?: Float.MAX_VALUE) - 4)
        val hi = range?.second ?: (values.max() + 4)
        val l = left
        val r = right - halo
        val t = top + halo
        val b = bottom
        fun x(i: Int) = l + (r - l) * i / (values.size - 1)
        fun y(v: Float) = b - (b - t) * (v - lo) / max(1f, hi - lo)
        val pts = values.mapIndexed { i, v -> x(i) to y(v) }
        val line = Path().apply {
            moveTo(pts[0].first, pts[0].second)
            // Catmull-Rom through the points, as cubic curves: smooth, and through every reading.
            for (i in 0 until pts.size - 1) {
                val p0 = pts[max(0, i - 1)]; val p1 = pts[i]; val p2 = pts[i + 1]; val p3 = pts[min(pts.size - 1, i + 2)]
                cubicTo(
                    p1.first + (p2.first - p0.first) / 6, p1.second + (p2.second - p0.second) / 6,
                    p2.first - (p3.first - p1.first) / 6, p2.second - (p3.second - p1.second) / 6,
                    p2.first, p2.second,
                )
            }
        }
        val fill = Path(line).apply { lineTo(pts.last().first, b); lineTo(pts.first().first, b); close() }
        c.drawPath(fill, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, t, 0f, b, withAlpha(color, 0x59), withAlpha(color, 0x00), Shader.TileMode.CLAMP)
        })
        resting?.let {
            val ry = y(it.toFloat())
            c.drawLine(l, ry, r, ry, Paint(Paint.ANTI_ALIAS_FLAG).apply {
                this.color = s.track; strokeWidth = 1.5f; pathEffect = DashPathEffect(floatArrayOf(4f, 4f), 0f)
            })
        }
        c.drawPath(line, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color; style = Paint.Style.STROKE; strokeWidth = 2.5f; strokeJoin = Paint.Join.ROUND; strokeCap = Paint.Cap.ROUND
        })
        if (glowDot) {
            val (dx, dy) = pts.last()
            c.drawCircle(dx, dy, halo, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = withAlpha(color, 0x40) })
            c.drawCircle(dx, dy, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
        }
    }

    /** A filled heart [size] across, centered on ([cx], [cy]). */
    internal fun heart(c: Canvas, cx: Float, cy: Float, size: Float, color: Int) {
        val s = size / 24f
        val p = Path().apply {
            // Material's heart, in a 24 box.
            moveTo(12f, 21.35f)
            lineTo(10.55f, 20.03f)
            cubicTo(5.4f, 15.36f, 2f, 12.28f, 2f, 8.5f)
            cubicTo(2f, 5.42f, 4.42f, 3f, 7.5f, 3f)
            cubicTo(9.24f, 3f, 10.91f, 3.81f, 12f, 5.09f)
            cubicTo(13.09f, 3.81f, 14.76f, 3f, 16.5f, 3f)
            cubicTo(19.58f, 3f, 22f, 5.42f, 22f, 8.5f)
            cubicTo(22f, 12.28f, 18.6f, 15.36f, 13.45f, 20.04f)
            close()
        }
        c.save()
        c.translate(cx - size / 2, cy - size / 2)
        c.scale(s, s)
        c.drawPath(p, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color })
        c.restore()
    }

    /** [values] averaged down to at most [count] points, so the curve is calm rather than jagged. */
    internal fun smooth(values: List<Int>, count: Int): List<Float> {
        if (values.size <= count) return values.map { it.toFloat() }
        return (0 until count).map { i ->
            val from = values.size * i / count
            val to = max(from + 1, values.size * (i + 1) / count)
            values.subList(from, to).average().toFloat()
        }
    }

    internal fun withAlpha(color: Int, alpha: Int) = (color and 0x00FFFFFF) or (alpha shl 24)

    // ---- Type ----

    enum class Weight { Regular, Medium, Bold }

    /** Draws text in sp at dp positions (the canvas is already in dp): sizes follow the phone's text size. */
    internal class Pen(private val spec: Spec) {
        private val faces = mapOf(
            Weight.Regular to Typeface.create("sans-serif", Typeface.NORMAL),
            Weight.Medium to Typeface.create("sans-serif-medium", Typeface.NORMAL),
            Weight.Bold to Typeface.create("sans-serif", Typeface.BOLD),
        )

        private fun paint(size: Float, color: Int, weight: Weight) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = faces[weight]
            textSize = size * spec.fontScale
            this.color = color
            // Big numbers sit a little tighter, as display type does.
            if (size >= 28) letterSpacing = -0.02f
        }

        fun width(text: String, size: Float, weight: Weight) = paint(size, 0, weight).measureText(text)

        fun capHeight(size: Float, bold: Boolean): Float {
            val b = android.graphics.Rect()
            paint(size, 0, if (bold) Weight.Bold else Weight.Regular).getTextBounds("8", 0, 1, b)
            return b.height().toFloat()
        }

        fun capHalf(size: Float, bold: Boolean) = capHeight(size, bold) / 2

        /** A line of text at [size]: from the top of its tallest letter to the bottom of its lowest. */
        fun lineHeight(size: Float) = paint(size, 0, Weight.Regular).fontMetrics.let { it.descent - it.ascent }
        fun ascent(size: Float) = -paint(size, 0, Weight.Regular).fontMetrics.ascent
        fun descent(size: Float) = paint(size, 0, Weight.Regular).fontMetrics.descent

        /** [text], cut short with "…" so it's no wider than [max]. */
        fun fit(text: String, max: Float, size: Float, weight: Weight): String {
            if (width(text, size, weight) <= max) return text
            var n = text.length
            while (n > 1 && width(text.take(n).trimEnd() + "…", size, weight) > max) n--
            return text.take(n).trimEnd() + "…"
        }

        fun text(c: Canvas, text: String, x: Float, baseline: Float, size: Float, color: Int, weight: Weight) =
            c.drawText(text, x, baseline, paint(size, color, weight))

        fun textEnd(c: Canvas, text: String, right: Float, baseline: Float, size: Float, color: Int, weight: Weight) =
            c.drawText(text, right - width(text, size, weight), baseline, paint(size, color, weight))

        fun textCenter(c: Canvas, text: String, center: Float, baseline: Float, size: Float, color: Int, weight: Weight) =
            c.drawText(text, center - width(text, size, weight) / 2, baseline, paint(size, color, weight))
    }
}
