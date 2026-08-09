# 实时频谱分析仪 实现计划

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** 实现一个 Android 麦克风实时频谱分析 App：上下两张共用对数频率 X 轴的图表（瞬时频谱 + 10 秒瀑布图），X 轴可切换频率/音高模式，含峰值保持线与最强音高显示。

**Architecture:** 三段流水线 —— AudioRecord 采集线程 → DSP 协程（双分辨率 FFT：低频带 8 倍抽取 + 4096 点 FFT，高频带 4096 点 FFT，1kHz 拼接；半音分箱）→ `StateFlow<SpectrumFrame>` → Compose Canvas 渲染。DSP 全部为纯 JVM Kotlin，不依赖 Android 运行时，可单元测试。

**Tech Stack:** Kotlin 2.0.21, AGP 8.7.3, Jetpack Compose (BOM 2024.12.01), JTransforms 3.1, Coroutines 1.9.0, JUnit 4。

## Global Constraints

- 包名 `com.spect`；applicationId `com.spect`
- minSdk 26，compileSdk/targetSdk 35
- 权限只有 `android.permission.RECORD_AUDIO`
- DSP 代码（`app/src/main/java/com/spect/dsp/`）禁止 import 任何 `android.*` 类，保证纯 JVM 可测
- 单元测试放 `app/src/test/java/com/spect/dsp/`，命令 `./gradlew :app:testDebugUnitTest`
- dB 量程固定 -100..0 dBFS
- X 轴固定 20Hz..20kHz 对数映射
- 音高模式固定 MIDI 24(C1)..108(C8)，每半音一格，同半音取最大值
- 瀑布图 10 秒历史（430 行 @ ~43fps），最新帧在底部
- 峰值保持：保持 500ms 后以 12dB/s 衰减
- 低于 -80dB 不显示最强音高
- 提交信息格式：`feat: ...` / `test: ...` / `chore: ...`

## 前置条件（执行前检查）

```bash
java -version            # 需要 17+
echo $ANDROID_HOME       # 或 local.properties 里 sdk.dir
gradle --version         # 用于生成 wrapper；若无则用 Android Studio 生成
```

若 `gradle` 不在 PATH：用 Android Studio 打开项目目录让它生成 wrapper，或 `brew/apt install gradle`。此步失败则停下报告用户，不要继续。

---

### Task 1: 项目脚手架

**Files:**
- Create: `settings.gradle.kts`
- Create: `build.gradle.kts`
- Create: `gradle.properties`
- Create: `app/build.gradle.kts`
- Create: `app/src/main/AndroidManifest.xml`
- Create: `app/src/main/java/com/spect/MainActivity.kt`

**Interfaces:**
- Produces: 可构建的 Compose 空壳 App；后续所有任务在此基础上加代码。

- [ ] **Step 1: 写 `settings.gradle.kts`**

```kotlin
pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}
rootProject.name = "spect"
include(":app")
```

- [ ] **Step 2: 写根 `build.gradle.kts`**

```kotlin
plugins {
    id("com.android.application") version "8.7.3" apply false
    kotlin("android") version "2.0.21" apply false
    kotlin("plugin.compose") version "2.0.21" apply false
}
```

- [ ] **Step 3: 写 `gradle.properties`**

```properties
org.gradle.jvmargs=-Xmx4g
android.useAndroidX=true
kotlin.code.style=official
```

- [ ] **Step 4: 写 `app/build.gradle.kts`**

```kotlin
plugins {
    id("com.android.application")
    kotlin("android")
    kotlin("plugin.compose")
}

android {
    namespace = "com.spect"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.spect"
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1"
    }

    buildFeatures { compose = true }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("com.github.wendykierp:JTransforms:3.1")

    testImplementation("junit:junit:4.13.2")
}
```

- [ ] **Step 5: 写 `app/src/main/AndroidManifest.xml`**

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <uses-permission android:name="android.permission.RECORD_AUDIO" />
    <uses-feature android:name="android.hardware.microphone" android:required="true" />

    <application
        android:label="Spect"
        android:theme="@android:style/Theme.Material.NoActionBar">
        <activity
            android:name=".MainActivity"
            android:exported="true">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
