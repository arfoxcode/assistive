package arfoxcode.joaohouto.assistivemenutool

import org.junit.Assert.assertEquals
import org.junit.Test

class SystemStatsTest {

    @Test
    fun speed() {
        assertEquals(500L, bytesPerSec(1000L, 2000L, 2000L))
    }

    @Test
    fun counterReset() {
        assertEquals(0L, bytesPerSec(2000L, 1000L, 2000L))
    }

    @Test
    fun unsupported() {
        assertEquals(0L, bytesPerSec(-1L, 1000L, 2000L))
    }

    @Test
    fun zeroTime() {
        assertEquals(0L, bytesPerSec(1000L, 2000L, 0L))
    }

    @Test
    fun zeroTotal() {
        assertEquals(0, percent(10L, 0L))
    }

    @Test
    fun half() {
        assertEquals(50, percent(5L, 10L))
    }
}
