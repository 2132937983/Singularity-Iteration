# 动态声音：需要在游戏里和用耳朵确认的项目（0.1.11.453）

离线已经验证的内容见 [设计文档](../design/acoustics.md) 第 14、15 节。下面这些只能实机确认。

## 1. 自动场景

```bash
./gradlew --init-script tools/hud-capture.init.gradle runHudCapture -PsiCaptureScene=acoustics
```

会自动开一个平坦世界，走完十三步后退出，音量极低。看日志里的 `[acoustics]` 行：

| 步骤 | 应当看到 |
|---|---|
| in the hall | 4 台热力发电机，`sight` 为 1（直达；这时 `way` 是绕行的部分，为 −120），`underruns` 之后不再增加 |
| the fifth one starts / runs | 第五台（静置后才加煤）的 `run` 先小于 1，再升到 1 |
| in the office, door open | `sight` 变小，`bends` 不为 0 |
| in the office, door shut | 中高频比上一步低，低频几乎不变 |
| after a reload of the resources | 机器还在，没有 `failed`，响度约 10 秒后回到关门时的水平 |
| with earmuffs、volume 0 | `0 voices`，`mixing` 几秒内降到 6 ms/s 左右。只有主音量为 0 或暂停时才显示 `at rest` |
| volume back | 声部回来 |
| simple loops | 显示 `simple loops`，不超过 6 个 |
| among two hundred | 200 台左右，多数标 `(crowd)`；`tick` 小于 1 ms，`search` 小于 20 ms |
| the two hundred are gone | 只剩 5 台，没有拖尾 |

### 飞行与小队（2.0）

```bash
./gradlew --init-script tools/hud-capture.init.gradle runHudCapture -PsiCaptureScene=acoustics_flight
```

穿整套量子战甲，放出一架量子、一架纳米僚机，起飞、加速、电磁滑流、急刹，然后传送到几百格外，让一架的推进器一直坏着，最后在高空脱掉战甲坠落。`radio:` 行是小队说过的话。

| 步骤 | 应当看到 |
|---|---|
| the Wingmen come out | 两个机体，名字不同；`armory.launch` |
| with thrust | `quantum_flight (own)` 的 `thrust` 升到 1；巡航时没有反复的 `flight.brake` |
| slipstream | `boost` 大于 0 |
| braking | `flight.brake (own)` |
| the squad is there | 传送后两架仍在，距离几格 |
| one has lost a thruster | 约 20 秒后 `radio:` 出现“动力异常，正在脱离”，说一次 |
| falling | `radio:` 依次出现“检测到危险坠落”“已接住你” |

## 2. 设备与兼容

- [ ] 切换输出设备、插拔耳机后声音恢复
- [ ] 开关“定向音频”（HRTF）后声音恢复，方向正确
- [ ] F3+T 重载、换维度、退出再进入，没有残留的声音
- [ ] 与 Sound Physics Remastered 一起使用：是否重复加了混响或遮挡
- [ ] 与 Sodium 一起使用：放置和拆除方块后声音立即变化
- [ ] 专用服务器加客户端：状态同步正常，服务端 TPS 没有变化
- [ ] 新客户端连 447 服务器：机器仍有声音，只是没有负载和转速

## 3. 听感（戴耳机，至少一次两小时以上）

- [ ] 早晨开机：锅炉、汽轮机、加工设备依次加入，是否想站着听完
- [ ] 从大厅走进观察室关上木门：低音是否安定，不闷、不轰
- [ ] 开门、关门、拆墙：变化是否及时，有没有跳变或咔声
- [ ] 楼上听楼下：低频是否过多
- [ ] 站在几百台机器中间：是否想调低音量
- [ ] 盯着一台机器看：它是否自然地清楚起来，而不是突然变大
- [ ] 断电、堵料、正常停机：不看界面能否分辨
- [ ] 停机后的金属声：是否过密
- [ ] 露天和洞穴：有没有不该有的混响

### 飞行、小队与战斗（2.0）

- [ ] 闭上眼：能否分清电动、离子、量子背包，以及普通、纳米、量子僚机
- [ ] 自己的战甲：是否像从身体里传来；连续飞行十分钟是否疲劳
- [ ] 僚机从身边掠过、绕圈、从背后追上：方向和音高变化是否自然
- [ ] 水下、洞穴、机库出库：是否立刻听出换了地方
- [ ] 六架僚机同时开火：能否听清“检测到危险坠落”
- [ ] 通讯：一小时正常游戏后，是否觉得它话多；有没有一句是假的
- [ ] 通讯提示音在车间里够不够清楚，深夜里会不会突兀
- [ ] `wingman_voice` 打开后，朗读的语言和音量是否合适
- [ ] 点击、单次声有没有可感的延迟

### 程序化声学（0.1.11.452，全部未在游戏里验证）

先在电脑上做，不需要游戏：`./gradlew auditionAcoustics -Pcompare`，再 `./gradlew acousticLab`，进“盲听对照”。

- [ ] 盲听 `morning`、`turbine`、`crowd`、`suits`：更喜欢哪一份；乐谱有没有电子味、发虚或发硬
- [ ] 28 段短纹理（打粉、煮沸、水流）：听三分钟，能否认出重复
- [ ] 汽轮机从 12% 加到满载：不看界面能否听出来
- [ ] 打粉机换成金属锭、骨头和作物：声音是否像那种材料
- [ ] 墨脉、白弧、日蚀：闭上眼能否分清；日蚀的低频在小音箱上还剩多少
- [ ] 受损的僚机：能否从六架里听出是哪一架

