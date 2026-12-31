# 工业模拟实验室

不启动 Minecraft，把同一件玩家任务分别按 0.1.11.454 和当前版本跑一遍。

```bash
./gradlew industrialLab
```

结果在 `build/industrial-lab/`：`index.html`（图表页，可导出 CSV / JSON）、`results.csv`、`results.json`。

| 部分 | 用的是什么 |
|---|---|
| 新版机器 | 机器类自己的常量、随模组发布的配方文件、`PowerDraw`、`Momentum`、`StandardProcessingTiming`、`MachineUpgradeStats` |
| 新版发电 | `SolarPanelBlockEntity.evaluate`、`SteamPhysics`、各发电机的常量 |
| 电网 | 游戏里的 `FairShareDistributor` 与 `DispatchRule`，每刻结算一次 |
| 旧版 | `LabMachine` / `IndustrialLab` 里写明的旧规则与旧数值（来自提交 `9051d992d`） |
| 大目标造价 | `costs.py`：从两个版本的配方文件推算，结果存 `costs.json`；改了配方后重跑 `python3 tools/industrial_lab/costs.py` |

离线近似：没有区块加载、线缆额定、爆炸和结算分窗；一段线上所有端口之间线损相同；玩家搬运不花时间；磨矿按默认硬度算；流体与原版物品不计电。
`IndustrialLabTest` 在 `test` 里跑同样的场景：任何一项变差、能量不守恒或负载挨饿都会失败。
