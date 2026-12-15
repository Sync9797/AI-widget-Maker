package com.sidequest.widgetmaker.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi
import androidx.glance.appwidget.GlanceRemoteViews
import androidx.test.core.app.ApplicationProvider
import com.sidequest.widgetmaker.shots.StarterShots
import com.sidequest.widgetmaker.spec.Look
import com.sidequest.widgetmaker.spec.Starters
import com.sidequest.widgetmaker.spec.Tokens
import com.sidequest.widgetmaker.spec.WidgetTheme
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.time.LocalDateTime

/** Draws starters through Glance's RemoteViews, as a launcher would, into build/homeshots. */
@OptIn(ExperimentalGlanceRemoteViewsApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w800dp-h1200dp-xhdpi")
class HomeShots {
    @Test
    fun render() = runBlocking {
        // Only on request (-PshotsHome): it draws every starter, which CI doesn't need.
        if (System.getProperty("shots.home") == null) return@runBlocking
        System.getProperty("shots.font")?.let { org.robolectric.RuntimeEnvironment.setFontScale(it.toFloat()) }
        if (System.getProperty("shots.night") != null) org.robolectric.RuntimeEnvironment.setQualifiers("+night")
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val out = File("build/homeshots").apply { mkdirs() }
        val only = System.getProperty("shots.only")?.split(',')?.map { it.trim() }?.toSet()
        val drop = System.getProperty("shots.drop")?.split(",") ?: emptyList()
        val tokens = Tokens(LocalDateTime.of(2026, 12, 2, 14, 30), 64, false, feeds = StarterShots.SAMPLE.filterKeys { k -> drop.none { k.startsWith(it) } } +
            (System.getProperty("shots.set")?.split(';')?.mapNotNull { kv -> kv.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0].trim() to it[1] } }?.toMap() ?: emptyMap()))
        val sizes = (System.getProperty("shots.sizes") ?: "170x80,170x170,170x340,350x170,350x350").split(",").map { it.split("x").let { (a, b) -> DpSize(a.toInt().dp, b.toInt().dp) } }
        val theme = WidgetTheme.everywhere.first { it.name == (System.getProperty("shots.theme") ?: "expressive") }
        Starters.all.filter { only == null || it.title in only }.forEach { s ->
            val k = context.resources.displayMetrics.density
            val row = sizes.map { size ->
                val rv = GlanceRemoteViews().compose(context, size) {
                    DesignWidget(s.design, tokens, theme, Look(), System.getProperty("shots.shape")?.let { com.sidequest.widgetmaker.spec.WidgetShape.valueOf(it) }, null, android.content.Intent())
                }.remoteViews
                val host = FrameLayout(context)
                val v = rv.apply(context, host)
                val w = (size.width.value * k).toInt(); val h = (size.height.value * k).toInt()
                host.addView(v, FrameLayout.LayoutParams(w, h))
                host.measure(View.MeasureSpec.makeMeasureSpec(w, View.MeasureSpec.EXACTLY), View.MeasureSpec.makeMeasureSpec(h, View.MeasureSpec.EXACTLY))
                host.layout(0, 0, w, h)
                if (System.getProperty("shots.dump") != null) dump(v, 0, "${s.title} ${size}")
                Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { host.draw(Canvas(it)) }
            }
            val W = row.sumOf { it.width } + 20 * row.size; val H = row.maxOf { it.height }
            val sheet = Bitmap.createBitmap(W, H, Bitmap.Config.ARGB_8888)
            val c = Canvas(sheet); c.drawColor(0xFF4B6CB7.toInt()); var x = 0
            row.forEach { c.drawBitmap(it, x.toFloat(), 0f, null); x += it.width + 20 }
            File(out, (System.getProperty("shots.shape") ?: "") + s.title.replace(' ', '_') + ".png").outputStream().use { sheet.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    private fun dump(v: View, depth: Int, tag: String) {
        if (depth == 0) println("=== $tag")
        val text = ((v as? android.widget.TextView)?.text?.let { " '$it'" } ?: "") +
            (runCatching { " id=" + v.resources.getResourceEntryName(v.id) }.getOrDefault("")) +
            ((v as? android.widget.ImageView)?.let { " d=${it.drawable?.javaClass?.simpleName} ${it.drawable?.intrinsicWidth}x${it.drawable?.intrinsicHeight} lp=${it.layoutParams?.width},${it.layoutParams?.height}" } ?: "") +
            " lp=${v.layoutParams?.width},${v.layoutParams?.height}"
        println("  ".repeat(depth) + "${v.javaClass.simpleName} ${v.width}x${v.height} @${v.left},${v.top} vis=${v.visibility}$text")
        if (v is ViewGroup) for (i in 0 until v.childCount) dump(v.getChildAt(i), depth + 1, tag)
    }
}
