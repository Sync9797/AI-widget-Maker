package com.sidequest.widgetmaker

import com.sidequest.widgetmaker.spec.LockDesign
import com.sidequest.widgetmaker.spec.LockGlance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class LockDesignTest {
    private fun preset(id: String) = LockDesign.PRESETS.first { it.id == id }

    private val values = mapOf(
        "weather.temp" to "58°", "weather.condition" to "Light rain", "weather.high" to "61°", "weather.low" to "49°",
        "crypto.XRP.price" to "$2.43", "crypto.XRP.change" to "-1.8%",
        "health.heart.last" to "64", "health.charge" to "72", "health.charge.label" to "Charged",
        "health.rest" to "88", "health.effort" to "8.4", "health.effort.pct" to "40", "health.sleep" to "7h 2m", "noop.stress" to "1.2", "noop.stress.label" to "Low", "noop.stress.pct" to "40",
        "notify.empty" to "Nothing new",
    )

    @Test
    fun theReadyMadeDesignsFillTheirValues() {
        assertEquals(LockGlance("rain", "58°", "58°  61°/49°", "Light rain", "weather"), preset("weather").show(values))
        assertEquals(LockGlance("coin", "$2.43", "XRP $2.43", "▼ -1.8% today", "crypto"), preset("xrp").show(values))
        assertEquals(LockGlance("heart", "64", "64 bpm", "Heart rate", "health"), preset("heart").show(values))
        assertEquals(LockGlance("bolt", "72", "Charge 72%", "Charged", "health", ring = 0.72f), preset("charge").show(values))
        assertEquals(LockGlance("steps", "8.4", "Effort 8.4", "Today", "health", ring = 0.4f), preset("effort").show(values))
        assertEquals(LockGlance("moon", "88", "Rest 88%", "7h 2m asleep", "health", ring = 0.88f), preset("rest").show(values))
        assertEquals(LockGlance("flame", "1.2", "Stress 1.2", "Low", "health", ring = 0.4f), preset("stress").show(values))
    }

    @Test
    fun missedNotificationsFallBackWhenNothingIsWaiting() {
        assertEquals(LockGlance("bell", "0", "Nothing new", null, "{notify.1.open}"), preset("missed").show(values))
        val waiting = values + mapOf("notify.count" to "3", "notify.new" to "3 new", "notify.1.line" to "Mom · Call me")
        assertEquals(LockGlance("bell", "3", "3 new", "Mom · Call me", "{notify.1.open}"), preset("missed").show(waiting))
    }

    @Test
    fun missingValuesShowDashesAndDropTheDetail() {
        val g = preset("charge").show(emptyMap())
        assertEquals("Charge --%", g.title)
        assertNull(g.detail)
        assertNull(g.ring)
        assertEquals(setOf("XRP"), LockDesign.coins(preset("xrp")))
    }

    @Test
    fun claudesReplyIsReadAndChecked() {
        val d = LockDesign.parse(
            "Here you go:\n{\"name\":\"Bitcoin\",\"icon\":\"coin\",\"short\":\"{crypto.BTC.change}\",\"title\":\"BTC {crypto.BTC.price}\"," +
                "\"detail\":\"{crypto.BTC.arrow} {crypto.BTC.change}\",\"tap\":\"crypto\"}", "lock_1", "bitcoin",
        )
        assertEquals("Bitcoin", d.name)
        assertEquals(setOf("BTC"), LockDesign.coins(d))
        assertEquals("▲ +2.1%", d.show(mapOf("crypto.BTC.price" to "$97,412", "crypto.BTC.change" to "+2.1%")).detail)
        assertThrows(LockDesign.Companion.Invalid::class.java) { LockDesign.parse("{\"name\":\"X\",\"title\":\"a\",\"icon\":\"rocket\"}", "x", "") }
        assertThrows(LockDesign.Companion.Invalid::class.java) { LockDesign.parse("no json here", "x", "") }
    }
}
