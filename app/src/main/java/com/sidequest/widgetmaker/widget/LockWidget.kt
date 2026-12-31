package com.sidequest.widgetmaker.widget

import android.content.Context
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionSendBroadcast
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.currentState
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.sidequest.widgetmaker.R
import com.sidequest.widgetmaker.music.MusicControlReceiver
import com.sidequest.widgetmaker.data.LockStore
import com.sidequest.widgetmaker.spec.TapAction
import com.sidequest.widgetmaker.spec.Taps
import com.sidequest.widgetmaker.ui.TapIntents
import kotlinx.coroutines.launch

/**
 * A lock screen widget: the design picked for it in the app (see [LockDesign]; Glance picks what matters now), as an
 * icon and a value at 1x1 or an icon
 * and two lines at 2x1. White on nothing, so One UI can tint it to the lock clock's color.
 */
class LockWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        provideContent {
            val rev = currentState(REV) ?: 0L
            val (glance, tokens) = remember(rev) { load(context, appWidgetId) }
            Content(context, glance, tokens)
        }
    }

    /** One lock widget's drawing (the same for Glance's updates and for [pushNow]). */
    @androidx.compose.runtime.Composable
    private fun Content(context: Context, glance: com.sidequest.widgetmaker.spec.LockGlance, tokens: com.sidequest.widgetmaker.spec.Tokens) {
            val tap = glance.tap?.let { Taps.resolve(it, tokens) }
            val action = when (tap) {
                null -> null
                is TapAction.Media -> actionSendBroadcast(MusicControlReceiver.intent(context, tap.command))
                else -> actionStartActivity(TapIntents.intent(context, tap))
            }
            val base = GlanceModifier.fillMaxSize().let { m -> action?.let { m.clickable(it) } ?: m }
            val white = ColorProvider(Color.White)
            val soft = ColorProvider(Color(0xD9FFFFFF))
            val icon = iconFor(glance.icon)
            val density = context.resources.displayMetrics.density
            if (LocalSize.current.width < 100.dp) {
                // 1x1: the icon (in its ring, for a score) over its value.
                Column(base, verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally) {
                    Badge(icon, glance.ring, if (glance.ring != null) 30 else 20, density, white, glance.title)
                    if (glance.short.isNotEmpty()) Text(glance.short, style = TextStyle(color = white, fontSize = 13.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                }
            } else {
                // 2x1: the icon beside a bold line and a soft one.
                // A long title (a quote) gets smaller type and up to three lines (four with no detail line), its icon less room.
                val long = glance.title.length > 22
                val titleSize = when {
                    !long -> 14.sp
                    glance.title.length <= 48 -> 12.sp
                    else -> 11.sp
                }
                Row(base.padding(horizontal = if (long) 4.dp else 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Badge(icon, glance.ring, if (glance.ring != null) 32 else if (long) 16 else 22, density, white, null)
                    Spacer(GlanceModifier.width(if (long) 6.dp else 8.dp))
                    Column {
                        Text(glance.title, style = TextStyle(color = white, fontSize = titleSize, fontWeight = FontWeight.Bold), maxLines = if (!long) 1 else if (glance.detail == null) 4 else 3)
                        glance.detail?.let { Text(it, style = TextStyle(color = soft, fontSize = if (long) 10.sp else 12.sp), maxLines = 1) }
                    }
                }
            }
    }

    /** The icon, inside a gauge of [ring] (0 to 1) when there is one. */
    @androidx.compose.runtime.Composable
    private fun Badge(icon: Int, ring: Float?, sizeDp: Int, density: Float, tint: ColorProvider, description: String?) {
        if (ring == null) {
            Image(ImageProvider(icon), description, GlanceModifier.size(sizeDp.dp), colorFilter = ColorFilter.tint(tint))
            return
        }
        androidx.glance.layout.Box(GlanceModifier.size(sizeDp.dp), contentAlignment = Alignment.Center) {
            Image(ImageProvider(ringBitmap(ring, sizeDp, density)), description, GlanceModifier.size(sizeDp.dp))
            Image(ImageProvider(icon), null, GlanceModifier.size((sizeDp * 0.5f).dp), colorFilter = ColorFilter.tint(tint))
        }
    }

    companion object {
        private val REV = longPreferencesKey("lock_rev")

        /** A white gauge: a faint full track and the filled part from the top, clockwise. */
        fun ringBitmap(fraction: Float, sizeDp: Int, density: Float): android.graphics.Bitmap {
            val px = (sizeDp * density).toInt().coerceAtLeast(8)
            val bmp = android.graphics.Bitmap.createBitmap(px, px, android.graphics.Bitmap.Config.ARGB_8888)
            val c = android.graphics.Canvas(bmp)
            val stroke = 3f * density
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                style = android.graphics.Paint.Style.STROKE; strokeWidth = stroke; strokeCap = android.graphics.Paint.Cap.ROUND
            }
            val box = android.graphics.RectF(stroke / 2, stroke / 2, px - stroke / 2, px - stroke / 2)
            paint.color = 0x59FFFFFF
            c.drawOval(box, paint)
            paint.color = android.graphics.Color.WHITE
            if (fraction > 0f) c.drawArc(box, -90f, 360f * fraction.coerceIn(0.02f, 1f), false, paint)
            return bmp
        }

        fun iconFor(name: String) = when (name) {
            "pause" -> R.drawable.icon_pause
            "calendar" -> R.drawable.icon_calendar
            "umbrella" -> R.drawable.icon_umbrella
            "bolt" -> R.drawable.icon_bolt
            "battery" -> R.drawable.icon_battery
            "cloud" -> R.drawable.icon_cloud
            "sun" -> R.drawable.icon_sun
            "rain" -> R.drawable.icon_rain
            "snow" -> R.drawable.icon_snow
            "storm" -> R.drawable.icon_storm
            "heart" -> R.drawable.icon_heart
            "flame" -> R.drawable.icon_flame
            "moon" -> R.drawable.icon_moon
            "bell" -> R.drawable.icon_bell
            "coin" -> R.drawable.icon_coin
            "steps" -> R.drawable.icon_steps
            "star" -> R.drawable.icon_star
            "sparkle" -> R.drawable.icon_sparkle
            "smile" -> R.drawable.icon_smile
            "phone" -> R.drawable.icon_phone
            "car" -> R.drawable.icon_car
            "pin" -> R.drawable.icon_pin
            "news" -> R.drawable.icon_news
            "ticket" -> R.drawable.icon_ticket
            "thermometer" -> R.drawable.icon_thermometer
            "watch" -> R.drawable.icon_watch
            "check" -> R.drawable.icon_check
            "quote" -> R.drawable.icon_quote
            "jacket" -> R.drawable.icon_jacket
            "wind" -> R.drawable.icon_wind
            "sunglasses" -> R.drawable.icon_sunglasses
            "tanktop" -> R.drawable.icon_tanktop
            "onfire" -> R.drawable.icon_onfire
            "frozen" -> R.drawable.icon_frozen
            "flood" -> R.drawable.icon_flood
            "lightning" -> R.drawable.icon_lightning
            "exit" -> R.drawable.icon_exit
            "blizzard" -> R.drawable.icon_blizzard
            else -> R.drawable.icon_music
        }

        /** Which of the three lock widgets (1 to 3) a placed widget is, by its provider. */
        fun slotOf(context: Context, appWidgetId: Int): Int =
            when (android.appwidget.AppWidgetManager.getInstance(context).getAppWidgetInfo(appWidgetId)?.provider?.className) {
                LockWidgetReceiver2::class.java.name -> 2
                LockWidgetReceiver3::class.java.name -> 3
                else -> 1
            }

        /** The slots (1 to 3) that are on the lock screen now. */
        suspend fun placedSlots(context: Context): Set<Int> = runCatching {
            val manager = GlanceAppWidgetManager(context)
            manager.getGlanceIds(LockWidget::class.java).map { slotOf(context, manager.getAppWidgetId(it)) }.toSet()
        }.getOrDefault(emptySet())

        /** What a lock widget shows now, from fresh values. */
        private fun load(context: Context, appWidgetId: Int): Pair<com.sidequest.widgetmaker.spec.LockGlance, com.sidequest.widgetmaker.spec.Tokens> {
            val tokens = AiWidget.currentTokens(context)
            return LockStore(context).designForSlot(slotOf(context, appWidgetId)).show(tokens.values()) to tokens
        }

        /**
         * Redraws every lock widget with fresh values: handed straight to the lock screen (Glance runs its updates as
         * background work, which Android can hold back for a long time), then through Glance too, to keep it in step.
         */
        suspend fun refreshAll(context: Context) {
            val app = context.applicationContext
            runCatching {
                val manager = GlanceAppWidgetManager(app)
                manager.getGlanceIds(LockWidget::class.java).forEach { id ->
                    val appWidgetId = manager.getAppWidgetId(id)
                    val loaded = runCatching { load(app, appWidgetId) }.getOrNull() ?: return@forEach
                    // Drawing is what costs battery: only when what it shows changed (the battery, the screen
                    // turning on and each refresh all ask, and most of the time nothing has).
                    if (lastShown[appWidgetId] == loaded.first) return@forEach
                    lastShown[appWidgetId] = loaded.first
                    runCatching { pushNow(app, appWidgetId, loaded) }
                    updateAppWidgetState(app, id) { it[REV] = System.nanoTime() }
                    LockWidget().update(app, id)
                }
            }
        }

        /** What each lock widget (by its id) was last drawn showing, while the app runs. */
        private val lastShown = java.util.concurrent.ConcurrentHashMap<Int, com.sidequest.widgetmaker.spec.LockGlance>()

        /** Draws one lock widget now, at each size the lock screen may show it, and hands it over. */
        @OptIn(androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi::class)
        private suspend fun pushNow(
            context: Context, appWidgetId: Int,
            loaded: Pair<com.sidequest.widgetmaker.spec.LockGlance, com.sidequest.widgetmaker.spec.Tokens> = load(context, appWidgetId),
        ) {
            val manager = android.appwidget.AppWidgetManager.getInstance(context)
            val (glance, tokens) = loaded
            val sizes = sizesOf(manager.getAppWidgetOptions(appWidgetId))
            suspend fun at(size: androidx.compose.ui.unit.DpSize) = androidx.glance.appwidget.GlanceRemoteViews()
                .compose(context, size) { LockWidget().Content(context, glance, tokens) }.remoteViews
            val views = if (sizes.size == 1 || android.os.Build.VERSION.SDK_INT < android.os.Build.VERSION_CODES.S) at(sizes[0])
            else android.widget.RemoteViews(sizes.associate { android.util.SizeF(it.width.value, it.height.value) to at(it) })
            manager.updateAppWidget(appWidgetId, views)
        }

        /**
         * Shows each of the three lock widgets in the widget picker as the design its slot holds now, so "Lock
         * screen widget 1, 2 and 3" can be told apart. Android 15 and later (and only if the picker uses these
         * previews); before that, the picker shows each one's fixed preview, its number and starting design.
         * Android limits how often this may change, so it's called when a slot changes and when the app opens.
         */
        @OptIn(androidx.glance.appwidget.ExperimentalGlanceRemoteViewsApi::class)
        suspend fun publishPreviews(context: Context) = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
            if (android.os.Build.VERSION.SDK_INT < 35) return@withContext
            val app = context.applicationContext
            // Only when a slot's design changed since the last time.
            val prefs = app.getSharedPreferences("lock_previews", Context.MODE_PRIVATE)
            val designs = (1..3).joinToString("\n") { LockStore(app).designForSlot(it).toString() }
            if (prefs.getString("designs", null) == designs) return@withContext
            prefs.edit().putString("designs", designs).apply()
            val manager = android.appwidget.AppWidgetManager.getInstance(app)
            val tokens = AiWidget.currentTokens(app)
            val store = LockStore(app)
            listOf(LockWidgetReceiver::class.java, LockWidgetReceiver2::class.java, LockWidgetReceiver3::class.java).forEachIndexed { i, receiver ->
                runCatching {
                    val glance = store.designForSlot(i + 1).show(tokens.values())
                    val views = androidx.glance.appwidget.GlanceRemoteViews()
                        .compose(app, androidx.compose.ui.unit.DpSize(140.dp, 60.dp)) { LockWidget().Content(app, glance, tokens) }.remoteViews
                    manager.setWidgetPreview(android.content.ComponentName(app, receiver), android.appwidget.AppWidgetProviderInfo.WIDGET_CATEGORY_KEYGUARD, views)
                }
            }
        }

        /** The sizes (dp) the host gave for a widget; a 2x1 if it gave none. */
        internal fun sizesOf(options: android.os.Bundle): List<androidx.compose.ui.unit.DpSize> {
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                @Suppress("DEPRECATION")
                options.getParcelableArrayList<android.util.SizeF>(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_SIZES)
                    ?.filter { it.width > 0 && it.height > 0 }?.distinct()?.takeIf { it.isNotEmpty() }
                    ?.let { list -> return list.map { androidx.compose.ui.unit.DpSize(it.width.dp, it.height.dp) } }
            }
            val minW = options.getInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)
            val maxH = options.getInt(android.appwidget.AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)
            if (minW <= 0 || maxH <= 0) return listOf(androidx.compose.ui.unit.DpSize(140.dp, 60.dp))
            return listOf(androidx.compose.ui.unit.DpSize(minW.dp, maxH.dp))
        }

        /** Last time the screen turning on redrew them, so a burst of wakes redraws once. */
        @Volatile private var lastWake = 0L

        /**
         * The screen turned on (the lock screen is about to be looked at): redraw the lock widgets, at most once a
         * minute, and fetch fresh data if it's older than the refresh interval.
         */
        suspend fun onScreenOn(context: Context) {
            val now = System.currentTimeMillis()
            if (now - lastWake < 60_000) return
            lastWake = now
            if (placedSlots(context).isEmpty()) return
            val feeds = com.sidequest.widgetmaker.feeds.Feeds(context)
            val age = now - feeds.snapshot().updatedAt
            if (age > feeds.settings.refreshMinutes.coerceIn(15, 60) * 60_000L) com.sidequest.widgetmaker.feeds.FeedWorker.refreshSoon(context)
            refreshAll(context)
        }
    }
}

/** Lock screen widget 1. Each of the three has its own provider, so One UI lists all three and each keeps its design. */
open class LockWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LockWidget()

    /** The lock screen's own periodic update: recompute from fresh values (not the last ones), and keep watching. */
    override fun onUpdate(context: Context, appWidgetManager: android.appwidget.AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        BatteryWatch.watch(context)
        // No goAsync() here: Glance's onUpdate above has taken it already, so a second one is null (it crashed the
        // app on every lock widget update, as after each app update).
        Background.scope.launch { LockWidget.refreshAll(context) }
    }
}

/** Lock screen widget 2. */
class LockWidgetReceiver2 : LockWidgetReceiver()

/** Lock screen widget 3. */
class LockWidgetReceiver3 : LockWidgetReceiver()
