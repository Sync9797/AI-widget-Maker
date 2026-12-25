package com.sidequest.widgetmaker

import com.sidequest.widgetmaker.feeds.PhoneMath
import com.sidequest.widgetmaker.notify.Alert
import com.sidequest.widgetmaker.notify.AlertsMath
import com.sidequest.widgetmaker.spec.TapAction
import com.sidequest.widgetmaker.spec.Taps
import com.sidequest.widgetmaker.spec.Tokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class AlertsTest {
    private val now = 1_800_000_000_000L
    private val mom = Alert("a1", "com.google.android.apps.messaging", "Messages", "Mom", "Call me", now - 120_000, message = true)
    private val bank = Alert("a2", "com.bank", "Bank", "Statement ready", "Tap to view", now - 60_000, message = false)

    @Test
    fun messagesOnlyLeavesOutOtherApps() {
        val v = AlertsMath.values(listOf(mom, bank), hasAccess = true, messagesOnly = true, nowMs = now)
        assertEquals("1", v["notify.count"])
        assertEquals("Mom", v["notify.1.who"])
        assertEquals("2m", v["notify.1.ago"])
        assertEquals("notify:a1", v["notify.1.open"])
        assertNull(v["notify.2.who"])
    }

    @Test
    fun everythingThatAlertsIsNewestFirst() {
        val v = AlertsMath.values(listOf(mom, bank), hasAccess = true, messagesOnly = false, nowMs = now)
        assertEquals("2 new", v["notify.new"])
        assertEquals("Statement ready", v["notify.1.who"])
        assertEquals("Mom · Call me", v["notify.2.line"])
    }

    @Test
    fun nothingWaitingLeavesTheCountUnsetForTheSmile() {
        val v = AlertsMath.values(emptyList(), hasAccess = true, messagesOnly = true, nowMs = now)
        assertNull(v["notify.count"])
        assertEquals("Nothing new", v["notify.empty"])
        assertTrue(v["notify.phrase"] in AlertsMath.PHRASES)
    }

    @Test
    fun withoutAccessItSaysHowToAllowIt() {
        val v = AlertsMath.values(listOf(mom), hasAccess = false, messagesOnly = true, nowMs = now)
        assertNull(v["notify.count"])
        assertEquals("Allow notification access", v["notify.empty"])
    }

    @Test
    fun theCatchphraseHoldsForAnHourAndChanges() {
        val hour = 3_600_000L
        val start = now / hour * hour
        assertEquals(AlertsMath.phrase(start), AlertsMath.phrase(start + hour - 1))
        val seen = (0 until 48).map { AlertsMath.phrase(start + it * hour) }.toSet()
        assertTrue(seen.size >= 5)
    }

    @Test
    fun messagesAreKnownByCategoryStyleOrApp() {
        assertTrue(AlertsMath.isMessage("msg", null, "com.any", null))
        assertTrue(AlertsMath.isMessage(null, "android.app.Notification\$MessagingStyle", "com.any", null))
        assertTrue(AlertsMath.isMessage(null, null, "com.whatsapp", null))
        assertTrue(AlertsMath.isMessage(null, null, "com.carrier.sms", "com.carrier.sms"))
        assertFalse(AlertsMath.isMessage("email", null, "com.google.android.gm", null))
    }

    @Test
    fun agoIsShort() {
        assertEquals("now", AlertsMath.ago(10_000))
        assertEquals("45m", AlertsMath.ago(45 * 60_000L))
        assertEquals("3h", AlertsMath.ago(3 * 3_600_000L))
        assertEquals("2d", AlertsMath.ago(50 * 3_600_000L))
    }

    @Test
    fun aRowTapOpensItsNotification() {
        val tokens = Tokens(LocalDateTime.of(2026, 12, 18, 9, 0), 50, false, feeds = mapOf("notify.1.open" to "notify:k3x9"))
        assertEquals(TapAction.Notification("k3x9"), Taps.resolve("{notify.1.open}", tokens))
        assertNull(Taps.resolve("{notify.2.open}", tokens))
    }

    @Test
    fun batteryTemperatureFillsABarAndSaysHowWarm() {
        fun at(tenths: Int) = PhoneMath.values(null, false, emptyList(), 0, null, tenths, false, null, null, 40, 100)
        assertEquals("0", at(150)["battery.tempPct"])
        assertEquals("50", at(350)["battery.tempPct"])
        assertEquals("Normal", at(350)["battery.tempState"])
        assertEquals("Warm", at(400)["battery.tempState"])
        assertEquals("Hot", at(450)["battery.tempState"])
        assertEquals("60", at(300)["phone.storageFreePct"])
    }
}

class DrawnArtTest {
    @Test
    fun aLongDayIsAveragedDownToACalmLine() {
        val day = (0 until 96).map { 60 + it % 7 }
        val calm = com.sidequest.widgetmaker.widget.DrawnArt.smooth(day, 48)
        assertEquals(48, calm.size)
        assertTrue(calm.all { it in 60f..66f })
        assertEquals(listOf(70f, 72f), com.sidequest.widgetmaker.widget.DrawnArt.smooth(listOf(70, 72), 48))
    }

    @Test
    fun everyDrawnStarterNamesADrawingThatExists() {
        val drawn = com.sidequest.widgetmaker.spec.Starters.all.mapNotNull { it.design.drawn }
        assertTrue(drawn.containsAll(listOf("heartRate", "sleep", "stress", "activity", "date", "briefing", "forecast", "weatherGauge", "upcoming", "monthAgenda", "month", "briefingList", "smartStack", "nowPlaying", "musicMini", "notifications", "crypto", "commute", "news", "events", "battery", "devices", "deviceRings", "phoneHealth")))
        assertTrue(drawn.all { it in com.sidequest.widgetmaker.widget.DrawnArt.NAMES })
    }

    @Test
    fun claudeIsToldEveryDrawingAndUnknownOnesAreDropped() {
        com.sidequest.widgetmaker.widget.DrawnArt.NAMES.forEach { assertTrue(it, com.sidequest.widgetmaker.ai.Prompts.SYSTEM.contains("\"$it\"")) }
        val made = com.sidequest.widgetmaker.spec.DesignParser.parse("""{"name":"X","drawn":"nope","root":{"type":"text","text":"hi"}}""")
        assertEquals(null, made.drawn)
        assertEquals("date", com.sidequest.widgetmaker.spec.DesignParser.parse("""{"name":"X","drawn":"date","root":{"type":"text","text":"hi"}}""").drawn)
    }

    @Test
    fun retiredStylesAreNotOfferedAndDrawAsTheirSuccessors() {
        val T = com.sidequest.widgetmaker.spec.WidgetTheme.Companion
        assertTrue(T.everywhere.none { it in setOf(com.sidequest.widgetmaker.spec.WidgetTheme.glass, com.sidequest.widgetmaker.spec.WidgetTheme.tonal, com.sidequest.widgetmaker.spec.WidgetTheme.material) })
        assertEquals(com.sidequest.widgetmaker.spec.WidgetTheme.liquid, T.current(com.sidequest.widgetmaker.spec.WidgetTheme.glass))
        assertEquals(com.sidequest.widgetmaker.spec.WidgetTheme.expressive, T.current(com.sidequest.widgetmaker.spec.WidgetTheme.tonal))
    }
}
