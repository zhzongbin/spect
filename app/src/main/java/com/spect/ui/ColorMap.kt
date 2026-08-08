package com.spect.ui

/** inferno 风格 256 级颜色查找表：-100dB → 黑，0dB → 亮黄白。 */
object ColorMap {
    private val STOPS = intArrayOf(
        0xFF000000.toInt(), 0xFF1B0C41.toInt(), 0xFF4A0C6B.toInt(),
        0xFF781C6D.toInt(), 0xFFA52C60.toInt(), 0xFFCF4446.toInt(),
        0xFFED6925.toInt(), 0xFFFB9B06.toInt(), 0xFFF7D13D.toInt(),
        0xFFFCFFA4.toInt(),
    )

    private val LUT = IntArray(256) { i ->
        val t = i / 255f * (STOPS.size - 1)
        val seg = t.toInt().coerceAtMost(STOPS.size - 2)
        val frac = t - seg
        lerpColor(STOPS[seg], STOPS[seg + 1], frac)
    }

    fun color(db: Float, dbMin: Float = -100f, dbMax: Float = 0f): Int {
        val t = ((db - dbMin) / (dbMax - dbMin)).coerceIn(0f, 1f)
        return LUT[(t * 255).toInt()]
    }

    private fun lerpColor(a: Int, b: Int, t: Float): Int {
        fun chan(shift: Int): Int {
            val ca = (a shr shift) and 0xFF
            val cb = (b shr shift) and 0xFF
            return (ca + ((cb - ca) * t).toInt()) and 0xFF
        }
        return (0xFF shl 24) or (chan(16) shl 16) or (chan(8) shl 8) or chan(0)
    }
}
