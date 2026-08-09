package com.spect.ui

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.spect.dsp.NoteBinner
import com.spect.dsp.NoteMath
import com.spect.dsp.SpectrumFrame
import kotlin.math.ln

private const val COLS = 512
private const val ROWS = 430          // 10 秒 @ ~43fps

/** 下图：瀑布图。最新帧在顶部（0s），向下滚入历史（10s）。 */
@Composable
fun WaterfallChart(
    frame: SpectrumFrame?,
    noteMode: Boolean,
    modifier: Modifier = Modifier,
) {
    val bg = MaterialTheme.colorScheme.surface
    val labelColor = MaterialTheme.colorScheme.onSurface.toArgb()

    val bitmap = remember { Bitmap.createBitmap(COLS, ROWS, Bitmap.Config.ARGB_8888) }
    val rowsBuf = remember { ArrayDeque<IntArray>() }   // 最旧在前，最新在尾
    var tick by remember { mutableIntStateOf(0) }
    val textPaint = remember {
        Paint().apply { color = labelColor; textSize = 28f; isAntiAlias = true }
    }

    LaunchedEffect(frame, noteMode) {
        if (frame == null) return@LaunchedEffect
        val mapper = XAxisMapper(width = COLS.toFloat())
        val row = IntArray(COLS) { x ->
            val f = mapper.xToFreq(x + 0.5f)
            ColorMap.color(sampleDb(frame, noteMode, f))
        }
        rowsBuf.addLast(row)
        while (rowsBuf.size > ROWS) rowsBuf.removeFirst()
        val px = IntArray(COLS * ROWS)
        rowsBuf.forEachIndexed { i, r ->
            // 最新帧在顶部（row 0），历史向下滚动
            System.arraycopy(r, 0, px, (rowsBuf.size - 1 - i) * COLS, COLS)
        }
        bitmap.setPixels(px, 0, COLS, 0, 0, COLS, ROWS)
        tick++
    }

    Canvas(modifier.background(bg)) {
        @Suppress("UNUSED_EXPRESSION") tick   // 读 tick 以订阅重绘
        drawImage(
            image = bitmap.asImageBitmap(),
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(COLS, ROWS),
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(size.width.toInt(), size.height.toInt()),
        )
        // 时间轴标签（右侧）：0s 顶部，10s 底部
        val native = drawContext.canvas.nativeCanvas
        native.drawText("0s", size.width - 56f, 32f, textPaint)
        native.drawText("5s", size.width - 56f, size.height / 2f, textPaint)
        native.drawText("10s", size.width - 64f, size.height - 40f, textPaint)
        // X 轴刻度标签（底部）
        val mapper = XAxisMapper(width = size.width)
        val ticks = if (noteMode) mapper.noteTicks() else mapper.frequencyTicks()
        for (t in ticks) {
            native.drawText(t.label, t.x + 4f, size.height - 10f, textPaint)
        }
    }
}

/** 在 log 频率轴上采样一帧的能量：音高模式按半音取格，频率模式按 log-f 线性插值。 */
private fun sampleDb(frame: SpectrumFrame, noteMode: Boolean, freq: Float): Float {
    if (noteMode) {
        val i = NoteMath.freqToMidi(freq) - NoteBinner.NOTE_MIN
        return if (i in frame.noteDb.indices) frame.noteDb[i] else -100f
    }
    val hz = frame.binHz
    val db = frame.freqDb
    if (freq <= hz.first()) return db.first()
    if (freq >= hz.last()) return db.last()
    val idx = hz.binarySearch(freq)
    if (idx >= 0) return db[idx]
    val ins = -idx - 1
    val k1 = ins - 1
    val k2 = ins
    if (k1 < 0) return db.first()
    if (k2 >= hz.size) return db.last()
    val t = (ln(freq) - ln(hz[k1])) / (ln(hz[k2]) - ln(hz[k1]))
    return db[k1] + t * (db[k2] - db[k1])
}
