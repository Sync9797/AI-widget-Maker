package com.sidequest.widgetmaker.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import com.sidequest.widgetmaker.spec.WidgetShape
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sign
import kotlin.math.sin

/**
 * Draws widget panels in any shape. Widgets can only show rectangles (and,
 * on Android 12+, rounded corners), so a shaped panel is an image: the
 * shape's fill, plus a soft edge on top, with the content drawn over both.
 */
object ShapePainter {
    /** Panels are drawn at most this many pixels across (they're scaled up smoothly). */
    const val MAX_SIDE = 480

    /** The bitmap size for a panel of [w]×[h] pixels. */
    fun outSize(w: Int, h: Int): Pair<Int, Int> {
        val scale = min(1f, MAX_SIDE.toFloat() / max(w, h))
        return max(8, (w * scale).roundToInt()) to max(8, (h * scale).roundToInt())
    }

    /** The outline of [shape] filling [w]×[h] pixels; [radius] for the rounded ones. */
    fun path(shape: WidgetShape, w: Float, h: Float, radius: Float, inset: Float = 0f): Path {
        val r = RectF(inset, inset, w - inset, h - inset)
        val rad = max(0f, radius - inset)
        return Path().apply {
            when (shape) {
                WidgetShape.rounded, WidgetShape.pill -> addRoundRect(r, rad, rad, Path.Direction.CW)
                WidgetShape.stadium -> min(r.width(), r.height()).div(2).let { addRoundRect(r, it, it, Path.Direction.CW) }
                WidgetShape.clover -> polar(this, r, square = true) { t -> 0.86 + 0.14 * cos(4 * t - PI) }
                // Five petals, one pointing up (screen y runs down, so up is t = 3π/2).
                WidgetShape.flower -> polar(this, r, square = true) { t -> 0.87 + 0.13 * cos(5 * (t + PI / 2)) }
                WidgetShape.pebble -> polar(this, r, square = false) { t -> 1 + 0.06 * cos(2 * t + 0.6) + 0.04 * cos(3 * t + 1.9) }
                WidgetShape.ticket -> ticket(this, r, rad)
                WidgetShape.leaf, WidgetShape.leafReverse -> {
                    val side = min(r.width(), r.height())
                    val corners = if (shape == WidgetShape.leaf) com.sidequest.widgetmaker.spec.Shapes.LEAF_CORNERS else com.sidequest.widgetmaker.spec.Shapes.LEAF_REVERSE_CORNERS
                    val (tl, tr, br, bl) = corners.map { max(0f, it * side - inset) }
                    addRoundRect(r, floatArrayOf(tl, tl, tr, tr, br, br, bl, bl), Path.Direction.CW)
                }
                WidgetShape.circle -> addOval(r, Path.Direction.CW)
                // Built in a square, then stretched to the box like the other round shapes.
                WidgetShape.sideCircle -> stretched(this, r) { p, sq -> sideCircle(p, sq) }
                WidgetShape.gem -> stretched(this, r) { p, sq -> gem(p, sq) }
                // Eight soft scallops; twelve small rays.
                WidgetShape.softBurst -> polar(this, r, square = true) { t -> 0.9 + 0.1 * cos(8 * t) }
                WidgetShape.sunny -> polar(this, r, square = true) { t -> 0.94 + 0.06 * cos(12 * t) }
                // A squircle whose sides puff out a little between its corners.
                WidgetShape.puffy -> polar(this, r, square = false) { t ->
                    val c = abs(cos(t)); val sn = abs(sin(t))
                    val n = 3.2
                    (1.0 / (c.pow(n) + sn.pow(n)).pow(1 / n)) * (1 + 0.035 * cos(8 * t))
                }
                WidgetShape.arch -> {
                    val bottom = min(rad * 0.35f, r.width() / 6)
                    addRoundRect(r, floatArrayOf(r.width() / 2, r.width() / 2, r.width() / 2, r.width() / 2, bottom, bottom, bottom, bottom), Path.Direction.CW)
                }
                WidgetShape.squircle -> squircle(this, r)
                WidgetShape.cookie -> cookie(this, r, lobes = 9)
            }
        }
    }

    /** A superellipse: flat sides blending into soft corners. */
    private fun squircle(path: Path, r: RectF, n: Double = 4.5) {
        val cx = r.centerX(); val cy = r.centerY(); val a = r.width() / 2; val b = r.height() / 2
        val steps = 120
        for (i in 0..steps) {
            val t = 2 * PI * i / steps
            val c = cos(t); val s = sin(t)
            val x = cx + a * sign(c) * abs(c).pow(2 / n)
            val y = cy + b * sign(s) * abs(s).pow(2 / n)
            if (i == 0) path.moveTo(x.toFloat(), y.toFloat()) else path.lineTo(x.toFloat(), y.toFloat())
        }
        path.close()
    }

