package com.sidequest.widgetmaker

import com.sidequest.widgetmaker.widget.BatteryWatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BatteryWatchTest {
    @Test
    fun designsShowingTheBatteryAreFound() {
        assertTrue(BatteryWatch.showsBattery("""{"text":"{battery}%"}"""))
        assertTrue(BatteryWatch.showsBattery("""{"fill":{"value":"{battery}"}}"""))
        assertTrue(BatteryWatch.showsBattery("""{"text":"{battery.left}"}"""))
        assertTrue(BatteryWatch.showsBattery("""{"text":"{charging}"}"""))
        assertFalse(BatteryWatch.showsBattery("""{"text":"{noop.battery} {devices.1.battery}"}"""))
        assertFalse(BatteryWatch.showsBattery("""{"icon":"battery","text":"{date}"}"""))
    }

    @Test
    fun checksComeSoonerWhileCharging() {
        assertEquals(5L, BatteryWatch.nextCheckMinutes(charging = true))
        assertEquals(15L, BatteryWatch.nextCheckMinutes(charging = false))
    }
}