```

- [ ] **Step 6: 写 `app/src/main/java/com/spect/MainActivity.kt`（空壳占位，Task 10 会替换）**

```kotlin
package com.spect

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme { Text("Spect") } }
    }
}
```

- [ ] **Step 7: 生成 Gradle wrapper 并构建**

```bash
gradle wrapper --gradle-version 8.10   # 若无 gradle 命令见"前置条件"
./gradlew :app:assembleDebug
```

Expected: `BUILD SUCCESSFUL`，产出 `app/build/outputs/apk/debug/app-debug.apk`

- [ ] **Step 8: 写 `.gitignore` 并提交**

`.gitignore` 内容：

```
.gradle/
build/
*/build/
local.properties
*.iml
.idea/
```

```bash
git add -A
git commit -m "chore: android compose project scaffold"
```

---

### Task 2: NoteMath + NoteBinner（音高映射与分箱）

**Files:**
- Create: `app/src/main/java/com/spect/dsp/NoteMath.kt`
- Create: `app/src/main/java/com/spect/dsp/NoteBinner.kt`
- Create: `app/src/main/java/com/spect/dsp/SpectrumFrame.kt`
- Test: `app/src/test/java/com/spect/dsp/NoteBinnerTest.kt`

**Interfaces:**
- Produces（后续任务依赖这些签名）:
  - `NoteMath.freqToMidi(freqHz: Float): Int`
  - `NoteMath.midiToFreq(midi: Int): Float`
  - `NoteMath.midiToName(midi: Int): String`
  - `NoteBinner.NOTE_MIN = 24`, `NoteBinner.NOTE_MAX = 108`
  - `NoteBinner.bin(freqHz: FloatArray, db: FloatArray): FloatArray` — 长度 85，索引 = midi - 24
  - `NoteBinner.strongest(noteDb: FloatArray, freqHz: FloatArray, db: FloatArray): NoteEstimate?`
  - `data class NoteEstimate(midi: Int, name: String, freqHz: Float)`
  - `data class SpectrumFrame(freqDb: FloatArray, binHz: FloatArray, noteDb: FloatArray, strongestNote: NoteEstimate?)`

- [ ] **Step 1: 写失败的测试 `app/src/test/java/com/spect/dsp/NoteBinnerTest.kt`**

```kotlin
package com.spect.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteBinnerTest {

    @Test
    fun `440Hz is A4 midi 69`() {
        assertEquals(69, NoteMath.freqToMidi(440f))
        assertEquals("A4", NoteMath.midiToName(69))
    }

    @Test
    fun `middle C is C4 midi 60`() {
        assertEquals(60, NoteMath.freqToMidi(261.63f))
        assertEquals("C4", NoteMath.midiToName(60))
    }

    @Test
    fun `midiToFreq round trip`() {
        assertEquals(440f, NoteMath.midiToFreq(69), 0.01f)
        assertEquals(261.63f, NoteMath.midiToFreq(60), 0.01f)
    }

    @Test
    fun `bin takes max within semitone`() {
        // 440Hz 和 445Hz 都映射到 A4；不同 dB，应取最大值 -10
        val binner = NoteBinner()
        val freqHz = floatArrayOf(440f, 445f)
        val db = floatArrayOf(-10f, -20f)
        val noteDb = binner.bin(freqHz, db)
        assertEquals(85, noteDb.size)
        assertEquals(-10f, noteDb[69 - NoteBinner.NOTE_MIN], 0.001f)
    }

    @Test
    fun `bin floors empty notes at -100`() {
        val binner = NoteBinner()
        val noteDb = binner.bin(floatArrayOf(440f), floatArrayOf(-10f))
        assertEquals(-100f, noteDb[60 - NoteBinner.NOTE_MIN], 0.001f)
    }

    @Test
    fun `strongest returns peak note with interpolated frequency`() {
        val binner = NoteBinner()
        // 439Hz 峰值，相邻 bin 434/444（都映射到 A4）；
        // 抛物线 delta = 0.5*(-25+20)/(-25+30-20) = 1/6 → 439 + 5/6 ≈ 439.83
        val freqHz = floatArrayOf(434f, 439f, 444f)
        val db = floatArrayOf(-25f, -15f, -20f)
        val noteDb = binner.bin(freqHz, db)
        val s = binner.strongest(noteDb, freqHz, db)
        assertTrue(s != null)
        assertEquals(69, s!!.midi)
        assertEquals("A4", s.name)
        assertEquals(439.83f, s.freqHz, 0.5f)
    }

    @Test
    fun `strongest returns null below threshold`() {
        val binner = NoteBinner()
        val freqHz = floatArrayOf(440f)
        val db = floatArrayOf(-90f)
        val noteDb = binner.bin(freqHz, db)
        assertNull(binner.strongest(noteDb, freqHz, db))
    }
}
```

- [ ] **Step 2: 跑测试确认失败**

```bash
./gradlew :app:testDebugUnitTest --tests "com.spect.dsp.NoteBinnerTest"
```

Expected: FAIL — `Unresolved reference: NoteMath`

- [ ] **Step 3: 实现 `app/src/main/java/com/spect/dsp/NoteMath.kt`**

```kotlin
package com.spect.dsp

import kotlin.math.log2
import kotlin.math.pow
import kotlin.math.roundToInt

object NoteMath {
    const val REF_FREQ = 440f
    const val REF_MIDI = 69

    private val NOTE_NAMES = arrayOf("C", "C#", "D", "D#", "E", "F", "F#", "G", "G#", "A", "A#", "B")

    /** 频率 → 最近半音的 MIDI 编号。freqHz 必须 > 0。 */
    fun freqToMidi(freqHz: Float): Int =
        (12f * log2(freqHz / REF_FREQ) + REF_MIDI).roundToInt()

    fun midiToFreq(midi: Int): Float =
        REF_FREQ * 2f.pow((midi - REF_MIDI) / 12f)

    /** MIDI 60 → "C4"，MIDI 69 → "A4"（八度 = midi/12 - 1） */
    fun midiToName(midi: Int): String =
        NOTE_NAMES[midi % 12] + (midi / 12 - 1).toString()
}
```

- [ ] **Step 4: 实现 `app/src/main/java/com/spect/dsp/SpectrumFrame.kt`**

```kotlin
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
```

- [ ] **Step 5: 实现 `app/src/main/java/com/spect/dsp/NoteBinner.kt`**

```kotlin
package com.spect.dsp

import kotlin.math.abs

