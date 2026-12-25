package com.sidequest.widgetmaker

import com.sidequest.widgetmaker.widget.DrawnArt
import org.junit.Assert.assertEquals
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
        listOf("upcoming", "monthAgenda", "date", "briefing", "briefingList", "smartStack", "nowPlaying", "musicMini", "notifications", "commute", "news", "events", "battery", "devices", "deviceRings", "phoneHealth").forEach { name ->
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
    fun playPauseFramesKeepTheControlsInPlace() {
        val art = android.graphics.Bitmap.createBitmap(300, 300, android.graphics.Bitmap.Config.ARGB_8888)
        listOf(170 to 80, 170 to 170, 300 to 230, 350 to 170, 170 to 340).forEach { (w, h) ->
            fun taps(slide: String?) = DrawnArt.Spec(w, h, 1f, 1f, 0xFF000000.toInt(), 0xB3000000.toInt(), 0x33000000,
                mapOf("music.title" to "Song") + (slide?.let { mapOf("music.slide" to it) } ?: emptyMap()), art = { art })
                .also { DrawnArt.draw("nowPlaying", it) }.taps.map { it.tap to it.area }
            // Mid-change frames are drawn, and every button stays where the last frame puts it.
            assertEquals("${w}x$h", taps(null), taps("0.3"))
            assertEquals("${w}x$h", taps(null), taps("0.6"))
        }
    }

    @Test
    fun aSquareWithArtIsTheSleeveWithItsOwnControls() {
        val art = android.graphics.Bitmap.createBitmap(300, 300, android.graphics.Bitmap.Config.ARGB_8888)
        listOf(150 to 150, 170 to 170, 250 to 250, 290 to 270).forEach { (w, h) ->
            val playing = DrawnArt.Spec(w, h, 1f, 1f, 0xFF000000.toInt(), 0xB3000000.toInt(), 0x33000000, mapOf("music.title" to "Song", "music.playing" to "yes"), art = { art })
            DrawnArt.draw("nowPlaying", playing)
            val taps = playing.taps.map { it.tap }
            assertTrue("${w}x$h $taps", taps.containsAll(listOf("music:prev", "music:toggle", "music:next")))
            val last = DrawnArt.Spec(w, h, 1f, 1f, 0xFF000000.toInt(), 0xB3000000.toInt(), 0x33000000,
                mapOf("music.title" to "Song", "music.last" to "yes", "music.last.package" to "com.example.music"), art = { art })
            DrawnArt.draw("nowPlaying", last)
            assertTrue("${w}x$h ${last.taps}", last.taps.map { it.tap }.containsAll(listOf("music:resume", "app:com.example.music")))
            listOf(playing, last).forEach { s ->
                val areas = s.taps.map { it.area }
                areas.forEach { a -> assertTrue("${w}x$h $a", a.left >= 0 && a.top >= 0 && a.right <= w && a.bottom <= h) }
                areas.forEachIndexed { i, a -> areas.drop(i + 1).forEach { b -> assertTrue("${w}x$h overlap", !android.graphics.RectF.intersects(a, b)) } }
            }
        }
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
