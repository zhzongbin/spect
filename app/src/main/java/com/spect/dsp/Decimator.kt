package com.spect.dsp

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * 抗混叠低通（窗函数法 sinc FIR）+ 整数倍抽取。
 * 流式：process 可反复调用，内部保留跨块状态。
 */
class Decimator(
    val factor: Int = 8,
    val taps: FloatArray = lowPassFir(129, 2400f, 44100),
) {
    private val ring = FloatArray(taps.size)
    private var pos = 0          // 下一个写入位置
    private var count = 0L       // 已处理的输入采样总数

    /** 输入 PCM16 块，输出抽取后的浮点采样（±1）。 */
    fun process(input: ShortArray): FloatArray {
        val out = ArrayList<Float>(input.size / factor + 1)
        for (s in input) {
            ring[pos] = s / 32768f
            pos = (pos + 1) % taps.size
            if (count % factor == (factor - 1).toLong() && count >= taps.size - 1L) {
                out.add(convolve())
            }
            count++
        }
        return out.toFloatArray()
    }

    /** ring 中最新采样位于 (pos-1)。taps[k] 对应新采第 k 个历史采样。 */
    private fun convolve(): Float {
        var acc = 0f
        var idx = pos
        for (k in taps.indices) {
            idx = (idx - 1 + taps.size) % taps.size
            acc += taps[k] * ring[idx]
        }
        return acc
    }

    companion object {
        /** 窗函数法低通 FIR：sinc 加 Hamming 窗。 */
        fun lowPassFir(numTaps: Int, cutoffHz: Float, sampleRate: Int): FloatArray {
            val m = (numTaps - 1) / 2
            return FloatArray(numTaps) { n ->
                val x = n - m
                val sinc = if (x == 0) {
                    2f * cutoffHz / sampleRate
                } else {
                    (sin(2 * PI * cutoffHz * x / sampleRate) / (PI * x)).toFloat()
                }
                val hamming = (0.54 - 0.46 * cos(2 * PI * n / (numTaps - 1))).toFloat()
                sinc * hamming
            }
        }
    }
}
