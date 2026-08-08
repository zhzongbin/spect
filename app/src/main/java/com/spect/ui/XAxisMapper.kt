package com.spect.ui

import com.spect.dsp.NoteBinner
import com.spect.dsp.NoteMath
import kotlin.math.exp
import kotlin.math.ln

data class Tick(val x: Float, val label: String)

/** 两图共用的对数频率 X 轴映射。 */
class XAxisMapper(
    val fMin: Float = 20f,
    val fMax: Float = 20000f,
    val width: Float,
) {
    private val logMin = ln(fMin)
    private val logMax = ln(fMax)

    fun freqToX(f: Float): Float = width * (ln(f) - logMin) / (logMax - logMin)

    fun xToFreq(x: Float): Float = exp(logMin + (logMax - logMin) * x / width)

    fun frequencyTicks(): List<Tick> =
        listOf(20, 50, 100, 200, 500, 1000, 2000, 5000, 10000, 20000).map { f ->
            Tick(freqToX(f.toFloat()), if (f >= 1000) "${f / 1000}k" else "$f")
        }

    /** 每八度一条刻度（C1..C8），过滤掉超出范围的。 */
    fun noteTicks(): List<Tick> =
        (NoteBinner.NOTE_MIN..NoteBinner.NOTE_MAX step 12).map { midi ->
            Tick(freqToX(NoteMath.midiToFreq(midi)), NoteMath.midiToName(midi))
        }.filter { it.x in 0f..width }
}
