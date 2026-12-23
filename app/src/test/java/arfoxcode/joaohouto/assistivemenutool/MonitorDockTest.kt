package arfoxcode.joaohouto.assistivemenutool

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MonitorDockTest {
    @Test fun dockPosition() {
        assertEquals(0, dockedX(false, 1080, 80))
        assertEquals(1000, dockedX(true, 1080, 80))
    }

    @Test fun sideFollowsWindowCenter() {
        assertFalse(isRightSide(100, 200, 1080))
        assertTrue(isRightSide(600, 200, 1080))
    }

    @Test fun dockOnlyWhenDraggedFarBelowMinimum() {
        assertFalse(shouldDock(1f, -60f, -30f, 200, 100))
        assertTrue(shouldDock(1f, -100f, -50f, 200, 100))
        assertFalse(shouldDock(1f, -100f, -50f, 0, 0))
    }

    @Test fun centerFavoriteMovesToEmptySlot() {
        val slots = List(9) { AppShortcut.empty(it) }.toMutableList()
        slots[4] = AppShortcut(packageName = "a.b", slotIndex = 4)
        val result = freeCenterSlot(slots)
        assertTrue(result[4].isEmpty)
        assertEquals("a.b", result[0].packageName)
        assertEquals(0, result[0].slotIndex)
    }
}
