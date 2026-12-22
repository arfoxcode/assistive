package arfoxcode.joaohouto.assistivemenutool

import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MonitorFormatTest {
    private val us = Locale.US

    @Test fun rateZeroAndNegative() {
        assertEquals("0 B/s", formatRate(0, us))
        assertEquals("0 B/s", formatRate(-5, us))
    }

    @Test fun rateBytes() = assertEquals("1023 B/s", formatRate(1023, us))
    @Test fun rateKilobytes() = assertEquals("1 KB/s", formatRate(1024, us))
    @Test fun rateMegabytes() = assertEquals("1.5 MB/s", formatRate(1_572_864, us))

    @Test fun percentUnknownTotal() {
        assertNull(percentOrNull(10, 0))
        assertEquals(50, percentOrNull(5, 10))
    }

    @Test fun lightColors() {
        assertTrue(isLightColor(0xFFFFFFFF.toInt()))
        assertFalse(isLightColor(0xFF000000.toInt()))
        assertFalse(isLightColor(0xFF20242B.toInt()))
    }

    @Test fun clampInsideScreen() {
        assertEquals(100 to 200, clampPosition(100, 200, 50, 50, 1080, 1920))
    }

    @Test fun clampOutsideScreen() {
        assertEquals(0 to 0, clampPosition(-30, -10, 50, 50, 1080, 1920))
        assertEquals(1030 to 1870, clampPosition(5000, 5000, 50, 50, 1080, 1920))
    }

    @Test fun clampViewLargerThanScreen() {
        assertEquals(0 to 0, clampPosition(40, 40, 2000, 3000, 1080, 1920))
    }

    @Test fun scaleIsClamped() {
        assertEquals(MONITOR_SCALE_MIN, clampScale(0.1f), 0f)
        assertEquals(MONITOR_SCALE_MAX, clampScale(9f), 0f)
        assertEquals(1.2f, clampScale(1.2f), 0f)
        assertEquals(1f, clampScale(Float.NaN), 0f)
    }
}
