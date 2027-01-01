# 新增一个战甲单元（0.1.11.447 起）

体系的说明在 `docs/design/ascension.md`。一台内置单元由三张表里的条目组成，其余地方都从这三张表得出。

**1. 它是什么**：`common/suit/rule/Blueprint.java`

```java
//          编号            颜色      部位  战甲 体积 学科  EU/t 待命条件      特征        战斗 机动 工程 潜行
EMP_EMITTER("emp_emitter", 0x6FA8FF, "HC", "N", 2, VEIL, 4, Duty.HOSTILES, Trait.MK2, 6, 1, 0, 8),
```

| 栏 | 意思 |
| --- | --- |
| 部位 | `H` 头、`C` 胸、`L` 腿、`F` 靴，可以多个 |
| 战甲 | `N` 纳米、`Q` 量子、`NQ` 两者。只写 `N` 的单元装进量子甲片需要活体内衬 |
| 体积 | 运行时占用的舱容（纳米舱与内舱；在量子舱里一律占 1） |
| 待命条件 | `Duty`：周围没有它的工作对象时待命，不收电 |
| 特征 | `VISOR` 要面罩才显示，`MK2` 有 Mk.II，`STRUCTURAL` 不能收起，`UNPOWERED` 没电也工作 |
| 四个权重 | 自动编排时各方案多想要它；0 表示只在有空位时运行 |

**2. 它的数字**：`common/suit/rule/Figure.java`，每个数字一条，写三级（Mk.I、Mk.II、谐振级）和单位。逻辑里用 `Figure.X.at(等级)` 读取，等级用 `SuitModules.level(玩家, 单元)`（含主频、核心与食甚的加成）。不要在逻辑里另写数字：提示、改装台对比和手册都读这张表。

**3. 它做什么**：`common/suit/SuitModuleType.java`，写爆发技能和装在僚机上的效果：

```java
EMP_EMITTER(unit().wingman((w, k) -> { w.stagger *= 1 + 0.25F * k; w.jammer = true; })
    .burst("emp", 3, single(35, 55, 200), (p, piece, input) -> NanoBursts.emp(p, piece))),
```

`burst` 的参数：服务器配置里的名字、在能力环里的顺序、能量点与升温与冷却（刻）、动作。`k` 在 Mk.I 为 1，Mk.II 为 1.5。能装进战甲而没写僚机效果时，游戏启动就会报错。

量子行动写在 `QuantumActions.Kind`；两台单元的耦合写在 `Coupling`（谁输出、谁输入、流动的是什么），作用用 `Couplings.active(玩家, 耦合)` 判断。耦合的结果不得成为另一项耦合的输入。

物品、Mk.II 物品、创造模式栏、服务器开关、管理面板、改装台、轮盘与能力环、提示、僚机属性卡都从这三张表得出。

另外要准备的文件：

1. 四种语言的文本：名称、`.desc`（写它现在真正做什么）、`figure.mio_icif.<数字>`、`gui.mio_icif.wingman.module.<编号>`；仿照 `tools/lang_111447.py`；
2. 配方、贴图，物品标签 `mio_icif:suit_modules`，以及 `src/generated` 里的配方解锁（`runData` 生成）；
3. 手册：在 `tools/suit_manual_text.py` 的 `NOTES` 写步骤与注意，再运行 `python3 tools/suit_manual.py .`；数据表自动生成；
4. 外观：不用另做。外舱单元按占用的格数点亮甲片上的灯缝（`client/armament/Sockets`），见 [forge_kinesis.md](../design/forge_kinesis.md) 3.4。

`SuitModuleGameTests.everyUnitIsComplete` 会列出缺少的文本、配方、模型和标签；`SuitRulesTest` 检查三张表本身。

## 合并或改名一台单元

在 `rule/UnitLineage` 里加一行“旧编号 → 新编号”。旧物品保留注册、不进创造栏，读取时按新单元算；甲片在玩家身上或放进改装台、武装库时改写一次，多出来的单元退还。新单元的体积不能大于来源里最小的那台（`SuitRulesTest` 会查）。

## 附属模组

附属的单元走公共 API（`core/api/suit`），是否工作、耗电和选哪一件与内置单元用同一套规则（`SuitModules`、`UnitRef`）。附属单元的体积取 `SuitModuleTraits.latticePoints()`（在量子舱里为 1），四套方案的权重都是 1，不属于任何学科，因此没有等级。
