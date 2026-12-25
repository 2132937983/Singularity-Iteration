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

このページは燃料の流れを追う。ウラン鉱石から燃料棒まで、そして使い終わった棒から次の燃料まで。
原子炉の中での働きは[原子炉の部品](reactor_parts.md)を参照。

> **警告：** ウラン、プルトニウム、MOX とほとんどの燃料棒は放射性で、持っているだけで害を受ける。防護服一式、量子スーツ一式、または毒素フィルターが働いているナノスーツ一式を着るか、<ItemLink id="mio_icif:normal/item_contain_ment_box" />に入れて運ぶ。

## 燃料を作る

| できる物 | 作り方 |
|---|---|
| <ItemLink id="mio_icif:resource/item_uran" /> | <ItemLink id="mio_icif:resource/item_raw_uran_ore" />を精錬する。または<ItemLink id="mio_icif:resource/item_uran_238" /> 6 個と<ItemLink id="mio_icif:resource/item_uran_235_small" /> 3 個でクラフト |
| <ItemLink id="mio_icif:resource/item_uran_238" /> | 粉砕ウラン鉱石を<ItemLink id="mio_icif:producer/block_centrifuge_elc" />にかける |
| <ItemLink id="mio_icif:resource/item_mox" /> | <ItemLink id="mio_icif:resource/item_uran_238" /> 6 個と<ItemLink id="mio_icif:resource/item_plutonium" /> 3 個でクラフト |
| <ItemLink id="mio_icif:reactor/item_proton_shard" /> | <ItemLink id="mio_icif:resource/item_plutonium" />を<ItemLink id="mio_icif:producer/block_molecular_transformer" />にかける（15,500,000 EU） |
| <ItemLink id="mio_icif:normal/item_fuel_rod" /> | 鉄板を<ItemLink id="mio_icif:producer/block_metal_former" />で押し出す |

ウラン鉱石は先に洗うと最も多く取れる。[鉱石と素材](ores.md)を参照。

## 燃料棒に詰める

<ItemLink id="mio_icif:normal/item_fuel_rod" />と燃料を<ItemLink id="mio_icif:producer/block_canner_elc" />（缶詰モード）に入れる。

| 燃料 | 燃料棒 |
|---|---|
| <ItemLink id="mio_icif:resource/item_uran" /> | <ItemLink id="mio_icif:reactor/item_reactor_uranium_simple" /> |
| <ItemLink id="mio_icif:resource/item_mox" /> | <ItemLink id="mio_icif:reactor/item_reactor_mox_simple" /> |
| <ItemLink id="mio_icif:reactor/item_proton_shard" /> | <ItemLink id="mio_icif:reactor/item_reactor_proton_simple" /> |
| <ItemLink id="mio_icif:resource/item_uran_238" /> | <ItemLink id="mio_icif:reactor/item_reactor_isotope_rod" /> |
| <ItemLink id="mio_icif:resource/item_lithium_dust" /> | <ItemLink id="mio_icif:reactor/item_reactor_lithium_cell" /> |
| <ItemLink id="mio_icif:cell/item_cell_unstable_hotwater" /> | <ItemLink id="mio_icif:normal/item_deuterium_cell" /> |

- 二連棒：単一棒 2 本と鉄板 1 枚。四連棒：単一棒 4 本と鉄板 3 枚、銅板 2 枚。
- <ItemLink id="mio_icif:reactor/item_reactor_proton_octuple" />：未使用の<ItemLink id="mio_icif:reactor/item_reactor_proton_quad" /> 2 本と高密度鉄板 4 枚で<ItemLink id="mio_icif:reactor/item_proton_octuple_casing" />を作り、<ItemLink id="mio_icif:producer/block_molecular_transformer" />に入れる（2,108,000,000 EU）。

## 使い終わった棒の再処理

使い終わった棒を<ItemLink id="mio_icif:producer/block_centrifuge_elc" />に入れる。ウランと陽子の棒は、機械が先に 4,000 HU に達する必要がある。

| 使い終わった棒 | 得られる物 |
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

少量 9 個で 1 個になる。最初のプルトニウムはウランの棒から得られ、MOX の棒は使ったプルトニウムを返し、少し増える。

## 増殖

増殖棒を燃えている燃料棒の隣に置く。必要な進み具合は 10,000。燃料棒のセル 1 個が毎秒 1 を与え、炉殻の熱が 3,000 HU たまるごとに 1 増える。

| 増殖棒 | 変わる先 | 備考 |
|---|---|---|
| <ItemLink id="mio_icif:reactor/item_reactor_lithium_cell" /> | <ItemLink id="mio_icif:normal/item_tritium_cell" /> | 1 パルスごとに炉殻へ 1 HU 入る |
| <ItemLink id="mio_icif:reactor/item_reactor_isotope_rod" /> | <ItemLink id="mio_icif:normal/item_re_enriched_uranium" /> | 石炭の粉とクラフトすると<ItemLink id="mio_icif:resource/item_uran" />になる |

- 増殖棒は、ほかの隣と同じように燃料棒の熱を増やすが、EU は増やさない。
- 四連棒 1 本の隣で炉殻が冷えていれば、2,500 秒かかる。

## 中性子源

| 燃料棒 | 寿命 | 熱 |
|---|---|---|
| <ItemLink id="mio_icif:normal/item_tritium_cell" /> | 10,000 s | 1 HU/s |
| <ItemLink id="mio_icif:normal/item_deuterium_cell" /> | 5,000 s | - |

中性子源は隣の燃料棒に 1 パルスを加え、EU も熱も増える。原子炉が止まっていても崩壊する。終わると<ItemLink id="mio_icif:normal/item_fuel_rod" />が残る。

## レシピ

<RecipesFor id="mio_icif:resource/item_uran" fallbackText="-" />

<RecipesFor id="mio_icif:resource/item_mox" fallbackText="-" />

<RecipesFor id="mio_icif:reactor/item_reactor_uranium_dual" fallbackText="-" />

<RecipesFor id="mio_icif:reactor/item_reactor_uranium_quad" fallbackText="-" />

<RecipesFor id="mio_icif:reactor/item_proton_octuple_casing" fallbackText="-" />
