# 新增一个战甲模块（0.1.11.416 起）

一个内置模块的全部设定写在 `common/suit/SuitModuleType.java` 的一条里：

```java
JAMMER(unit("jammer", 0xE040FB, HEAD)                 // 编号、颜色、能装的部位
    .nano(2).drain(4).mk2()                           // 纳米战甲专用，2 点晶格；4 EU/t；有 Mk.II
    .wingman((w, k) -> w.jammer = true)),             // 装在僚机上的效果（k：Mk.I 为 1，Mk.II 为 1.5）
```

| 写法 | 意思 |
| --- | --- |
| 不写 `.nano` / `.shared` | 量子战甲专用 |
| `.shared(点数)` | 两种战甲通用 |
| `.visor()` | 传感器，要戴战甲头盔才显示 |
| `.alwaysOn()` | 装上就工作，没有开关 |
| `.unpowered()` | 战甲没电也工作 |
| `.bandwidth(QB)` | 占用的算力；能装进量子战甲的模块必须写，0 也要写 |
| `.burst(配置名, 按键顺序, 消耗, 动作)` | 爆发技能 |

没写算力或僚机效果时，游戏启动就会报错。物品、Mk.II 物品、创造模式栏、服务器配置里的开关、装备控制台开关、提示文字里的分类和爆发消耗都从这一条得出。

量子行动（按键技能）写在 `QuantumActions.Kind`，两个模块的协同写在 `QuantumSynergy`。

另外要准备的文件：

1. 四种语言的文本：名称、`.desc`、`.desc.mk2`、`gui.mio_icif.wingman.module.<编号>`，纳米模块还有配置项的文本；
2. 配方、贴图，以及物品标签 `mio_icif:suit_modules`；模型由 `runData` 生成。

`SuitModuleGameTests.everyUnitIsComplete` 会列出缺少的文本、配方、模型和标签。

附属模组的模块走公共 API（`SuitModuleRegistry`），见 `docs/core_addon_guide.md`；是否工作、耗电和选哪一件，与内置模块用同一套规则（`SuitModules`、`UnitRef`）。