class NoteBinner(
    private val floorDb: Float = -100f,
    private val thresholdDb: Float = -80f,
) {
    companion object {
        const val NOTE_MIN = 24   // C1
        const val NOTE_MAX = 108  // C8
        const val SIZE = NOTE_MAX - NOTE_MIN + 1  // 85
    }

    /** 每个频率 bin 映射到最近半音；同半音内取最大值。返回长度 SIZE 的数组。 */
    fun bin(freqHz: FloatArray, db: FloatArray): FloatArray {
        require(freqHz.size == db.size)
        val out = FloatArray(SIZE) { floorDb }
        for (i in freqHz.indices) {
            val f = freqHz[i]
            if (f <= 0f) continue
            val midi = NoteMath.freqToMidi(f)
            if (midi in NOTE_MIN..NOTE_MAX) {
                val idx = midi - NOTE_MIN
                if (db[i] > out[idx]) out[idx] = db[i]
            }
        }
        return out
    }

    /** 能量最高的半音 → 音名 + 该半音内峰值 bin 抛物线插值后的频率。低于门限返回 null。 */
    fun strongest(noteDb: FloatArray, freqHz: FloatArray, db: FloatArray): NoteEstimate? {
        val idx = noteDb.indices.maxByOrNull { noteDb[it] } ?: return null
        if (noteDb[idx] < thresholdDb) return null
        val midi = idx + NOTE_MIN

        // 找该半音内能量最高的 bin
        var peak = -1
        var peakVal = -Float.MAX_VALUE
        for (i in freqHz.indices) {
            if (freqHz[i] > 0f && NoteMath.freqToMidi(freqHz[i]) == midi && db[i] > peakVal) {
                peakVal = db[i]
                peak = i
            }
        }
        val f = if (peak >= 0) interpolate(freqHz, db, peak) else NoteMath.midiToFreq(midi)
        return NoteEstimate(midi, NoteMath.midiToName(midi), f)
    }

    /** 三点抛物线插值（在 dB 域），delta 限制在 ±1 个 bin 内。 */
    private fun interpolate(freqHz: FloatArray, db: FloatArray, k: Int): Float {
        if (k <= 0 || k >= db.size - 1) return freqHz[k]
        val l = db[k - 1]; val c = db[k]; val r = db[k + 1]
        val denom = l - 2f * c + r
        if (abs(denom) < 1e-6f) return freqHz[k]
        val delta = (0.5f * (l - r) / denom).coerceIn(-1f, 1f)
        return if (delta >= 0f)
            freqHz[k] + delta * (freqHz[k + 1] - freqHz[k])
        else
            freqHz[k] + delta * (freqHz[k] - freqHz[k - 1])
    }
}
```

- [ ] **Step 6: 跑测试确认通过**

```bash
./gradlew :app:testDebugUnitTest --tests "com.spect.dsp.NoteBinnerTest"
```

Expected: `BUILD SUCCESSFUL`，7 个测试通过

- [ ] **Step 7: 提交**

```bash
git add -A
git commit -m "feat: note math and semitone binning"
```

---

### Task 3: Decimator（抗混叠低通 + 8 倍抽取）

**Files:**
- Create: `app/src/main/java/com/spect/dsp/Decimator.kt`
- Test: `app/src/test/java/com/spect/dsp/DecimatorTest.kt`

**Interfaces:**
- Produces:
  - `Decimator(factor: Int = 8, taps: FloatArray = lowPassFir(129, 2400f, 44100))`
  - `Decimator.process(input: ShortArray): FloatArray` — 输出为浮点采样（±1），长度 ≈ input.size / 8
  - `Decimator.lowPassFir(numTaps: Int, cutoffHz: Float, sampleRate: Int): FloatArray`（companion）

- [ ] **Step 1: 写失败的测试 `app/src/test/java/com/spect/dsp/DecimatorTest.kt`**

```kotlin
package com.spect.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

class DecimatorTest {

    private fun sine(freq: Float, sampleRate: Int, seconds: Float): ShortArray {
        val n = (sampleRate * seconds).toInt()
        return ShortArray(n) { i ->
            (sin(2 * PI * freq * i / sampleRate) * 32767).toInt().toShort()
        }
    }

    private fun maxAbs(samples: FloatArray, skip: Int): Float {
        var m = 0f
        for (i in skip until samples.size) m = maxOf(m, abs(samples[i]))
        return m
    }

    @Test
    fun `decimates by factor 8`() {
        val dec = Decimator()
        val out = dec.process(sine(1000f, 44100, 1f))
        // 44100/8 = 5512.5，减去 FIR 建立期 128/8 = 16 → ~5496
        assertEquals(5496f, out.size.toFloat(), 2f)
    }

    @Test
    fun `passes 1kHz with near unity gain`() {
        val dec = Decimator()
        val out = dec.process(sine(1000f, 44100, 1f))
        // 跳过滤波器建立期（129 个输出点）
        assertTrue("passband amplitude ${maxAbs(out, 200)}", maxAbs(out, 200) > 0.9f)
    }

    @Test
    fun `suppresses 20kHz above output nyquist`() {
        val dec = Decimator()
        val out = dec.process(sine(20000f, 44100, 1f))
        assertTrue("stopband amplitude ${maxAbs(out, 200)}", maxAbs(out, 200) < 0.02f)
    }
}
```

- [ ] **Step 2: 跑测试确认失败**

```bash
./gradlew :app:testDebugUnitTest --tests "com.spect.dsp.DecimatorTest"
```

Expected: FAIL — `Unresolved reference: Decimator`

- [ ] **Step 3: 实现 `app/src/main/java/com/spect/dsp/Decimator.kt`**

```kotlin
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
```

- [ ] **Step 4: 跑测试确认通过**

```bash
./gradlew :app:testDebugUnitTest --tests "com.spect.dsp.DecimatorTest"
```

Expected: `BUILD SUCCESSFUL`，3 个测试通过

- [ ] **Step 5: 提交**

```bash
git add -A
git commit -m "feat: anti-aliasing decimator"
```

---

### Task 4: FftAnalyzer（Hann 窗 + FFT + dBFS）

**Files:**
- Create: `app/src/main/java/com/spect/dsp/FftAnalyzer.kt`
- Test: `app/src/test/java/com/spect/dsp/FftAnalyzerTest.kt`

**Interfaces:**
- Produces:
  - `FftAnalyzer(size: Int, sampleRate: Int)`
  - `FftAnalyzer.binCount: Int`（= size/2 + 1）
  - `FftAnalyzer.binFreq(k: Int): Float`
  - `FftAnalyzer.magnitudesDb(samples: FloatArray): FloatArray` — samples.size 必须 == size；返回 binCount 个 dBFS 值，下限 -100；满幅正弦峰值 ≈ 0dB

- [ ] **Step 1: 写失败的测试 `app/src/test/java/com/spect/dsp/FftAnalyzerTest.kt`**

```kotlin
package com.spect.dsp

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.PI
import kotlin.math.sin

