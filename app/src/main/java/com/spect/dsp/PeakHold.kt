package com.spect.dsp

/**
 * 逐 bin 峰值保持：上升立即跟随，保持 holdMs 后按 decayDbPerSec 衰减，
 * 衰减不会低于当前输入值。
 */
class PeakHold(
    private val holdMs: Long = 500,
    private val decayDbPerSec: Float = 12f,
) {
    private var peaks = FloatArray(0)
    private var holdUntil = LongArray(0)
    private var lastNow = 0L

    fun update(db: FloatArray, nowMs: Long): FloatArray {
        if (peaks.size != db.size) {
            peaks = db.copyOf()
            holdUntil = LongArray(db.size) { nowMs + holdMs }
            lastNow = nowMs
            return peaks.copyOf()
        }
        val dt = (nowMs - lastNow) / 1000f
        lastNow = nowMs
        for (i in db.indices) {
            when {
                db[i] >= peaks[i] -> {
                    peaks[i] = db[i]
                    holdUntil[i] = nowMs + holdMs
                }
                nowMs > holdUntil[i] -> {
                    peaks[i] = maxOf(db[i], peaks[i] - decayDbPerSec * dt)
                }
            }
        }
        return peaks.copyOf()
    }
}
