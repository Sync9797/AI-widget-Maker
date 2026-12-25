package com.sidequest.widgetmaker.music

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import androidx.core.app.NotificationManagerCompat
import com.sidequest.widgetmaker.widget.AiWidget
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.io.File

/**
 * What's playing on the phone, from any music, podcast or video app (Android's
 * media sessions, which need notification access), and its controls.
 */
object Music {
    private const val PREFS = "music"
    private const val ART = "music_art.png"
    private const val LAST_ART = "music_last_art.png"
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var pending: Job? = null

    fun hasAccess(context: Context) = context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)

    /** Opens the screen to allow notification access for this app. */
    fun accessIntent(context: Context): Intent =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME, listener(context).flattenToString())
        } else Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)

    /** The app's info screen, where Android 13+ hides "Allow restricted settings" for apps not from a store. */
    fun appInfoIntent(context: Context): Intent =
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, android.net.Uri.parse("package:" + context.packageName))

    fun listener(context: Context) = ComponentName(context, MusicListener::class.java)

    fun current(context: Context): NowPlaying? {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val pkg = p.getString("package", null) ?: return null
        return NowPlaying(
            title = p.getString("title", "").orEmpty(),
            artist = p.getString("artist", "").orEmpty(),
            album = p.getString("album", "").orEmpty(),
            packageName = pkg,
            appName = p.getString("app", "").orEmpty(),
            playing = p.getBoolean("playing", false),
            positionMs = p.getLong("position", 0),
            updatedAt = p.getLong("updatedAt", 0),
            durationMs = p.getLong("duration", 0),
        )
    }

    fun values(context: Context): Map<String, String> =
        MusicMath.values(current(context), hasAccess(context), SystemClock.elapsedRealtime(), lastPlayed(context))

    /** After a tap on play or pause: what the widget already shows, until this time (the player catches up meanwhile). */
    @Volatile private var expect: Pair<Boolean, Long>? = null

    /** The song that played last, kept after its app closed (when nothing plays now). */
    fun lastPlayed(context: Context): NowPlaying? {
        val p = context.getSharedPreferences(LAST, Context.MODE_PRIVATE)
        val pkg = p.getString("package", null) ?: return null
        return NowPlaying(
            title = p.getString("title", "").orEmpty(),
            artist = p.getString("artist", "").orEmpty(),
            album = p.getString("album", "").orEmpty(),
            packageName = pkg,
            appName = p.getString("app", "").orEmpty(),
            playing = false,
        )
    }

    /** Keeps what was playing (and its cover) as the last song, as its app's session goes away. */
    private fun remember(context: Context) {
        val now = current(context)?.takeIf { it.title.isNotBlank() } ?: return
        context.getSharedPreferences(LAST, Context.MODE_PRIVATE).edit().clear()
            .putString("title", now.title).putString("artist", now.artist).putString("album", now.album)
            .putString("package", now.packageName).putString("app", now.appName).apply()
        val art = File(context.filesDir, ART)
        val last = File(context.filesDir, LAST_ART)
        if (art.exists()) runCatching { art.copyTo(last, overwrite = true) } else last.delete()
    }

    private const val LAST = "music_last"

    /** The album art, if what's playing has one; else the last song's, when nothing plays. */
    fun art(context: Context): Bitmap? {
        val file = when {
            current(context) != null -> File(context.filesDir, ART)
            lastPlayed(context) != null -> File(context.filesDir, LAST_ART)
            else -> return null
        }
        if (!file.exists()) return null
        return runCatching { BitmapFactory.decodeFile(file.path) }.getOrNull()
    }

    /** The session to show and control: the one playing, else the last one used. */
    fun controller(context: Context): MediaController? {
        val sessions = runCatching {
            context.getSystemService(MediaSessionManager::class.java).getActiveSessions(listener(context))
        }.getOrNull().orEmpty()
        val last = current(context)?.packageName
        // A session that says it's playing while the phone is silent (an app that quit mid-ad, say) shouldn't win
        // over the one you last used.
        val audible = audioPlaying(context)
        return sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING && (audible || remote(it)) }
            ?: sessions.firstOrNull { it.packageName == last }
            ?: sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: sessions.firstOrNull()
    }

    /** Whether the phone is playing music, video or podcast audio right now (on its speaker, headphones or Bluetooth). */
    private fun audioPlaying(context: Context): Boolean =
        runCatching { context.getSystemService(AudioManager::class.java).isMusicActive }.getOrDefault(true)

    /** Playing somewhere else (Cast, a TV): the phone itself stays silent, so its session is taken at its word. */
    private fun remote(c: MediaController): Boolean =
        c.playbackInfo?.playbackType == MediaController.PlaybackInfo.PLAYBACK_TYPE_REMOTE

    /** What the session says: playing (or buffering). */
    private fun claimsPlaying(c: MediaController?): Boolean =
        c?.playbackState?.state in setOf(PlaybackState.STATE_PLAYING, PlaybackState.STATE_BUFFERING)

    /** Saves what [controller] is playing (or that nothing is) and redraws the widgets if it changed. */
    fun save(context: Context, controller: MediaController?) {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val meta = controller?.metadata
        val now0 = controller?.let {
            NowPlaying(
                title = meta?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty(),
                artist = (meta?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: meta?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)).orEmpty(),
                album = meta?.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty(),
                packageName = it.packageName,
                appName = label(context, it.packageName),
                // Playing only if the phone is actually making sound too (or it plays on a TV): some apps leave their
                // session saying "playing" after they stop, which kept the widget showing a pause button.
                playing = claimsPlaying(it) && (it.playbackState?.state == PlaybackState.STATE_BUFFERING || remote(it) || audioPlaying(context)),
                positionMs = it.playbackState?.position?.coerceAtLeast(0) ?: 0,
                updatedAt = it.playbackState?.lastPositionUpdateTime?.takeIf { t -> t > 0 } ?: SystemClock.elapsedRealtime(),
                durationMs = meta?.getLong(MediaMetadata.METADATA_KEY_DURATION)?.coerceAtLeast(0) ?: 0,
            )
        }
        // Just tapped: show what was tapped while the player catches up (sound takes a moment to start or stop).
        val expected = expect?.takeIf { SystemClock.elapsedRealtime() < it.second }?.first
        val now = if (expected != null && now0 != null && now0.playing != expected) now0.copy(playing = expected) else now0
        // The session went away: keep its song (and cover, before it's deleted below) as the last played.
        if (now == null) remember(context)
        // Album art can arrive after the track's name (Spotify sends it a moment later), so it's checked on
        // every update, not only when the track changes.
        val artChanged = updateArt(context, now, meta)
        if (now == current(context)) {
            if (artChanged) redrawSoon(context)
            // After the app was closed and opened again, the saved song can already match: still keep watching it.
            if (claimsPlaying(controller) && ticker?.isActive != true) tick(context, true)
            return
        }
        val wasPlaying = current(context)?.playing
        if (now == null) p.edit().clear().apply() else p.edit()
            .putString("title", now.title).putString("artist", now.artist).putString("album", now.album)
            .putString("package", now.packageName).putString("app", now.appName).putBoolean("playing", now.playing)
            .putLong("position", now.positionMs).putLong("updatedAt", now.updatedAt).putLong("duration", now.durationMs)
            .apply()
        // Kept checking while the session says it plays, even when silent, so sound starting a moment later shows.
        tick(context, claimsPlaying(controller))
        if (claimsPlaying(controller) && now?.playing == false) recheckSoon(context)
        // Playing turned to paused or back: show it now, with the record sliding; other changes wait for a burst to settle.
        if (now != null && wasPlaying != null && wasPlaying != now.playing) animate(context) else redrawSoon(context)
    }

    /**
     * Saves the album art when what's known about it changes: a new track, or art arriving later for the same one.
     * Apps give it as a picture or as a link (Spotify often does: a content:// link, or a web address); links are
     * read in the background. True when the saved art changed now (a link's art redraws the widgets itself).
     */
    private fun updateArt(context: Context, now: NowPlaying?, meta: MediaMetadata?): Boolean {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val file = File(context.filesDir, ART)
        val bitmap = meta?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: meta?.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON)
        val link = listOf(MediaMetadata.METADATA_KEY_ALBUM_ART_URI, MediaMetadata.METADATA_KEY_ART_URI, MediaMetadata.METADATA_KEY_DISPLAY_ICON_URI)
            .firstNotNullOfOrNull { k -> meta?.getString(k)?.takeIf { it.isNotBlank() } }
        val source = when {
            now == null -> "none"
            bitmap != null -> "bitmap:${bitmap.width}x${bitmap.height}:${bitmap.generationId}"
            link != null -> "link:$link"
            else -> "none"
        }
        val key = "${now?.packageName}|${now?.title}|${now?.album}|$source"
        if (p.getString("artKey", null) == key) return false
        p.edit().putString("artKey", key).apply()
        when {
            bitmap != null -> writeArt(file, bitmap)
            link != null -> {
                // Keep the last art until the new one is read, unless the track changed.
                if (p.getString("artTrack", null) != "${now?.packageName}|${now?.title}") file.delete()
                val app = context.applicationContext
                scope.launch(kotlinx.coroutines.Dispatchers.IO) {
                    readLink(app, link)?.let { writeArt(file, it) }
                    redrawSoon(app)
                }
            }
            else -> file.delete()
        }
        p.edit().putString("artTrack", "${now?.packageName}|${now?.title}").apply()
        return bitmap != null || link == null
    }

    /** The picture at a content:// or file:// link, or a web address (https only). */
    private fun readLink(context: Context, link: String): Bitmap? = runCatching {
        val uri = android.net.Uri.parse(link)
        when (uri.scheme) {
            "content", "file", "android.resource" -> context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            "https" -> (java.net.URL(link).openConnection() as java.net.HttpURLConnection).run {
                connectTimeout = 8000
                readTimeout = 8000
                try { inputStream.use { BitmapFactory.decodeStream(it) } } finally { disconnect() }
            }
            else -> null
        }
    }.getOrNull()

    private fun writeArt(file: File, art: Bitmap) {
        // Small enough for a widget update (they're limited in size), sharp enough for a big tile.
        val side = 300
        val scaled = Bitmap.createScaledBitmap(art, side, side * art.height / maxOf(1, art.width), true)
        runCatching { file.outputStream().use { scaled.compress(Bitmap.CompressFormat.PNG, 100, it) } }
    }

    /**
     * Waits a moment for a burst of changes (a new track sends several) to settle, then redraws the widgets that
     * show music (music players, the smart stack), all at once. The rest don't change, and redrawing them too
     * (the frosted ones blur a picture each) held the music widgets back by a few seconds.
     */
    private fun redrawSoon(context: Context) {
        val app = context.applicationContext
        pending?.cancel()
        pending = scope.launch {
            delay(150)
            // Shown at once, then Glance's own update follows in step.
            runCatching { AiWidget.pushNow(app, musicWidgets(app, drawnOnly = false)) }
            redrawMusic(app, drawnOnly = false)
            com.sidequest.widgetmaker.widget.LockWidget.refreshAll(app)
        }
    }

    /** The ids of the widgets that show music: all of them, or only the drawn players. */
    private suspend fun musicWidgets(app: Context, drawnOnly: Boolean): List<Int> {
        val store = com.sidequest.widgetmaker.data.DesignStore(app)
        val manager = androidx.glance.appwidget.GlanceAppWidgetManager(app)
        return manager.getGlanceIds(AiWidget::class.java).map { manager.getAppWidgetId(it) }.filter { id ->
            val design = store.designFor(id)?.design ?: return@filter false
            (!drawnOnly || design.drawn in setOf("nowPlaying", "musicMini")) && com.sidequest.widgetmaker.spec.WidgetTheme.playsMusic(design)
        }
    }

    /** Glance's own update of the widgets that show music (kept in step after a direct drawing). */
    private suspend fun redrawMusic(app: Context, drawnOnly: Boolean) {
        val manager = androidx.glance.appwidget.GlanceAppWidgetManager(app)
        kotlinx.coroutines.coroutineScope {
            musicWidgets(app, drawnOnly).forEach { id -> launch { AiWidget.refresh(app, manager.getGlanceIdBy(id)) } }
        }
    }

    private var anim: Job? = null

    /**
     * Shows a play/pause change at once, as a few quick frames: the drawn players' record slides in or out of its
     * sleeve and the button presses in. (Widgets can't animate by themselves.) Then the last frame, for all of them.
     */
    private fun animate(context: Context) {
        val app = context.applicationContext
        pending?.cancel()
        anim?.cancel()
        anim = scope.launch {
            // The drawn players get the frames, straight to the launcher; then every music widget gets the final drawing.
            val drawn = musicWidgets(app, drawnOnly = true)
            val frames = listOf(0.2f, 0.4f, 0.6f, 0.8f).map { mapOf("music.slide" to it.toString()) }
            runCatching { AiWidget.pushNow(app, drawn, frames, gapMs = 30) }
            runCatching { AiWidget.pushNow(app, musicWidgets(app, drawnOnly = false) - drawn.toSet()) }
            redrawMusic(app, drawnOnly = false)
            com.sidequest.widgetmaker.widget.LockWidget.refreshAll(app)
        }
    }

    private var ticker: Job? = null

    /** Reads what's playing again and saves it (redrawing if it changed). */
    fun recheck(context: Context) {
        runCatching { save(context, controller(context)) }
    }

    /**
     * While music plays: checks every few seconds that it still is, so a pause the player didn't announce (or that
     * was missed while Android had the app asleep) shows within seconds, and moves music progress bars along every
     * 20 seconds (only widgets that show one; a timer element counts by itself).
     */
    private fun tick(context: Context, playing: Boolean) {
        ticker?.cancel()
        if (!playing) return
        val app = context.applicationContext
        ticker = scope.launch {
            var n = 0
            while (true) {
                delay(CHECK_MS)
                n++
                // Stops this loop (through save) once it isn't playing any more.
                recheck(app)
                // Progress bars move only while sound is really playing.
                if (n % (20_000 / CHECK_MS).toInt() != 0 || current(app)?.playing != true) continue
                val store = com.sidequest.widgetmaker.data.DesignStore(app)
                val manager = androidx.glance.appwidget.GlanceAppWidgetManager(app)
                manager.getGlanceIds(AiWidget::class.java).forEach { id ->
                    val design = store.designFor(manager.getAppWidgetId(id))?.design ?: return@forEach
                    if (com.sidequest.widgetmaker.spec.DesignParser.encode(design).contains("music.progress")) AiWidget.refresh(app, id)
                }
            }
        }
    }

    /** How often a playing song is checked on. */
    private const val CHECK_MS = 5_000L

    private fun label(context: Context, pkg: String): String = runCatching {
        val pm = context.packageManager
        pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
    }.getOrDefault(pkg)

    /** Play/pause, next or previous: on the session directly, or as a media key if there's no access. */
    fun control(context: Context, command: String) {
        val c = controller(context)
        if (command == "resume" || (c == null && command == "toggle" && lastPlayed(context) != null)) { resume(context, c); return }
        if (c != null) {
            val t = c.transportControls
            when (command) {
                "toggle" -> {
                    // What the widget shows decides: pause if it shows playing, else play. It changes right away.
                    val shown = current(context)?.playing ?: claimsPlaying(c)
                    if (shown) t.pause() else t.play()
                    showNow(context, !shown)
                }
                "next" -> t.skipToNext()
                "prev" -> t.skipToPrevious()
            }
            recheckSoon(context)
            return
        }
        val code = when (command) {
            "next" -> KeyEvent.KEYCODE_MEDIA_NEXT
            "prev" -> KeyEvent.KEYCODE_MEDIA_PREVIOUS
            else -> KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE
        }
        val audio = context.getSystemService(AudioManager::class.java)
        val time = SystemClock.uptimeMillis()
        audio.dispatchMediaKeyEvent(KeyEvent(time, time, KeyEvent.ACTION_DOWN, code, 0))
        audio.dispatchMediaKeyEvent(KeyEvent(time, time, KeyEvent.ACTION_UP, code, 0))
        recheckSoon(context)
    }

    /** Shows [playing] on the widgets now, before the player says so (it's held for a few seconds while it catches up). */
    private fun showNow(context: Context, playing: Boolean) {
        expect = playing to SystemClock.elapsedRealtime() + 3_000
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (p.getString("package", null) == null) return
        p.edit().putBoolean("playing", playing).putLong("position", current(context)?.let { MusicMath.position(it, SystemClock.elapsedRealtime()) } ?: 0)
            .putLong("updatedAt", SystemClock.elapsedRealtime()).apply()
        tick(context, playing)
        animate(context)
    }

    /**
     * Plays the last song again. A session that's still there is told to play; else a play key goes to Android,
     * which hands it to the app that played last (music apps restart from it). If nothing plays a moment later,
     * that app is opened instead.
     */
    private fun resume(context: Context, c: MediaController?) {
        val last = lastPlayed(context)
        val session = c?.takeIf { last == null || it.packageName == last.packageName }
        if (session != null) session.transportControls.play() else {
            val audio = context.getSystemService(AudioManager::class.java)
            val time = SystemClock.uptimeMillis()
            audio.dispatchMediaKeyEvent(KeyEvent(time, time, KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_MEDIA_PLAY, 0))
            audio.dispatchMediaKeyEvent(KeyEvent(time, time, KeyEvent.ACTION_UP, KeyEvent.KEYCODE_MEDIA_PLAY, 0))
        }
        recheckSoon(context)
        val app = context.applicationContext
        scope.launch {
            delay(2_500)
            if (current(app)?.playing == true) return@launch
            val pkg = last?.packageName ?: return@launch
            app.packageManager.getLaunchIntentForPackage(pkg)?.let { runCatching { app.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } }
        }
    }

    /** After a button press, looks again shortly after (players take a moment), in case the player doesn't say. */
    private fun recheckSoon(context: Context) {
        val app = context.applicationContext
        scope.launch {
            delay(400)
            recheck(app)
            delay(1_500)
            recheck(app)
        }
    }
}