class FftAnalyzerTest {

    private fun sineAtBin(bin: Int, amp: Float, analyzer: FftAnalyzer): FloatArray {
        val f = analyzer.binFreq(bin)
        return FloatArray(analyzer.size) { i ->
            (amp * sin(2 * PI * f * i / analyzer.sampleRate)).toFloat()
        }
    }

    private fun peakBin(db: FloatArray): Int =
        db.indices.maxByOrNull { db[it] }!!

    @Test
    fun `full scale sine peaks at 0 dBFS`() {
        val a = FftAnalyzer(4096, 44100)
        val db = a.magnitudesDb(sineAtBin(100, 1.0f, a))
        assertEquals(100, peakBin(db))
        assertEquals(0f, db[100], 0.5f)
    }

    @Test
    fun `half scale sine peaks at -6 dBFS`() {
        val a = FftAnalyzer(4096, 44100)
        val db = a.magnitudesDb(sineAtBin(200, 0.5f, a))
        assertEquals(200, peakBin(db))
        assertEquals(-6.02f, db[200], 0.5f)
    }

    @Test
    fun `silence floors at -100`() {
        val a = FftAnalyzer(4096, 44100)
        val db = a.magnitudesDb(FloatArray(4096))
        assertEquals(-100f, db[100], 0.001f)
    }
}
```

- [ ] **Step 2: 跑测试确认失败**

```bash
./gradlew :app:testDebugUnitTest --tests "com.spect.dsp.FftAnalyzerTest"
```

Expected: FAIL — `Unresolved reference: FftAnalyzer`

- [ ] **Step 3: 实现 `app/src/main/java/com/spect/dsp/FftAnalyzer.kt`**

```kotlin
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
```

- [ ] **Step 4: 跑测试确认通过**

```bash
./gradlew :app:testDebugUnitTest --tests "com.spect.dsp.FftAnalyzerTest"
```

Expected: `BUILD SUCCESSFUL`，3 个测试通过

- [ ] **Step 5: 提交**

```bash
git add -A
git commit -m "feat: hann windowed fft analyzer with dBFS output"
```

---

### Task 5: SpectrumPipeline（双带调度 + 拼接）

**Files:**
- Create: `app/src/main/java/com/spect/dsp/SpectrumPipeline.kt`
- Test: `app/src/test/java/com/spect/dsp/SpectrumPipelineTest.kt`

**Interfaces:**
- Consumes: `Decimator`、`FftAnalyzer`、`NoteBinner`、`SpectrumFrame`（Task 2–4）
- Produces:
  - `SpectrumPipeline(sampleRate: Int = 44100, crossoverHz: Float = 1000f)`
  - `SpectrumPipeline.push(pcm: ShortArray): List<SpectrumFrame>` — 流式，每 ~1024 个输入采样产一帧（~43fps）
  - 帧的 `binHz`：低频段间隔 ~1.35Hz（抽取带 4096 点 FFT），高频段间隔 ~10.77Hz（全速率 4096 点 FFT），在 crossoverHz 处拼接

设计说明：低频带窗口 4096@5512.5Hz ≈ 743ms，比高频带（93ms）延迟大，显示上低频内容略有滞后——可接受，属于多分辨率方案的固有特性。

- [ ] **Step 1: 写失败的测试 `app/src/test/java/com/spect/dsp/SpectrumPipelineTest.kt`**

```kotlin
package com.spect.dsp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin

class SpectrumPipelineTest {

    /** 200Hz (amp 0.5) + 5000Hz (amp 0.25) 双正弦，2 秒 */
    private fun dualSine(sampleRate: Int, seconds: Float): ShortArray {
        val n = (sampleRate * seconds).toInt()
        return ShortArray(n) { i ->
            val v = 0.5 * sin(2 * PI * 200 * i / sampleRate) +
                    0.25 * sin(2 * PI * 5000 * i / sampleRate)
            (v * 32767).roundToInt().toShort()
        }
    }

    private fun peakDbNear(hz: FloatArray, db: FloatArray, target: Float, tolerance: Float): Float {
        var best = -Float.MAX_VALUE
        for (i in hz.indices) {
            if (abs(hz[i] - target) <= tolerance && db[i] > best) best = db[i]
        }
        assertTrue("no bin within ${tolerance}Hz of $target", best > -Float.MAX_VALUE)
        return best
    }

    @Test
    fun `produces frames at ~43fps`() {
        val pipe = SpectrumPipeline()
        val frames = pipe.push(dualSine(44100, 2f))
        assertEquals(86f, frames.size.toFloat(), 2f)
    }

