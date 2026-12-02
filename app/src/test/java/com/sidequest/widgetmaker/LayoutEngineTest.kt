package com.sidequest.widgetmaker

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import com.sidequest.widgetmaker.spec.DesignParser
import com.sidequest.widgetmaker.spec.Look
import com.sidequest.widgetmaker.spec.Panel
import com.sidequest.widgetmaker.spec.ShapeFamily
import com.sidequest.widgetmaker.spec.Shapes
import com.sidequest.widgetmaker.spec.SizeClass
import com.sidequest.widgetmaker.spec.TextNode
import com.sidequest.widgetmaker.spec.WidgetShape
import com.sidequest.widgetmaker.spec.visible
import com.sidequest.widgetmaker.widget.ShapeOutline
import com.sidequest.widgetmaker.widget.ShapePainter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class LayoutEngineTest {
    @Test
    fun sizesAndFamilies() {
        assertEquals(SizeClass.tiny, SizeClass.of(90, 90))
        assertEquals(SizeClass.row, SizeClass.of(320, 80))
        assertEquals(SizeClass.square, SizeClass.of(170, 194))
        assertEquals(SizeClass.tall, SizeClass.of(170, 400))
        assertEquals(SizeClass.wide, SizeClass.of(320, 160))
        assertEquals(SizeClass.large, SizeClass.of(290, 320))
        assertEquals(ShapeFamily.round, Shapes.family(WidgetShape.flower))
        assertEquals(ShapeFamily.round, Shapes.family(WidgetShape.puffy))
        assertEquals(ShapeFamily.arch, Shapes.family(WidgetShape.arch))
        assertEquals(ShapeFamily.pill, Shapes.family(WidgetShape.pill))
        assertEquals(ShapeFamily.card, Shapes.family(WidgetShape.leaf))
    }

    @Test
    fun aWide4x2KeepsToTheBoxierShapes() {
        val design = DesignParser.parse("""{"name":"T","root":{"type":"text","text":"x"}}""")
        // One UI's 4×2 cell, and a stock launcher's.
        assertEquals(WidgetShape.rounded, Shapes.panel(360, 260, design, Look(), WidgetShape.flower).shape)
        assertEquals(WidgetShape.rounded, Shapes.panel(320, 160, design, Look(), WidgetShape.circle).shape)
        assertEquals(WidgetShape.leaf, Shapes.panel(360, 260, design, Look(), WidgetShape.leaf).shape)
        // A 4×4, a 2×4, a 2×2, a 3×2 and one row take any shape.
        assertEquals(WidgetShape.flower, Shapes.panel(360, 540, design, Look(), WidgetShape.flower).shape)
        assertEquals(WidgetShape.flower, Shapes.panel(170, 540, design, Look(), WidgetShape.flower).shape)
        assertEquals(WidgetShape.circle, Shapes.panel(170, 260, design, Look(), WidgetShape.circle).shape)
        assertEquals(WidgetShape.cookie, Shapes.panel(265, 260, design, Look(), WidgetShape.cookie).shape)
        assertEquals(WidgetShape.sideCircle, Shapes.panel(320, 110, design, Look(), WidgetShape.sideCircle).shape)
    }

    @Test
    fun partsCanBeKeptToAFamilyOrASize() {
        val design = DesignParser.parse(
            """{"name":"S","root":{"type":"column","children":[
              {"type":"text","text":"a","show":{"family":["round","arch"],"size":["large","nonsense"]}}]}}""",
        )
        val part = (design.root as com.sidequest.widgetmaker.spec.ColumnNode).children[0]
        assertEquals(listOf("round", "arch"), part.show?.family)
        // Unknown sizes are dropped when a design is read.
        assertEquals(listOf("large"), part.show?.size)
        assertTrue(visible(part, 300, 320, family = ShapeFamily.round))
        assertTrue(!visible(part, 300, 320, family = ShapeFamily.card))
        assertTrue(!visible(part, 170, 194, family = ShapeFamily.round))
        assertTrue(visible(TextNode("plain"), 90, 90))
    }

    @Test
    fun roundShapesKeepTheirContentInside() {
        for (shape in listOf(WidgetShape.circle, WidgetShape.cookie, WidgetShape.flower, WidgetShape.clover, WidgetShape.sunny, WidgetShape.softBurst, WidgetShape.gem, WidgetShape.puffy)) {
            for (side in listOf(150, 194, 300)) {
                val panel = ShapeOutline.safe(Panel(side, side, shape, side / 2, 0, 0, 0))
                val mask = Bitmap.createBitmap(side, side, Bitmap.Config.ALPHA_8)
                Canvas(mask).drawPath(ShapePainter.path(shape, side.toFloat(), side.toFloat(), side / 2f), Paint(Paint.ANTI_ALIAS_FLAG))
                val l = panel.padH; val r = side - panel.padH - 1; val t = panel.padTop; val b = side - panel.padV - 1
                // Every corner of the content box is inside the shape (the edges between them are too, the box being convex).
                for ((x, y) in listOf(l to t, r to t, l to b, r to b)) {
                    assertTrue("$shape $side: ($x,$y) is outside", (mask.getPixel(x, y) ushr 24) >= 0x80)
                }
                // And it's a usable size, not a sliver.
                assertTrue("$shape $side: box ${r - l}×${b - t}", (r - l) >= side * 0.45 && (b - t) >= side * 0.35)
            }
        }
        // Cards keep their own padding.
        val card = Panel(170, 194, WidgetShape.rounded, 24, 14, 14, 14)
        assertEquals(card, ShapeOutline.safe(card))
    }

    @Test
    fun readyMadeWidgetsGetARoundLayoutThatSlides() {
        fun cycles(n: com.sidequest.widgetmaker.spec.Node, family: ShapeFamily): Boolean = visible(n, 170, 194, family = family) && when (n) {
            is com.sidequest.widgetmaker.spec.ColumnNode -> n.cycle > 0 || n.children.any { cycles(it, family) }
            is com.sidequest.widgetmaker.spec.RowNode -> n.children.any { cycles(it, family) }
            else -> false
        }
        for (title in listOf("Daily briefing", "Briefing list", "Countdown", "Upcoming events", "Clock and weather", "Weather forecast")) {
            val root = com.sidequest.widgetmaker.spec.Starters.all.first { it.title == title }.design.root as com.sidequest.widgetmaker.spec.ColumnNode
            // On a round shape only the round layout shows, and its pages slide; on a card, the card layout as before.
            assertEquals(title, 1, root.children.count { visible(it, 170, 194, family = ShapeFamily.round) })
            assertTrue(title, cycles(root, ShapeFamily.round))
            assertTrue(title, root.children.count { visible(it, 170, 194, family = ShapeFamily.card) } >= 1)
            assertTrue(title, root.children.none { visible(it, 170, 194, family = ShapeFamily.card) && visible(it, 170, 194, family = ShapeFamily.round) })
        }
    }

    @Test
    fun upcomingEventsKeepsItsListAt4x4OnEveryShape() {
        val root = com.sidequest.widgetmaker.spec.Starters.all.first { it.title == "Upcoming events" }.design.root as com.sidequest.widgetmaker.spec.ColumnNode
        fun scrolls(n: com.sidequest.widgetmaker.spec.Node, w: Int, h: Int, f: ShapeFamily): Boolean = visible(n, w, h, family = f) && when (n) {
            is com.sidequest.widgetmaker.spec.ColumnNode -> n.scroll || n.children.any { scrolls(it, w, h, f) }
            is com.sidequest.widgetmaker.spec.RowNode -> n.children.any { scrolls(it, w, h, f) }
            else -> false
        }
        fun slides(n: com.sidequest.widgetmaker.spec.Node, w: Int, h: Int, f: ShapeFamily): Boolean = visible(n, w, h, family = f) && when (n) {
            is com.sidequest.widgetmaker.spec.ColumnNode -> n.cycle > 0 || n.children.any { slides(it, w, h, f) }
            is com.sidequest.widgetmaker.spec.RowNode -> n.children.any { slides(it, w, h, f) }
            else -> false
        }
        // 4×4: the scrolling list, round shape or not.
        assertTrue(scrolls(root, 290, 320, ShapeFamily.round))
        assertTrue(!slides(root, 290, 320, ShapeFamily.round))
        assertTrue(scrolls(root, 290, 320, ShapeFamily.card))
        // Smaller and round: one event at a time, sliding.
        assertTrue(slides(root, 170, 194, ShapeFamily.round))
        assertTrue(!scrolls(root, 170, 194, ShapeFamily.round))
    }

    @Test
    fun theTrafficMapFillsTheShapeAndIsCutToIt() {
        assertEquals("map", com.sidequest.widgetmaker.spec.Starters.all.first { it.title == "Nearby traffic" }.design.backdrop)
        // Only the map is a backdrop for now.
        assertEquals(null, DesignParser.parse("""{"name":"B","backdrop":"photo","root":{"type":"text","text":"x"}}""").backdrop)
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val map = Bitmap.createBitmap(300, 200, Bitmap.Config.ARGB_8888).apply { eraseColor(0xFF46B37A.toInt()) }
        map.compress(Bitmap.CompressFormat.PNG, 100, com.sidequest.widgetmaker.feeds.TrafficMap.file(context).outputStream())
        val out = com.sidequest.widgetmaker.widget.MapBackdrop.build(context, Panel(160, 160, WidgetShape.circle, 80, 0, 0, 0))!!
        // Filled in the middle, see-through in the corners: the circle's outline.
        assertEquals(0xFF, out.getPixel(out.width / 2, out.height / 2) ushr 24)
        assertEquals(0, out.getPixel(2, 2) ushr 24)
    }

    @Test
    fun bigNumbersTakeThePlayfulFaceAndBadgesTakeAShape() {
        val display = com.sidequest.widgetmaker.spec.Display
        assertTrue(display.applies(TextNode("72°", size = 32, maxLines = 1)))
        assertTrue(!display.applies(TextNode("Good morning", size = 18, maxLines = 1)))
        assertTrue(!display.applies(TextNode("72°", size = 32, maxLines = 1, chip = true)))
        assertTrue(!display.applies(TextNode("72°", size = 32, maxLines = 1, font = "system")))
        assertTrue(display.applies(TextNode("Hi", size = 14, font = "display")))
        val parsed = DesignParser.parse("""{"name":"F","root":{"type":"row","background":"#FF000000","shape":"cookie","children":[
          {"type":"text","text":"a","font":"comic sans"}]}}""").root as com.sidequest.widgetmaker.spec.RowNode
        assertEquals(WidgetShape.cookie, parsed.shape)
        assertEquals(null, (parsed.children[0] as TextNode).font)
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val drawn = com.sidequest.widgetmaker.widget.DisplayText.draw(context, "72°", 32f)
        assertTrue(drawn.widthDp > 20f && drawn.heightDp > 30f)
        val badge = com.sidequest.widgetmaker.widget.ShapeBadge.bitmap(WidgetShape.cookie)
        assertEquals(0xFF, badge.getPixel(badge.width / 2, badge.height / 2) ushr 24)
        assertEquals(0, badge.getPixel(1, 1) ushr 24)
    }
}
