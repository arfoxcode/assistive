package arfoxcode.joaohouto.assistivemenutool

import org.junit.Assert.assertEquals
import org.junit.Test

class MonitorThemeTest {

    @Test
    fun classicIsDefaultForUnknownOrMissingTheme() {
        assertEquals(MonitorTheme.CLASSIC, MonitorTheme.fromId(null))
        assertEquals(MonitorTheme.CLASSIC, MonitorTheme.fromId("unknown"))
    }

    @Test
    fun restoresEveryThemeById() {
        assertEquals(MonitorTheme.CLASSIC, MonitorTheme.fromId("classic"))
        assertEquals(MonitorTheme.CYBER, MonitorTheme.fromId("cyber"))
        assertEquals(MonitorTheme.MODERN, MonitorTheme.fromId("modern"))
    }
}
