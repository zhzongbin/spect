# Spect

Android 麦克风实时频谱分析器。

## 功能

- **上图**：当前时刻频谱曲线（Y 轴 dB），带峰值保持线（保持 0.5s 后 12dB/s 衰减）
- **下图**：10 秒瀑布图（spectrogram），最新帧在顶部、向下滚动，inferno 色表表示能量
- **共享对数频率 X 轴**（20Hz–20kHz），可切换两种模式：
  - 频率模式：Hz 刻度（20/50/100/…/20k）
  - 音高模式：按半音分箱，C1–C8 音名刻度，适合看乐音泛音结构
- 顶部实时显示最强能量对应的音名与频率（如 `A4 · 440.0 Hz`）
- 深色主题

## 技术要点

- Kotlin + Jetpack Compose，minSdk 26
- 双分辨率 FFT：低频带 8 倍抽取 + 4096 点 FFT（1.35Hz 分辨率，可分辨 C2 附近半音），高频带 4096 点 FFT，1kHz 拼接
- JTransforms 实数 FFT，Hann 窗，dBFS 归一化
- DSP 层纯 JVM 实现，31 个单元测试覆盖（分箱、抽取、FFT、流水线、峰值保持、坐标映射、色表）

## 构建

```bash
./gradlew :app:assembleDebug          # 构建 APK
./gradlew :app:testDebugUnitTest      # 单元测试
./gradlew :app:installDebug           # 安装到设备
```

需要 JDK 17+ 与 Android SDK（compileSdk 35）。

## 文档

- 设计文档：`docs/superpowers/specs/2026-08-08-spectrum-analyzer-design.md`
- 实现计划：`docs/superpowers/plans/2026-08-08-spectrum-analyzer.md`

## License

MIT