    /** Material 3 Expressive's "cookie": a circle with soft scalloped bumps. */
    private fun cookie(path: Path, r: RectF, lobes: Int) {
        val cx = r.centerX(); val cy = r.centerY(); val rad = min(r.width(), r.height()) / 2
        val depth = rad * 0.075
        val steps = 240
        for (i in 0..steps) {
            val t = 2 * PI * i / steps
            val rr = rad - depth + depth * cos(lobes * t)
            val x = cx + rr * cos(t); val y = cy + rr * sin(t)
            if (i == 0) path.moveTo(x.toFloat(), y.toFloat()) else path.lineTo(x.toFloat(), y.toFloat())
        }
        path.close()
    }

    /**
     * A closed outline whose distance from the center follows [radius] (at angle t, in radians),
     * scaled so its widest point touches the box: a circle's box when [square], else [r] itself.
     */
    private fun polar(path: Path, r: RectF, square: Boolean, radius: (Double) -> Double) {
        val steps = 360
        val pts = (0..steps).map { val t = 2 * PI * it / steps; radius(t).let { rr -> rr * cos(t) to rr * sin(t) } }
        // Centered on the outline's own bounds, so a shape that reaches further one way (five petals)
        // still sits in the middle of its cell.
        val minX = pts.minOf { it.first }; val maxX = pts.maxOf { it.first }
        val minY = pts.minOf { it.second }; val maxY = pts.maxOf { it.second }
        val spanX = (maxX - minX) / 2; val spanY = (maxY - minY) / 2
        val midX = (maxX + minX) / 2; val midY = (maxY + minY) / 2
        val side = min(r.width(), r.height()) / 2
        // A square shape scales evenly, so its leaves or petals stay the same size all round.
        // A round shape stretches evenly to its box (it may be a little taller than wide, as One UI's widgets are),
        // so its leaves or petals keep their proportions; others fill it each way.
        val a = if (square) r.width() / 2 / max(spanX, spanY) else r.width() / 2 / spanX
        val b = if (square) r.height() / 2 / max(spanX, spanY) else r.height() / 2 / spanY
        pts.forEachIndexed { i, (px, py) ->
            val x = r.centerX() + a * (px - midX); val y = r.centerY() + b * (py - midY)
            if (i == 0) path.moveTo(x.toFloat(), y.toFloat()) else path.lineTo(x.toFloat(), y.toFloat())
        }
        path.close()
    }

    /** Two circles, bottom left and top right, joined into one capsule slanting across the square. */
    /** [build] drawn in the square at [r]'s middle, then stretched to fill [r]. */
    private fun stretched(path: Path, r: RectF, build: (Path, RectF) -> Unit) {
        val side = min(r.width(), r.height())
        val square = RectF(r.centerX() - side / 2, r.centerY() - side / 2, r.centerX() + side / 2, r.centerY() + side / 2)
        val shape = Path().also { build(it, square) }
        shape.transform(android.graphics.Matrix().apply { setScale(r.width() / side, r.height() / side, r.centerX(), r.centerY()) })
        path.addPath(shape)
    }

    private fun sideCircle(path: Path, r: RectF) {
        val side = min(r.width(), r.height())
        val left = r.centerX() - side / 2; val top = r.centerY() - side / 2
        val end = side * com.sidequest.widgetmaker.spec.Shapes.SIDE_CIRCLE_END
        val ax = left + end; val ay = top + side - end // bottom left
        val bx = left + side - end; val by = top + end // top right
        // The band between them: the two centers pushed out sideways by the radius.
        val len = kotlin.math.hypot((bx - ax).toDouble(), (by - ay).toDouble()).toFloat()
        val nx = -(by - ay) / len * end; val ny = (bx - ax) / len * end
        val shape = Path().apply {
            addCircle(ax, ay, end, Path.Direction.CW)
            op(Path().apply { addCircle(bx, by, end, Path.Direction.CW) }, Path.Op.UNION)
            op(Path().apply {
                moveTo(ax + nx, ay + ny); lineTo(bx + nx, by + ny); lineTo(bx - nx, by - ny); lineTo(ax - nx, ay - ny); close()
            }, Path.Op.UNION)
        }
        path.addPath(shape)
    }

    /** A rounded square turned 45° (Material 3 Expressive's gem), as big as the box allows. */
    private fun gem(path: Path, r: RectF) {
        val box = min(r.width(), r.height())
        // A rounded square of side a, corner radius c, turned 45°, reaches (a/2 - c)·√2 + c from its middle.
        val ratio = 0.3f
        val a = box / 2 / ((0.5f - ratio) * 1.41421356f + ratio)
        val c = a * ratio
        val square = Path().apply {
            addRoundRect(RectF(r.centerX() - a / 2, r.centerY() - a / 2, r.centerX() + a / 2, r.centerY() + a / 2), c, c, Path.Direction.CW)
            transform(android.graphics.Matrix().apply { setRotate(45f, r.centerX(), r.centerY()) })
        }
        path.addPath(square)
    }

