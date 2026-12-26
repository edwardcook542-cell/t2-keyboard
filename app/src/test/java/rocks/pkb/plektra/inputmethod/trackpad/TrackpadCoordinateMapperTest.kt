package rocks.pkb.plektra.inputmethod.trackpad

import org.junit.Assert.assertEquals
import org.junit.Test

class TrackpadCoordinateMapperTest {
    @Test
    fun `maps thirds using actual 1080 coordinate range`() {
        val range = TrackpadAxisRange(min = 0f, max = 1080f)

        assertEquals(0, TrackpadCoordinateMapper.third(359f, range))
        assertEquals(1, TrackpadCoordinateMapper.third(360f, range))
        assertEquals(1, TrackpadCoordinateMapper.third(719f, range))
        assertEquals(2, TrackpadCoordinateMapper.third(720f, range))
        assertEquals(2, TrackpadCoordinateMapper.third(1003f, range))
    }

    @Test
    fun `normalizes ranges with a non-zero minimum`() {
        val range = TrackpadAxisRange(min = 100f, max = 1000f)

        assertEquals(0f, TrackpadCoordinateMapper.normalized(100f, range), 0.0001f)
        assertEquals(0.5f, TrackpadCoordinateMapper.normalized(550f, range), 0.0001f)
        assertEquals(1f, TrackpadCoordinateMapper.normalized(1000f, range), 0.0001f)
        assertEquals(0, TrackpadCoordinateMapper.third(399f, range))
        assertEquals(1, TrackpadCoordinateMapper.third(400f, range))
        assertEquals(2, TrackpadCoordinateMapper.third(700f, range))
    }

    @Test
    fun `clamps coordinates outside of range`() {
        val range = TrackpadAxisRange(min = 10f, max = 1010f)

        assertEquals(0f, TrackpadCoordinateMapper.normalized(-50f, range), 0.0001f)
        assertEquals(1f, TrackpadCoordinateMapper.normalized(2000f, range), 0.0001f)
    }
}
