---
navigation:
  title: "収納箱・タンク・セル"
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

# 収納箱・タンク・セル

<Row>
  <BlockImage id="mio_icif:build/block_iron_storage" scale="3" />
  <BlockImage id="mio_icif:build/block_iridium_storage" scale="3" />
  <BlockImage id="mio_icif:build/block_iron_tank" scale="3" />
  <BlockImage id="mio_icif:build/block_iridium_tank" scale="3" />
</Row>

収納箱はアイテムを、タンクとセルは流体を入れる。
正しい道具で取り外せば、収納箱もタンクも中身を保つ。

## 収納箱

| 箱 | スロット |
|---|---|
| <ItemLink id="mio_icif:build/block_wood_storage" /> | 27 |
| <ItemLink id="mio_icif:build/block_bronze_storage" /> | 45 |
| <ItemLink id="mio_icif:build/block_iron_storage" /> | 45 |
| <ItemLink id="mio_icif:build/block_adviron_storage" /> | 63 |
| <ItemLink id="mio_icif:build/block_titanium_storage" /> | 84 |
| <ItemLink id="mio_icif:build/block_iridium_storage" /> | 126 |

- 箱は<ItemLink id="mio_icif:item_tool_wrench" />で取り外す。右クリック 1 回でよく、中身はアイテムに残る。
- 十分なつるはしでも中身は残る。チタンはどのつるはしでも、青銅と鉄は石以上、鋼鉄は鉄以上、イリジウムはダイヤモンド以上。木の箱に道具は要らない。
- 空の箱はまた重ねられる。中身のある箱は 1 個で 1 スロットを使う。

> **警告：** 素手や弱すぎる道具で金属の箱を壊すと、中身は落ちるが、箱そのものは失われる。タンクは流体ごと失われる。

## タンク

| タンク | 容量 |
|---|---|
| <ItemLink id="mio_icif:build/block_bronze_tank" /> | 16,000 mB |
| <ItemLink id="mio_icif:build/block_iron_tank" /> | 32,000 mB |
| <ItemLink id="mio_icif:build/block_titanium_tank" /> | 64,000 mB |
| <ItemLink id="mio_icif:build/block_adviron_tank" /> | 128,000 mB |
| <ItemLink id="mio_icif:build/block_iridium_tank" /> | 1,024,000 mB |

- 同じ種類のタンクを縦に積むと、1 つのタンクとして働く。流体は下からたまり、容量は合計される。
- タンクに入る流体は一度に 1 種類。
- セルを持ってタンクを右クリックする。流体の入ったセルはタンクへ注ぎ、空のセルはタンクから満たす。1 スタックを 1 回で処理できる。
- タンクはレンチか、どれかのつるはしで取り外す。流体はアイテムに残り、ツールチップに量が出る。

## 流体セル

セルはバケツと同じ 1,000 mB を入れるが、同じ流体の満タンのセルは 64 個まで重なる。
<ItemLink id="mio_icif:cell/item_cell_empty" />で水源などを右クリックすると流体をくむ。満タンのセルでブロックを右クリックすると流体を置く。

- 満タンでないセルは流体を置けない。タンクや機械の容器スロットでは使える。
- タンクから満たすときは、ほかの Mod の流体もセルに入る。

| セル | 入手方法 |
|---|---|
| <ItemLink id="mio_icif:cell/item_cell_air" /> | <ItemLink id="mio_icif:producer/block_compressor_elc" />で空のセルを圧縮 |
| <ItemLink id="mio_icif:cell/item_cell_constructionfoam" /> | <ItemLink id="mio_icif:producer/block_canner_elc" />の混合モード：水と<ItemLink id="mio_icif:resource/item_cf_dust" /> |
| <ItemLink id="mio_icif:cell/item_cell_coolant" /> | <ItemLink id="mio_icif:producer/block_canner_elc" />の混合モード：蒸留水と<ItemLink id="mio_icif:resource/item_lapi_dust" /> 1 個、または水と 8 個 |
| <ItemLink id="mio_icif:cell/item_cell_biomass" /> | <ItemLink id="mio_icif:producer/block_canner_elc" />の混合モード：水と<ItemLink id="mio_icif:normal/item_biochaff" /> |
| <ItemLink id="mio_icif:cell/item_cell_distilledwater" /> | <ItemLink id="mio_icif:producer/block_solar_distiller" />か<ItemLink id="mio_icif:producer/block_condenser" /> |
| <ItemLink id="mio_icif:cell/item_cell_unstable_hotwater" /> | <ItemLink id="mio_icif:producer/block_centrifuge_elc" />（熱量 4,000）で<ItemLink id="mio_icif:cell/item_cell_hotwater" />を分離 |
| <ItemLink id="mio_icif:cell/item_cell_uumatter" /> | <ItemLink id="mio_icif:producer/block_matter_elc" /> |

## レシピ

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
