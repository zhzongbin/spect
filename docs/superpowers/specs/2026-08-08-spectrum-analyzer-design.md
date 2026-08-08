# 实时频谱分析仪 设计文档

日期：2026-08-08
平台：Android（Kotlin + Jetpack Compose）

## 目标

安卓麦克风实时频谱分析软件。主界面上下两张共用 X 轴（频率）的图表：

- **上图**：当前时刻的频谱曲线，Y 轴 dB，叠加峰值保持线
- **下图**：瀑布图（spectrogram），Y 轴为距离当前时刻的时间（秒），颜色亮度代表能量高低
- X 轴可切换**频率模式**与**音高模式**；两种模式均为对数频率映射
- 顶部显示最强能量对应的音名与频率

## 已确认的决策

| 项 | 决策 |
|---|---|
| 技术栈 | Kotlin + Jetpack Compose |
| X 轴 | 两种模式都是对数映射；频率模式标 Hz，音高模式标音名 |
| 音高模式数据 | 按半音分箱（每半音一格，同半音内能量取最大值） |
| FFT | 动态多分辨率（双带：低频带大 FFT + 高频带小 FFT） |
| 瀑布图历史 | 最近 10 秒，最新帧在底部 |
| 附加功能 | 峰值保持线、最强音高显示（无暂停、dB 量程调节等） |
| 低音频响 | 保证到 C2（65Hz）附近；C1 以下不承诺分辨 |

## 架构

### 数据流水线（三段，线程隔离）

```
AudioRecord (采集线程, 44.1kHz mono PCM16)
   → 无锁环形队列
   → DspEngine (DSP 协程: 双分辨率 FFT, 幅度→dB, 音符分箱)
   → StateFlow<SpectrumFrame> (~43 帧/秒)
   → Compose UI (重绘)
```

采集线程只负责读 AudioRecord 并写入环形队列，不做任何计算；DSP 协程从队列取数据做全部信号处理；UI 只消费 `StateFlow<SpectrumFrame>`。

### 双分辨率 DSP

- **高频带**：44.1kHz 直接 4096 点 FFT（Hann 窗，hop 1024），负责 ≥1kHz，分辨率 ~10.8Hz
- **低频带**：8 倍抽取（44.1k → 5.5125kHz，抗混叠低通后抽取），4096 点 FFT → 1.35Hz 分辨率，负责 <1kHz；可分辨 C2 附近相邻半音
- **拼接**：1kHz 交叉。低频带 Nyquist 富余到 2.7kHz，重叠区（1k–2.7k）弃用高频带数据，统一用低频带结果，避免两带过渡处的幅度不一致
- **dB 转换**：幅度 → dBFS，`20*log10(mag / fullScale)`，下限截断到 -100dB
- **帧率**：hop 1024 @ 44.1kHz ≈ 43 帧/秒

### 音符分箱

- 半音编号：`n = 12*log2(f/440) + 69`（MIDI 惯例，A4=69）
- 每个 FFT bin 映射到最近半音；同一半音内多个 bin 取**最大值**（峰值惯例，避免平均抹掉尖峰）
- 显示范围固定为 MIDI 24（C1, ~33Hz）至 108（C8, ~4.2kHz），共 85 格，每半音一格；低于 C2 的格子因物理分辨率限制只做参考显示

### X 轴映射（`XAxisMapper`，两图共用）

- 对数映射：`x = width * (log(f) - log(fMin)) / (log(fMax) - log(fMin))`，fMin=20Hz，fMax=20kHz
- 频率模式：刻度标签 20/50/100/200/500/1k/2k/5k/10k/20k Hz
- 音高模式：每八度一条网格线 + 音名标签（C1…C8）

### 图表渲染

