package com.sidequest.widgetmaker.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.util.LruCache
import androidx.core.content.res.ResourcesCompat
import com.sidequest.widgetmaker.R
import kotlin.math.ceil
import kotlin.math.max

/**
 * Text in the playful display face (Fredoka), drawn as a picture: home screens can't load an app's own fonts,
 * so the widget shows the text as an image. It's drawn white and tinted when shown, so theme colors stay live.
 */
object DisplayText {
    /** A drawn line and its size on screen, in dp. */
    class Drawn(val bitmap: Bitmap, val widthDp: Float, val heightDp: Float)

    private var face: Typeface? = null
    private val cache = LruCache<String, Drawn>(32)

    fun typeface(context: Context): Typeface =
        face ?: (runCatching { ResourcesCompat.getFont(context, R.font.fredoka_semibold) }.getOrNull() ?: Typeface.DEFAULT_BOLD).also { face = it }

    /** [text] at [sizeSp] (already scaled for the widget), at the phone's font size setting. */
    fun draw(context: Context, text: String, sizeSp: Float): Drawn {
        val metrics = context.resources.displayMetrics
        val fontScale = context.resources.configuration.fontScale
        val key = "$text|$sizeSp|$fontScale|${metrics.density}"
        cache.get(key)?.let { return it }
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            typeface = typeface(context)
            textSize = sizeSp * fontScale * metrics.density
            color = 0xFFFFFFFF.toInt()
        }
        val fm = paint.fontMetrics
        val w = max(1, ceil(paint.measureText(text)).toInt())
        val h = max(1, ceil(fm.descent - fm.ascent).toInt())
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ALPHA_8)
        Canvas(bitmap).drawText(text, 0f, -fm.ascent, paint)
        return Drawn(bitmap, w / metrics.density, h / metrics.density).also { cache.put(key, it) }
    }
}
