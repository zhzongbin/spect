package com.spect.dsp

/**
 * 双分辨率频谱流水线。
 * 高频带：全速率 4096 点 FFT，hop 1024（~43fps），负责 >= crossoverHz。
 * 低频带：8 倍抽取后 4096 点 FFT，hop 128（同 ~43fps），负责 < crossoverHz。
 * 帧在高频带边界发出，配对最新的低频带结果。
 */
class SpectrumPipeline(
    val sampleRate: Int = 44100,
    private val crossoverHz: Float = 1000f,
) {
    private val highFftSize = 4096
    private val highHop = 1024
    private val lowFftSize = 4096
    private val lowHop = 128
    private val decimation = 8

    val lowRate = sampleRate / decimation   // 5512 Hz

    private val highAnalyzer = FftAnalyzer(highFftSize, sampleRate)
    private val lowAnalyzer = FftAnalyzer(lowFftSize, lowRate)
    private val decimator = Decimator(decimation)
    private val binner = NoteBinner()

    private val highRing = FloatArray(highFftSize)
    private var highPos = 0
    private var highNew = 0

    private val lowRing = FloatArray(lowFftSize)
    private var lowPos = 0
    private var lowNew = 0

    private var latestLowDb: FloatArray? = null

    /** 流式输入 PCM 块，返回本块产生的帧（可能为 0 或多帧）。 */
    fun push(pcm: ShortArray): List<SpectrumFrame> {
        val frames = ArrayList<SpectrumFrame>()

        for (s in decimator.process(pcm)) {
            lowRing[lowPos] = s
            lowPos = (lowPos + 1) % lowFftSize
            if (++lowNew >= lowHop) {
                lowNew = 0
                latestLowDb = lowAnalyzer.magnitudesDb(linearize(lowRing, lowPos))
            }
        }

        for (s in pcm) {
            highRing[highPos] = s / 32768f
            highPos = (highPos + 1) % highFftSize
            if (++highNew >= highHop) {
                highNew = 0
                val highDb = highAnalyzer.magnitudesDb(linearize(highRing, highPos))
                frames.add(buildFrame(highDb, latestLowDb))
            }
        }
        return frames
    }

    /** 环形缓冲线性化为 最旧→最新 的 FloatArray。 */
    private fun linearize(ring: FloatArray, nextWrite: Int): FloatArray {
        val out = FloatArray(ring.size)
        for (i in ring.indices) out[i] = ring[(nextWrite + i) % ring.size]
        return out
    }

    private fun buildFrame(highDb: FloatArray, lowDb: FloatArray?): SpectrumFrame {
        val highRes = sampleRate.toFloat() / highFftSize
        val lowRes = lowRate.toFloat() / lowFftSize

        var lowCount = 0
        if (lowDb != null) {
            for (k in 1 until lowDb.size) if (k * lowRes < crossoverHz) lowCount++
        }
        var highCount = 0
        for (k in 1 until highDb.size) if (k * highRes >= crossoverHz) highCount++

        val binHz = FloatArray(lowCount + highCount)
        val db = FloatArray(lowCount + highCount)
        var o = 0
        if (lowDb != null) {
            for (k in 1 until lowDb.size) {
                val f = k * lowRes
                if (f < crossoverHz) { binHz[o] = f; db[o] = lowDb[k]; o++ }
            }
        }
        for (k in 1 until highDb.size) {
            val f = k * highRes
            if (f >= crossoverHz) { binHz[o] = f; db[o] = highDb[k]; o++ }
        }

        val noteDb = binner.bin(binHz, db)
        return SpectrumFrame(db, binHz, noteDb, binner.strongest(noteDb, binHz, db))
    }
}
