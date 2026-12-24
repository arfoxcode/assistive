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

    @Test fun usageInGigabytes() {
        assertEquals("3.0 / 6.0 GB", formatUsage(3 * BYTES_PER_GB_RAM, 6 * BYTES_PER_GB_RAM, BYTES_PER_GB_RAM, us))
        assertEquals("64 / 128 GB", formatUsage(64_000_000_000, 128_000_000_000, BYTES_PER_GB_STORAGE, us))
        assertEquals("--", formatUsage(1, 0, BYTES_PER_GB_RAM, us))
    }

    @Test fun cornersAreControls() {
        assertEquals(TouchZone.CLOSE, touchZone(190f, 5f, 200, 100, 32, true))
        assertEquals(TouchZone.RESIZE, touchZone(190f, 95f, 200, 100, 32, true))
        assertEquals(TouchZone.BODY, touchZone(50f, 5f, 200, 100, 32, true))
        assertEquals(TouchZone.BODY, touchZone(190f, 50f, 200, 100, 32, true))
        assertEquals(TouchZone.BODY, touchZone(190f, 5f, 200, 100, 32, false))
    }

    @Test fun dragResizes() {
        assertEquals(1f, scaleFromDrag(1f, 0f, 0f, 200, 100), 0.001f)
        assertEquals(1.2f, scaleFromDrag(1f, 40f, 20f, 200, 100), 0.001f)
        assertEquals(MONITOR_SCALE_MIN, scaleFromDrag(1f, -500f, -500f, 200, 100), 0f)
        assertEquals(1f, scaleFromDrag(1f, 40f, 40f, 0, 0), 0f)
    }

    @Test fun batteryTemperature() {
        assertEquals(36.5f, batteryCelsius(365)!!, 0.001f)
        assertNull(batteryCelsius(0))
        assertNull(batteryCelsius(5000))
        assertEquals("36.5 \u00B0C", formatTemperature(36.5f, us))
        assertEquals("--", formatTemperature(null, us))
    }

    @Test fun temperatureLevels() {
        assertEquals(TempLevel.NORMAL, temperatureLevel(37.9f))
        assertEquals(TempLevel.WARM, temperatureLevel(38f))
        assertEquals(TempLevel.HOT, temperatureLevel(42f))
    }

    @Test fun temperatureRange() {
        assertEquals(36f to 36f, updateRange(null, null, 36f))
        assertEquals(35f to 39f, updateRange(36f, 39f, 35f))
        assertEquals(36f to 39f, updateRange(36f, 39f, null))
    }
}
