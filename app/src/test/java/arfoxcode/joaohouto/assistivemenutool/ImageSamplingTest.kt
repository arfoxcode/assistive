package arfoxcode.joaohouto.assistivemenutool

import org.junit.Assert.assertEquals
import org.junit.Test

class ImageSamplingTest {
    @Test fun smallImageIsNotReduced() = assertEquals(1, sampleSizeFor(150, 150, 168))
    @Test fun largePhotoIsReduced() = assertEquals(16, sampleSizeFor(4000, 3000, 168))
    @Test fun exactMultiple() = assertEquals(4, sampleSizeFor(672, 672, 168))
    @Test fun shortestSideDecides() = assertEquals(1, sampleSizeFor(4000, 200, 168))
    @Test fun invalidInput() {
        assertEquals(1, sampleSizeFor(-1, -1, 168))
        assertEquals(1, sampleSizeFor(100, 100, 0))
    }
}
