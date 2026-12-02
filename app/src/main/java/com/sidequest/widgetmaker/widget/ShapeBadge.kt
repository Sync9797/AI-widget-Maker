package com.sidequest.widgetmaker.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.util.LruCache
import com.sidequest.widgetmaker.spec.WidgetShape

/**
 * A shape (a cookie, a flower, a sunny burst...) as a white silhouette, tinted when drawn: the background of a
 * badge or a chip that isn't a rounded rectangle. Widgets can only round corners, so the shape is a picture.
 */
object ShapeBadge {
    private const val SIDE = 128
    private val cache = LruCache<WidgetShape, Bitmap>(16)

    fun bitmap(shape: WidgetShape): Bitmap = cache.get(shape) ?: Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ALPHA_8).also {
        Canvas(it).drawPath(ShapePainter.path(shape, SIDE.toFloat(), SIDE.toFloat(), SIDE / 2f), Paint(Paint.ANTI_ALIAS_FLAG))
        cache.put(shape, it)
    }
}
