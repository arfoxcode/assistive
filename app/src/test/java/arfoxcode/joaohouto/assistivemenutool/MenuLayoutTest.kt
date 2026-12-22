package arfoxcode.joaohouto.assistivemenutool

import org.junit.Assert.assertEquals
import org.junit.Test

class MenuLayoutTest {
    @Test fun emptyIsOneByOne() {
        val layout = computeMenuLayout(emptyList())
        assertEquals(1, layout.rows)
        assertEquals(1, layout.cols)
        assertEquals(0, layout.placements.size)
    }

    @Test fun singleTileMovesToOrigin() {
        val layout = computeMenuLayout(listOf(MenuCell(slotIndex = 4, tileSize = 1)))
        assertEquals(1, layout.rows)
        assertEquals(1, layout.cols)
        assertEquals(MenuPlacement(4, 0, 0, 1), layout.placements.single())
    }

    @Test fun defaultFourActionsKeepTwoRowsThreeCols() {
        val cells = (0..3).map { MenuCell(it, 1) }
        val layout = computeMenuLayout(cells)
        assertEquals(2, layout.rows)
        assertEquals(3, layout.cols)
        assertEquals(MenuPlacement(3, 1, 0, 1), layout.placements[3])
    }

    @Test fun cornersKeepFullGrid() {
        val layout = computeMenuLayout(listOf(MenuCell(0, 2), MenuCell(8, 1)))
        assertEquals(3, layout.rows)
        assertEquals(3, layout.cols)
    }

    @Test fun spanIsClampedAtEdge() {
        val layout = computeMenuLayout(listOf(MenuCell(4, 3)))
        assertEquals(2, layout.placements.single().span)
        assertEquals(2, layout.rows)
        assertEquals(2, layout.cols)
    }

    @Test fun outOfRangeIndexIsClamped() {
        val layout = computeMenuLayout(listOf(MenuCell(99, 1)))
        assertEquals(8, layout.placements.single().slotIndex)
    }

    @Test fun middleColumnOnlyCollapsesToOneColumn() {
        val layout = computeMenuLayout(listOf(MenuCell(1, 1), MenuCell(4, 1), MenuCell(7, 1)))
        assertEquals(3, layout.rows)
        assertEquals(1, layout.cols)
    }
}
