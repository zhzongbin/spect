package com.spect.dsp

import com.spect.ui.Tick
import com.spect.ui.XAxisMapper
import org.junit.Assert.assertEquals
import org.junit.Test

class XAxisMapperTest {

    private val mapper = XAxisMapper(width = 1000f)

    @Test
    fun `endpoints map to edges`() {
        assertEquals(0f, mapper.freqToX(20f), 0.01f)
        assertEquals(1000f, mapper.freqToX(20000f), 0.01f)
    }

    @Test
    fun `geometric midpoint maps to center`() {
        // sqrt(20 * 20000) = 632.46
        assertEquals(500f, mapper.freqToX(632.46f), 1f)
    }

    @Test
    fun `xToFreq round trips`() {
        assertEquals(440f, mapper.xToFreq(mapper.freqToX(440f)), 0.1f)
    }

    @Test
    fun `frequency ticks have expected labels`() {
        val labels = mapper.frequencyTicks().map { it.label }
        assertEquals(listOf("20", "50", "100", "200", "500", "1k", "2k", "5k", "10k", "20k"), labels)
        val tick1k: Tick = mapper.frequencyTicks().first { it.label == "1k" }
        assertEquals(mapper.freqToX(1000f), tick1k.x, 0.01f)
    }

    @Test
    fun `note ticks are octaves C1 through C8`() {
        val labels = mapper.noteTicks().map { it.label }
        assertEquals(listOf("C1", "C2", "C3", "C4", "C5", "C6", "C7", "C8"), labels)
        val c4 = mapper.noteTicks().first { it.label == "C4" }
        assertEquals(mapper.freqToX(261.63f), c4.x, 1f)
    }
}
