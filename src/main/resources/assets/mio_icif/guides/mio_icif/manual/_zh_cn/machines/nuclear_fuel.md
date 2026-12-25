---
navigation:
  title: "核燃料"
  icon: mio_icif:resource/item_uran
  parent: generators.md
  position: 22
item_ids:
  - mio_icif:normal/item_fuel_rod
  - mio_icif:resource/item_uran
  - mio_icif:resource/item_uran_235
  - mio_icif:resource/item_uran_235_small
  - mio_icif:resource/item_uran_238
  - mio_icif:resource/item_uran_238_small
  - mio_icif:resource/item_plutonium
  - mio_icif:resource/item_plutonium_small
  - mio_icif:resource/item_mox
  - mio_icif:reactor/item_proton_shard
  - mio_icif:reactor/item_proton_octuple_casing
  - mio_icif:reactor/item_reactor_lithium_cell
  - mio_icif:reactor/item_reactor_isotope_rod
  - mio_icif:normal/item_re_enriched_uranium
  - mio_icif:normal/item_tritium_cell
  - mio_icif:normal/item_deuterium_cell
  - mio_icif:resource/item_uranium_ingot
  - mio_icif:block_uranium
  - mio_icif:reactor/item_reactor_uranium_simple_depleted
  - mio_icif:reactor/item_reactor_uranium_dual_depleted
  - mio_icif:reactor/item_reactor_uranium_quad_deplete
  - mio_icif:reactor/item_reactor_mox_simple_depleted
  - mio_icif:reactor/item_reactor_mox_dual_deplete
  - mio_icif:reactor/item_reactor_mox_quad_deplete
  - mio_icif:reactor/item_reactor_proton_simple_depleted
  - mio_icif:reactor/item_reactor_proton_dual_depleted
  - mio_icif:reactor/item_reactor_proton_quad_depleted
  - mio_icif:reactor/item_reactor_proton_octuple_depleted
---

# 核燃料

<Row>
  <ItemImage id="mio_icif:resource/item_uran" scale="3" />
  <ItemImage id="mio_icif:resource/item_uran_235" scale="3" />
  <ItemImage id="mio_icif:resource/item_uran_238" scale="3" />
  <ItemImage id="mio_icif:resource/item_plutonium" scale="3" />
  <ItemImage id="mio_icif:resource/item_mox" scale="3" />
  <ItemImage id="mio_icif:reactor/item_proton_shard" scale="3" />
</Row>

本页讲燃料的来龙去脉：从铀矿石到燃料棒，再从烧尽的燃料棒到下一种燃料。
燃料棒在反应堆里怎样工作，见[反应堆元件](reactor_parts.md)。

> **警告：** 铀、钚、MOX 和大多数燃料棒带放射性：放在物品栏里就会伤害你。请穿全套防化服、全套量子装甲，或毒素过滤器在工作的全套纳米装甲，或者把它们装进<ItemLink id="mio_icif:normal/item_contain_ment_box" />。

## 制作燃料

| 产物 | 做法 |
|---|---|
| <ItemLink id="mio_icif:resource/item_uran" /> | 把<ItemLink id="mio_icif:resource/item_raw_uran_ore" />放进熔炉烧，或用 6 个<ItemLink id="mio_icif:resource/item_uran_238" />加 3 个<ItemLink id="mio_icif:resource/item_uran_235_small" />合成 |
| <ItemLink id="mio_icif:resource/item_uran_238" /> | 粉碎铀矿石经<ItemLink id="mio_icif:producer/block_centrifuge_elc" /> |
| <ItemLink id="mio_icif:resource/item_mox" /> | 6 个<ItemLink id="mio_icif:resource/item_uran_238" />加 3 个<ItemLink id="mio_icif:resource/item_plutonium" />合成 |
| <ItemLink id="mio_icif:reactor/item_proton_shard" /> | <ItemLink id="mio_icif:resource/item_plutonium" />经<ItemLink id="mio_icif:producer/block_molecular_transformer" />，15,500,000 EU |
| <ItemLink id="mio_icif:normal/item_fuel_rod" /> | 用<ItemLink id="mio_icif:producer/block_metal_former" />挤压铁板 |

铀矿石先洗再离心，产出最多：见[矿石与材料](ores.md)。

## 装填燃料棒

把<ItemLink id="mio_icif:normal/item_fuel_rod" />和燃料放进<ItemLink id="mio_icif:producer/block_canner_elc" />（装罐模式）。

| 燃料 | 燃料棒 |
|---|---|
| <ItemLink id="mio_icif:resource/item_uran" /> | <ItemLink id="mio_icif:reactor/item_reactor_uranium_simple" /> |
| <ItemLink id="mio_icif:resource/item_mox" /> | <ItemLink id="mio_icif:reactor/item_reactor_mox_simple" /> |
| <ItemLink id="mio_icif:reactor/item_proton_shard" /> | <ItemLink id="mio_icif:reactor/item_reactor_proton_simple" /> |
| <ItemLink id="mio_icif:resource/item_uran_238" /> | <ItemLink id="mio_icif:reactor/item_reactor_isotope_rod" /> |
| <ItemLink id="mio_icif:resource/item_lithium_dust" /> | <ItemLink id="mio_icif:reactor/item_reactor_lithium_cell" /> |
| <ItemLink id="mio_icif:cell/item_cell_unstable_hotwater" /> | <ItemLink id="mio_icif:normal/item_deuterium_cell" /> |

