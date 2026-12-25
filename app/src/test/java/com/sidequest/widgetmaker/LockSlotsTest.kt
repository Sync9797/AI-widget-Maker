package com.sidequest.widgetmaker

import com.sidequest.widgetmaker.data.LockStore
import com.sidequest.widgetmaker.spec.LockDesign
import org.junit.Assert.assertEquals
import androidx.compose.ui.unit.dp
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class LockSlotsTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun theThreeSlotsStartDifferentAndKeepTheirOwnPicks() {
        val store = LockStore(context)
        assertEquals(listOf("glance", "weather", "missed"), (1..3).map { store.designForSlot(it).id })
        store.assignSlot(2, "xrp")
        assertEquals(listOf("glance", "xrp", "missed"), (1..3).map { store.designForSlot(it).id })
    }

    @Test
    fun slotOneKeepsThePickMadeBeforeThereWereThree() {
        context.getSharedPreferences("lock", 0).edit().putString("default", "charge").commit()
        assertEquals("charge", LockStore(context).designForSlot(1).id)
    }

    @Test
    fun deletingADesignPutsItsSlotsBackToGlance() {
        val store = LockStore(context)
        val mine = LockDesign("lock_9", "Mine", "star", "1", "One", custom = true)
        store.save(mine)
        store.assignSlot(3, mine.id)
        store.delete(mine.id)
        store.unassign(mine.id)
        assertEquals("glance", store.designForSlot(3).id)
    }

    @Test
    fun aDryForecastDrawsTheTemperatureLine() {
        val values = (1..5).associate { "weather.h$it.rain" to "0%" } + (1..5).associate { "weather.h$it.temp" to "${31 + it}°" } +
            (1..5).associate { "weather.h$it.time" to "${7 + it} AM" } + mapOf("weather.temp" to "32°", "weather.condition" to "Clear")
        val s = com.sidequest.widgetmaker.widget.DrawnArt.Spec(374, 170, 1f, 1f, 0xFFFFFFFF.toInt(), 0xB3FFFFFF.toInt(), 0x33FFFFFF, values)
        org.junit.Assert.assertNotNull(com.sidequest.widgetmaker.widget.DrawnArt.draw("forecast", s))
    }

    @Test
    fun theQuoteChangesEachHourAndVisitsAll() {
        val Q = com.sidequest.widgetmaker.spec.Quotes
        val t = java.time.LocalDateTime.of(2026, 12, 25, 9, 0)
        assertEquals(Q.of(t), Q.of(t.plusMinutes(59)))
        org.junit.Assert.assertNotEquals(Q.of(t), Q.of(t.plusHours(1)))
        // Every quote comes round once before any repeats.
        assertEquals(Q.ALL.toSet(), (0 until Q.ALL.size).map { Q.of(t.plusHours(it.toLong())) }.toSet())
        // Short enough for the lines of a lock widget.
        Q.ALL.forEach { (quote, _) -> org.junit.Assert.assertTrue(quote, quote.length <= 95) }
        val quote = LockDesign.PRESETS.first { it.id == "quote" }
        val shown = quote.show(mapOf("quote" to "Know thyself", "quote.author" to "Socrates"))
        assertEquals("Know thyself", shown.title)
        assertEquals(null, shown.detail)
        // A quote design made with its author still shows none on the lock screen.
        val made = LockDesign("q", "Mine", "quote", "", "{quote}", "{quote.author}")
        assertEquals(null, made.show(mapOf("quote" to "Know thyself", "quote.author" to "Socrates")).detail)
    }

    @Test
    fun lockSizesFallBackToTwoByOne() {
        assertEquals(listOf(androidx.compose.ui.unit.DpSize(140.dp, 60.dp)), com.sidequest.widgetmaker.widget.LockWidget.sizesOf(android.os.Bundle()))
    }
}
