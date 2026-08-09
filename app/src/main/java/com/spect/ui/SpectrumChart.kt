package com.spect.ui

import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import com.spect.dsp.NoteBinner
import com.spect.dsp.NoteMath
import com.spect.dsp.PeakHold
import com.spect.dsp.SpectrumFrame
import kotlin.math.pow

private const val DB_MIN = -100f
private const val DB_MAX = 0f

/** 上图：当前帧 dB 曲线 + 峰值保持线。音高模式画阶梯线（每半音一格）。 */
@Composable
fun SpectrumChart(
    frame: SpectrumFrame?,
    noteMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val peakHold = remember { PeakHold() }
    val lineColor = MaterialTheme.colorScheme.primary
    val peakColor = MaterialTheme.colorScheme.tertiary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val bg = MaterialTheme.colorScheme.surface
    val textPaint = remember {
        Paint().apply {
            color = android.graphics.Color.LTGRAY
            textSize = 24f
            isAntiAlias = true
        }
    }

    Canvas(modifier.background(bg)) {
        val mapper = XAxisMapper(width = size.width)
        val ticks = if (noteMode) mapper.noteTicks() else mapper.frequencyTicks()
        for (t in ticks) {
            drawLine(gridColor, Offset(t.x, 0f), Offset(t.x, size.height), strokeWidth = 1f)
        }
        // 横向 20dB 网格 + 左侧 dB 标签
        val native = drawContext.canvas.nativeCanvas
        for (db in -100..0 step 20) {
            val y = yOf(db.toFloat())
            if (db != 0 && db != -100) {
                drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
            }
            native.drawText("$db", 8f, y - 6f, textPaint)
        }
        if (frame == null) return@Canvas

        val nowMs = System.nanoTime() / 1_000_000
        val db = if (noteMode) frame.noteDb else frame.freqDb
        val peak = peakHold.update(db, nowMs)

        drawSpectrumCurve(frame, noteMode, mapper, db, lineColor)
        drawSpectrumCurve(frame, noteMode, mapper, peak, peakColor)
    }
}

private fun DrawScope.yOf(db: Float): Float =
    size.height * (1f - (db - DB_MIN) / (DB_MAX - DB_MIN))

private fun DrawScope.drawSpectrumCurve(
    frame: SpectrumFrame,
    noteMode: Boolean,
    mapper: XAxisMapper,
    db: FloatArray,
    color: Color,
) {
    val path = Path()
    if (noteMode) {
        val halfStep = 2f.pow(1f / 24f)   // 半个半音的频率因子
        for (i in db.indices) {
            val midi = NoteBinner.NOTE_MIN + i
            val fc = NoteMath.midiToFreq(midi)
            val xl = mapper.freqToX(fc / halfStep).coerceIn(0f, size.width)
            val xr = mapper.freqToX(fc * halfStep).coerceIn(0f, size.width)
            val y = yOf(db[i])
            if (i == 0) path.moveTo(xl, y)
            path.lineTo(xl, y)
            path.lineTo(xr, y)
        }
    } else {
        var started = false
        for (i in frame.binHz.indices) {
            val f = frame.binHz[i]
            if (f < mapper.fMin) continue
            val x = mapper.freqToX(f).coerceIn(0f, size.width)
            val y = yOf(db[i])
            if (!started) { path.moveTo(x, y); started = true } else path.lineTo(x, y)
        }
    }
    drawPath(path, color, style = Stroke(width = 2f))
}