然后在游戏里：

- [ ] 启动日志没有 `mio_icif` 声音文件的警告；`/si_acoustics` 没有 `failed`
- [ ] 关掉 `machine_acoustics`：机器和僚机仍有声音，响度和其他机器一致，音乐照常播放（这条路用到 `ModelledSoundMixin`）
- [ ] `/playsound mio_icif:machine.loop.saw block @s`：响一遍就结束
- [ ] 关掉 `machine_acoustics`，把“方块”音量调到 0 再调回来：机器声恢复，来回几次以后音乐仍能播放
- [ ] 装上、卸下、重载 Studio Audio Pack：声音不断、不重叠、不残留
- [ ] 装一个只含一个录音的资源包：只有那一种声音改变
- [ ] 与 Sound Physics Remastered、Sodium 一起启动，mixin 没有冲突
- [ ] 慢电脑上走进大工厂：`/si_acoustics` 的混音耗时能否稳在 25% 以下，减少实时声部时有没有可闻的变化

### 战斗、出入水、冷却（0.1.11.453，全部未在游戏里验证，也没有人听过）

先不开游戏：`./gradlew auditionAcoustics -Pscene=fight`，再 `water`、`cooling`。

- [ ] 挥臂、命中、重击：能否听出先后；拳脚和刀刃是否分得开
- [ ] 重击和下砸：打得是否够重；它已经接近总限幅，离线量过，再加 `level` 或 `duck` 都不会更突出；要让它更清楚，只能把 `crafts.json` 里僚机引擎的 `outside` 调低
- [ ] 四架以上僚机围攻：打击声会不会太密；四架时挥臂声多半被引擎盖住，是否可以接受
- [ ] 连携五声：能否听出在升高；一场长战斗后是否嫌多
- [ ] 护盾破裂和部件失效：能否分清
- [ ] 火箭在 10、40、70 格外爆炸：只有一声，没有原版爆炸叠在上面
- [ ] 俯冲入水、冲出水面：只响一次；蹚水、贴着浪飞不响；在岸上看僚机入水，声音来自水面
- [ ] 喷气背包、量子战甲、僚机起飞：现在有启动声，转速从零爬升。僚机从远处飞回来时没有
- [ ] 纳米战甲过热、日蚀食甚结束：泄压、循环、收阀，顺序和长短是否对得上画面；旁边的玩家听不到
- [ ] 展示架放上、取下，一次取下整套：各只响一声

### 机体、救援、机库、英语语音（0.1.11.454，全部未在游戏里验证，也没有人听过）

先不开游戏：`./gradlew auditionAcoustics -Pscene=damage`，再 `voices`、`radio`、`squad`。

- [ ] 僚机挨打：利刃、拳头、箭、爆炸、火、闪电能否分清；站在岩浆里不会连成一片
- [ ] 被围攻时中弹声和自己的近战声会不会混在一起
- [ ] 五种部件失效：不看卡片能否听出是哪一个
- [ ] 受损的引擎：摩擦、低鸣、颤响能否从六架里听出来；长时间飞行是否嫌烦
- [ ] 救援：接住、松钩、落地的顺序对得上画面；牵引线扯断时没有松钩声
- [ ] 击落的战甲回到机库：夹具、拆板、取件，隔 5–11 秒焊一次，修完装件、自检、松开；六个机位同时修会不会太吵
- [ ] 重新进入世界时，正在修的战甲不会从头响一遍
- [ ] 打开 `wingman_radio_voices`：四个人的声音能否分清；机号和正文之间的停顿自然；救援能打断别人；从不两个人同时说话
- [ ] 语音在车间里、六架僚机开火时是否听得清；`wingman_callout_volume` 调到 0 时完全没有声音
- [ ] 同时打开 `wingman_voice`：有录音的那句不会再被朗读一遍
- [ ] 关掉 `machine_acoustics` 再试一次语音：仍能播放，也能被打断

## 4. 可以直接调的数

| 感觉 | 改哪里 |
|---|---|
| 整体太响或太轻 | `Plant.LEVEL`（dB） |
| 大工厂或大混战太响 | `Comfort.plant()`、`Comfort.battle()` 的前两个数 |
| 墙隔得太多或太少 | `Substance.loss` 里的 0.55 |
| 混响太多 | `Room.CLARITY`、`SHORTER` |
| 楼板太响 | `Field.FLOOR_BASE`，或某类机器的 `floor` |
| 习惯得太快或太多 | `Machine.familiar` 的 38 秒；`Plant.hear` 里的 2、5、7.5 dB |
| 某台机器太突出 | `machines.json` 里的 `level` |
| 战斗时机器让得太多或太少 | `cues.json` 里的 `duck` |
| 某个动作太响或太轻 | `cues.json` 里的 `level`；自己听时另有 `own` |
| 某种机体太响或太轻 | `crafts.json` 里的 `level`；驾驶者和旁观者分别用 `inside`、`outside` |
| 通讯太响或太轻 | `cues.json` 里 `radio` 的 `level`；随环境的幅度在 `Shots` |
| 某个乐谱不像或不好听 | `acoustics/composed.json`；从录音拟合的在 `scores.json`，改完重新拟合会覆盖，不满意就从 `scores.json` 删掉它再运行 `pack.py`，会退回短纹理 |
| 实时演算太费 CPU | `Mixer.LIVE_SCORES`，以及 `measure` 里的 25% 和 20% |
| 通讯话太多 | `Radio` 里的间隔和加倍次数；`WingmanCallouts.Kind` 里每一句的分量 |
