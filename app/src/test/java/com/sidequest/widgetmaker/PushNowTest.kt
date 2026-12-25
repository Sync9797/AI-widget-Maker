package com.sidequest.widgetmaker

import android.appwidget.AppWidgetManager
import android.os.Bundle
import com.sidequest.widgetmaker.data.DesignStore
import com.sidequest.widgetmaker.spec.SavedDesign
import com.sidequest.widgetmaker.spec.Starters
import com.sidequest.widgetmaker.widget.AiWidget
import com.sidequest.widgetmaker.widget.AiWidgetReceiver
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PushNowTest {
    /** A music widget drawn directly (skipping Glance's queue) reaches the launcher, frames and all. */
    @Test
    fun aMusicWidgetIsHandedToTheLauncherDirectly() = runBlocking {
        val context = RuntimeEnvironment.getApplication()
        val manager = AppWidgetManager.getInstance(context)
        val id = shadowOf(manager).createWidget(AiWidgetReceiver::class.java, androidx.glance.appwidget.R.layout.glance_default_loading_layout)
        manager.updateAppWidgetOptions(id, Bundle().apply {
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 170); putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 180)
            putInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 170); putInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 180)
        })
        val starter = Starters.all.first { it.title == "Now playing" }
        val store = DesignStore(context)
        store.save(SavedDesign("np", starter.title, starter.design, createdAt = 1))
        store.assign(id, "np")
        assertEquals(1, AiWidget.pushNow(context, listOf(id), listOf(mapOf("music.slide" to "0.5")), gapMs = 0))
        assertNotNull(shadowOf(manager).getViewFor(id))
    }
}
