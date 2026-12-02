package com.sidequest.widgetmaker.feeds

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * Where the phone is, as cheaply as can be: the newest position the phone already knows (no GPS turned on for
 * it), and only when that's older than [maxAgeMillis] one low-power fix from the network. Read when the feeds
 * refresh (every 15 to 60 minutes), never in between. Null without the location permission or a position.
 */
object Here {
    fun allowed(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            context.checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** Whether it may also read where the phone is while the app is closed (when widgets refresh). */
    fun allowedInBackground(context: Context): Boolean = Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
        context.checkSelfPermission(Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED

    @Suppress("MissingPermission")
    suspend fun where(context: Context, maxAgeMillis: Long): Place? {
        if (!allowed(context)) return null
        val lm = context.getSystemService(LocationManager::class.java) ?: return null
        val known = runCatching { lm.allProviders.mapNotNull { lm.getLastKnownLocation(it) }.maxByOrNull { it.time } }.getOrNull()
        val fresh = known?.takeIf { System.currentTimeMillis() - it.time <= maxAgeMillis }
        val location = fresh ?: current(lm) ?: known
        return location?.let { Place("Here", it.latitude, it.longitude) }
    }

    /** One fix from the network (cell and Wi-Fi), on phones that can ask for just one; up to 15 seconds. */
    @Suppress("MissingPermission")
    private suspend fun current(lm: LocationManager): Location? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        val provider = listOf(LocationManager.NETWORK_PROVIDER, LocationManager.FUSED_PROVIDER)
            .firstOrNull { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) } ?: return null
        return withTimeoutOrNull(15_000) {
            suspendCancellableCoroutine { cont ->
                val cancel = CancellationSignal()
                cont.invokeOnCancellation { cancel.cancel() }
                runCatching {
                    lm.getCurrentLocation(provider, cancel, { it.run() }) { location -> if (cont.isActive) cont.resume(location) }
                }.onFailure { if (cont.isActive) cont.resume(null) }
            }
        }
    }
}
