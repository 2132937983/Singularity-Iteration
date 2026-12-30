---
navigation:
  title: "量子战甲：相干度"
  icon: mio_icif:module/item_module_phase_jump_drive
  parent: suit/index.md
  position: 3
item_ids:
  - mio_icif:module/item_quantum_bay_expander
---

# 量子战甲：相干度

量子战甲只有一个读数：**相干度**。每次行动消耗一部分，战甲再用 EU 恢复。

## 相干度

- 战甲可容纳 100 点相干度。相干电容器提高上限。
- 最后一次行动 1.5 秒后开始恢复，每秒 8 点，每点 2,500 EU。
- **退相干**：降到 0 时全部行动锁定 4 秒，运行中的力场消失。
- 会把相干度花到 0 的行动先提醒一次。缺得越多，锁得越久。

## 行动

| 行动 | 单元 | 相干度 | 冷却 |
|---|---|---|---|
| 量子跃迁 | <ItemLink id="mio_icif:module/item_module_phase_jump_drive" /> | 25 | 每次充能 2.5 秒 |
| 相位偏移 | <ItemLink id="mio_icif:module/item_module_phase_modulator" /> | 35 | 8 秒 |
| 力场展开 | <ItemLink id="mio_icif:module/item_module_deflector_mk2" /> | 15，之后每秒 10 | 6 秒 |
| 时间扭曲 | <ItemLink id="mio_icif:module/item_module_behavior_predictor_mk2" /> | 60 | 25 秒 |
| 纠缠齐射 | <ItemLink id="mio_icif:module/item_module_entanglement_relay" /> | 20 | 10 秒 |

- **量子跃迁**：瞬移到视线所指的位置，不会穿墙。等级越高，距离与充能次数越多。
- **相位偏移**：攻击、投射物与爆炸从你身上穿过。期间不能攻击或挖掘。
- **力场展开**：半径 4 格的力场罩。敌方投射物停在其中，敌对生物挡在外面。再按一次收起。
- **时间扭曲**：10 格内的敌对生物减速 70%，其投射物降到四分之一速度。首领只减一半。
- **纠缠齐射**：本维度内全部僚机在同一刻命中你的目标。

力场展开与时间扭曲需要二级。主频可以让 Mk.I 单元达到二级。

## 连击

- **量子隧穿**：跃迁后 1 秒内的相位偏移只花一半。
- **冻结齐射**：在自己的时间扭曲中齐射，同时命中最多 8 个减速的生物，伤害 1.5 倍。
- **静止弹幕**：用按键收起力场时，停在其中的投射物飞回各自的射手。

## 食甚

量子四件齐全，且胸甲装有高级推进核心或重力子壁垒时，即为日蚀战甲。

- 透支时不会立即退相干。8 秒内行动不花相干度，冷却减半，六门学科全部谐振。
- 之后退相干 12 秒。距上次开始 60 秒后才能再次进入食甚。

## 配方

<RecipesFor id="mio_icif:module/item_quantum_bay_expander" fallbackText="-" />
