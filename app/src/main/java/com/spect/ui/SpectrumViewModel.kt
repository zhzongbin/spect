package com.spect.ui

import androidx.lifecycle.ViewModel
import com.spect.audio.AudioCapture
import com.spect.dsp.SpectrumFrame
import com.spect.dsp.SpectrumPipeline
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SpectrumViewModel : ViewModel() {
    private val pipeline = SpectrumPipeline()
    private val capture = AudioCapture(onSamples = ::onSamples)

    private val _frame = MutableStateFlow<SpectrumFrame?>(null)
    val frame: StateFlow<SpectrumFrame?> = _frame.asStateFlow()

    private val _noteMode = MutableStateFlow(false)
    val noteMode: StateFlow<Boolean> = _noteMode.asStateFlow()

    @Volatile
    private var running = false

    fun start() {
        if (!running) {
            running = true
            capture.start()
        }
    }

    fun stop() {
        if (running) {
            running = false
            capture.stop()
        }
    }

    fun toggleMode() {
        _noteMode.value = !_noteMode.value
    }

    override fun onCleared() = stop()

    /** 采集线程回调：流水线很轻（每块 ~2 次 4096 点 FFT），直接在此跑。 */
    private fun onSamples(pcm: ShortArray) {
        val frames = pipeline.push(pcm)
        if (frames.isNotEmpty()) _frame.value = frames.last()
    }
}
