# 工业声学：录音需求清单（给 Codex）

系统在分支 `feat/acoustics`，设计见 [acoustics.md](acoustics.md)。Claude 负责系统，Codex 负责全部录音。
系统现在用已有录音运行，任何一批交付都能单独替换，不必等齐。

**先做 A 批和 B 批。** 它们决定日常听感和最重要的“早晨开机”场景。

## 1. 系统已经会做的，录音里不要做

| 系统负责 | 所以录音要 |
|---|---|
| 距离、方向、遮挡、门窗、隔壁房间 | 干声，单声道，**不带混响、不带空气感** |
| 房间混响 | 同上 |
| 启动、停机、转速变化（改播放速度和高频） | 只录**稳定满速**，不带起停、不带淡入淡出 |
| 负载大小、过热、流量（改分层音量） | 每层只录一种声源，不要混在一起 |
| 响度统一 | 响度随意，峰值不超过 −3 dBFS 即可 |
| 循环接缝、随机跳转 | 首尾自然衔接即可，不必做复杂循环 |
| 每台机器的细微差别、几十台相加 | 不要做变体、不要做“一群机器” |
| 长时间后退到背景 | 不要为了耐听而压得很闷 |

**不需要的文件类型：** 近/中/远分层、环境层、群体层、startup、shutdown、每次加工响一次的进料出料声、“旧机器记忆”变体。

## 2. 技术要求

| 项 | 循环 | 单次事件 |
|---|---|---|
| 格式 | OGG Vorbis，单声道，48 kHz，质量 5–6 | 同左 |
| 长度 | **24–40 s**（最低 20 s） | 0.3–2 s，尾音自然结束 |
| 峰值 | ≤ −3 dBFS | ≤ −3 dBFS |
| 尖锐度 | **≤ 0.14**（体检表的 `sharpness`） | ≤ 0.2 |
| 低切 | 30 Hz 以下切掉，无直流 | 同左 |
| 突出事件 | 不要有能被记住的单个声音，例如一声明显的“咔” | 只含一个事件 |

内容要求：

1. **节拍要准。** 有冲程的机器在整个文件里保持同一周期，误差小于 10 ms。系统会检测周期，只按整数个冲程跳转。
2. **纹理要变。** 24 秒内质感持续有细微变化，不能是 2 秒素材复制出来的。
3. **基音统一。** 有音高的持续声，基音取 50 Hz 的简单比例，误差不超过 ±0.3%：
   `50、66.7、75、100、125、133.3、150、166.7、200、225、250、300、400 Hz`。
   现有录音的基音有 58、62、92、105、113、118、146、176、221 Hz 等，放在一起会互相“拍”，听着发毛。统一后，一个大厅合起来是一个和弦。
   这也有现实依据：同一电网上的电机锁在同一个频率上。
4. **不要纯音哨声。** 600 Hz 以上不要有长时间突出的单一频率。
5. **不使用 IC2 或其他模组、游戏的素材。** 用户很喜欢 IC2 质量生成机那种低沉的脉动嗡鸣，可以参考感觉，不能取样。

## 3. 四个技术时代的音色

玩家应当闭着眼也知道自己站在哪个时代。

| 时代 | 机器 | 音色 |
|---|---|---|
| 蒸汽与机械 | 锅炉、汽轮机、斯特林、水轮、打粉、压缩 | 铸铁、油、皮带、蒸汽。主体在 60–400 Hz，瞬态圆润 |
| 电气 | 变压器、电动机、电炉、感应炉、车床 | 100 Hz 及其倍频的嗡鸣，紧密的轴承声，接触器 |
| 石化 | 精炼、蒸馏、泵、管道、储罐 | 液体在金属里流动，燃烧器的低吼，少量气泡 |
| 量子 | 物质生成、分子重组、聚变、传送 | 安静、低频、缓慢脉动。只有约 15% 的“非现实”成分，不要合成器音色和扫频 |

