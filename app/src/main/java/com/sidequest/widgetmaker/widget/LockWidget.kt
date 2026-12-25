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
import com.sidequest.widgetmaker.spec.LockGlance
import com.sidequest.widgetmaker.spec.TapAction
import com.sidequest.widgetmaker.spec.Taps
import com.sidequest.widgetmaker.ui.TapIntents

/**
 * The lock screen glance: one thing that matters now (see [LockGlance]), as an icon and a value at 1x1 or an icon
 * and two lines at 2x1. White on nothing, so One UI can tint it to the lock clock's color.
 */
class LockWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        provideContent {
            val rev = currentState(REV) ?: 0L
            val (glance, tokens) = remember(rev) {
                val tokens = AiWidget.currentTokens(context)
                LockGlance.pick(tokens.values()) to tokens
            }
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
            if (LocalSize.current.width < 100.dp) {
                // 1x1: the icon over its value.
                Column(base, verticalAlignment = Alignment.CenterVertically, horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(ImageProvider(icon), glance.title, GlanceModifier.size(20.dp), colorFilter = ColorFilter.tint(white))
                    if (glance.short.isNotEmpty()) Text(glance.short, style = TextStyle(color = white, fontSize = 13.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                }
            } else {
                // 2x1: the icon beside a bold line and a soft one.
                Row(base.padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Image(ImageProvider(icon), null, GlanceModifier.size(22.dp), colorFilter = ColorFilter.tint(white))
                    Spacer(GlanceModifier.width(8.dp))
                    Column {
                        Text(glance.title, style = TextStyle(color = white, fontSize = 14.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                        glance.detail?.let { Text(it, style = TextStyle(color = soft, fontSize = 12.sp), maxLines = 1) }
                    }
                }
            }
        }
    }

    companion object {
        private val REV = longPreferencesKey("lock_rev")

        private fun iconFor(name: String) = when (name) {
            "pause" -> R.drawable.icon_pause
            "calendar" -> R.drawable.icon_calendar
            "umbrella" -> R.drawable.icon_umbrella
            "bolt" -> R.drawable.icon_bolt
            "battery" -> R.drawable.icon_battery
            "cloud" -> R.drawable.icon_cloud
            "sun" -> R.drawable.icon_sun
            else -> R.drawable.icon_music
        }

        /** Redraws every lock screen glance with fresh data. */
        suspend fun refreshAll(context: Context) {
            runCatching {
                GlanceAppWidgetManager(context).getGlanceIds(LockWidget::class.java).forEach { id ->
                    updateAppWidgetState(context, id) { it[REV] = System.nanoTime() }
                    LockWidget().update(context, id)
                }
            }
        }
    }
}

class LockWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LockWidget()
}
