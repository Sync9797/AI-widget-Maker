package com.sidequest.widgetmaker

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.sidequest.widgetmaker.feeds.Feeds
import com.sidequest.widgetmaker.feeds.Place
import com.sidequest.widgetmaker.ui.MakerViewModel
import com.sidequest.widgetmaker.ui.SourcesForm
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** The Settings form starts from the saved data sources, never from empty defaults that saving would write back. */
@RunWith(RobolectricTestRunner::class)
class SettingsKeepTest {
    @Test
    fun formStartsFromTheSavedSettings() {
        val app = ApplicationProvider.getApplicationContext<Application>()
        val feeds = Feeds(app)
        feeds.settings = feeds.settings.copy(
            tomtomKey = "abc123",
            home = Place("12 Elm St", 37.4, -79.1),
            work = Place("1 Main St", 37.3, -79.2),
            place = Place("Lynchburg", 37.41, -79.14),
        )
        // Straight away, before anything loads in the background: what the Settings screen copies first.
        val form = SourcesForm.from(MakerViewModel(app).state.value.sources)
        assertEquals("abc123", form.tomtomKey)
        assertEquals("12 Elm St", form.home)
        assertEquals("1 Main St", form.work)
        assertEquals("Lynchburg", form.town)
    }
}
