package arfoxcode.joaohouto.assistivemenutool

import org.junit.Assert.assertEquals
import org.junit.Test

class DisplayControlTest {
    @Test
    fun percentToRaw_isClamped() {
        assertEquals(5, SystemDisplayControl.percentToRaw(0))
        assertEquals(255, SystemDisplayControl.percentToRaw(100))
        assertEquals(255, SystemDisplayControl.percentToRaw(150))
    }

    @Test
    fun rawToPercent_isClamped() {
        assertEquals(100, SystemDisplayControl.rawToPercent(255))
        assertEquals(100, SystemDisplayControl.rawToPercent(1023))
        assertEquals(50, SystemDisplayControl.rawToPercent(128))
    }
}