    @Test
    fun `low band resolves 200Hz peak`() {
        val pipe = SpectrumPipeline()
        val frame = pipe.push(dualSine(44100, 2f)).last()
        // 低频带分辨率 1.35Hz，容差 5Hz
        val peakDb = peakDbNear(frame.binHz, frame.freqDb, 200f, 5f)
        assertEquals(-6.02f, peakDb, 3f)
    }

    @Test
    fun `high band resolves 5000Hz peak`() {
        val pipe = SpectrumPipeline()
        val frame = pipe.push(dualSine(44100, 2f)).last()
        val peakDb = peakDbNear(frame.binHz, frame.freqDb, 5000f, 40f)
        assertEquals(-12.04f, peakDb, 3f)
    }

    @Test
    fun `bins are spliced at crossover`() {
        val pipe = SpectrumPipeline()
        val frame = pipe.push(dualSine(44100, 2f)).last()
        // 拼接点：900Hz 的 bin 间距 ~1.35Hz（低频带），1100Hz 的间距 ~10.77Hz（高频带）
        fun gapNear(target: Float): Float {
            var best = 0; var bestDist = Float.MAX_VALUE
            for (i in frame.binHz.indices) {
                val d = abs(frame.binHz[i] - target)
                if (d < bestDist) { bestDist = d; best = i }
            }
            return frame.binHz[best + 1] - frame.binHz[best]
        }
        assertEquals(1.35f, gapNear(900f), 0.5f)
        assertEquals(10.77f, gapNear(1100f), 3f)
    }
}
```

- [ ] **Step 2: 跑测试确认失败**

```bash
./gradlew :app:testDebugUnitTest --tests "com.spect.dsp.SpectrumPipelineTest"
```

Expected: FAIL — `Unresolved reference: SpectrumPipeline`

- [ ] **Step 3: 实现 `app/src/main/java/com/spect/dsp/SpectrumPipeline.kt`**

```kotlin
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
```

- [ ] **Step 4: 跑测试确认通过**

```bash
./gradlew :app:testDebugUnitTest --tests "com.spect.dsp.SpectrumPipelineTest"
```

Expected: `BUILD SUCCESSFUL`，4 个测试通过

- [ ] **Step 5: 提交**

```bash
git add -A
git commit -m "feat: dual-resolution spectrum pipeline"
```

---

### Task 6: PeakHold（峰值保持）

**Files:**
- Create: `app/src/main/java/com/spect/dsp/PeakHold.kt`
- Test: `app/src/test/java/com/spect/dsp/PeakHoldTest.kt`

**Interfaces:**
- Produces:
  - `PeakHold(holdMs: Long = 500, decayDbPerSec: Float = 12f)`
  - `PeakHold.update(db: FloatArray, nowMs: Long): FloatArray` — 返回当前峰值包络（拷贝）；输入数组长度变化时重置

- [ ] **Step 1: 写失败的测试 `app/src/test/java/com/spect/dsp/PeakHoldTest.kt`**

```kotlin
package com.spect.dsp

import org.junit.Assert.assertEquals
import org.junit.Test

class PeakHoldTest {

    @Test
    fun `peak follows rising value immediately`() {
        val ph = PeakHold()
        ph.update(floatArrayOf(-20f), 0)
        val peak = ph.update(floatArrayOf(-10f), 100)
        assertEquals(-10f, peak[0], 0.001f)
    }

    @Test
    fun `peak holds during hold period`() {
        val ph = PeakHold()
        ph.update(floatArrayOf(-10f), 0)
        val peak = ph.update(floatArrayOf(-50f), 400)
        assertEquals(-10f, peak[0], 0.001f)
    }

    @Test
    fun `peak decays after hold period`() {
        val ph = PeakHold()
        ph.update(floatArrayOf(-10f), 0)     // holdUntil = 500
        ph.update(floatArrayOf(-50f), 100)
        // t=600：超过保持期，dt = (600-100)/1000 = 0.5s → 衰减 6dB → max(-50, -16)
        val peak = ph.update(floatArrayOf(-50f), 600)
        assertEquals(-16f, peak[0], 0.001f)
    }

    @Test
    fun `decayed peak never drops below current value`() {
        val ph = PeakHold()
        ph.update(floatArrayOf(-10f), 0)
        // 长时间后衰减到 -10 - 12*9.9 = -128.8，但被当前值 -30 托底
        val peak = ph.update(floatArrayOf(-30f), 10000)
        assertEquals(-30f, peak[0], 0.001f)
    }

    @Test
    fun `resets when input size changes`() {
        val ph = PeakHold()
        ph.update(floatArrayOf(-10f), 0)
        val peak = ph.update(floatArrayOf(-40f, -50f), 100)
        assertEquals(2, peak.size)
        assertEquals(-40f, peak[0], 0.001f)
    }
}
```

- [ ] **Step 2: 跑测试确认失败**

```bash
./gradlew :app:testDebugUnitTest --tests "com.spect.dsp.PeakHoldTest"
```

Expected: FAIL — `Unresolved reference: PeakHold`

- [ ] **Step 3: 实现 `app/src/main/java/com/spect/dsp/PeakHold.kt`**

```kotlin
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
```

- [ ] **Step 4: 跑测试确认通过**

```bash
./gradlew :app:testDebugUnitTest --tests "com.spect.dsp.PeakHoldTest"
```

Expected: `BUILD SUCCESSFUL`，5 个测试通过

- [ ] **Step 5: 提交**

```bash
git add -A
git commit -m "feat: peak hold envelope"
```

---

### Task 7: XAxisMapper（对数 X 轴映射与刻度）

**Files:**
- Create: `app/src/main/java/com/spect/ui/XAxisMapper.kt`
- Test: `app/src/test/java/com/spect/dsp/XAxisMapperTest.kt`（纯 JVM，放 dsp 测试目录无妨）

**Interfaces:**
- Consumes: `NoteMath`（Task 2）
- Produces:
  - `data class Tick(val x: Float, val label: String)`
  - `XAxisMapper(fMin: Float = 20f, fMax: Float = 20000f, width: Float)`
  - `freqToX(f: Float): Float`、`xToFreq(x: Float): Float`
  - `frequencyTicks(): List<Tick>`（20/50/100/200/500/1k/2k/5k/10k/20k）
  - `noteTicks(): List<Tick>`（C1..C8 每八度一条）

- [ ] **Step 1: 写失败的测试 `app/src/test/java/com/spect/dsp/XAxisMapperTest.kt`**

```kotlin
package com.spect.dsp