## 4. 交付方式

1. 从 `feat/acoustics` 切分支 `art/acoustics-<批次>`，例如 `art/acoustics-a`。
2. 替换类：直接覆盖同名 ogg，其他都不用改。
3. 新增类：ogg 放到事件名对应的路径。事件 `machine.steam.rotor` 对应 `sounds/machine/steam/rotor.ogg`。在 `sounds.json` 加条目，字幕键沿用表里写的已有键。写着“N 个文件”的是一个事件配多个文件，每次随机选一个，照 `machine.workshop.expand` 的写法。
4. 可以改 `assets/mio_icif/acoustics/machines.json` 里对应机器的 `layers` 和 `gain`，在报告里写明改了哪些。不改 `blocks`、`body`、`reach`。
5. 自查，不需要启动游戏：

```bash
./gradlew auditionAcoustics -Pscene=recordings
```

输出 `build/acoustics/recordings.tsv`。交付的文件 `remarks` 一栏应为空。含义：`short` 短于 12 s；`repeats` 找不到足够的跳转点；`sharp` 太尖；`quiet`、`hot` 响度离谱。

```bash
./gradlew auditionAcoustics -Pscene=morning
```

输出双耳 WAV，戴耳机听自己的声音在厂房里的样子。场景名：`morning`、`evening`、`door`、`macerator`、`materials`、`crowd`。

6. 报告写三件事：交了什么；和本清单不同的地方；自己不满意的地方。

## 5. A 批：替换最刺耳、最短的循环

文件名不变，系统不用改。按优先级排列。数值是现在的体检结果。

| 事件 `machine.loop.` | 现在的问题 | 目标 |
|---|---|---|
| `extractor` | 尖锐 0.571，低频 0%，8 s | 活塞挤压湿物料：低沉的液压推压加轻微的水声，周期 1.5 s，低频占 40% 以上 |
| `kinetic_gen` | 尖锐 0.525，低频 2%，8 s | 大直径发电机：100 Hz 嗡鸣加平稳的轴承滚动，低频 50% 以上 |
| `drill` | 尖锐 0.415，低频 5%，8 s | 钻杆在岩石里低速转动：沉、有颗粒、偶有应力松动，低频 50% |
| `stirling` | 尖锐 0.415，低频 0%，10 s | 热气机的柔和往复：两拍一组，周期 0.6 s，轻的活塞与连杆声 |
| `batch_crafter` | 尖锐 0.415，低频 0%，10 s | 精密装配机：短促的伺服与气动夹爪，周期 2 s，圆润，不要金属敲击 |
| `distiller` | 尖锐 0.404，响度 −34 | 缓慢沸腾和滴落，铜质容器的共鸣，非常安静 |
| `recycler` | 尖锐 0.355，10 s | 双轴撕碎机：低速咬合，周期 1.36 s，碎料声圆而厚 |
| `washer` | 尖锐 0.367，8 s | 滚筒加水流：周期 0.6 s，水声为主，低频 40% |
| `fluid_valve` | 尖锐 0.359，响度 −36 | 阀内节流的轻微水流，不要嘶声 |
| `lathe` | 尖锐 0.319，低频 2%，8 s | 主轴平稳转动加连续切屑，切屑声在 1–2 kHz，不刺耳 |
| `electric_heater` | 尖锐 0.270，低频 3% | 电热丝：100 Hz 轻嗡加热空气流动 |
| `induction_furnace` | 尖锐 0.259，8 s | 中频感应：150 Hz 基音的厚实嗡鸣，熔池的轻微翻动，不要啸叫 |
| `canner` | 尖锐 0.239，8 s | 灌装线：周期 1 s 的柔和灌注加压盖 |
| `electrolyzer` | 尖锐 0.201，跳转点 0 | 细密的气泡加 100 Hz 整流嗡鸣 |
| `crop_matron` | 尖锐 0.176，10 s | 喷淋与小电机，安静，户外感 |
| `steam_turbine` | 尖锐 0.145 | 见 B 批，由分层代替 |
| `fluid` | 只有 2 s | 冷凝器：蒸汽变水，向下流动的水帘 |
| `blast_furnace` | 只有 8 s，很好听 | 同样的感觉，加长到 30 s 以上 |
| `matter_fab` | 只有 8 s，用户很喜欢 | **保持 1.00 s 的脉动和低频特征**，加长到 30 s，脉动之间有细微差别 |

