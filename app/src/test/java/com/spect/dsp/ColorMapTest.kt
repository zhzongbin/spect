package com.spect.dsp

import com.spect.ui.ColorMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorMapTest {

    private fun luminance(argb: Int): Float {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return 0.299f * r + 0.587f * g + 0.114f * b
    }

    @Test
    fun `dbMin maps to black`() {
        assertEquals(0xFF000000.toInt(), ColorMap.color(-100f))
    }

    @Test
    fun `dbMax maps to brightest`() {
        val brightest = ColorMap.color(0f)
        val mid = ColorMap.color(-50f)
        assertTrue(luminance(brightest) > luminance(mid))
    }

    @Test
    fun `clamps out of range`() {
        assertEquals(ColorMap.color(-100f), ColorMap.color(-200f))
        assertEquals(ColorMap.color(0f), ColorMap.color(10f))
    }

    @Test
    fun `luminance is non-decreasing across the range`() {
        var prev = -1f
        for (i in 0..100) {
            val lum = luminance(ColorMap.color(-100f + i))
            assertTrue("luminance decreased at ${-100 + i}dB", lum >= prev - 0.5f)
            prev = lum
        }
    }
}
