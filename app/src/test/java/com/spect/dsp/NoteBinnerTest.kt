package com.spect.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteBinnerTest {

    @Test
    fun `440Hz is A4 midi 69`() {
        assertEquals(69, NoteMath.freqToMidi(440f))
        assertEquals("A4", NoteMath.midiToName(69))
    }

    @Test
    fun `middle C is C4 midi 60`() {
        assertEquals(60, NoteMath.freqToMidi(261.63f))
        assertEquals("C4", NoteMath.midiToName(60))
    }

    @Test
    fun `midiToFreq round trip`() {
        assertEquals(440f, NoteMath.midiToFreq(69), 0.01f)
        assertEquals(261.63f, NoteMath.midiToFreq(60), 0.01f)
    }

    @Test
    fun `bin takes max within semitone`() {
        // 440Hz 和 445Hz 都映射到 A4；不同 dB，应取最大值 -10
        val binner = NoteBinner()
        val freqHz = floatArrayOf(440f, 445f)
        val db = floatArrayOf(-10f, -20f)
        val noteDb = binner.bin(freqHz, db)
        assertEquals(85, noteDb.size)
        assertEquals(-10f, noteDb[69 - NoteBinner.NOTE_MIN], 0.001f)
    }

    @Test
    fun `bin floors empty notes at -100`() {
        val binner = NoteBinner()
        val noteDb = binner.bin(floatArrayOf(440f), floatArrayOf(-10f))
        assertEquals(-100f, noteDb[60 - NoteBinner.NOTE_MIN], 0.001f)
    }

    @Test
    fun `strongest returns peak note with interpolated frequency`() {
        val binner = NoteBinner()
        // 构造 439Hz 峰值：439 映射到 A4
        val freqHz = floatArrayOf(100f, 439f, 500f)
        val db = floatArrayOf(-50f, -15f, -40f)
        val noteDb = binner.bin(freqHz, db)
        val s = binner.strongest(noteDb, freqHz, db)
        assertTrue(s != null)
        assertEquals(69, s!!.midi)
        assertEquals("A4", s.name)
        assertEquals(439f, s.freqHz, 1f)
    }

    @Test
    fun `strongest returns null below threshold`() {
        val binner = NoteBinner()
        val freqHz = floatArrayOf(440f)
        val db = floatArrayOf(-90f)
        val noteDb = binner.bin(freqHz, db)
        assertNull(binner.strongest(noteDb, freqHz, db))
    }
}