第二梯队：音色没有问题，只是短，原样加长到 24 s 以上即可。
`pump`、`saw`、`refinery`、`servo`、`electric_motor`、`combustion_heat`、`item_burner`、`geothermal`、`heat_exchanger`、`fermenter`、`coolant_injector`、`magnetizer`、`tesla`、`charger`、`wireless_node`、`geomagnetic`、`rtg`、`replicator`、`scanner`、`pattern_storage`、`molecular`、`neutron`、`teleporter`、`chunk_loader`、`terraformer`、`quantum_station`。

`compressor`、`macerator`、`metal_former`、`centrifuge` 四个旧循环只在系统关闭时使用，**不用做**。

## 6. B 批：早晨开机

用户最喜欢的场景：锅炉升温，蒸汽进管，汽轮机慢慢转起来，加工设备陆续加入。走过汽机房、加工大厅、管廊，上楼进观察室，关上木门，隔着玻璃听工厂平稳的低音。

“驱动”是系统控制这一层音量的量。“就绪”表示服务端已经提供这个量，录音一到就能用。

| 新事件 | 机器 | 驱动 | 内容 | 状态 |
|---|---|---|---|---|
| `machine.steam.rotor` | 汽轮机 | `speed` | 重型转子和轴承，基音 50 Hz，有重量的平稳滚动。从 1/3 速度放到全速都要好听 | 就绪 |
| `machine.steam.generator` | 汽轮机 | `load` | 发电机带载的 100 Hz 嗡鸣，负载越大越厚 | 就绪 |
| `machine.steam.admission` | 汽轮机 | `load` | 蒸汽进入叶栅的宽带气流，主体 300–1500 Hz，柔和 | 就绪 |
| `machine.steam.vent` | 汽轮机排汽 | `flow` | 大口径排汽，低而宽，不是嘶声。替换 `workshop.exhaust` | 就绪 |
| `machine.boiler.fire` | 锅炉 | `load` | 炉膛燃烧的低吼，偶有轻微起伏 | 就绪 |
| `machine.boiler.water` | 锅炉 | `heat` | 水从微响到沸腾的翻滚，厚壁容器内的闷响。只录满沸，系统负责由小变大 | 就绪 |
| `machine.boiler.drum` | 锅炉 | `flow` | 汽包与主汽管的压力流动 | 就绪 |
| `machine.stirling.piston` | 斯特林 | `speed` | 活塞与连杆，周期 0.6 s | 就绪 |
| `machine.stirling.burner` | 斯特林 | `heat` | 热端的小火焰 | 就绪 |
| `machine.tick.heavy`（4 个文件） | 锅炉、汽轮机、高炉 | 事件 `cool`、`warm` | 厚铸铁的热胀冷缩：低沉的单声“嗒”或“咚”，0.3–1 s，四个互不相同 | 就绪 |
| `machine.tick.sheet`（4 个文件） | 电炉、加热器、斯特林 | 同上 | 薄钢板的轻“叮”“嗒”，0.2–0.6 s，偏软 | 就绪 |

字幕键：转子、发电机、进汽用 `mio_icif.subtitle.machine.loop.steam_turbine`；锅炉三层用 `…machine.loop.steam_boiler`；斯特林用 `…machine.loop.stirling`；热胀冷缩用 `…machine.workshop.expand` 和 `…contract`。

