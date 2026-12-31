package com.sidequest.widgetmaker.music

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService

/**
 * Notification access lets the app see the phone's media sessions: this
 * follows them and keeps the music widgets up to date. It also keeps the
 * missed-notifications widget up to date (see [com.sidequest.widgetmaker.notify.Alerts]):
 * what it shows stays on the phone.
 */
class MusicListener : NotificationListenerService() {
    private var sessions: MediaSessionManager? = null
    private var watched: MediaController? = null

    private val onSessions = MediaSessionManager.OnActiveSessionsChangedListener { follow() }

    private val onChange = object : MediaController.Callback() {
        override fun onPlaybackStateChanged(state: PlaybackState?) = follow()
        override fun onMetadataChanged(metadata: MediaMetadata?) = follow()
        override fun onSessionDestroyed() = follow()
    }

    override fun onListenerConnected() {
        val manager = getSystemService(MediaSessionManager::class.java)
        sessions = manager
        runCatching { manager.addOnActiveSessionsChangedListener(onSessions, Music.listener(this)) }
        follow()
        // This service keeps running, so battery widgets can follow the battery right away too.
        com.sidequest.widgetmaker.widget.BatteryWatch.watch(this)
        com.sidequest.widgetmaker.notify.Alerts.sync(this)
    }

    override fun onNotificationPosted(sbn: android.service.notification.StatusBarNotification?) {
        // A player redraws its notification when it pauses or plays: a second way to notice, if its session's own
        // callback didn't come.
        if (isMedia(sbn)) follow()
        com.sidequest.widgetmaker.notify.Alerts.syncSoon(this)
    }

    override fun onNotificationRemoved(sbn: android.service.notification.StatusBarNotification?) {
        if (isMedia(sbn)) follow()
        com.sidequest.widgetmaker.notify.Alerts.syncSoon(this)
    }

    private fun isMedia(sbn: android.service.notification.StatusBarNotification?): Boolean {
        val n = sbn?.notification ?: return false
        return n.category == android.app.Notification.CATEGORY_TRANSPORT ||
            n.extras?.containsKey(android.app.Notification.EXTRA_MEDIA_SESSION) == true ||
            sbn.packageName == Music.current(this)?.packageName
    }

    override fun onNotificationRankingUpdate(rankingMap: RankingMap?) =
        com.sidequest.widgetmaker.notify.Alerts.syncSoon(this)

    override fun onListenerDisconnected() {
        runCatching { sessions?.removeOnActiveSessionsChangedListener(onSessions) }
        watched?.unregisterCallback(onChange)
        watched = null
        // Some phones (Samsung's battery care) unbind it in the background: ask Android to connect it again.
        runCatching { requestRebind(Music.listener(this)) }
    }

    /** Watches the session that matters now and saves what it's playing. */
    private fun follow() {
        val c = Music.controller(this)
        if (c?.sessionToken != watched?.sessionToken) {
            watched?.unregisterCallback(onChange)
            c?.registerCallback(onChange)
            watched = c
        }
        Music.save(this, c)
    }
}

/** The widget's play/pause, next and previous buttons. */
class MusicControlReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        intent.getStringExtra(COMMAND)?.let { Music.control(context, it) }
    }

    companion object {
        const val COMMAND = "command"

        fun intent(context: Context, command: String): Intent =
            Intent(context, MusicControlReceiver::class.java)
                .putExtra(COMMAND, command)
                .setData(android.net.Uri.parse("aiwidget://music/$command"))
    }
}
