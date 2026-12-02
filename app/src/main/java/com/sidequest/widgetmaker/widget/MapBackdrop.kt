package com.sidequest.widgetmaker.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import android.util.LruCache
import com.sidequest.widgetmaker.feeds.TrafficMap
import com.sidequest.widgetmaker.spec.Panel
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * The traffic map as a widget's whole background (a design with "backdrop":"map"): cropped to fill the panel and
 * cut to its outline, so on a circle the map is round, on a flower it has petals. Null until there's a map.
 */
object MapBackdrop {
    /** Pixels per dp: sharp enough for a map, small enough for the home screen to take. */
    private const val SCALE = 2f

    private val cache = LruCache<String, Bitmap>(4)

    fun build(context: Context, panel: Panel): Bitmap? {
        val file = TrafficMap.file(context)
        if (!file.exists()) return null
        val key = "${panel.width}x${panel.height}:${panel.shape}:${panel.radius}:${file.lastModified()}"
        cache.get(key)?.let { return it }
        val map = BitmapFactory.decodeFile(file.path) ?: return null
        val w = max(1, (panel.width * SCALE).roundToInt())
        val h = max(1, (panel.height * SCALE).roundToInt())
        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        // The shape first, then the map drawn only where the shape is.
        canvas.save()
        canvas.scale(SCALE, SCALE)
        canvas.drawPath(ShapePainter.path(panel.shape, panel.width.toFloat(), panel.height.toFloat(), panel.radius.toFloat()), Paint(Paint.ANTI_ALIAS_FLAG))
        canvas.restore()
        // Center-cropped, so the map fills the shape without stretching.
        val scale = max(w.toFloat() / map.width, h.toFloat() / map.height)
        val sw = (w / scale).roundToInt().coerceAtMost(map.width)
        val sh = (h / scale).roundToInt().coerceAtMost(map.height)
        val sx = (map.width - sw) / 2
        val sy = (map.height - sh) / 2
        canvas.drawBitmap(map, Rect(sx, sy, sx + sw, sy + sh), Rect(0, 0, w, h), Paint(Paint.FILTER_BITMAP_FLAG).apply {
            xfermode = PorterDuffXfermode(PorterDuff.Mode.SRC_IN)
        })
        map.recycle()
        cache.put(key, out)
        return out
    }
}