验收：在 `morning` 场景里，汽轮机起转的 9 秒应当让人想站着听完；`evening` 停机后的“嗒”声稀疏、不规则、令人安心。

## 7. C 批：加工机器分层

原则：**空转层**告诉玩家机器通着电，**加工层**告诉玩家正在干活、干的是什么。每台两层，不超过三层。

| 机器 | 空转层（驱动 `run`） | 加工层（驱动 `load`） | 材料变化 | 状态 |
|---|---|---|---|---|
| 打粉机 | `macerator.rotor` 已有，满意 | 5 组物料已有 | `grind_crystal` 尖锐 0.408，**重做**：玻璃质的细碎声，但主体降到 2 kHz 以下 | 就绪 |
| 压缩机 | `workshop.pump` 已有 | `workshop.press` 只有 6.4 s，加长 | 无 | 就绪 |
| 离心机 | `workshop.spindle` 已有 | `workshop.separate` 只有 8.4 s，加长 | 无 | 就绪 |
| 金属成型机 | `workshop.belt` 只有 5.8 s，加长 | `roll` 好；`cut` 8.4 s、`extrude` 9.1 s，加长 | 三种模式 | 就绪 |
| 提取机 | `machine.extractor.motor` | `machine.extractor.squeeze` | 无 | 改 `machines.json` 即可 |
| 回收机 | `machine.recycler.shafts` | `machine.recycler.shred` | 无 | 同上 |
| 洗矿机 | `machine.washer.drum` | `machine.washer.water` | 无 | 同上 |
| 锯 | `machine.saw.blade` 空转 | `machine.saw.cut` 切木 | 无 | 同上 |
| 电炉 | `machine.furnace.coil` 100 Hz 轻嗡 | `machine.furnace.heat` 热空气，驱动用 `run` | 无 | 同上 |
| 感应炉 | `machine.induction.inverter` | `machine.induction.melt`，驱动 `heat` | 无 | 同上 |
| 高炉 | `machine.blast.blower` 鼓风 | `machine.blast.hearth` 炉缸，驱动 `heat` | 无 | 同上 |
| 钻机 | `machine.drill.motor` | `machine.drill.stone`、`machine.drill.soil`、`machine.drill.deep`、`machine.drill.ore` | 岩石、泥土、深板岩、矿物，按此顺序 | 就绪，改 `machines.json` 即可 |

字幕键沿用各机器的 `mio_icif.subtitle.machine.loop.<机器>`。

## 8. D 批：事件声

事件声响得少，但每一次都带信息，所以要一听就懂、不吓人。

| 新事件 | 何时响 | 内容 |
|---|---|---|
| `machine.stop.power_small`、`_large` | 断电 | 接触器释放：小型机器一声轻“嗒”，大型机器一声带铁芯余振的“咚”。替换 `workshop.release` |
| `machine.stop.jam`（3 个文件） | 产物放不下 | 机构被顶住的闷响加短促停转，0.6–1.2 s。替换 `workshop.jam`（尖锐 0.366） |
| `machine.start.contactor`（3 个文件） | 通电开始工作 | 接触器吸合，0.2 s，圆润 |
| `machine.complete` | 一批完成（同名替换） | 现在的提示音多台同时响时刺耳。要一声低的、木质或小铜钟质感的提示，基音 300 或 400 Hz，1 s 内消失，十台先后响起也不烦 |
| `machine.workshop.crank` | 摇动手摇发电机 | 已有，可用，棘轮感再清楚些更好 |

## 9. E 批：电气、石化、量子