import com.spect.ui.Tick
import com.spect.ui.XAxisMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class XAxisMapperTest {

    private val mapper = XAxisMapper(width = 1000f)

    @Test
    fun `endpoints map to edges`() {
        assertEquals(0f, mapper.freqToX(20f), 0.01f)
        assertEquals(1000f, mapper.freqToX(20000f), 0.01f)
    }

    @Test
    fun `geometric midpoint maps to center`() {
        // sqrt(20 * 20000) = 632.46
        assertEquals(500f, mapper.freqToX(632.46f), 1f)
    }

    @Test
    fun `xToFreq round trips`() {
        assertEquals(440f, mapper.xToFreq(mapper.freqToX(440f)), 0.1f)
    }

    @Test
    fun `frequency ticks have expected labels`() {
        val labels = mapper.frequencyTicks().map { it.label }
        assertEquals(listOf("20", "50", "100", "200", "500", "1k", "2k", "5k", "10k", "20k"), labels)
        val tick1k: Tick = mapper.frequencyTicks().first { it.label == "1k" }
        assertEquals(mapper.freqToX(1000f), tick1k.x, 0.01f)
    }

    @Test
    fun `note ticks are octaves C1 through C8`() {
        val labels = mapper.noteTicks().map { it.label }
        assertEquals(listOf("C1", "C2", "C3", "C4", "C5", "C6", "C7", "C8"), labels)
        val c4 = mapper.noteTicks().first { it.label == "C4" }
        assertEquals(mapper.freqToX(261.63f), c4.x, 1f)
    }
}
```

- [ ] **Step 2: 跑测试确认失败**

```bash
./gradlew :app:testDebugUnitTest --tests "com.spect.dsp.XAxisMapperTest"
```

Expected: FAIL — `Unresolved reference: XAxisMapper`

- [ ] **Step 3: 实现 `app/src/main/java/com/spect/ui/XAxisMapper.kt`**

```kotlin
package com.spect.ui

import com.spect.dsp.NoteBinner
import com.spect.dsp.NoteMath
import kotlin.math.exp
import kotlin.math.ln

data class Tick(val x: Float, val label: String)

/** 两图共用的对数频率 X 轴映射。 */
class XAxisMapper(
    val fMin: Float = 20f,
    val fMax: Float = 20000f,
    val width: Float,
) {
    private val logMin = ln(fMin)
    private val logMax = ln(fMax)

    fun freqToX(f: Float): Float = width * (ln(f) - logMin) / (logMax - logMin)

    fun xToFreq(x: Float): Float = exp(logMin + (logMax - logMin) * x / width)

    fun frequencyTicks(): List<Tick> =
        listOf(20, 50, 100, 200, 500, 1000, 2000, 5000, 10000, 20000).map { f ->
            Tick(freqToX(f.toFloat()), if (f >= 1000) "${f / 1000}k" else "$f")
        }

    /** 每八度一条刻度（C1..C8），过滤掉超出范围的。 */
    fun noteTicks(): List<Tick> =
        (NoteBinner.NOTE_MIN..NoteBinner.NOTE_MAX step 12).map { midi ->
            Tick(freqToX(NoteMath.midiToFreq(midi)), NoteMath.midiToName(midi))
        }.filter { it.x in 0f..width }
}
```

- [ ] **Step 4: 跑测试确认通过**

```bash
./gradlew :app:testDebugUnitTest --tests "com.spect.dsp.XAxisMapperTest"
```

Expected: `BUILD SUCCESSFUL`，5 个测试通过

- [ ] **Step 5: 提交**

```bash
git add -A
git commit -m "feat: logarithmic x-axis mapper with frequency and note ticks"
```

---

### Task 8: ColorMap（dB → 颜色 LUT）

**Files:**
- Create: `app/src/main/java/com/spect/ui/ColorMap.kt`
- Test: `app/src/test/java/com/spect/dsp/ColorMapTest.kt`

**Interfaces:**
- Produces:
  - `ColorMap.color(db: Float, dbMin: Float = -100f, dbMax: Float = 0f): Int` — ARGB Int，inferno 风格渐变，-100→黑，0→亮黄白

- [ ] **Step 1: 写失败的测试 `app/src/test/java/com/spect/dsp/ColorMapTest.kt`**

```kotlin
package com.spect.dsp

