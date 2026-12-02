package com.sidequest.widgetmaker

import com.sidequest.widgetmaker.feeds.DevicesMath
import com.sidequest.widgetmaker.spec.ColumnNode
import com.sidequest.widgetmaker.spec.Fitter
import com.sidequest.widgetmaker.spec.RowNode
import com.sidequest.widgetmaker.spec.TextNode
import com.sidequest.widgetmaker.spec.Tokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

class FitterTest {
    private val tokens = Tokens(LocalDateTime.of(2026, 11, 14, 9, 0), 64, false)

    @Test
    fun tooTallShrinksTooShortStays() {
        val column = ColumnNode(children = List(6) { TextNode("Line $it", size = 20, maxLines = 1) })
        // Six 20 sp lines need about 142 dp: in 100 dp it shrinks, but no further than the floor.
        val tight = Fitter.fit(column, 200f, 100f, 1f, tokens, shows = { true })
        assertTrue(tight.k < 1f)
        assertTrue(tight.k >= Fitter.MIN_SHRINK)
        assertEquals(1f, Fitter.fit(column, 200f, 400f, 1f, tokens, shows = { true }).k)
    }

    @Test
    fun textTooWideShrinksToFitItsLine() {
        val price = TextNode("$0.9123456", size = 44, maxLines = 1)
        val fitted = Fitter.fit(ColumnNode(children = listOf(price)), 130f, 200f, 1f, tokens, shows = { true }).root as ColumnNode
        val size = (fitted.children[0] as TextNode).size
        assertTrue("shrunk from 44 to $size", size < 44)
        assertTrue(size >= (44 * Fitter.MIN_TEXT).toInt())
        // And the home screen shrinks it further if it must, so it's never cut short.
        assertTrue((fitted.children[0] as TextNode).autoFit)
        // Text that fits keeps its size.
        val short = Fitter.fit(ColumnNode(children = listOf(TextNode("$1", size = 44, maxLines = 1))), 130f, 200f, 1f, tokens, shows = { true }).root as ColumnNode
        assertEquals(44, (short.children[0] as TextNode).size)
    }

    @Test
    fun crowdedRowsCutTheirLongestText() {
        val row = RowNode(children = listOf(TextNode("Galaxy Watch Ultra Classic"), TextNode("100%")))
        val fitted = Fitter.fit(row, 100f, 40f, 1f, tokens, shows = { true }).root as RowNode
        val name = fitted.children[0] as TextNode
        assertTrue("the long name gives way", name.grow)
        assertEquals(1, name.maxLines)
        assertFalse("the percent keeps its size", fitted.children[1].grow)
        // A row with room is left alone.
        assertEquals(row, Fitter.fit(row, 400f, 40f, 1f, tokens, shows = { true }).root)
    }

    @Test
    fun shortcutsOpenTheirAppAndPillsParse() {
        assertEquals(com.sidequest.widgetmaker.spec.TapAction.App("com.anthropic.claude"), com.sidequest.widgetmaker.spec.Taps.resolve("app:com.anthropic.claude", tokens))
        assertEquals(null, com.sidequest.widgetmaker.spec.Taps.resolve("app:bad package!", tokens))
        val claude = com.sidequest.widgetmaker.spec.DesignParser.parse(
            """{"name":"Claude","root":{"type":"column","tap":"app:com.anthropic.claude","children":[{"type":"appicon","packageName":"com.anthropic.claude"}]}}""",
        )
        assertEquals("app:com.anthropic.claude", com.sidequest.widgetmaker.spec.Taps.forWidget(claude))
        val pill = com.sidequest.widgetmaker.spec.DesignParser.parse("""{"name":"P","root":{"type":"progress","height":34,"text":"{battery}%"}}""").root as com.sidequest.widgetmaker.spec.ProgressNode
        assertTrue(pill.pill)
        assertEquals(34, pill.height)
    }

    @Test
    fun everyConnectedDeviceIsListedAndWidgetsCanHideSome() {
        val values = DevicesMath.values(
            listOf(
                DevicesMath.Device("Phone", 92, DevicesMath.Kind.phone),
                DevicesMath.Device("Car kit", -1, DevicesMath.Kind.other),
                DevicesMath.Device("Buds", 40, DevicesMath.Kind.buds),
            ),
        )
        assertEquals("3", values["devices.count"])
        assertEquals("Car kit", values["devices.3.name"]) // No battery reading: listed last.
        assertEquals("--", values["devices.3.pct"])
        assertEquals("", values["devices.3.level"])
        val hidden = DevicesMath.hide(values + ("weather.temp" to "72°"), setOf("Buds"))
        assertEquals("2", hidden["devices.count"])
        assertEquals("Car kit", hidden["devices.2.name"])
        assertEquals(null, hidden["devices.3.name"])
        assertEquals("72°", hidden["weather.temp"])
    }

