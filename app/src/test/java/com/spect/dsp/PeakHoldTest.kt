package com.spect.dsp

import org.junit.Assert.assertEquals
import org.junit.Test

class PeakHoldTest {

    @Test
    fun `peak follows rising value immediately`() {
        val ph = PeakHold()
        ph.update(floatArrayOf(-20f), 0)
        val peak = ph.update(floatArrayOf(-10f), 100)
        assertEquals(-10f, peak[0], 0.001f)
    }

    @Test
    fun `peak holds during hold period`() {
        val ph = PeakHold()
        ph.update(floatArrayOf(-10f), 0)
        val peak = ph.update(floatArrayOf(-50f), 400)
        assertEquals(-10f, peak[0], 0.001f)
    }

    @Test
    fun `peak decays after hold period`() {
        val ph = PeakHold()
        ph.update(floatArrayOf(-10f), 0)     // holdUntil = 500
        ph.update(floatArrayOf(-50f), 100)
        // t=600：超过保持期，dt = (600-100)/1000 = 0.5s → 衰减 6dB → max(-50, -16)
        val peak = ph.update(floatArrayOf(-50f), 600)
        assertEquals(-16f, peak[0], 0.001f)
    }

    @Test
    fun `decayed peak never drops below current value`() {
        val ph = PeakHold()
        ph.update(floatArrayOf(-10f), 0)
        // 长时间后衰减到 -10 - 12*9.9 = -128.8，但被当前值 -30 托底
        val peak = ph.update(floatArrayOf(-30f), 10000)
        assertEquals(-30f, peak[0], 0.001f)
    }

    @Test
    fun `resets when input size changes`() {
        val ph = PeakHold()
        ph.update(floatArrayOf(-10f), 0)
        val peak = ph.update(floatArrayOf(-40f, -50f), 100)
        assertEquals(2, peak.size)
        assertEquals(-40f, peak[0], 0.001f)
    }
}
