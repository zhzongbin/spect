package com.spect.dsp

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class FftAnalyzerTest {

    private fun sineAtBin(bin: Int, amp: Float, analyzer: FftAnalyzer): FloatArray {
        val f = analyzer.binFreq(bin)
        return FloatArray(analyzer.size) { i ->
            (amp * sin(2 * PI * f * i / analyzer.sampleRate)).toFloat()
        }
    }

    private fun peakBin(db: FloatArray): Int =
        db.indices.maxByOrNull { db[it] }!!

    @Test
    fun `full scale sine peaks at 0 dBFS`() {
        val a = FftAnalyzer(4096, 44100)
        val db = a.magnitudesDb(sineAtBin(100, 1.0f, a))
        assertEquals(100, peakBin(db))
        assertEquals(0f, db[100], 0.5f)
    }

    @Test
    fun `half scale sine peaks at -6 dBFS`() {
        val a = FftAnalyzer(4096, 44100)
        val db = a.magnitudesDb(sineAtBin(200, 0.5f, a))
        assertEquals(200, peakBin(db))
        assertEquals(-6.02f, db[200], 0.5f)
    }

    @Test
    fun `silence floors at -100`() {
        val a = FftAnalyzer(4096, 44100)
        val db = a.magnitudesDb(FloatArray(4096))
        assertEquals(-100f, db[100], 0.001f)
    }
}