    @Test
    fun scrollingListsShowOnlyWholeRows() {
        // Five 30 dp rows in a 100 dp list: the ones that fit whole share out the room left below them,
        // and the first that doesn't starts past the bottom edge instead of showing cut off.
        val rows = List(5) { ColumnNode(children = listOf(com.sidequest.widgetmaker.spec.SpacerNode(size = 30))) }
        val list = ColumnNode(children = rows, scroll = true, grow = true)
        val fitted = Fitter.fit(ColumnNode(children = listOf(list)), 200f, 100f, 1f, tokens, shows = { true }).root as ColumnNode
        val spaced = fitted.children[0] as ColumnNode
        var top = 0
        val tops = mutableListOf<Int>()
        for (c in spaced.children) {
            if (c is ColumnNode) { tops += top; top += 30 } else top += (c as com.sidequest.widgetmaker.spec.SpacerNode).size
        }
        val whole = tops.count { it + 30 <= 100 }
        assertTrue("at least one row shows whole", whole >= 1)
        // The first row that doesn't fit starts past the edge, with room to spare: it never peeks in.
        assertTrue("row ${whole + 1} starts at ${tops[whole]}", tops[whole] >= 100 + Fitter.HIDE_MARGIN / 2)
        // And the whole rows reach down close to the edge (the gaps opened up), not bunched at the top.
        assertTrue(tops[whole - 1] + 30 >= 100 - 30)
        // A list that fits entirely is left as it is.
        val short = Fitter.fit(ColumnNode(children = listOf(ColumnNode(children = rows.take(2), scroll = true, grow = true))), 200f, 100f, 1f, tokens, shows = { true }).root as ColumnNode
        assertEquals(2, (short.children[0] as ColumnNode).children.size)
    }

    @Test
    fun listsRunDownToACurvedEdgeAndNothingElseDoes() {
        val Shapes = com.sidequest.widgetmaker.spec.Shapes
        val list = ColumnNode(children = listOf(TextNode("a")), scroll = true, grow = true)
        val plus = TextNode("+")
        val root = com.sidequest.widgetmaker.spec.RowNode(children = listOf(ColumnNode(children = listOf(TextNode("29"), plus)), list))
        val rounded = com.sidequest.widgetmaker.spec.Panel(200, 200, com.sidequest.widgetmaker.spec.WidgetShape.rounded, 28, 16, 16, 16)
        val star = rounded.copy(shape = com.sidequest.widgetmaker.spec.WidgetShape.softBurst)
        assertTrue(Shapes.listFlows(root, rounded))
        // Every shape now holds it: its rows keep inside the outline (see the next test).
        assertTrue(Shapes.listFlows(root, star))
        // A list hidden at this size doesn't count.
        assertEquals(false, Shapes.listFlows(root, rounded, shows = { it !== list }))
        // What sits beside the list keeps its room at the bottom; the list itself doesn't.
        val kept = Shapes.keepBesideList(root, 16) as com.sidequest.widgetmaker.spec.RowNode
        val side = kept.children[0] as ColumnNode
        assertEquals(16, (side.children.last() as com.sidequest.widgetmaker.spec.SpacerNode).size)
        assertEquals(list, kept.children[1])
    }

    @Test
    fun listRowsKeepInsideACurvedShape() {
        // A circle 200 dp across: its inside at height y (from the top) spans 100 ± sqrt(100² - (y - 100)²).
        val circle = com.sidequest.widgetmaker.spec.Outline { y0, y1 ->
            fun half(y: Float) = kotlin.math.sqrt(kotlin.math.max(0f, 100f * 100f - (y - 100f) * (y - 100f)))
            val h = kotlin.math.min(half(y0), half(y1))
            if (h <= 0f) null else (100f - h) to (100f + h)
        }
        val rows = List(8) { ColumnNode(children = listOf(TextNode("row")), height = 30) }
        val list = ColumnNode(children = rows, scroll = true, grow = true)
        // The list starts 40 dp down (under a header), as in a widget.
        val fitted = Fitter.fit(ColumnNode(children = listOf(com.sidequest.widgetmaker.spec.SpacerNode(size = 40), list)), 200f, 200f, 1f, tokens, shows = { true }, outline = circle).root as ColumnNode
        val laid = fitted.children[1] as ColumnNode
        val shown = laid.children.filterIsInstance<ColumnNode>()
        // Each row is indented to keep inside the circle where it sits: deeper in further down.
        var y = 40f
        for ((i, row) in shown.withIndex()) {
            if (laid.height > 0 && y + 30 > 40 + laid.height) break
            val half = kotlin.math.sqrt(kotlin.math.max(0f, 100f * 100f - (kotlin.math.max(kotlin.math.abs(y - 100f), kotlin.math.abs(y + 30 - 100f))).let { it * it }))
            assertTrue("row $i starts inside", row.indentStart >= (100 - half) - 1)
            assertTrue("row $i ends inside", 200 - row.indentEnd <= (100 + half) + 1)
            y += 30
        }
        // The list stops where the circle gets too narrow, so nothing scrolls through the bottom of it.
        assertTrue("list ends at ${laid.height}", laid.height in 1..199)
    }

    @Test
    fun pagesTakeTheRoomOfTheTallestAndRoundRulesFollowTheShape() {
        val pages = com.sidequest.widgetmaker.spec.DesignParser.parse(
            """{"name":"P","root":{"type":"column","cycle":1,"children":[
              {"type":"spacer","size":40},{"type":"spacer","size":70},{"type":"spacer","size":20}]}}""",
        ).root as com.sidequest.widgetmaker.spec.ColumnNode
        // Read for at least two seconds a page.
        assertEquals(2, pages.cycle)
        // 70 dp of pages fit in 80 without shrinking anything (three stacked would need 130).
        assertEquals(1f, Fitter.fit(pages, 100f, 80f, 1f, tokens, shows = { true }).k)
        val roundOnly = com.sidequest.widgetmaker.spec.TextNode("x", show = com.sidequest.widgetmaker.spec.Show(round = true))
        assertTrue(com.sidequest.widgetmaker.spec.visible(roundOnly, 160, 160, family = com.sidequest.widgetmaker.spec.ShapeFamily.round))
        assertTrue(!com.sidequest.widgetmaker.spec.visible(roundOnly, 160, 160, family = com.sidequest.widgetmaker.spec.ShapeFamily.card))
    }
}
