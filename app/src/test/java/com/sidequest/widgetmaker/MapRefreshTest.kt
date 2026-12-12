package com.sidequest.widgetmaker

import com.sidequest.widgetmaker.feeds.MapRefresh
import com.sidequest.widgetmaker.spec.DesignParser
import com.sidequest.widgetmaker.spec.TapAction
import com.sidequest.widgetmaker.spec.Taps
import com.sidequest.widgetmaker.spec.Tokens
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime

class MapRefreshTest {
    private val tokens = Tokens(now = LocalDateTime.of(2026, 12, 12, 9, 0), battery = null, charging = false)

    @Test
    fun refreshMapTapResolves() {
        assertEquals(TapAction.RefreshMap, Taps.resolve("refresh-map", tokens))
    }

    @Test
    fun aWidgetTheMapFillsRefreshesItButOtherTapsStay() {
        val filled = DesignParser.parse("""{"name":"Map","backdrop":"map","root":{"type":"column","tap":"commute","children":[{"type":"text","text":"{traffic.commute}"}]}}""")
        assertEquals(Taps.REFRESH_MAP, Taps.forWidget(filled))
        val own = DesignParser.parse("""{"name":"Map","backdrop":"map","root":{"type":"column","tap":"weather","children":[]}}""")
        assertEquals("weather", Taps.forWidget(own))
        val plain = DesignParser.parse("""{"name":"Commute","root":{"type":"column","children":[{"type":"text","text":"{traffic.commute}"}]}}""")
        assertEquals("commute", Taps.forWidget(plain))
    }

    @Test
    fun tapsAreSparedRightAfterAMap() {
        val now = 1_000_000L
        assertEquals(MapRefresh.Outcome.notSetUp, MapRefresh.outcome(ready = false, lastMapMs = null, nowMs = now))
        assertEquals(MapRefresh.Outcome.refresh, MapRefresh.outcome(ready = true, lastMapMs = null, nowMs = now))
        assertEquals(MapRefresh.Outcome.tooSoon, MapRefresh.outcome(ready = true, lastMapMs = now - 10_000, nowMs = now))
        assertEquals(MapRefresh.Outcome.refresh, MapRefresh.outcome(ready = true, lastMapMs = now - 31_000, nowMs = now))
    }
}
