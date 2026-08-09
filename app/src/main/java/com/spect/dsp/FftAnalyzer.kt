package com.spect.dsp

import org.jtransforms.fft.DoubleFFT_1D
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.log10

/**
 * Hann 窗 + 实数 FFT + 幅度转 dBFS。
 * 归一化：amplitude = 2*|X[k]| / sum(window)，满幅且在 bin 中心的正弦 → 0 dBFS。
 */
class FftAnalyzer(val size: Int, val sampleRate: Int) {
    private val fft = DoubleFFT_1D(size.toLong())
    private val window = FloatArray(size) { n ->
        (0.5 * (1 - cos(2 * PI * n / (size - 1)))).toFloat()
    }
    private val windowSum = window.sum()
    private val buf = DoubleArray(size)

    val binCount = size / 2 + 1

    fun binFreq(k: Int): Float = k * sampleRate.toFloat() / size

    /** samples.size 必须 == size。返回 binCount 个 dBFS 值，下限 -100。 */
    fun magnitudesDb(samples: FloatArray): FloatArray {
        require(samples.size == size) { "expected $size samples, got ${samples.size}" }
        for (i in 0 until size) buf[i] = (samples[i] * window[i]).toDouble()
        fft.realForward(buf)
        // JTransforms 实数 FFT 打包格式：buf[0]=Re[0], buf[1]=Re[N/2],
        // buf[2k]=Re[k], buf[2k+1]=Im[k] (0<k<N/2)
        val out = FloatArray(binCount)
        for (k in 0 until binCount) {
            val mag = when (k) {
                0 -> abs(buf[0])
                size / 2 -> abs(buf[1])
                else -> hypot(buf[2 * k], buf[2 * k + 1])
            }
            val amplitude = 2.0 * mag / windowSum
            val db = 20 * log10(amplitude.coerceAtLeast(1e-10))
            out[k] = db.toFloat().coerceAtLeast(-100f)
        }
        return out
    }
}
