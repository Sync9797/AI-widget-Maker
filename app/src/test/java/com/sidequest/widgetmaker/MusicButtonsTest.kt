package com.sidequest.widgetmaker

import com.sidequest.widgetmaker.spec.DesignParser
import com.sidequest.widgetmaker.spec.Starters
import org.junit.Assert.assertTrue
import org.junit.Test

class MusicButtonsTest {
    @Test
    fun musicStartersOfferRestartPlayAndSkip() {
        listOf("Now playing", "Music mini", "Smart stack").forEach { title ->
            val json = DesignParser.encode(Starters.all.first { it.title == title }.design)
            listOf("music:prev", "music:toggle", "music:next").forEach { tap ->
                assertTrue("$title has $tap", json.contains("\"$tap\""))
            }
        }
    }
}
