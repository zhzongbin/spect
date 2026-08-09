package com.spect.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

class SpectrumPipelineTest {

    /** 200Hz (amp 0.5) + 5000Hz (amp 0.25) 双正弦，2 秒 */
    private fun dualSine(sampleRate: Int, seconds: Float): ShortArray {
        val n = (sampleRate * seconds).toInt()
        return ShortArray(n) { i ->
            val v = 0.5 * sin(2 * PI * 200 * i / sampleRate) +
                    0.25 * sin(2 * PI * 5000 * i / sampleRate)
            (v * 32767).roundToInt().toShort()
        }
    }

    private fun peakDbNear(hz: FloatArray, db: FloatArray, target: Float, tolerance: Float): Float {
        var best = -Float.MAX_VALUE
        for (i in hz.indices) {
            if (abs(hz[i] - target) <= tolerance && db[i] > best) best = db[i]
        }
        assertTrue("no bin within ${tolerance}Hz of $target", best > -Float.MAX_VALUE)
        return best
    }

    @Test
    fun `produces frames at ~43fps`() {
        val pipe = SpectrumPipeline()
        val frames = pipe.push(dualSine(44100, 2f))
        assertEquals(86f, frames.size.toFloat(), 2f)
    }

    @Test
    fun `low band resolves 200Hz peak`() {
        val pipe = SpectrumPipeline()
        val frame = pipe.push(dualSine(44100, 2f)).last()
        // 低频带分辨率 1.35Hz，容差 5Hz
        val peakDb = peakDbNear(frame.binHz, frame.freqDb, 200f, 5f)
        assertEquals(-6.02f, peakDb, 3f)
    }

    @Test
    fun `high band resolves 5000Hz peak`() {
        val pipe = SpectrumPipeline()
        val frame = pipe.push(dualSine(44100, 2f)).last()
        val peakDb = peakDbNear(frame.binHz, frame.freqDb, 5000f, 40f)
        assertEquals(-12.04f, peakDb, 3f)
    }

    @Test
    fun `bins are spliced at crossover`() {
        val pipe = SpectrumPipeline()
        val frame = pipe.push(dualSine(44100, 2f)).last()
        // 拼接点：900Hz 的 bin 间距 ~1.35Hz（低频带），1100Hz 的间距 ~10.77Hz（高频带）
        fun gapNear(target: Float): Float {
            var best = 0
            var bestDist = Float.MAX_VALUE
            for (i in frame.binHz.indices) {
                val d = abs(frame.binHz[i] - target)
                if (d < bestDist) { bestDist = d; best = i }
            }
            return frame.binHz[best + 1] - frame.binHz[best]
        }
        assertEquals(1.35f, gapNear(900f), 0.5f)
        assertEquals(10.77f, gapNear(1100f), 3f)
    }
}
