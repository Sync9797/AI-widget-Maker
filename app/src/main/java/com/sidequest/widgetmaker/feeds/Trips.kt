package com.sidequest.widgetmaker.feeds

import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** Which drive the traffic widget shows: from [from] to [to], [to] being [label] ("Home" or "Work"). */
data class Trip(val from: Place, val to: Place, val label: String)

object Trips {
    /** Within this many meters of home counts as being home. */
    const val AT_HOME_METERS = 800.0

    /**
     * The drive to show. Knowing where you are ([here]): at home, the drive to work; anywhere else, the drive home
     * from where you are. Not knowing: mornings ([hour] before noon) home to work, from noon work to home. Null when
     * the addresses it needs aren't set.
     */
    fun plan(here: Place?, home: Place?, work: Place?, hour: Int): Trip? {
        home ?: return null
        if (here != null) {
            return if (meters(here, home) <= AT_HOME_METERS) work?.let { Trip(here, it, "Work") }
            else Trip(here, home, "Home")
        }
        work ?: return null
        return if (hour < 12) Trip(home, work, "Work") else Trip(work, home, "Home")
    }

    /** The distance between two places, in meters (along the earth's surface). */
    fun meters(a: Place, b: Place): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(b.lat - a.lat)
        val dLon = Math.toRadians(b.lon - a.lon)
        val h = sin(dLat / 2).pow(2) + cos(Math.toRadians(a.lat)) * cos(Math.toRadians(b.lat)) * sin(dLon / 2).pow(2)
        return 2 * r * asin(sqrt(h))
    }
}
