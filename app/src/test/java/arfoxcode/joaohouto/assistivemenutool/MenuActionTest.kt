package arfoxcode.joaohouto.assistivemenutool

import org.junit.Assert.assertEquals
import org.junit.Test

class MenuActionTest {
    @Test fun everyActionIsSelectableExactlyOnce() {
        val listed = actionCategories.flatMap { it.second }
        assertEquals(MenuAction.entries.toSet(), listed.toSet())
        assertEquals(MenuAction.entries.size, listed.size)
    }
}