import com.spect.ui.ColorMap
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorMapTest {

    private fun luminance(argb: Int): Float {
        val r = (argb shr 16) and 0xFF
        val g = (argb shr 8) and 0xFF
        val b = argb and 0xFF
        return 0.299f * r + 0.587f * g + 0.114f * b
    }

    @Test
    fun `dbMin maps to black`() {
        assertEquals(0xFF000000.toInt(), ColorMap.color(-100f))
    }

    @Test
    fun `dbMax maps to brightest`() {
        val brightest = ColorMap.color(0f)
        val mid = ColorMap.color(-50f)
        assertTrue(luminance(brightest) > luminance(mid))
    }

    @Test
    fun `clamps out of range`() {
        assertEquals(ColorMap.color(-100f), ColorMap.color(-200f))
        assertEquals(ColorMap.color(0f), ColorMap.color(10f))
    }

    @Test
    fun `luminance is non-decreasing across the range`() {
        var prev = -1f
        for (i in 0..100) {
            val lum = luminance(ColorMap.color(-100f + i))
            assertTrue("luminance decreased at ${-100 + i}dB", lum >= prev - 0.5f)
            prev = lum
        }
    }
}
```

- [ ] **Step 2: 跑测试确认失败**

```bash
./gradlew :app:testDebugUnitTest --tests "com.spect.dsp.ColorMapTest"
```

Expected: FAIL — `Unresolved reference: ColorMap`

- [ ] **Step 3: 实现 `app/src/main/java/com/spect/ui/ColorMap.kt`**

```kotlin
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
```

- [ ] **Step 4: 跑测试确认通过**

```bash
./gradlew :app:testDebugUnitTest --tests "com.spect.dsp.ColorMapTest"
```

Expected: `BUILD SUCCESSFUL`，4 个测试通过

- [ ] **Step 5: 提交**

```bash
git add -A
git commit -m "feat: inferno-style color map"
```

---

### Task 9: AudioCapture（AudioRecord 采集线程）

**Files:**
- Create: `app/src/main/java/com/spect/audio/AudioCapture.kt`

**Interfaces:**
- Produces:
  - `AudioCapture(sampleRate: Int = 44100, chunkSize: Int = 2048, onSamples: (ShortArray) -> Unit)`
  - `start()` / `stop()`；`start()` 在 AudioRecord 初始化失败时抛 `IllegalStateException`

无单元测试（依赖 Android 音频硬件）。DSP 流水线已用合成信号测过；本类只做搬运。

- [ ] **Step 1: 实现 `app/src/main/java/com/spect/audio/AudioCapture.kt`**

```kotlin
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
```

- [ ] **Step 2: 确认编译**

```bash
./gradlew :app:assembleDebug
```

Expected: `BUILD SUCCESSFUL`

- [ ] **Step 3: 提交**

```bash
git add -A
git commit -m "feat: audio capture thread"
```

---

### Task 10: SpectrumViewModel（流水线 → StateFlow）

**Files:**
- Create: `app/src/main/java/com/spect/ui/SpectrumViewModel.kt`

**Interfaces:**
- Consumes: `AudioCapture`、`SpectrumPipeline`
- Produces:
  - `SpectrumViewModel.frame: StateFlow<SpectrumFrame?>`
  - `SpectrumViewModel.noteMode: StateFlow<Boolean>`
  - `start()` / `stop()` / `toggleMode()`

- [ ] **Step 1: 实现 `app/src/main/java/com/spect/ui/SpectrumViewModel.kt`**

```kotlin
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
```

- [ ] **Step 2: 确认编译并跑全部单测**

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

Expected: `BUILD SUCCESSFUL`，所有既有测试仍通过

- [ ] **Step 3: 提交**

```bash
git add -A
git commit -m "feat: spectrum view model wiring pipeline to ui state"
```

---

### Task 11: 图表 UI（SpectrumChart + WaterfallChart + AnalyzerScreen + MainActivity）

**Files:**
- Create: `app/src/main/java/com/spect/ui/SpectrumChart.kt`
- Create: `app/src/main/java/com/spect/ui/WaterfallChart.kt`
- Create: `app/src/main/java/com/spect/ui/AnalyzerScreen.kt`
- Modify: `app/src/main/java/com/spect/MainActivity.kt`（整体替换）

**Interfaces:**
- Consumes: 之前所有任务的公开接口
- Produces: 完整可运行的 App

设计说明：
- 两图各自用 `XAxisMapper(width = size.width)` 在绘制时构造——同一参数（20..20000Hz），自然对齐。
- 峰值保持放在 UI 层（`remember { PeakHold() }`），因为它是显示关注而非数据关注；模式切换导致数组长度变化时 PeakHold 自动重置，可接受。
- 瀑布图：430 行（10s × 43fps）× 512 列。每帧：log 采样当前帧 → 一行 ARGB → 入队尾部、丢超龄头部 → 重建 Bitmap（22 万 Int 拷贝，亚毫秒）→ `tick` 状态触发 Canvas 重绘。
- 时间标签（0s/5s/10s）与频率/音名标签用 nativeCanvas 文本绘制，0s 在底部。

- [ ] **Step 1: 实现 `app/src/main/java/com/spect/ui/SpectrumChart.kt`**

```kotlin
package com.spect.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.material3.MaterialTheme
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

    Canvas(modifier.background(bg)) {
        val mapper = XAxisMapper(width = size.width)
        val ticks = if (noteMode) mapper.noteTicks() else mapper.frequencyTicks()
        for (t in ticks) {
            drawLine(gridColor, Offset(t.x, 0f), Offset(t.x, size.height), strokeWidth = 1f)
        }
        // 横向 20dB 网格
        for (db in -80..-20 step 20) {
            val y = yOf(db.toFloat())
            drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        }
        if (frame == null) return@Canvas

        val nowMs = System.nanoTime() / 1_000_000
        val db = if (noteMode) frame.noteDb else frame.freqDb
        val peak = peakHold.update(db, nowMs)

        drawSpectrumCurve(frame, noteMode, mapper, db, lineColor)
        drawSpectrumCurve(frame, noteMode, mapper, peak, peakColor)
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.yOf(db: Float): Float =
    size.height * (1f - (db - DB_MIN) / (DB_MAX - DB_MIN))

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawSpectrumCurve(
    frame: SpectrumFrame,
    noteMode: Boolean,
    mapper: XAxisMapper,
    db: FloatArray,
    color: androidx.compose.ui.graphics.Color,
) {
    val path = Path()
    if (noteMode) {
        val halfStep = 2f.pow(1f / 24f)   // 半音的一半（倍频程因子）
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
```

- [ ] **Step 2: 实现 `app/src/main/java/com/spect/ui/WaterfallChart.kt`**

```kotlin
package com.spect.ui

import android.graphics.Bitmap
import android.graphics.Paint
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.toArgb
import com.spect.dsp.NoteBinner
import com.spect.dsp.NoteMath
import com.spect.dsp.SpectrumFrame
import kotlin.math.ln

private const val COLS = 512
private const val ROWS = 430          // 10 秒 @ ~43fps

/** 下图：瀑布图。最新帧在底部（0s），向上滚入历史（10s）。 */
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
            // 最旧的行在顶部
            System.arraycopy(r, 0, px, (ROWS - rowsBuf.size + i) * COLS, COLS)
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
        // 时间轴标签（右侧）：0s 底部，10s 顶部
        val native = drawContext.canvas.nativeCanvas
        native.drawText("0s", size.width - 56f, size.height - 10f, textPaint)
        native.drawText("5s", size.width - 56f, size.height / 2f, textPaint)
        native.drawText("10s", size.width - 64f, 32f, textPaint)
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
    val t = ((ln(freq) - ln(hz[k1])) / (ln(hz[k2]) - ln(hz[k1])))
    return db[k1] + t * (db[k2] - db[k1])
}
```

- [ ] **Step 3: 实现 `app/src/main/java/com/spect/ui/AnalyzerScreen.kt`**

```kotlin
package com.spect.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel

@Composable
fun AnalyzerScreen(vm: SpectrumViewModel = viewModel()) {
    val frame by vm.frame.collectAsState()
    val noteMode by vm.noteMode.collectAsState()

    DisposableEffect(Unit) {
        vm.start()
        onDispose { vm.stop() }
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val s = frame?.strongestNote
            Text(
                text = if (s != null) "%s · %.1f Hz".format(s.name, s.freqHz) else "—",
                style = MaterialTheme.typography.titleMedium,
            )
            TextButton(onClick = { vm.toggleMode() }) {
                Text(if (noteMode) "音高模式" else "频率模式")
            }
        }
        SpectrumChart(frame, noteMode, Modifier.fillMaxWidth().weight(1f))
        WaterfallChart(frame, noteMode, Modifier.fillMaxWidth().weight(1f))
    }
}
```

- [ ] **Step 4: 替换 `app/src/main/java/com/spect/MainActivity.kt`（权限流程）**

```kotlin
package com.spect

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.spect.ui.AnalyzerScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                var granted by remember {
                    mutableStateOf(
                        ContextCompat.checkSelfPermission(
                            this, Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                    )
                }
                val launcher = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { granted = it }

                if (granted) {
                    AnalyzerScreen()
                } else {
                    PermissionRequest(onRequest = {
                        launcher.launch(Manifest.permission.RECORD_AUDIO)
                    })
                }
            }
        }
    }
}