    /** A rounded card with a half-circle notch cut into the middle of each side. */
    private fun ticket(path: Path, r: RectF, rad: Float) {
        val notch = com.sidequest.widgetmaker.spec.Shapes.ticketNotch(r.width(), r.height())
        val card = Path().apply { addRoundRect(r, rad, rad, Path.Direction.CW) }
        val holes = Path().apply {
            addCircle(r.left, r.centerY(), notch, Path.Direction.CW)
            addCircle(r.right, r.centerY(), notch, Path.Direction.CW)
        }
        card.op(holes, Path.Op.DIFFERENCE)
        path.addPath(card)
    }

    /** A white silhouette of the shape, to be tinted with the panel's color (Material 3 colors stay live this way). */
    fun mask(shape: WidgetShape, w: Int, h: Int, radius: Float): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(out).drawPath(path(shape, w.toFloat(), h.toFloat(), radius), Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() })
        return out
    }

    /** [image] cut to the shape. */
    fun clip(image: Bitmap, shape: WidgetShape, radius: Float): Bitmap {
        val out = mask(shape, image.width, image.height, radius)
        Canvas(out).drawBitmap(image, 0f, 0f, Paint(Paint.FILTER_BITMAP_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        })
        return out
    }

    /** The Glass theme's panel: a smoky see-through tint with a soft highlight at the top. */
    fun glass(shape: WidgetShape, w: Int, h: Int, radius: Float): Bitmap {
        val fill = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(fill)
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, h.toFloat(), 0x7A1C2333, 0x590B0F1A, Shader.TileMode.CLAMP)
        })
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), Paint().apply {
            shader = LinearGradient(0f, 0f, 0f, h * 0.6f, 0x2EFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
        })
        return clip(fill, shape, radius)
    }

    /**
     * The premium finish over a panel: a soft white sheen fading out down its top half, and an edge
     * [thickness] pixels wide in [color] at the top, fading to a third of it at the bottom (light from
     * above, like polished glass). [sheen] is the sheen's strength at the top, 0 to 255.
     */
    fun finish(shape: WidgetShape, w: Int, h: Int, radius: Float, thickness: Float, color: Int, sheen: Int): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        if (sheen > 0) {
            canvas.drawPath(path(shape, w.toFloat(), h.toFloat(), radius), Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(0f, 0f, 0f, h * 0.55f, (sheen shl 24) or 0xFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
            })
        }
        if (thickness > 0.2f) {
            val alpha = color ushr 24
            val rgb = color and 0xFFFFFF
            canvas.drawPath(
                path(shape, w.toFloat(), h.toFloat(), radius, inset = thickness / 2),
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    style = Paint.Style.STROKE
                    strokeWidth = thickness
                    shader = LinearGradient(0f, 0f, 0f, h.toFloat(), (alpha shl 24) or rgb, ((alpha / 3) shl 24) or rgb, Shader.TileMode.CLAMP)
                },
            )
        }
        return out
    }

    /**
     * Liquid glass's rim: light bending at the edge of clear glass. A bright rim that glints at the top left
     * and bottom right and fades between, over a faint dark line just inside it for depth.
     */
    fun liquidRim(shape: WidgetShape, w: Int, h: Int, radius: Float, thickness: Float): Bitmap {
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        // Depth: a soft dark line just inside the rim.
        canvas.drawPath(path(shape, w.toFloat(), h.toFloat(), radius, inset = thickness * 1.6f), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = thickness
            color = 0x1A000000
        })
        // The rim: bright at two opposite corners, where light catches it.
        canvas.drawPath(path(shape, w.toFloat(), h.toFloat(), radius, inset = thickness / 2), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = thickness
            shader = LinearGradient(
                0f, 0f, w.toFloat(), h.toFloat(),
                intArrayOf(0xE6FFFFFF.toInt(), 0x33FFFFFF, 0x1AFFFFFF, 0x33FFFFFF, 0xB3FFFFFF.toInt()),
                floatArrayOf(0f, 0.3f, 0.5f, 0.7f, 1f), Shader.TileMode.CLAMP,
            )
        })
        // A faint sheen across the top, as on curved glass.
        canvas.drawPath(path(shape, w.toFloat(), h.toFloat(), radius), Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(0f, 0f, 0f, h * 0.35f, 0x1FFFFFFF, 0x00FFFFFF, Shader.TileMode.CLAMP)
        })
        return out
    }

    /** A soft bright edge along the shape, [thickness] pixels wide; null for none. */
    fun edge(shape: WidgetShape, w: Int, h: Int, radius: Float, thickness: Float, color: Int): Bitmap? {
        if (thickness <= 0.2f) return null
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        Canvas(out).drawPath(
            path(shape, w.toFloat(), h.toFloat(), radius, inset = thickness / 2),
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = thickness
                this.color = color
            },
        )
        return out
    }
}
