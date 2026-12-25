---
navigation:
  title: "反应堆元件"
  icon: mio_icif:reactor/item_reactor_golden_vent
  parent: generators.md
  position: 22
item_ids:
  - mio_icif:reactor/item_reactor_uranium_simple
  - mio_icif:reactor/item_reactor_uranium_dual
  - mio_icif:reactor/item_reactor_uranium_quad
  - mio_icif:reactor/item_reactor_mox_simple
  - mio_icif:reactor/item_reactor_mox_dual
  - mio_icif:reactor/item_reactor_mox_quad
  - mio_icif:reactor/item_reactor_proton_simple
  - mio_icif:reactor/item_reactor_proton_dual
  - mio_icif:reactor/item_reactor_proton_quad
  - mio_icif:reactor/item_reactor_proton_octuple
  - mio_icif:reactor/item_reactor_vent
  - mio_icif:reactor/item_reactor_vent_core
  - mio_icif:reactor/item_reactor_golden_vent
  - mio_icif:reactor/item_reactor_diamond_vent
  - mio_icif:reactor/item_reactor_iridium_vent
  - mio_icif:reactor/item_reactor_iridium_oc_vent
  - mio_icif:reactor/item_reactor_vent_spread
  - mio_icif:reactor/item_reactor_steam_vent
  - mio_icif:reactor/item_reactor_steam_vent_core
  - mio_icif:reactor/item_reactor_steam_vent_overclocked
  - mio_icif:reactor/item_reactor_steam_vent_advanced
  - mio_icif:reactor/item_reactor_heat_switch
  - mio_icif:reactor/item_reactor_heat_switch_core
  - mio_icif:reactor/item_reactor_heat_switch_spread
  - mio_icif:reactor/item_reactor_diamond_heat_switch
  - mio_icif:reactor/item_reactor_collant_simple
  - mio_icif:reactor/item_reactor_collant_triple
  - mio_icif:reactor/item_reactor_coolant_six
  - mio_icif:reactor/item_reactor_condensator
  - mio_icif:reactor/item_reactor_condensator_lap
  - mio_icif:reactor/item_reactor_heatpack
  - mio_icif:reactor/item_reactor_plate
  - mio_icif:reactor/item_reactor_heat_plate
  - mio_icif:reactor/item_reactor_explosive_plate
  - mio_icif:reactor/item_reactor_reflector
  - mio_icif:reactor/item_reactor_thick_reflector
  - mio_icif:reactor/item_reactor_iridium_reflector
---

# 反应堆元件

<Row>
  <ItemImage id="mio_icif:reactor/item_reactor_uranium_quad" scale="3" />
  <ItemImage id="mio_icif:reactor/item_reactor_golden_vent" scale="3" />
  <ItemImage id="mio_icif:reactor/item_reactor_diamond_heat_switch" scale="3" />
  <ItemImage id="mio_icif:reactor/item_reactor_coolant_six" scale="3" />
  <ItemImage id="mio_icif:reactor/item_reactor_reflector" scale="3" />
  <ItemImage id="mio_icif:reactor/item_reactor_plate" scale="3" />
</Row>

燃料棒和元件放进<ItemLink id="mio_icif:generator/block_nuclear_reactor_generator" />与<ItemLink id="mio_icif:generator/block_steam_reactor" />的槽位。
反应堆每秒计算一个周期。HU 是热量单位。
建造之前先在[核反应堆模拟器](reactor_simulator.md)里试一遍布局：它用的是同一套规则。

## 各类元件怎样配合

1. 燃料棒每个周期产生 EU 和热量。
2. 燃料棒把热量平均分给紧邻（左、右、上、下）的、能储热的元件：散热片、热交换器、冷却单元和冷凝模块。
3. 旁边没有这样的元件时，热量全部进入反应堆的堆壳。
4. 散热片把热量排出反应堆。只有这才是真正的冷却。
5. 热交换器在元件和堆壳之间搬运热量，自身不排走热量。
6. 冷却单元和冷凝模块只储存热量，只能争取时间。

散热片排走的热量不少于燃料棒产生的热量，并且每个元件都不超过自己的热容量，布局才稳定。

> **警告：** 元件的热量超过热容量就会熔毁，元件连同里面的热量一起消失。之后燃料棒把热量交给剩下的元件，没有就进入堆壳。堆壳热量达到上限时反应堆爆炸。

## 怎样看热量

- 反应堆界面描出最热的三个元件：绿色；超过热容量 50% 为琥珀色，80% 以上为红色。
- 热平衡给出上个周期的产热、排热和堆壳变化。堆壳热量每个周期都在上升，说明布局不稳定。
- 没有隔板的反应堆，堆壳最多容纳 10,000 HU。隔板提高这个上限。
- 堆壳过热对周围的影响见<ItemLink id="mio_icif:generator/block_nuclear_reactor_generator" />的页面。

