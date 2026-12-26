package com.sidequest.widgetmaker.widget

import android.util.Log
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/**
 * Where widget work started by a broadcast runs (a redraw, a refresh), off the main thread. A failure there is
 * logged and dropped: a widget that fails to redraw keeps its last picture, which is better than the whole app
 * closing, as an uncaught error in a bare CoroutineScope does.
 */
object Background {
    val scope = CoroutineScope(
        SupervisorJob() + Dispatchers.Default + CoroutineExceptionHandler { _, error -> Log.w("Background", "Widget work failed", error) },
    )
}
