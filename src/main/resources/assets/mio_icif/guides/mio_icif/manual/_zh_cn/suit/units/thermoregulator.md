---
navigation:
  title: "热调节系统"
  icon: mio_icif:module/item_module_thermoregulator
  parent: suit/index.md
  position: 30
item_ids:
  - mio_icif:module/item_module_thermoregulator
  - mio_icif:module/item_module_thermoregulator_mk2
  - mio_icif:module/item_module_heat_sink_fins
  - mio_icif:module/item_module_heat_sink_fins_mk2
---

# 热调节系统

<ItemImage id="mio_icif:module/item_module_thermoregulator" scale="3" />

## 功能

热泵与可展开的散热鳍片。
不会冻结，火焰与熔岩伤害降低。
纳米核心散热更快、热量上限更高，过热时不减速。
胸甲与护腿的上限相加。

## 数据

| 项目 | 数值 |
|---|---|
| 部位 | 胸甲 / 护腿 |
| 战甲 | 纳米，或装有活体纳米内衬的量子甲片 |
| 舱容 | 1 |
| 学科 | 壁垒 |
| 耗电 | 2 EU/t |
| 何时工作 | 战甲有热量，或身处火焰、熔岩、冰冻时 |

| 指标 | Mk.I | Mk.II | 谐振级 |
|---|---|---|---|
| 火焰伤害 | -50% | -70% | -85% |
| 熔岩伤害 | -30% | -50% | -65% |
| 散热 | ×2 | ×2.75 | ×3.25 |
| 热量上限 | 热量 +50 | 热量 +75 | 热量 +100 |
| 命中排热 | 热量 +3 | 热量 +4 | 热量 +5 |

## 耦合

- **冷辐射** （光学迷彩）：光学迷彩的升温减少 30%。

## 注意

- 胸甲与护腿上的热量上限相加。其余效果只算一次。
- 用有电的武器近战命中时，热量随刀刃排出，每秒最多两次。其他模组的武器也算。

## 看得到的样子

- 热量超过 40% 时鳍片展开，由橙转红。单元挡下火焰或熔岩时，胸口喷出蒸汽。

## 旧单元

这个单元包含 <ItemLink id="mio_icif:module/item_module_heat_sink_fins" /> 的全部功能。
旧物品仍可直接装入，装上就是这个单元。也可以单独合成，换成新物品。

## 配方

<RecipesFor id="mio_icif:module/item_module_thermoregulator" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_thermoregulator_mk2" fallbackText="-" />
