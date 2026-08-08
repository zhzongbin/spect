package com.spect.dsp

data class NoteEstimate(
    val midi: Int,
    val name: String,
    val freqHz: Float,
)

data class SpectrumFrame(
    val freqDb: FloatArray,   // 拼接后全频带 dB，与 binHz 对齐
    val binHz: FloatArray,    // 每个 bin 的中心频率（低密高疏）
    val noteDb: FloatArray,   // 每半音一格，索引 = midi - NoteBinner.NOTE_MIN
    val strongestNote: NoteEstimate?,
) {
    override fun equals(other: Any?): Boolean = this === other
    override fun hashCode(): Int = System.identityHashCode(this)
}