## 燃料棒

一根燃料棒有 1、2 或 4 个燃料单元。每个单元发出**脉冲**：单联 1 个，双联 2 个，四联 3 个；紧邻的每根燃料棒、每块反射板、每根增殖棒、每个中子源再各加 1 个。

- 铀燃料单元的输出：每个脉冲 5 EU/t。
- 单元的热量：每秒 2 × 脉冲数 ×（脉冲数 + 1）HU。
- 所以脉冲越多，同样的燃料发电越多，但热量比 EU 涨得更快。
- 例：两根单联铀棒并排放，共 20 EU/t、24 HU/s，和一根双联棒相同。

下表是没有相邻加成的燃料棒，按服务器默认设置。

| 燃料棒 | 输出 | 热量 | 寿命 |
|---|---|---|---|
| <ItemLink id="mio_icif:reactor/item_reactor_uranium_simple" /> | 5 EU/t | 4 HU/s | 20,000 s |
| <ItemLink id="mio_icif:reactor/item_reactor_uranium_dual" /> | 20 EU/t | 24 HU/s | 20,000 s |
| <ItemLink id="mio_icif:reactor/item_reactor_uranium_quad" /> | 60 EU/t | 96 HU/s | 20,000 s |
| <ItemLink id="mio_icif:reactor/item_reactor_mox_simple" /> | 5–25 EU/t | 4 HU/s | 10,000 s |
| <ItemLink id="mio_icif:reactor/item_reactor_mox_dual" /> | 20–100 EU/t | 24 HU/s | 10,000 s |
| <ItemLink id="mio_icif:reactor/item_reactor_mox_quad" /> | 60–300 EU/t | 96 HU/s | 10,000 s |
| <ItemLink id="mio_icif:reactor/item_reactor_proton_simple" /> | 30–150 EU/t | 6 HU/s | 40,000 s |
| <ItemLink id="mio_icif:reactor/item_reactor_proton_dual" /> | 120–600 EU/t | 36 HU/s | 40,000 s |
| <ItemLink id="mio_icif:reactor/item_reactor_proton_quad" /> | 360–1,800 EU/t | 144 HU/s | 40,000 s |
| <ItemLink id="mio_icif:reactor/item_reactor_proton_octuple" /> | 720–3,600 EU/t | 288 HU/s | 40,000 s |

- MOX 和质子燃料棒在堆壳热时发电更多：低值是冷堆，高值是堆壳达到上限时。
- 在流体模式和蒸汽反应堆里，堆壳热量超过上限一半时，它们的热量翻倍。
- 燃料棒只在反应堆运行时消耗。烧尽的燃料棒留在槽位里，直到你取出。
- 燃料棒的制作见[核燃料](nuclear_fuel.md)。

## 散热片

"排热"是散热片每秒排出反应堆的热量。"吸自堆壳"是它每秒从堆壳吸进来的热量。

| 散热片 | 排热 | 吸自堆壳 | 热容量 |
|---|---|---|---|
| <ItemLink id="mio_icif:reactor/item_reactor_vent" /> | 6 HU/s | - | 1,000 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_vent_core" /> | 5 HU/s | 5 HU/s | 1,000 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_diamond_vent" /> | 12 HU/s | - | 1,000 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_golden_vent" /> | 20 HU/s | 36 HU/s | 1,000 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_iridium_vent" /> | 36 HU/s | - | 4,000 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_iridium_oc_vent" /> | 56 HU/s | 72 HU/s | 4,000 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_vent_spread" /> | 紧邻的每个元件 4 HU/s | - | - |

- 两种超频散热片每秒多吸进 16 HU。在它四面各放一个<ItemLink id="mio_icif:reactor/item_reactor_vent_spread" />，否则会熔毁。
- <ItemLink id="mio_icif:reactor/item_reactor_vent_spread" />不储热，燃料棒不会把热量交给它。它也不冷却冷凝模块。

## 蒸汽散热片

在<ItemLink id="mio_icif:generator/block_steam_reactor" />里，蒸汽散热片把热量变成蒸汽。在其他反应堆里它就是普通散热片。
它要热起来才有效：不超过 100 HU 时不产生蒸汽，达到热容量时才是满值。

| 散热片 | 排热 | 吸自堆壳 | 热容量 |
|---|---|---|---|
| <ItemLink id="mio_icif:reactor/item_reactor_steam_vent" /> | 12 HU/s | - | 1,100 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_steam_vent_core" /> | 10 HU/s | 10 HU/s | 1,100 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_steam_vent_advanced" /> | 24 HU/s | - | 1,100 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_steam_vent_overclocked" /> | 40 HU/s | 72 HU/s | 1,100 HU |

