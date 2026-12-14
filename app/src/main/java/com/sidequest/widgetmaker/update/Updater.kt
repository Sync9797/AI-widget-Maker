package com.sidequest.widgetmaker.update

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.pm.PackageInstaller
import android.os.Build
import android.widget.Toast
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.provider.Settings
import com.sidequest.widgetmaker.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/** Checks GitHub for a newer build, and downloads it straight into Android's installer. */
object Updater {
    private const val LATEST = "https://api.github.com/repos/Sync9797/AI-widget-Maker/releases/latest"
    private const val PREFS = "updates"
    private const val FILE = "AIWidgetMaker-update.apk"
    private val http = OkHttpClient.Builder().callTimeout(20, TimeUnit.SECONDS).build()
    /** For the APK itself: no limit on the whole download, only on a stall. */
    private val download = OkHttpClient.Builder().connectTimeout(20, TimeUnit.SECONDS).readTimeout(30, TimeUnit.SECONDS).build()

    sealed interface Result {
        data class Available(val release: Release) : Result
        data object UpToDate : Result
        data class Failed(val why: String) : Result
    }

    val currentVersion: String get() = BuildConfig.VERSION_NAME

    /** Whether to check each time the app opens (Settings). On unless turned off. */
    fun checkOnStart(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("on_start", true)

    fun setCheckOnStart(context: Context, on: Boolean) =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean("on_start", on).apply()

    /** Asks GitHub for the newest build and compares it with this one. */
    suspend fun check(): Result = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(LATEST)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "AIWidgetMaker")
                .build()
            http.newCall(request).execute().use { response ->
                when {
                    // Briefly missing while a new build is being published.
                    response.code == 404 -> Result.Failed("No build is published right now. Try again in a few minutes.")
                    !response.isSuccessful -> Result.Failed("GitHub said ${response.code}.")
                    else -> {
                        val release = UpdateMath.parse(response.body?.string().orEmpty())
                            ?: return@use Result.Failed("The latest build has no APK yet. Try again in a few minutes.")
                        if (UpdateMath.isNewer(release, BuildConfig.GIT_SHA, BuildConfig.VERSION_NAME)) Result.Available(release) else Result.UpToDate
                    }
                }
            }
        } catch (e: IOException) {
            Result.Failed("Couldn't reach GitHub. Check your internet connection.")
        }
    }

    /** Whether Android lets this app open the installer ("Install unknown apps"). */
    fun canInstall(context: Context) = context.packageManager.canRequestPackageInstalls()

    /** The screen to allow installing updates from this app. */
    fun allowInstallIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + context.packageName))

    /**
     * Downloads the new build straight into Android's installer (reporting progress 0-100): the APK is never
     * saved as a file, so nothing is left behind. Android then asks to confirm (or, from the second update on,
     * Android 12+ may install it without asking); [UpdateReceiver] hears how it went. Null once it's handed
     * over, else why it couldn't be.
     */
    suspend fun install(context: Context, release: Release, progress: (Int) -> Unit): String? = withContext(Dispatchers.IO) {
        val app = context.applicationContext
        cleanUp(app)
        val installer = app.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(app.packageName)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        try {
            installer.openSession(id).use { session ->
                val request = Request.Builder().url(release.apkUrl).header("User-Agent", "AIWidgetMaker").build()
                download.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) throw IOException("GitHub said ${response.code}")
                    val body = response.body ?: throw IOException("empty download")
                    val total = body.contentLength()
                    session.openWrite("base.apk", 0, total).use { out ->
                        body.byteStream().use { input ->
                            val buffer = ByteArray(64 * 1024)
                            var done = 0L
                            var shown = -1
                            while (true) {
                                val n = input.read(buffer)
                                if (n < 0) break
                                out.write(buffer, 0, n)
                                done += n
                                if (total > 0) (done * 100 / total).toInt().let { if (it != shown) { shown = it; progress(it) } }
                            }
                        }
                        session.fsync(out)
                    }
                }
                val done = PendingIntent.getBroadcast(
                    app, id, Intent(app, UpdateReceiver::class.java),
                    PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
                session.commit(done.intentSender)
            }
            null
        } catch (e: Exception) {
            runCatching { installer.abandonSession(id) }
            if (e is IOException) "The download didn't finish. Try again." else "Android couldn't start the update (${e.message ?: e.javaClass.simpleName})."
        }
    }

    /**
     * Clears what earlier updates left: the APK older versions saved in the app's Downloads folder, and any
     * install this app started that never finished (Android keeps its data until it's dropped).
     */
    fun cleanUp(context: Context) {
        runCatching { File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), FILE).delete() }
        runCatching {
            val installer = context.packageManager.packageInstaller
            installer.mySessions.forEach { runCatching { installer.abandonSession(it.sessionId) } }
        }
    }
}

/** Hears how an update went: asks you to confirm it when Android wants that, says why if it failed. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val confirm = (if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
                    else intent.getParcelableExtra(Intent.EXTRA_INTENT)) ?: return
                runCatching { context.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit // The app restarts as the new version.
            PackageInstaller.STATUS_FAILURE_ABORTED -> Unit // You said no; tap Update to try again.
            else -> {
                val why = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE) ?: "error $status"
                Toast.makeText(context, "The update didn't install: $why", Toast.LENGTH_LONG).show()
            }
        }
    }
}