@Composable
private fun PermissionRequest(onRequest: () -> Unit) {
    Column(
        Modifier.fillMaxSize().padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("需要麦克风权限以进行实时频谱分析")
        Spacer(Modifier.height(16.dp))
        Button(onClick = onRequest) { Text("授予权限") }
    }
}
```

`androidx.core.content.ContextCompat` 需要 `androidx.core:core-ktx`——app/build.gradle.kts 加一行依赖：

```kotlin
implementation("androidx.core:core-ktx:1.15.0")
```

- [ ] **Step 5: 全量构建 + 全部单测**

```bash
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

Expected: `BUILD SUCCESSFUL`，全部 31 个测试通过

- [ ] **Step 6: 真机/模拟器手工验证（无设备时跳过，以 assembleDebug 为准）**

```bash
./gradlew :app:installDebug
```

验收清单：
1. 授权后上图频谱曲线随环境声实时滚动
2. 吹口哨/哼长音：上图出现尖峰，顶部显示对应音名与频率（如 `A4 · 440.0 Hz`），峰值保持线缓慢衰减
3. 下图瀑布图从底部生长、向上滚动，亮纹对应持续音
4. 点「音高模式」：两图切换为半音阶梯/格，刻度变为 C1..C8；再点切回频率模式
5. 拒绝权限：显示权限说明与重试按钮，不崩溃

- [ ] **Step 7: 提交**

```bash
git add -A
git commit -m "feat: spectrum and waterfall charts with axis mode toggle"
```

---

## Self-Review 记录

- Spec 覆盖：双分辨率 FFT ✓(Task 3/4/5)、半音分箱 ✓(Task 2)、对数 X 轴双模式 ✓(Task 7)、峰值保持 ✓(Task 6/11)、最强音高 ✓(Task 2/11)、瀑布图 10s ✓(Task 11)、权限流程 ✓(Task 11)、纯 JVM 单测 ✓(Task 2-8)
- 类型一致性：`SpectrumFrame`/`NoteEstimate` 字段、`NoteBinner.NOTE_MIN` 引用、`XAxisMapper` 构造参数在各任务间一致
- 已知取舍：低频带显示滞后 ~0.7s（多分辨率固有）；瀑布图时间轴按 43fps 标定，为近似值
