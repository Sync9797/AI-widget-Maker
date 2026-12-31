package com.sidequest.widgetmaker.widget

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.sidequest.widgetmaker.data.DesignStore
import com.sidequest.widgetmaker.spec.DesignParser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

/**
 * Keeps battery widgets honest. The phone's battery is read only when a widget draws, and the
 * feed refresh is every 15 to 60 minutes, so a battery widget could show 80% at 60% or still say
 * "Charging" after you unplugged. Android doesn't wake apps for battery changes any more, so:
 *  - while the app is running (the app open, the music listener on, or right after a widget
 *    update), it listens for battery changes and redraws battery widgets on each new percent or
 *    plug in/out, straight away;
 *  - otherwise a light check redraws them every few minutes (5 while charging, 15 on battery).
 *    Android holds it back while the phone sleeps, and it runs on waking, before you'd look.
 * Only home widgets showing the battery are redrawn, and the check stops when none are placed. Lock widgets
 * don't keep it going: the screen turning on redraws them, when they are about to be seen.
 */
object BatteryWatch {
    /** Tokens that read the phone's battery right now. */
    private val TOKENS = listOf("{battery", "{charging")

    /** Whether a design (as saved JSON) shows the phone's battery. */
    fun showsBattery(designJson: String): Boolean = TOKENS.any { designJson.contains(it) }

    /** How long until the next check: charging moves about a percent a minute, using the phone much less. */
    fun nextCheckMinutes(charging: Boolean): Long = if (charging) 5 else 15

    /** What a widget shows of the battery; a redraw is due only when this changes. */
    data class Reading(val level: Int?, val plugged: Boolean, val status: Int)

    @Volatile private var listening = false
    @Volatile private var lastShown: Reading? = null

    /** Listens for battery changes for as long as the app runs, and starts the check. Harmless to call often. */
    fun watch(context: Context) {
        val app = context.applicationContext
        schedule(app, again = false)
        listen(app)
    }

    private fun listen(app: Context) {
        if (listening) return
        synchronized(this) {
            if (listening) return
            listening = runCatching {
                app.registerReceiver(object : BroadcastReceiver() {
                    override fun onReceive(c: Context, intent: Intent) {
                        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
                        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, 100).takeIf { it > 0 } ?: 100
                        val reading = Reading(
                            level = if (level < 0) null else level * 100 / scale,
                            plugged = intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0,
                            status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, 0), // Charging, full...
                        )
                        // This broadcast also comes for temperature and voltage: redraw only for what shows.
                        if (reading == lastShown) return
                        val first = lastShown == null
                        lastShown = reading
                        if (first) return // The sticky reading on registering: widgets already show it.
                        val pending: android.content.BroadcastReceiver.PendingResult? = goAsync()
                        com.sidequest.widgetmaker.widget.Background.scope.launch {
                            try { redraw(app) } finally { runCatching { pending?.finish() } }
                        }
                    }
                }, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                // The screen turning on: the lock screen is about to be seen, so its widgets get fresh values.
                app.registerReceiver(object : BroadcastReceiver() {
                    override fun onReceive(c: Context, intent: Intent) {
                        val pending: android.content.BroadcastReceiver.PendingResult? = goAsync()
                        com.sidequest.widgetmaker.widget.Background.scope.launch {
                            try { LockWidget.onScreenOn(app) } finally { runCatching { pending?.finish() } }
                        }
                    }
                }, IntentFilter(Intent.ACTION_SCREEN_ON))
                true
            }.getOrDefault(false)
        }
    }

    /**
     * Redraws the home widgets that show the battery, and the lock widgets if what they show changed; false when no
     * home widget shows the battery (the every-few-minutes check then stops).
     */
    suspend fun redraw(context: Context): Boolean {
        val store = DesignStore(context)
        val manager = GlanceAppWidgetManager(context)
        // Lock widgets (they show the battery in Glance): redrawn only if that changed what they show.
        if (LockWidget.placedSlots(context).isNotEmpty()) LockWidget.refreshAll(context)
        var any = false
        manager.getGlanceIds(AiWidget::class.java).forEach { id ->
            val design = store.designFor(manager.getAppWidgetId(id))?.design ?: return@forEach
            if (showsBattery(DesignParser.encode(design))) {
                any = true
                AiWidget.refresh(context, id)
            }
        }
        return any
    }

    internal fun charging(context: Context): Boolean =
        context.getSystemService(BatteryManager::class.java)?.isCharging == true

    private const val NAME = "battery-watch"

    private fun schedule(context: Context, again: Boolean) {
        val request = OneTimeWorkRequestBuilder<BatteryCheck>()
            .setInitialDelay(nextCheckMinutes(charging(context)), TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context)
            .enqueueUniqueWork(NAME, if (again) ExistingWorkPolicy.APPEND_OR_REPLACE else ExistingWorkPolicy.KEEP, request)
    }

    /** The every-few-minutes check (see [BatteryWatch]). */
    class BatteryCheck(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
        override suspend fun doWork(): Result {
            val app = applicationContext
            listen(app)
            // Stop when no widget shows the battery; placing one (or opening the app) starts it again.
            if (redraw(app)) schedule(app, again = true)
            return Result.success()
        }
    }
}
