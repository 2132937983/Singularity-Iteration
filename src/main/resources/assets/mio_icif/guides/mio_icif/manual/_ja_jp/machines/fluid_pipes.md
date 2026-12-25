---
navigation:
  title: "流体パイプ"
  icon: mio_icif:pipe/fluid_pipe_bronze_small
  parent: heavy.md
  position: 17
item_ids:
  - mio_icif:pipe/fluid_pipe_bronze_tiny
  - mio_icif:pipe/fluid_pipe_bronze_small
  - mio_icif:pipe/fluid_pipe_bronze_medium
  - mio_icif:pipe/fluid_pipe_bronze_large
  - mio_icif:pipe/fluid_pipe_steel_tiny
  - mio_icif:pipe/fluid_pipe_steel_small
  - mio_icif:pipe/fluid_pipe_steel_medium
  - mio_icif:pipe/fluid_pipe_steel_large
---

# 流体パイプ

<Row>
  <ItemImage id="mio_icif:pipe/fluid_pipe_bronze_tiny" scale="3" />
  <ItemImage id="mio_icif:pipe/fluid_pipe_bronze_small" scale="3" />
  <ItemImage id="mio_icif:pipe/fluid_pipe_bronze_medium" scale="3" />
  <ItemImage id="mio_icif:pipe/fluid_pipe_bronze_large" scale="3" />
  <ItemImage id="mio_icif:pipe/fluid_pipe_steel_large" scale="3" />
</Row>

## 機能

流体パイプは、機械が押し出した流体を、受け取るタンクや機械へ運ぶ。
青銅と鋼鉄に、それぞれ 4 つの太さがある。太いほど 1 tick に多く運ぶ。鋼鉄は青銅の 2 倍運ぶ。

## 技術データ

青銅：

<SiSpecs id="mio_icif:pipe/fluid_pipe_bronze_small" />

鋼鉄：

<SiSpecs id="mio_icif:pipe/fluid_pipe_steel_small" />

輸送量は、1 本のパイプが 1 tick に機械へ渡す合計。複数の機械で分け合う。

## 使用手順

1. 最初のパイプをタンクか機械に付けて置く。新しいパイプは、クリックしたブロックの側だけが開く。
2. 次のパイプを列の端に置く。クリックしたパイプとつながる。
3. <ItemLink id="mio_icif:item_tool_wrench" />で側面を右クリックすると、その継ぎ目が開閉する。パイプどうしの継ぎ目は両方が同時に変わる。

## 注意

- パイプは吸い出さない。流体を出す機械、<ItemLink id="mio_icif:producer/block_pump_elc" />、または<ItemLink id="mio_icif:upgrade/fluid_ejector_upgrade" />が押し込む。
- パイプに入る流体は一度に 1 種類。パイプどうしでは量がならされる。
- アイテムになったパイプに流体は残らない。中身が 1,000 mB より多ければ、壊した所に源が 1 ブロックできる。少なければ失われる。
- [送水パイプ](pipe_block_pipe_water.md)は、隣のものへ自動でつながる。

## レシピ

鋼鉄のパイプは同じ形で、材料が鋼鉄になる。

<RecipesFor id="mio_icif:pipe/fluid_pipe_bronze_tiny" fallbackText="-" />

<RecipesFor id="mio_icif:pipe/fluid_pipe_bronze_small" fallbackText="-" />

<RecipesFor id="mio_icif:pipe/fluid_pipe_bronze_medium" fallbackText="-" />

<RecipesFor id="mio_icif:pipe/fluid_pipe_bronze_large" fallbackText="-" />

<RecipesFor id="mio_icif:pipe/fluid_pipe_steel_tiny" fallbackText="-" />

<RecipesFor id="mio_icif:pipe/fluid_pipe_steel_small" fallbackText="-" />

<RecipesFor id="mio_icif:pipe/fluid_pipe_steel_medium" fallbackText="-" />

<RecipesFor id="mio_icif:pipe/fluid_pipe_steel_large" fallbackText="-" />
