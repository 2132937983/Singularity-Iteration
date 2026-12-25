---
navigation:
  title: "建筑材料"
  icon: mio_icif:build/block_construction_wall
  parent: machines.md
  position: 4
item_ids:
  - mio_icif:build/block_scaffold_wood
  - mio_icif:build/block_scaffold_iron
  - mio_icif:build/block_scaffold_steel
  - mio_icif:build/block_scaffold_titanium
  - mio_icif:build/block_scaffold_carbon
  - mio_icif:block_fence_iron
  - mio_icif:resource/item_cf_dust
  - mio_icif:build/block_construction_foam
  - mio_icif:build/block_cf_wall
  - mio_icif:build/block_construction_wall
  - mio_icif:build/block_alloy_glass
  - mio_icif:build/block_alloy_door
  - mio_icif:build/block_irradiant_glass_pane
---

# 建筑材料

<Row>
  <BlockImage id="mio_icif:build/block_scaffold_iron" scale="3" />
  <BlockImage id="mio_icif:build/block_cf_wall" scale="3" />
  <BlockImage id="mio_icif:build/block_construction_wall" scale="3" />
  <BlockImage id="mio_icif:build/block_alloy_glass" scale="3" />
</Row>

脚手架用来攀爬和高处施工。建筑泡沫能很快砌出墙。防爆方块用来保护反应堆房间。

## 脚手架

跨度是脚手架离支点最远的距离。支点是立在地上的脚手架柱，或脚手架旁边的实心方块。

| 脚手架 | 跨度 | 加固后 | 加固材料 |
|---|---|---|---|
| <ItemLink id="mio_icif:build/block_scaffold_wood" /> | 3 | 6 | 2 个<ItemLink id="minecraft:stick" /> |
| <ItemLink id="mio_icif:build/block_scaffold_iron" /> | 6 | 13 | 1 个<ItemLink id="mio_icif:block_fence_iron" /> |
| <ItemLink id="mio_icif:build/block_scaffold_steel" /> | 9 | - | - |
| <ItemLink id="mio_icif:build/block_scaffold_titanium" /> | 10 | - | - |
| <ItemLink id="mio_icif:build/block_scaffold_carbon" /> | 13 | - | - |

- 失去支点的脚手架会掉落成物品。
- 跨度取脚手架自身和它所依立柱中较大的一个。所以加固立柱后，普通脚手架也能伸得更远。
- 加固时，右键点击立在地上的柱子里的脚手架。拆掉时加固材料会退还。
- 在脚手架里像梯子一样攀爬，里面没有摔落伤害。
- <ItemLink id="mio_icif:build/block_scaffold_steel" />和<ItemLink id="mio_icif:build/block_scaffold_carbon" />在当前版本没有合成配方。
- 除木质脚手架外，导线都能从脚手架中穿过。

## 建筑泡沫

1. 合成<ItemLink id="mio_icif:resource/item_cf_dust" />。在<ItemLink id="mio_icif:producer/block_canner_elc" />的混合模式里，一份粉末加 1,000 mB 水得到 1,000 mB 泡沫。
2. 在同一台机器里给<ItemLink id="mio_icif:build/item_cf_sprayer" />装泡沫。它装 8,000 mB，每格泡沫用 100 mB。
3. 右键方块喷出泡沫。普通模式一次最多填 10 格，单格模式填 1 格。潜行右键切换模式。
4. 等泡沫变硬，或对它使用<ItemLink id="minecraft:sand" />，立刻变硬。

| 喷在 | 变成 | 亮度 15 的平均时间 | 亮度 0 的平均时间 |
|---|---|---|---|
| 空处，或木质脚手架 | <ItemLink id="mio_icif:build/block_cf_wall" /> | 5 分钟 | 80 分钟 |
| 金属脚手架 | <ItemLink id="mio_icif:build/block_construction_wall" /> | 10 分钟 | 160 分钟 |

- 光照越强，硬化越快。
- 变硬前可以从泡沫中穿过。
- 喷在导线上会把导线包住，再用<ItemLink id="mio_icif:build/item_obscurator" />套上别的方块的外观：见[扳手与工具箱](../tools/wrenches.md)。
- <ItemLink id="mio_icif:build/block_construction_wall" />没有合成配方，只能用泡沫喷金属脚手架得到。

## 抗爆能力

| 方块 | 爆炸抗性 |
|---|---|
| <ItemLink id="mio_icif:build/block_cf_wall" /> | 10 |
| <ItemLink id="mio_icif:build/block_construction_wall" /> | 1,200 |
| <ItemLink id="mio_icif:build/block_alloy_glass" /> | 6,000,000 |
| <ItemLink id="mio_icif:build/block_alloy_door" /> | 6,000,000 |

- <ItemLink id="mio_icif:build/block_alloy_door" />只能用红石信号打开。
- <ItemLink id="mio_icif:build/block_irradiant_glass_pane" />是太阳能板和<ItemLink id="mio_icif:producer/block_molecular_transformer" />核心的材料。

## 配方

<ItemLink id="mio_icif:producer/block_metal_former" />的挤压模式把<ItemLink id="mio_icif:resource/item_iron_casing" />做成<ItemLink id="mio_icif:block_fence_iron" />。

<RecipesFor id="mio_icif:build/block_scaffold_wood" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_scaffold_iron" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_scaffold_titanium" fallbackText="-" />

<RecipesFor id="mio_icif:resource/item_cf_dust" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_alloy_glass" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_alloy_door" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_irradiant_glass_pane" fallbackText="-" />
