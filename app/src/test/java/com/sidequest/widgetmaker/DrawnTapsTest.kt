package com.sidequest.widgetmaker

import com.sidequest.widgetmaker.widget.DrawnArt
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DrawnTapsTest {
    private fun spec(w: Int, h: Int) = DrawnArt.Spec(
        w, h, 1f, 1f, 0xFF000000.toInt(), 0xB3000000.toInt(), 0x33000000,
        mapOf("calendar.1" to "Dentist", "calendar.1.when" to "Today 3 PM", "calendar.2" to "Standup", "calendar.2.when" to "Fri", "calendar.d0.num" to "1"),
    )

    @Test
    fun drawnEventsAreTheirOwnTapAreasAndThePlusAddsOne() {
        val s = spec(200, 340)
        DrawnArt.draw("upcoming", s)
        val taps = s.taps.map { it.tap }
        assertTrue(taps.toString(), "calendar-new" in taps && "{calendar.1.link}" in taps && "{calendar.2.link}" in taps)
    }

    @Test
    fun tapAreasStayInsideTheWidget() {
        listOf("upcoming", "monthAgenda", "date", "briefing", "briefingList", "smartStack", "nowPlaying", "musicMini", "notifications", "commute", "news", "events").forEach { name ->
            listOf(170 to 80, 170 to 170, 170 to 340, 350 to 170, 350 to 350).forEach { (w, h) ->
                val s = spec(w, h)
                DrawnArt.draw(name, s)
                s.taps.forEach { t ->
                    assertTrue("$name ${w}x$h ${t.area}", t.area.left >= -8 && t.area.top >= -8 && t.area.right <= w + 8 && t.area.bottom <= h + 8)
                }
            }
        }
    }

    @Test
    fun smartStackLeavesMusicToItsOwnLayout() {
        val playing = DrawnArt.Spec(200, 200, 1f, 1f, 0xFF000000.toInt(), 0xB3000000.toInt(), 0x33000000, mapOf("music.playing" to "yes", "music.title" to "Song"))
        org.junit.Assert.assertNull(DrawnArt.draw("smartStack", playing))
        val soon = DrawnArt.Spec(200, 200, 1f, 1f, 0xFF000000.toInt(), 0xB3000000.toInt(), 0x33000000, mapOf("music.playing" to "yes", "calendar.soon" to "yes", "calendar.1" to "Dentist"))
        org.junit.Assert.assertNotNull(DrawnArt.draw("smartStack", soon))
    }

    @Test
    fun musicControlsAreTheirOwnTapAreasAtEverySize() {
        listOf("nowPlaying", "musicMini").forEach { name ->
            listOf(170 to 80, 260 to 80, 170 to 170, 170 to 340, 350 to 170, 350 to 350).forEach { (w, h) ->
                val s = DrawnArt.Spec(w, h, 1f, 1f, 0xFF000000.toInt(), 0xB3000000.toInt(), 0x33000000, mapOf("music.title" to "Song", "music.playing" to "yes"))
                DrawnArt.draw(name, s)
                val taps = s.taps.map { it.tap }
                assertTrue("$name ${w}x$h $taps", taps.containsAll(listOf("music:prev", "music:toggle", "music:next")))
                val areas = s.taps.map { it.area }
                areas.forEachIndexed { i, a -> areas.drop(i + 1).forEach { b -> assertTrue("$name ${w}x$h overlap", !android.graphics.RectF.intersects(a, b)) } }
            }
        }
    }
}
