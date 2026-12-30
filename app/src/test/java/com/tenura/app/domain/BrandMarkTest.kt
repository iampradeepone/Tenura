package com.tenura.app.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.hypot

/** The twin-blocks mark: geometry, the generated icon files and the short launcher name. */
class BrandMarkTest {

    private fun res(path: String): String =
        listOf(File("src/main/res/$path"), File("app/src/main/res/$path")).first { it.exists() }.readText()

    private fun points(cmds: List<BrandMark.Cmd>) = cmds.flatMap {
        when (it) {
            is BrandMark.Cmd.Move -> listOf(it.x to it.y)
            is BrandMark.Cmd.Line -> listOf(it.x to it.y)
            is BrandMark.Cmd.Quad -> listOf(it.cx to it.cy, it.x to it.y)
            BrandMark.Cmd.Close -> emptyList()
        }
    }

    private fun inside(inner: BrandMark.Box, outer: BrandMark.Box) =
        inner.l >= outer.l && inner.r <= outer.r && inner.t >= outer.t && inner.b <= outer.b

    @Test fun windowsAndDoorSitInsideTheirTowers() {
        BrandMark.shortWindows.forEach { assertTrue(inside(it, BrandMark.shortTower)) }
        BrandMark.tallWindows.forEach { assertTrue(inside(it, BrandMark.tallTower)) }
        val d = BrandMark.door
        assertTrue(d.l > BrandMark.tallTower.l && d.r < BrandMark.tallTower.r && d.top > BrandMark.tallWindows.last().b)
        assertTrue(BrandMark.litWindow in BrandMark.tallWindows)
    }

    @Test fun tallTowerIsTallerAndBridgeJoinsBothTowers() {
        assertTrue(BrandMark.tallTower.height > BrandMark.shortTower.height)
        assertEquals(BrandMark.shortTower.r, BrandMark.bridge.l, 0f)
        assertEquals(BrandMark.tallTower.l, BrandMark.bridge.r, 0f)
        assertEquals(BrandMark.shortTower.b, BrandMark.plinth.t, 0f)
    }

    @Test fun everyPointLiesWithinTheStatedBounds() {
        val b = BrandMark.bounds
        points(BrandMark.silhouette).forEach { (x, y) -> assertTrue("$x,$y", x in b.l..b.r && y in b.t..b.b) }
    }

    @Test fun towersFitInsideTheSealRing() {
        val s = BrandMark.SEAL_MARK_SCALE
        val midY = (BrandMark.bounds.t + BrandMark.bounds.b) / 2
        val limit = BrandMark.RING_INNER - BrandMark.RING_INNER_STROKE
        points(BrandMark.silhouette).forEach { (x, y) ->
            assertTrue(hypot((x - 60f) * s, (y - midY) * s) < limit)
        }
    }

    @Test fun roundedBoxesAreClosedAndTopOnlyBoxesHaveSquareFeet() {
        val tower = BrandMark.box(BrandMark.tallTower)
        assertTrue(tower.first() is BrandMark.Cmd.Move && tower.last() == BrandMark.Cmd.Close)
        assertEquals(2, tower.count { it is BrandMark.Cmd.Quad })
        assertEquals(4, BrandMark.box(BrandMark.litWindow).count { it is BrandMark.Cmd.Quad })
        assertEquals(5, BrandMark.box(BrandMark.bridge).size)
    }

    @Test fun pathDataFormatsCompactly() {
        val d = BrandMark.pathData(BrandMark.box(BrandMark.bridge))
        assertEquals("M54,60 L66,60 L66,67 L54,67 Z", d)
        assertEquals("M27,30 L33,30 L33,33.5 L27,33.5 Z", BrandMark.pathData(BrandMark.box(BrandMark.bridge), 0.5f))
    }

    @Test fun launcherIconIsGeneratedFromTheSameGeometry() {
        val xml = res("drawable/ic_launcher_foreground.xml")
        val s = 0.58f; val d = 60f - 60f * s; val dy = 60f - 60.5f * s
        listOf(BrandMark.shortBody, BrandMark.tallBody, BrandMark.box(BrandMark.bridge), BrandMark.box(BrandMark.plinth), BrandMark.box(BrandMark.litWindow))
            .forEach { assertTrue(xml.contains(BrandMark.pathData(it, s, d, dy))) }
        assertFalse("no stroked trishul left", xml.contains("strokeColor"))
        assertTrue(res("drawable/ic_launcher_monochrome.xml").contains(BrandMark.pathData(BrandMark.silhouette, s, d, dy)))
        assertTrue(res("drawable/ic_notification.xml").contains("evenOdd"))
        assertTrue(res("mipmap-anydpi-v26/ic_launcher.xml").contains("@drawable/ic_launcher_monochrome"))
    }

    @Test fun launcherMarkStaysInsideTheAdaptiveIconSafeZone() {
        // Safe zone: a 66dp circle in a 108dp icon, i.e. radius 36.67 in the 120-unit viewport.
        val s = 0.58f; val d = 60f - 60f * s; val dy = 60f - 60.5f * s
        points(BrandMark.silhouette).forEach { (x, y) -> assertTrue(hypot(x * s + d - 60f, y * s + dy - 60f) <= 120f * 33f / 108f) }
    }

    @Test fun launcherNameIsShortAndFullNameIsKept() {
        val strings = res("values/strings.xml")
        val short = Regex("<string name=\"app_name\">([^<]+)</string>").find(strings)!!.groupValues[1]
        assertEquals("Tenura", short)
        assertTrue("fits under the icon without an ellipsis", short.length <= 12)
        assertTrue(strings.contains("<string name=\"app_full_name\">Tenura – Rent, beautifully kept</string>"))
    }
}