- 双联棒：2 根单联棒加 1 块铁板。四联棒：4 根单联棒加 3 块铁板和 2 块铜板。
- <ItemLink id="mio_icif:reactor/item_reactor_proton_octuple" />：2 根未用过的<ItemLink id="mio_icif:reactor/item_reactor_proton_quad" />加 4 块致密铁板合成<ItemLink id="mio_icif:reactor/item_proton_octuple_casing" />，再放进<ItemLink id="mio_icif:producer/block_molecular_transformer" />（2,108,000,000 EU）。

## 处理烧尽的燃料棒

把烧尽的燃料棒放进<ItemLink id="mio_icif:producer/block_centrifuge_elc" />。铀棒和质子棒要求机器先升到 4,000 HU。

| 烧尽的燃料棒 | 得到 |
|---|---|
| <ItemLink id="mio_icif:reactor/item_reactor_uranium_simple_depleted" /> | 1 <ItemLink id="mio_icif:resource/item_plutonium_small" />, 4 <ItemLink id="mio_icif:resource/item_uran_238" />, 1 <ItemLink id="mio_icif:resource/item_iron_dust" /> |
| <ItemLink id="mio_icif:reactor/item_reactor_uranium_dual_depleted" /> | 2 <ItemLink id="mio_icif:resource/item_plutonium_small" />, 8 <ItemLink id="mio_icif:resource/item_uran_238" />, 3 <ItemLink id="mio_icif:resource/item_iron_dust" /> |
| <ItemLink id="mio_icif:reactor/item_reactor_uranium_quad_deplete" /> | 4 <ItemLink id="mio_icif:resource/item_plutonium_small" />, 16 <ItemLink id="mio_icif:resource/item_uran_238" />, 7 <ItemLink id="mio_icif:resource/item_iron_dust" /> |
| <ItemLink id="mio_icif:reactor/item_reactor_mox_simple_depleted" /> | 1 <ItemLink id="mio_icif:resource/item_plutonium_small" />, 3 <ItemLink id="mio_icif:resource/item_plutonium" />, 1 <ItemLink id="mio_icif:resource/item_iron_dust" /> |
| <ItemLink id="mio_icif:reactor/item_reactor_mox_dual_deplete" /> | 2 <ItemLink id="mio_icif:resource/item_plutonium_small" />, 6 <ItemLink id="mio_icif:resource/item_plutonium" />, 3 <ItemLink id="mio_icif:resource/item_iron_dust" /> |
| <ItemLink id="mio_icif:reactor/item_reactor_mox_quad_deplete" /> | 4 <ItemLink id="mio_icif:resource/item_plutonium_small" />, 12 <ItemLink id="mio_icif:resource/item_plutonium" />, 7 <ItemLink id="mio_icif:resource/item_iron_dust" /> |
| <ItemLink id="mio_icif:reactor/item_reactor_proton_simple_depleted" /> | 4 <ItemLink id="mio_icif:resource/item_uran_238" />, 1 <ItemLink id="mio_icif:resource/item_iron_dust" /> |
| <ItemLink id="mio_icif:reactor/item_reactor_proton_dual_depleted" /> | 8 <ItemLink id="mio_icif:resource/item_uran_238" />, 3 <ItemLink id="mio_icif:resource/item_iron_dust" /> |
| <ItemLink id="mio_icif:reactor/item_reactor_proton_quad_depleted" /> | 16 <ItemLink id="mio_icif:resource/item_uran_238" />, 7 <ItemLink id="mio_icif:resource/item_iron_dust" /> |
| <ItemLink id="mio_icif:reactor/item_reactor_proton_octuple_depleted" /> | 32 <ItemLink id="mio_icif:resource/item_uran_238" />, 14 <ItemLink id="mio_icif:resource/item_iron_dust" /> |

9 小撮合成 1 个。所以第一批钚来自铀棒，而 MOX 棒会把做它的钚还回来，还多一点。

## 增殖

把增殖棒紧贴正在燃烧的燃料棒。它需要 10,000 点进度。燃料棒的每个单元每秒给 1 点，堆壳每满 3,000 HU 再多 1 点。

| 增殖棒 | 变成 | 说明 |
|---|---|---|
| <ItemLink id="mio_icif:reactor/item_reactor_lithium_cell" /> | <ItemLink id="mio_icif:normal/item_tritium_cell" /> | 每个脉冲另给堆壳 1 HU |
| <ItemLink id="mio_icif:reactor/item_reactor_isotope_rod" /> | <ItemLink id="mio_icif:normal/item_re_enriched_uranium" /> | 加煤粉合成<ItemLink id="mio_icif:resource/item_uran" /> |

- 增殖棒和其他邻居一样会增加旁边燃料棒的热量，但不多发电。
- 贴着一根四联棒、堆壳冷时，增殖需要 2,500 秒。

## 中子源

| 燃料棒 | 寿命 | 热量 |
|---|---|---|
| <ItemLink id="mio_icif:normal/item_tritium_cell" /> | 10,000 s | 1 HU/s |
| <ItemLink id="mio_icif:normal/item_deuterium_cell" /> | 5,000 s | - |

中子源给紧邻的燃料棒加 1 个脉冲，EU 和热量都增加。反应堆停机时它也在衰变。用完后剩下<ItemLink id="mio_icif:normal/item_fuel_rod" />。

## 配方

<RecipesFor id="mio_icif:resource/item_uran" fallbackText="-" />

<RecipesFor id="mio_icif:resource/item_mox" fallbackText="-" />

<RecipesFor id="mio_icif:reactor/item_reactor_uranium_dual" fallbackText="-" />

<RecipesFor id="mio_icif:reactor/item_reactor_uranium_quad" fallbackText="-" />

<RecipesFor id="mio_icif:reactor/item_proton_octuple_casing" fallbackText="-" />
