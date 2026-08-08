package com.spect.audio

import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import kotlin.concurrent.thread

/**
 * AudioRecord 采集线程：循环读 PCM16 块并通过回调交付。
 * 回调在采集线程上执行——回调里不要做重活（流水线 push 很轻，允许）。
 * 采集端天然背压：AudioRecord 内部缓冲满了会丢旧数据，等价于丢旧保新。
 */
class AudioCapture(
    private val sampleRate: Int = 44100,
    private val chunkSize: Int = 2048,
    private val onSamples: (ShortArray) -> Unit,
) {
    @Volatile
    private var running = false
    private var thread: Thread? = null

    @SuppressLint("MissingPermission")   // 权限在 UI 层申请
    fun start() {
        check(thread == null) { "already started" }
        val minBuf = AudioRecord.getMinBufferSize(
            sampleRate, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT
        )
        val record = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            sampleRate,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            maxOf(minBuf, chunkSize * 2),
        )
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            record.release()
            throw IllegalStateException("AudioRecord init failed")
        }
        record.startRecording()
        running = true
        thread = thread(name = "AudioCapture") {
            val buf = ShortArray(chunkSize)
            while (running) {
                val n = record.read(buf, 0, buf.size)
                if (n > 0) onSamples(buf.copyOf(n))
            }
            record.stop()
            record.release()
        }
    }

    fun stop() {
        running = false
        thread?.join(1000)
        thread = null
    }
}
