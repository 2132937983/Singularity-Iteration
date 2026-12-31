# 声学实验室

不启动游戏就能听、能调、能量。播放的是游戏里同一套代码（合成、混音、传播、双耳渲染），不是另写的模拟。

## 试听

```bash
./gradlew acousticLab
```

浏览器打开 http://localhost:8452 ，只有本机能访问。用完按 Ctrl+C。

- **试验台**：选机器或飞行机体，拖动负载、转速、温度、流量、台数、距离，换房间，关门，断电。
  “游戏里的声音”和“原始录音”随时切换，响度相同。最近 30 秒可以存成 WAV。
- **盲听对照**：同一场景的两份，X 每轮随机，判断它是 A 还是 B。先渲染对照文件：

```bash
./gradlew auditionAcoustics -Pcompare
```

  全部场景约需几分钟，加 `-Pscene=turbine` 只做一个。至少判断 10 次；对 9 次以上才算听得出差别。听得出差别不等于变差，请另外记下更喜欢哪一份。
- **素材审计**：676 份原始录音逐个的时长、响度、峰值、频谱、接缝、最相像的另一份，以及它在 JAR 里变成了什么。

## 场景

`./gradlew auditionAcoustics -Pscene=<名字>` 写到 `build/acoustics/`。

| 名字 | 内容 |
|---|---|
| `morning`、`evening` | 清晨依次开机；傍晚依次停机、冷却 |
| `crowd`、`stress` | 240 台机器的大厅；300 台加 24 个飞行机体加每秒 14 发，只看数字 |
| `door`、`materials`、`flyby` | 门窗与破口；四种墙；开阔、大厅、洞穴、墙后、水下、驾驶舱 |
| `turbine`、`reactor`、`failure` | 汽轮机从冷到满载再脱扣；反应堆失去冷却泵、停堆、冷却；堵料、断电、降压、恢复 |
| `macerator` | 同一台打粉机换八种材料，超频，堵料，断电 |
| `hangar`、`suits`、`squad` | 机库着装与出击；墨脉、白弧、日蚀同一段飞行，先穿着再旁观；六架僚机，其中一架受损 |
| `fight`、`water`、`cooling` | 两架僚机近战，连携五级，破盾，击落，远近火箭；自己潜水再出水，然后在岸上看一架僚机做同样的事；食甚结束后的泄压、循环、收阀 |
| `damage`、`voices` | 一架僚机挨五种打击，五个部件逐个失效，修补，然后是机库里的维修；车间上空的四个英语声音 |
| `day`、`radio`、`longer` | 两分钟的一天；全部通讯音；五分钟普通工作，听它累不累 |

长时间稳定性：`java … Audition build/acoustics soak0 20`（`soak0` 工厂、`soak1` 僚机、`soak2` 反应堆，20 分钟游戏时间），报告坏数值、响度漂移、直流和混音线程的内存分配。

## 工具

都在这个目录，需要 Python 3 和 `numpy scipy soundfile`。

| 文件 | 作用 |
|---|---|
| `fit.py` | 把稳定的录音拟合成乐谱，写进 `acoustics/scores.json`。先 `./gradlew testClasses` |
| `pack.py` | 从 `src/studio` 生成 `src/main` 里的声音文件；英语语音降到 24 kHz（11 kHz 以上没有内容）。`--check` 只检查是否过期 |
| `audit.py` | 写 `docs/dev/resonance/audio_audit.tsv` |
| `vorbis_pack.py` | 无损缩小 ogg：解码后的每个采样不变 |
| `sound.py` | 频谱、纹理、响度、真峰值和毛病检查，其他工具共用 |

## 换一份录音，或加一台新机器

1. 录音放进 `src/studio/resources/assets/mio_icif/sounds/`，不要放进 `src/main`。
2. `python3 tools/acoustic_lab/fit.py <路径>`。总距离 4 以下可以用乐谱；录音自己前后两半之间也有 1–3。更大就不写乐谱，下一步会自动做成短纹理。
3. `python3 tools/acoustic_lab/pack.py`，再跑 `audit.py`。
4. 在试验台里切换“游戏里的声音”和“原始录音”听一遍。

没有录音也可以：在 `acoustics/composed.json` 手写一条乐谱（格式见 `dsp/Score.java`），再在 `machines.json` 里引用。
