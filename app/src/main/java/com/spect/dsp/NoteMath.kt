package com.spect.dsp

import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt

object NoteMath {
    const val REF_FREQ = 440f
    const val REF_MIDI = 69

    private val NOTE_NAMES = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    /** 频率 → 最近半音的 MIDI 编号。freqHz 必须 > 0。 */
    fun freqToMidi(freqHz: Float): Int =
        (12f * log2(freqHz / REF_FREQ) + REF_MIDI).roundToInt()

    fun midiToFreq(midi: Int): Float =
        REF_FREQ * 2f.pow((midi - REF_MIDI) / 12f)

    /** MIDI 60 → "C4"，MIDI 69 → "A4"（八度 = midi/12 - 1） */
    fun midiToName(midi: Int): String =
        NOTE_NAMES[midi % 12] + (midi / 12 - 1).toString()
}
