package com.sidequest.widgetmaker

import com.sidequest.widgetmaker.feeds.FeedSettings
import com.sidequest.widgetmaker.feeds.Place
import com.sidequest.widgetmaker.feeds.Trips
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TripsTest {
    private val home = Place("Home", 37.4138, -79.1422)
    private val work = Place("Work", 37.3527, -79.1781)

    @Test
    fun atHomeItsTheDriveToWork() {
        // A few hundred meters from the front door still counts as home.
        val inTheYard = Place("Here", 37.4160, -79.1430)
        val trip = Trips.plan(inTheYard, home, work, hour = 18)!!
        assertEquals("Work", trip.label)
        assertEquals(work, trip.to)
        assertEquals(inTheYard, trip.from)
    }

    @Test
    fun anywhereElseItsTheDriveHomeFromThere() {
        val atWork = Place("Here", 37.3530, -79.1779)
        assertEquals(Trip("Home"), Trips.plan(atWork, home, work, hour = 8)!!.let { Trip(it.label) })
        val atTheStore = Place("Here", 37.38, -79.25)
        val trip = Trips.plan(atTheStore, home, work, hour = 9)!!
        assertEquals("Home", trip.label)
        assertEquals(atTheStore, trip.from)
        assertEquals(home, trip.to)
        // Following you, the drive home needs no work address.
        assertEquals("Home", Trips.plan(atTheStore, home, null, hour = 9)!!.label)
        assertNull(Trips.plan(Place("Here", 37.4139, -79.1421), home, null, hour = 9))
    }

    @Test
    fun withoutALocationItGoesByTheTimeOfDay() {
        assertEquals("Work", Trips.plan(null, home, work, hour = 7)!!.label)
        assertEquals("Home", Trips.plan(null, home, work, hour = 17)!!.label)
        assertNull(Trips.plan(null, home, null, hour = 7))
        assertNull(Trips.plan(null, null, work, hour = 7))
    }

    @Test
    fun followingNeedsOnlyHome() {
        val s = FeedSettings(tomtomKey = "k", home = home)
        assertTrue(!s.trafficReady)
        assertTrue(s.copy(followLocation = true).trafficReady)
        assertTrue(Trips.meters(home, work) in 7000.0..7600.0)
    }

    private data class Trip(val label: String)
}
