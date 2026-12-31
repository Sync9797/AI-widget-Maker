package com.sidequest.widgetmaker.notify

import android.app.ActivityOptions
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import android.provider.Telephony
import android.service.notification.NotificationListenerService
import com.sidequest.widgetmaker.feeds.Feeds
import com.sidequest.widgetmaker.music.Music
import com.sidequest.widgetmaker.widget.AiWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.lang.ref.WeakReference

/**
 * Missed notifications: the ones still in the shade that made a sound or buzzed (silent and ongoing ones, like
 * music or a download, are left out), read with the same notification access as the music widgets. Only what the
 * widget shows is kept, on the phone.
 */
object Alerts {
    private const val PREFS = "alerts"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var pending: Job? = null
    private val json = Json { ignoreUnknownKeys = true }

    @Serializable
    private data class Saved(
        val id: String, val packageName: String, val app: String, val who: String, val text: String,
        val postedAt: Long, val message: Boolean,
    )

    /** What opens each one (its own tap), while the app runs, and the shade's key to clear it once opened. */
    private val opens = mutableMapOf<String, Pair<PendingIntent?, String>>()
    private var service: WeakReference<NotificationListenerService>? = null

    fun values(context: Context): Map<String, String> =
        AlertsMath.values(saved(context), Music.hasAccess(context), Feeds(context).settings.messagesOnly, System.currentTimeMillis())

    private fun saved(context: Context): List<Alert> = runCatching {
        val text = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("list", null) ?: return emptyList()
        json.decodeFromString(ListSerializer(Saved.serializer()), text).map {
            Alert(it.id, it.packageName, it.app, it.who, it.text, it.postedAt, it.message)
        }
    }.getOrDefault(emptyList())

    /** Reads what's in the shade now (called whenever a notification comes or goes) and redraws if it changed. */
    private var syncing: kotlinx.coroutines.Job? = null

    /**
     * [sync], a second after the last change: notifications come in bursts, and their ranking is updated many times
     * an hour, so reading them all again for each one was a steady drain on the battery.
     */
    fun syncSoon(listener: NotificationListenerService) {
        syncing?.cancel()
        syncing = scope.launch {
            kotlinx.coroutines.delay(1_000)
            runCatching { sync(listener) }
        }
    }

    fun sync(listener: NotificationListenerService) {
        service = WeakReference(listener)
        val active = runCatching { listener.activeNotifications }.getOrNull() ?: return
        val ranking = runCatching { listener.currentRanking }.getOrNull()
        val sms = runCatching { Telephony.Sms.getDefaultSmsPackage(listener) }.getOrNull()
        val found = mutableMapOf<String, Pair<PendingIntent?, String>>()
        val list = active.mapNotNull { sbn ->
            val n = sbn.notification ?: return@mapNotNull null
            if (sbn.packageName == listener.packageName || sbn.isOngoing || !sbn.isClearable) return@mapNotNull null
            if (n.flags and (Notification.FLAG_GROUP_SUMMARY or Notification.FLAG_FOREGROUND_SERVICE) != 0) return@mapNotNull null
            // Silent ones (no sound or buzz) aren't "missed".
            val rank = NotificationListenerService.Ranking()
            if (ranking?.getRanking(sbn.key, rank) == true && rank.importance < NotificationManager.IMPORTANCE_DEFAULT) return@mapNotNull null
            val extras = n.extras
            val template = extras.getString(Notification.EXTRA_TEMPLATE)
            val who = (extras.getCharSequence(Notification.EXTRA_CONVERSATION_TITLE) ?: extras.getCharSequence(Notification.EXTRA_TITLE))
                ?.toString().orEmpty().trim()
            val text = (lastMessage(extras) ?: extras.getCharSequence(Notification.EXTRA_TEXT))?.toString().orEmpty()
                .replace('\n', ' ').trim()
            if (who.isEmpty() && text.isEmpty()) return@mapNotNull null
            val id = idOf(sbn.key)
            found[id] = n.contentIntent to sbn.key
            Saved(
                id = id, packageName = sbn.packageName, app = label(listener, sbn.packageName),
                who = who.take(80), text = text.take(160), postedAt = sbn.postTime,
                message = AlertsMath.isMessage(n.category, template, sbn.packageName, sms),
            )
        }.sortedByDescending { it.postedAt }.take(40)
        synchronized(opens) { opens.clear(); opens.putAll(found) }
        val text = json.encodeToString(ListSerializer(Saved.serializer()), list)
        val prefs = listener.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (prefs.getString("list", null) == text) return
        prefs.edit().putString("list", text).apply()
        redrawSoon(listener)
    }

    /** The newest message of a chat (messaging style), which says more than its summary line. */
    private fun lastMessage(extras: android.os.Bundle): CharSequence? = runCatching {
        @Suppress("DEPRECATION")
        val messages = extras.getParcelableArray(Notification.EXTRA_MESSAGES) ?: return null
        (messages.lastOrNull() as? android.os.Bundle)?.getCharSequence("text")
    }.getOrNull()

    /** A short id from the shade's key (FNV-1a), so a tap can name one without carrying the key. */
    private fun idOf(key: String): String {
        var h = 0x811c9dc5L
        for (c in key) { h = (h xor c.code.toLong()) * 0x01000193L and 0xffffffffL }
        return java.lang.Long.toString(h, 36)
    }

    /** Opens notification [id] (as tapping it in the shade would), or its app; clears it if it would clear itself. */
    fun open(context: Context, id: String) {
        val (intent, key) = synchronized(opens) { opens[id] } ?: (null to null)
        val sent = intent != null && runCatching {
            if (Build.VERSION.SDK_INT >= 34) {
                val options = ActivityOptions.makeBasic()
                    .setPendingIntentBackgroundActivityStartMode(ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED)
                intent.send(context, 0, null, null, null, null, options.toBundle())
            } else intent.send()
        }.isSuccess
        if (sent) {
            key?.let { k -> service?.get()?.let { s -> runCatching { s.cancelNotification(k) } } }
            return
        }
        val pkg = saved(context).firstOrNull { it.id == id }?.packageName ?: return
        context.packageManager.getLaunchIntentForPackage(pkg)?.let {
            runCatching { context.startActivity(it.addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
        }
    }

    private fun label(context: Context, pkg: String): String = runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    /** Redraws the widgets that show notifications, once a burst of changes settles. */
    fun redrawSoon(context: Context) {
        val app = context.applicationContext
        pending?.cancel()
        pending = scope.launch {
            delay(300)
            val store = com.sidequest.widgetmaker.data.DesignStore(app)
            val manager = androidx.glance.appwidget.GlanceAppWidgetManager(app)
            manager.getGlanceIds(AiWidget::class.java).forEach { id ->
                val design = store.designFor(manager.getAppWidgetId(id))?.design ?: return@forEach
                if (com.sidequest.widgetmaker.spec.DesignParser.encode(design).contains("{notify.")) AiWidget.refresh(app, id)
            }
        }
    }
}
