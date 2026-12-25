# NEXUS：全域交互与规格统一（任务记录，0.1.11.446 起）

依据：`C:\Users\21329\Downloads\UI.txt`，2026-12-24 由用户交付，授权自行设计并实施到完成。
**本任务严禁启动游戏**：不得运行 runClient、runServer、任何 GameTestServer，也不得在游戏内截图。只做编译、JUnit、架构检查、离线预览与静态分析。需要实机确认的内容必须标注，不得虚构。
不提交、不暂存；改动留给用户审阅。

## 已经定型、不推翻的东西

* 原版容器外框（`VanillaFrame`）、槽位与机器图融合（`MergedSlots`、`MachineArt`）、深色屏幕（`DspUi`、`ShellUi`）、四种状态色（`SiGuiTheme`）。出处：`docs/gui_processing_machines.md` 与用户以往的确认。
* 菜单读数清单（`MachineMenu`）与样本 `golden/menus.snbt`。
* 相干场（面甲、战甲）与谐振腔（武装库、机库）的语言。

## 状态

| 阶段 | 内容 | 状态 | 记录 |
|---|---|---|---|
| 0 | 审查：数值与单位、状态与诊断、交互、提示、设置与批量、手册与查看器 | 完成 | `ledger.md` |
| 1 | 离线预览平台（真实界面类，不开游戏） | 完成 | `tools/nexus/README.md` |
| 2 | 计量（单位、格式、解析）统一到一处 | 完成 | `units.md` |
| 3 | 机器诊断：服务端一个模型，界面、Jade、终端共用 | 完成 | `developer-guide.md` 第 1 节 |
| 4 | 交互规范与公共控件，逐界面迁移，键盘可达 | 完成 | `interaction.md`、`design-system.md` |
| 5 | 设置复制与批量管理 | 完成 | `developer-guide.md` 第 1 节 |
| 6 | 物品提示、手册、多方块建造辅助 | 完成 | `coverage.md` |
| 7 | 验证、自审、变更日志、版本号 | 完成（离线部分） | `CHANGELOG.md` 0.1.11.446 |
| 8 | 实机确认 | 未做：本任务禁止启动游戏 | `coverage.md`“等待实机确认” |
