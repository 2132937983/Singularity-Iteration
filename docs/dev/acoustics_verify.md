# 声学系统：需要在游戏里和用耳朵确认的项目（0.1.11.448）

离线已经验证的内容见 [设计文档](../design/acoustics.md) 第 9、10 节。下面这些只能实机确认。

## 1. 自动场景

```bash
./gradlew --init-script tools/hud-capture.init.gradle runHudCapture -PsiCaptureScene=acoustics
```

会自动开一个平坦世界，走完十三步后退出，音量极低。看日志里的 `[acoustics]` 行：

| 步骤 | 应当看到 |
|---|---|
| in the hall | 4 台热力发电机，`way` 接近 0 dB，`0 underruns` |
| the fifth one starts / runs | 第五台（静置后才加煤）的 `run` 先小于 1，再升到 1 |
| in the office, door open | `sight` 变小，`bends` 不为 0 |
| in the office, door shut | 中高频比上一步低，低频几乎不变 |
| after a reload of the resources | 机器还在，没有 `failed`，响度约 10 秒后回到关门时的水平 |
| with earmuffs、volume 0 | 显示 `at rest`，混音停下 |
| volume back | 机器立刻回来 |
| simple loops | 显示 `simple loops`，不超过 6 个 |
| among two hundred | 200 台左右，多数标 `(crowd)`；`tick` 小于 1 ms，`search` 小于 20 ms |
| the two hundred are gone | 只剩 5 台，没有拖尾 |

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

## 4. 可以直接调的数

| 感觉 | 改哪里 |
|---|---|
| 整体太响或太轻 | `Plant.LEVEL`（dB） |
| 大工厂太响 | `Comfort.KNEE`、`SLOPE` |
| 墙隔得太多或太少 | `Substance.loss` 里的 0.55 |
| 混响太多 | `Room.CLARITY`、`SHORTER` |
| 楼板太响 | `Field.FLOOR_BASE`，或某类机器的 `floor` |
| 习惯得太快或太多 | `Machine.familiar` 的 38 秒；`Plant.hear` 里的 2、5、7.5 dB |
| 某台机器太突出 | `machines.json` 里的 `level` |
