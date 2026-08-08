package com.spect.dsp

import kotlin.math.abs

class NoteBinner(
    private val floorDb: Float = -100f,
    private val thresholdDb: Float = -80f,
) {
    companion object {
        const val NOTE_MIN = 24   // C1
        const val NOTE_MAX = 108  // C8
        const val SIZE = NOTE_MAX - NOTE_MIN + 1  // 85
    }

    /** 每个频率 bin 映射到最近半音；同半音内取最大值。返回长度 SIZE 的数组。 */
    fun bin(freqHz: FloatArray, db: FloatArray): FloatArray {
        require(freqHz.size == db.size)
        val out = FloatArray(SIZE) { floorDb }
        for (i in freqHz.indices) {
            val f = freqHz[i]
            if (f <= 0f) continue
            val midi = NoteMath.freqToMidi(f)
            if (midi in NOTE_MIN..NOTE_MAX) {
                val idx = midi - NOTE_MIN
                if (db[i] > out[idx]) out[idx] = db[i]
            }
        }
        return out
    }

    /** 能量最高的半音 → 音名 + 该半音内峰值 bin 抛物线插值后的频率。低于门限返回 null。 */
    fun strongest(noteDb: FloatArray, freqHz: FloatArray, db: FloatArray): NoteEstimate? {
        val idx = noteDb.indices.maxByOrNull { noteDb[it] } ?: return null
        if (noteDb[idx] < thresholdDb) return null
        val midi = idx + NOTE_MIN

        // 找该半音内能量最高的 bin
        var peak = -1
        var peakVal = -Float.MAX_VALUE
        for (i in freqHz.indices) {
            if (freqHz[i] > 0f && NoteMath.freqToMidi(freqHz[i]) == midi && db[i] > peakVal) {
                peakVal = db[i]
                peak = i
            }
        }
        val f = if (peak >= 0) interpolate(freqHz, db, peak) else NoteMath.midiToFreq(midi)
        return NoteEstimate(midi, NoteMath.midiToName(midi), f)
    }

    /** 三点抛物线插值（在 dB 域），delta 限制在 ±1 个 bin 内。 */
    private fun interpolate(freqHz: FloatArray, db: FloatArray, k: Int): Float {
        if (k <= 0 || k >= db.size - 1) return freqHz[k]
        val l = db[k - 1]; val c = db[k]; val r = db[k + 1]
        val denom = l - 2f * c + r
        if (abs(denom) < 1e-6f) return freqHz[k]
        val delta = (0.5f * (l - r) / denom).coerceIn(-1f, 1f)
        return if (delta >= 0f)
            freqHz[k] + delta * (freqHz[k + 1] - freqHz[k])
        else
            freqHz[k] + delta * (freqHz[k] - freqHz[k - 1])
    }
}