- **SpectrumChart（上图）**：Compose Canvas，当前帧 dB 折线；峰值保持：两个独立 `PeakHold` 实例分别作用于 `freqDb` 与 `noteDb`，随 X 轴模式切换显示对应的那条；每 bin 保持 0.5 秒后以 12dB/s 衰减；Y 轴固定 -100~0 dBFS
- **WaterfallChart（下图）**：方案 A —— Compose Canvas + Bitmap 滚动。每帧新频谱转换为一行颜色（能量→inferno 风格 256 色 LUT），位图内容上移一行，新行画在**底部**；ping-pong 双位图避免拷贝开销。10 秒 × 43fps ≈ 430 行，按画布高度缩放绘制
- **最强音高显示**：从分箱数据取能量最大的半音 → 音名 + 该 bin 内插值后的精确频率（如 `A4 · 440Hz`）；低于噪声门限（-80dB）时显示 `—`

### 模块边界（各自可独立单测）

| 模块 | 职责 | 依赖 |
|---|---|---|
| `audio/AudioCapture` | AudioRecord 采集，吐 PCM ShortArray 块 | Android 权限 |
| `dsp/Decimator` | 抗混叠 FIR + 8 倍抽取 | 无 |
| `dsp/FftAnalyzer` | Hann 窗 + FFT + 幅度→dB | JTransforms |
| `dsp/NoteBinner` | 频率↔半音映射、分箱、最强音估计 | 无（纯数学） |
| `dsp/SpectrumPipeline` | 双带调度、拼接，产 `SpectrumFrame` | 以上三者 |
| `dsp/PeakHold` | 峰值保持/衰减 | 无 |
| `ui/XAxisMapper` | 对数 X 映射 + 刻度计算（频率/音高两种模式） | 无（纯数学） |
| `ui/SpectrumChart` | 上图 Canvas | SpectrumFrame |
| `ui/WaterfallChart` | 下图 Canvas + Bitmap 滚动 | SpectrumFrame |
| `ui/ColorMap` | dB → 颜色 LUT | 无 |

`SpectrumFrame` 定义：

```kotlin
class SpectrumFrame(
    val freqDb: FloatArray,    // 拼接后的全频带 dB 值（对齐到 FFT bin 频率）
    val binHz: FloatArray,     // 每个 bin 的中心频率（不等间距，低密高疏）
    val noteDb: FloatArray,    // 每半音一格的 dB（索引 = MIDI 半音编号 - noteMin）
    val strongestNote: NoteEstimate?,  // 最强音高；低于门限为 null
)

class NoteEstimate(
    val midi: Int,       // 半音编号（69 = A4）
    val name: String,    // "A4"
    val freqHz: Float,   // 插值后的精确频率
)
```

### 错误处理

- `RECORD_AUDIO` 权限：启动时请求；拒绝则显示权限说明页 + 重试按钮，不进入主界面
- AudioRecord 初始化失败（设备被占用等）：提示并可重试
- 采集线程溢出（DSP 跟不上）：环形队列丢旧帧保新帧，不阻塞采集线程
- 权限在运行中被系统回收/麦克风被抢占：AudioRecord 读失败 → 停止流水线并提示

### 测试

- 纯 Kotlin 单元测试（不依赖 Android 运行时）：
  - `NoteBinner`：已知频率→半音映射（440→A4、261.6→C4）、分箱取最大值、最强音估计
  - `Decimator`：抽取后采样率/长度、抗混叠（高频分量被抑制）
  - `FftAnalyzer`：合成正弦 → 峰值 bin 与幅度 dB 正确
  - `SpectrumPipeline`：双正弦（一高一低）→ 拼接结果两个峰都在正确位置
  - `XAxisMapper`：对数映射端点、中点；两种模式刻度位置
  - `PeakHold`：峰值保持时长与衰减斜率
- UI 不写自动化测试，手工验证

### 技术依赖

- JTransforms（纯 JVM FFT）
- Kotlinx Coroutines
- Jetpack Compose（Material3）
- 权限：仅 `RECORD_AUDIO`
- minSdk 26，targetSdk 最新

### 明确不做（YAGNI）

- 暂停/继续、dB 量程调节、录音/导出、多窗口函数切换、A 加权、校准
- 音高模式与频率模式之外的第三种显示
- 横屏特殊布局（仅竖屏）