| 新事件 | 机器 | 内容 |
|---|---|---|
| `machine.loop.transformer`（同名替换可选） | 变压器 | 现有的已经合格：100 Hz，36 s |
| `machine.power.busbar` | 大型储能端口 | 比变压器更低更厚，50 Hz 加 100 Hz，像大电流通过母排 |
| `machine.fusion.magnet` | 聚变 | 超导磁体的低沉恒定嗡鸣，50 Hz，驱动 `run` |
| `machine.fusion.plasma` | 聚变 | 等离子体：低频翻滚加极轻的闪烁，驱动 `load`。这是全模组最有份量的声音，要让人敬畏但能久听 |
| `machine.reactor.core` | 核反应堆 | 水下的低沉嗡鸣，驱动 `run` |
| `machine.reactor.coolant` | 核反应堆 | 大流量冷却水，驱动 `flow` |
| `machine.refinery.burner` | 精炼塔 | 加热炉的低吼 |
| `machine.refinery.column` | 精炼塔 | 塔内液体逐层下落 |
| `machine.pump.motor`、`machine.pump.impeller` | 泵 | 电机；叶轮带水 |

以上除泵和精炼塔外，信号都已就绪。泵和精炼塔只有开关信号，两层都用 `run`。

## 10. F 批：僚机与战甲（0.1.11.450）

这些事件都已接好、都有字幕，现在各用一段已有录音占位，单独替换任何一个都行。**它们走原版声音引擎，不进建筑混音器**：
距离衰减由游戏负责，录音照旧要干声、单声道、不带混响。

| 事件 | 类型 | 何时响 | 系统已经会做的 | 现在的占位 | 要什么 |
|---|---|---|---|---|---|
| `wingman.drive` | 循环 | 每架飞行中的僚机 | 音高随速度、负载、多普勒变；受损时断续；击落后转速下降直至熄灭 | 原版信标嗡鸣 | 稳定满速的磁悬推进：100 Hz 附近的干净底音加一层细的高频啸声，六架同时在场不糊成一片 |
| `wingman.fall` | 循环 | 引擎熄火后坠落 | 音量与音高随下落速度变 | `maneuver_wind` | 气流冲过空壳战甲的风声，带一点松动金属片的颤响 |
| `wingman.line` | 循环 | 牵引另一架时 | 音高随上升变 | 原版信标嗡鸣升调 | 绷紧的缆绳加电磁约束：低沉的弦振，不要激光声 |
| `wingman.charge` | 循环 | 给队友或主人供能 | 只有音量淡入淡出 | `sfx_loop_charger` | 比充电座更轻，像两件外壳之间的稳定电流 |
| `wingman.catch` | 单次 | 接住坠落的同伴或主人 | 无 | `sfx_armory_latch` 降调 | 两具战甲撞上再扣住：一声有重量的闷撞，随后卡扣锁死，0.5–0.8 s |
| `wingman.restart` | 单次 | 被接住的机体重新点火 | 无 | `sfx_suit_visor_boot` 降调 | 第一下没点着，第二下转起来，1–1.6 s |
| `wingman.part_fails` | 单次，3 个文件 | 某个部件失效的那一刻 | 音高随机 ±5 % | `sfx_core_discharge` | 短促电弧加金属脱落，0.4–0.8 s，不要爆炸 |
| `wingman.radio` | 单次 | 普通通讯 | 同时多条只响一次；独立音量 | 原版音符盒风铃 | 对讲机开讲音，极短，0.15 s，圆润 |
| `wingman.radio_urgent` | 单次 | 呼救、被击落 | 同上 | 原版音符盒叮声 | 同一台对讲机的双响，比普通的亮，但不刺耳 |

还缺事件、等有录音再接的：编队从头顶高速掠过、机库出库轨道推送、外圈放哨转身时的伺服声。它们现在分别借用
`wingman.drive` 的多普勒、`armory.launch` 和无声。

## 11. 先后与数量

| 批次 | 内容 | 文件数 |
|---|---|---:|
| A | 替换刺耳和过短的循环 | 18 个必做，26 个加长 |
| B | 早晨开机 | 17 |
| C | 加工分层 | 25 |
| D | 事件声 | 10 |
| E | 电气、石化、量子 | 10 |
| F | 僚机与战甲 | 11 |

每批交付后由 Claude 接入，渲染新旧对比，再交用户试听。
