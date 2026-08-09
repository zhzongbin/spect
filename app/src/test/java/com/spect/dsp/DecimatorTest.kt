package com.spect.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class DecimatorTest {

    private fun sine(freq: Float, sampleRate: Int, seconds: Float): ShortArray {
        val n = (sampleRate * seconds).toInt()
        return ShortArray(n) { i ->
            (sin(2 * PI * freq * i / sampleRate) * 32767).toInt().toShort()
        }
    }

    private fun maxAbs(samples: FloatArray, skip: Int): Float {
        var m = 0f
        for (i in skip until samples.size) m = maxOf(m, abs(samples[i]))
        return m
    }

    @Test
    fun `decimates by factor 8`() {
        val dec = Decimator()
        val out = dec.process(sine(1000f, 44100, 1f))
        // 44100/8 = 5512.5，减去 FIR 建立期 128/8 = 16 → ~5496
        assertEquals(5496f, out.size.toFloat(), 2f)
    }

    @Test
    fun `passes 1kHz with near unity gain`() {
        val dec = Decimator()
        val out = dec.process(sine(1000f, 44100, 1f))
        // 跳过滤波器建立期（129 个输出点）
        assertTrue("passband amplitude ${maxAbs(out, 200)}", maxAbs(out, 200) > 0.9f)
    }

    @Test
    fun `suppresses 20kHz above output nyquist`() {
        val dec = Decimator()
        val out = dec.process(sine(20000f, 44100, 1f))
        assertTrue("stopband amplitude ${maxAbs(out, 200)}", maxAbs(out, 200) < 0.02f)
    }
}