## 热交换器

热交换器按"已用热容量的百分比"比较自己和相邻元件，把热量搬到较冷的一边。表中是每秒最多搬运的热量。

| 热交换器 | 与每个相邻元件 | 与堆壳 | 热容量 |
|---|---|---|---|
| <ItemLink id="mio_icif:reactor/item_reactor_heat_switch" /> | 12 HU/s | 4 HU/s | 2,500 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_diamond_heat_switch" /> | 24 HU/s | 8 HU/s | 10,000 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_heat_switch_spread" /> | 36 HU/s | - | 5,000 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_heat_switch_core" /> | - | 72 HU/s | 5,000 HU |

用热交换器把燃料棒的热量分给更多散热片，不必都紧贴燃料棒。

## 冷却单元与冷凝模块

| 元件 | 热容量 | 怎样再用 |
|---|---|---|
| <ItemLink id="mio_icif:reactor/item_reactor_collant_simple" /> | 10,000 HU | 靠相邻的散热片和热交换器冷却 |
| <ItemLink id="mio_icif:reactor/item_reactor_collant_triple" /> | 30,000 HU | 同上 |
| <ItemLink id="mio_icif:reactor/item_reactor_coolant_six" /> | 60,000 HU | 同上 |
| <ItemLink id="mio_icif:reactor/item_reactor_condensator" /> | 20,000 HU | 与红石合成：每个恢复 10,000 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_condensator_lap" /> | 100,000 HU | 与红石（每个 5,000 HU）或青金石（每个 40,000 HU）合成 |

- 冷凝模块只吸热，从不放热。满了就不再吸热，也不会熔毁。
- <ItemLink id="mio_icif:producer/block_redstone_reactor_coolant_injector" />和<ItemLink id="mio_icif:producer/block_lapis_reactor_coolant_injector" />可以在反应堆运行时恢复冷凝模块。
- <ItemLink id="mio_icif:reactor/item_reactor_heatpack" />相反：堆壳低于 1,000 HU 时，它每秒给紧邻的每个储热元件加 1 HU，最多加到 1,000 HU。

## 隔板

| 隔板 | 堆壳上限 | 爆炸威力 |
|---|---|---|
| <ItemLink id="mio_icif:reactor/item_reactor_plate" /> | +1,000 HU | -5 % |
| <ItemLink id="mio_icif:reactor/item_reactor_heat_plate" /> | +2,000 HU | -1 % |
| <ItemLink id="mio_icif:reactor/item_reactor_explosive_plate" /> | +500 HU | -10 % |

多块隔板的效果叠加。它们还降低堆壳过热时起火等效果的概率。MOX 和质子燃料棒的输出按堆壳热量占上限的比例计算，所以提高上限也会改变它们的输出。

## 中子反射板

反射板紧贴燃料棒时，像另一根燃料棒那样给每个单元加 1 个脉冲，但自己不消耗燃料，也不发热。

| 反射板 | 寿命 |
|---|---|
| <ItemLink id="mio_icif:reactor/item_reactor_reflector" /> | 30,000 个脉冲 |
| <ItemLink id="mio_icif:reactor/item_reactor_thick_reflector" /> | 120,000 个脉冲 |
| <ItemLink id="mio_icif:reactor/item_reactor_iridium_reflector" /> | 不损耗 |

紧邻的每根燃料棒、每个单元每秒消耗 1 个脉冲。贴着一根四联燃料棒的<ItemLink id="mio_icif:reactor/item_reactor_reflector" />能用 7,500 秒。

## 增殖棒与中子源

<ItemLink id="mio_icif:reactor/item_reactor_lithium_cell" />和<ItemLink id="mio_icif:reactor/item_reactor_isotope_rod" />也算脉冲的邻居，过一段时间会变成新的东西。<ItemLink id="mio_icif:normal/item_tritium_cell" />和<ItemLink id="mio_icif:normal/item_deuterium_cell" />在耗尽之前加 1 个脉冲。详见[核燃料](nuclear_fuel.md)。

## 两个元件的技术数据

每个元件的提示（按住 Shift）都有这样的表。

<SiSpecs id="mio_icif:reactor/item_reactor_uranium_quad" />

<SiSpecs id="mio_icif:reactor/item_reactor_golden_vent" />

## 配方

<RecipesFor id="mio_icif:reactor/item_reactor_vent" fallbackText="-" />

<RecipesFor id="mio_icif:reactor/item_reactor_heat_switch" fallbackText="-" />

<RecipesFor id="mio_icif:reactor/item_reactor_collant_simple" fallbackText="-" />

<RecipesFor id="mio_icif:reactor/item_reactor_plate" fallbackText="-" />

<RecipesFor id="mio_icif:reactor/item_reactor_reflector" fallbackText="-" />
