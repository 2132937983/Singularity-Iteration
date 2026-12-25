---
navigation:
  title: "储物箱、储罐与单元"
  icon: mio_icif:build/block_iron_storage
  parent: machines.md
  position: 3
item_ids:
  - mio_icif:build/block_wood_storage
  - mio_icif:build/block_bronze_storage
  - mio_icif:build/block_iron_storage
  - mio_icif:build/block_adviron_storage
  - mio_icif:build/block_titanium_storage
  - mio_icif:build/block_iridium_storage
  - mio_icif:build/block_bronze_tank
  - mio_icif:build/block_iron_tank
  - mio_icif:build/block_titanium_tank
  - mio_icif:build/block_adviron_tank
  - mio_icif:build/block_iridium_tank
  - mio_icif:cell/item_cell_empty
  - mio_icif:cell/item_cell_water
  - mio_icif:cell/item_cell_lava
  - mio_icif:cell/item_cell_air
  - mio_icif:cell/item_cell_biogas
  - mio_icif:cell/item_cell_biomass
  - mio_icif:cell/item_cell_constructionfoam
  - mio_icif:cell/item_cell_coolant
  - mio_icif:cell/item_cell_hotcoolant
  - mio_icif:cell/item_cell_distilledwater
  - mio_icif:cell/item_cell_hotwater
  - mio_icif:cell/item_cell_unstable_hotwater
  - mio_icif:cell/item_cell_pahoehoelava
  - mio_icif:cell/item_cell_steam
  - mio_icif:cell/item_cell_superheatedsteam
  - mio_icif:cell/item_cell_uumatter
---

# 储物箱、储罐与单元

<Row>
  <BlockImage id="mio_icif:build/block_iron_storage" scale="3" />
  <BlockImage id="mio_icif:build/block_iridium_storage" scale="3" />
  <BlockImage id="mio_icif:build/block_iron_tank" scale="3" />
  <BlockImage id="mio_icif:build/block_iridium_tank" scale="3" />
</Row>

储物箱存放物品，储罐和单元存放流体。
用正确的工具拆下时，储物箱和储罐都保留里面的东西。

## 储物箱

| 箱子 | 槽位 |
|---|---|
| <ItemLink id="mio_icif:build/block_wood_storage" /> | 27 |
| <ItemLink id="mio_icif:build/block_bronze_storage" /> | 45 |
| <ItemLink id="mio_icif:build/block_iron_storage" /> | 45 |
| <ItemLink id="mio_icif:build/block_adviron_storage" /> | 63 |
| <ItemLink id="mio_icif:build/block_titanium_storage" /> | 84 |
| <ItemLink id="mio_icif:build/block_iridium_storage" /> | 126 |

- 用<ItemLink id="mio_icif:item_tool_wrench" />拆箱子：右键一次即可，里面的东西都留在物品里。
- 等级足够的镐也能保留内容：钛箱用任何镐，青铜箱和铁箱用石镐以上，钢箱用铁镐以上，铱箱用钻石镐以上。木箱不需要工具。
- 空箱子可以重新堆叠；装了东西的箱子单独占一格。

> **警告：** 徒手或用等级不够的工具挖掉金属箱时，里面的东西会掉出来，箱子本身则消失。储罐会连同流体一起消失。

## 储罐

| 储罐 | 容量 |
|---|---|
| <ItemLink id="mio_icif:build/block_bronze_tank" /> | 16,000 mB |
| <ItemLink id="mio_icif:build/block_iron_tank" /> | 32,000 mB |
| <ItemLink id="mio_icif:build/block_titanium_tank" /> | 64,000 mB |
| <ItemLink id="mio_icif:build/block_adviron_tank" /> | 128,000 mB |
| <ItemLink id="mio_icif:build/block_iridium_tank" /> | 1,024,000 mB |

- 同种储罐上下叠放时合成一个罐。流体从底部积起，容量相加。
- 一个储罐一次只装一种流体。
- 手持单元右键储罐：有流体的单元先倒进储罐，空单元则从储罐装满。整叠单元一次点击就能处理。
- 用扳手或任何镐拆下储罐。流体留在物品里，提示会显示数量。

## 流体单元

单元和桶一样装 1,000 mB，但同种流体的满单元可以 64 个叠一格。
用<ItemLink id="mio_icif:cell/item_cell_empty" />右键流体源方块取走流体；用满单元右键方块放出流体。

- 没装满的单元不能放出流体，但可以用在储罐上和机器的容器槽里。
- 从储罐装流体时，单元也能装其他模组的流体。

| 单元 | 来源 |
|---|---|
| <ItemLink id="mio_icif:cell/item_cell_air" /> | <ItemLink id="mio_icif:producer/block_compressor_elc" />压缩空单元 |
| <ItemLink id="mio_icif:cell/item_cell_constructionfoam" /> | <ItemLink id="mio_icif:producer/block_canner_elc" />混合模式：水和<ItemLink id="mio_icif:resource/item_cf_dust" /> |
| <ItemLink id="mio_icif:cell/item_cell_coolant" /> | <ItemLink id="mio_icif:producer/block_canner_elc" />混合模式：蒸馏水加 1 个<ItemLink id="mio_icif:resource/item_lapi_dust" />，或水加 8 个 |
| <ItemLink id="mio_icif:cell/item_cell_biomass" /> | <ItemLink id="mio_icif:producer/block_canner_elc" />混合模式：水和<ItemLink id="mio_icif:normal/item_biochaff" /> |
| <ItemLink id="mio_icif:cell/item_cell_distilledwater" /> | <ItemLink id="mio_icif:producer/block_solar_distiller" />或<ItemLink id="mio_icif:producer/block_condenser" /> |
| <ItemLink id="mio_icif:cell/item_cell_unstable_hotwater" /> | <ItemLink id="mio_icif:producer/block_centrifuge_elc" />热量 4,000 时离心<ItemLink id="mio_icif:cell/item_cell_hotwater" /> |
| <ItemLink id="mio_icif:cell/item_cell_uumatter" /> | <ItemLink id="mio_icif:producer/block_matter_elc" /> |

## 配方

<RecipesFor id="mio_icif:build/block_wood_storage" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_bronze_storage" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_iron_storage" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_adviron_storage" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_titanium_storage" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_iridium_storage" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_bronze_tank" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_iron_tank" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_titanium_tank" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_adviron_tank" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_iridium_tank" fallbackText="-" />

<RecipesFor id="mio_icif:cell/item_cell_empty" fallbackText="-" />
