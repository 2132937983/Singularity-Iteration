---
navigation:
  title: "建築材料"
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

# 建築材料

<Row>
  <BlockImage id="mio_icif:build/block_scaffold_iron" scale="3" />
  <BlockImage id="mio_icif:build/block_cf_wall" scale="3" />
  <BlockImage id="mio_icif:build/block_construction_wall" scale="3" />
  <BlockImage id="mio_icif:build/block_alloy_glass" scale="3" />
</Row>

足場は登ったり高い所で作業したりするためのもの。建築用フォームは壁をすばやく作る。防爆ブロックは原子炉の部屋を守る。

## 足場

届く距離は、足場が支えからどれだけ離れられるか。支えとは、地面から立つ柱の中の足場、または足場の横の固体ブロック。

| 足場 | 届く距離 | 補強後 | 補強の材料 |
|---|---|---|---|
| <ItemLink id="mio_icif:build/block_scaffold_wood" /> | 3 | 6 | <ItemLink id="minecraft:stick" /> 2 本 |
| <ItemLink id="mio_icif:build/block_scaffold_iron" /> | 6 | 13 | <ItemLink id="mio_icif:block_fence_iron" /> 1 個 |
| <ItemLink id="mio_icif:build/block_scaffold_steel" /> | 9 | - | - |
| <ItemLink id="mio_icif:build/block_scaffold_titanium" /> | 10 | - | - |
| <ItemLink id="mio_icif:build/block_scaffold_carbon" /> | 13 | - | - |

- 支えを失った足場はアイテムになって落ちる。
- 届く距離は、足場自身とそれを支える柱のうち大きい方になる。柱を補強すれば、ふつうの足場も遠くまで伸ばせる。
- 補強するには、地面から立つ柱の中の足場を右クリックする。壊すと補強の材料は戻る。
- 足場の中では、はしごのように登れる。中では落下ダメージを受けない。
- <ItemLink id="mio_icif:build/block_scaffold_steel" />と<ItemLink id="mio_icif:build/block_scaffold_carbon" />には、このバージョンではレシピがない。
- 木製以外の足場には、ケーブルを通せる。

## 建築用フォーム

1. <ItemLink id="mio_icif:resource/item_cf_dust" />を作る。<ItemLink id="mio_icif:producer/block_canner_elc" />の混合モードで、粉 1 個と水 1,000 mB から 1,000 mB のフォームができる。
2. 同じ機械で<ItemLink id="mio_icif:build/item_cf_sprayer" />に入れる。容量は 8,000 mB で、フォーム 1 ブロックに 100 mB 使う。
3. ブロックを右クリックして吹き付ける。通常モードは最大 10 ブロック、単体モードは 1 ブロック。スニーク + 右クリックでモードを切り替える。
4. フォームが固まるまで待つか、<ItemLink id="minecraft:sand" />を使ってすぐに固める。

| 吹き付ける所 | できるもの | 明るさ 15 の平均時間 | 明るさ 0 の平均時間 |
|---|---|---|---|
| 空いた場所、または木製足場 | <ItemLink id="mio_icif:build/block_cf_wall" /> | 5 分 | 80 分 |
| 金属の足場 | <ItemLink id="mio_icif:build/block_construction_wall" /> | 10 分 | 160 分 |

- 明るいほど早く固まる。
- 固まる前のフォームは通り抜けられる。
- ケーブルに吹き付けると、ケーブルを包む。その後<ItemLink id="mio_icif:build/item_obscurator" />でほかのブロックの見た目にできる。[レンチとツールボックス](../tools/wrenches.md)を参照。
- <ItemLink id="mio_icif:build/block_construction_wall" />にクラフトレシピはない。金属の足場にフォームを吹き付けて作る。

## 爆発耐性

| ブロック | 爆発耐性 |
|---|---|
| <ItemLink id="mio_icif:build/block_cf_wall" /> | 10 |
| <ItemLink id="mio_icif:build/block_construction_wall" /> | 1,200 |
| <ItemLink id="mio_icif:build/block_alloy_glass" /> | 6,000,000 |
| <ItemLink id="mio_icif:build/block_alloy_door" /> | 6,000,000 |

- <ItemLink id="mio_icif:build/block_alloy_door" />はレッドストーン信号でだけ開く。
- <ItemLink id="mio_icif:build/block_irradiant_glass_pane" />は、ソーラーパネルと<ItemLink id="mio_icif:producer/block_molecular_transformer" />のコアの材料。

## レシピ

<ItemLink id="mio_icif:producer/block_metal_former" />の押出モードで<ItemLink id="mio_icif:resource/item_iron_casing" />から<ItemLink id="mio_icif:block_fence_iron" />ができる。

<RecipesFor id="mio_icif:build/block_scaffold_wood" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_scaffold_iron" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_scaffold_titanium" fallbackText="-" />

<RecipesFor id="mio_icif:resource/item_cf_dust" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_alloy_glass" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_alloy_door" fallbackText="-" />

<RecipesFor id="mio_icif:build/block_irradiant_glass_pane" fallbackText="-" />
