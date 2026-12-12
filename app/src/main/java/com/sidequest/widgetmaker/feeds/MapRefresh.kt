package com.sidequest.widgetmaker.feeds

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.widget.Toast

/**
 * Tap to refresh the traffic map: fetches the map and traffic again now, instead of waiting for the next
 * refresh (every 15 to 60 minutes). Taps within half a minute of the last map are let go, to spare TomTom's
 * free daily allowance.
 */
object MapRefresh {
    /** How soon after the last map another tap fetches one again. */
    const val MIN_GAP_MS = 30_000L

    /** What a tap does, given whether the map is set up and when the last one was made (null: none yet). */
    enum class Outcome { notSetUp, tooSoon, refresh }

    fun outcome(ready: Boolean, lastMapMs: Long?, nowMs: Long): Outcome = when {
        !ready -> Outcome.notSetUp
        lastMapMs != null && nowMs - lastMapMs in 0 until MIN_GAP_MS -> Outcome.tooSoon
        else -> Outcome.refresh
    }

    fun start(context: Context) {
        val app = context.applicationContext
        val feeds = Feeds(app)
        val last = feeds.snapshot().values["map.traffic"]?.toLongOrNull()
        when (outcome(TrafficMap.ready(feeds.settings), last, System.currentTimeMillis())) {
            Outcome.notSetUp -> {
                toast(app, "Add a TomTom key and your home in Data sources for the map.")
                app.startActivity(Intent(app, com.sidequest.widgetmaker.ui.MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            Outcome.tooSoon -> toast(app, "The map is up to date.")
            Outcome.refresh -> {
                toast(app, "Refreshing the map…")
                FeedWorker.refreshSoon(app, setOf("map", "traffic"))
            }
        }
    }

    private fun toast(context: Context, text: String) = Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
}

/** A tap on the map itself (see [MapRefresh]). */
class MapRefreshReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) = MapRefresh.start(context)

    companion object {
        fun intent(context: Context): Intent =
            Intent(context, MapRefreshReceiver::class.java).setData(android.net.Uri.parse("aiwidget://map/refresh"))
    }
}
