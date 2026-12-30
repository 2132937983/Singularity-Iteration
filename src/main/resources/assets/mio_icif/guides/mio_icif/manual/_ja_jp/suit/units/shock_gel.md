---
navigation:
  title: "アダプティブソール"
  icon: mio_icif:module/item_module_shock_gel
  parent: suit/index.md
  position: 35
item_ids:
  - mio_icif:module/item_module_shock_gel
  - mio_icif:module/item_module_shock_gel_mk2
  - mio_icif:module/item_module_gecko_setae
  - mio_icif:module/item_module_gecko_setae_mk2
---

# アダプティブソール

<ItemImage id="mio_icif:module/item_module_shock_gel" scale="3" />

## 機能

ブーツの衝撃ゲルと吸着セタ。
落下防護が安くなり、着地直後のジャンプが弾み、氷・ソウルサンド・ハチミツでも滑らず遅くならない。
スニークで壁に向かうと登る。
レベル 2 から滑り落ちない。

## データ

| 項目 | 値 |
|---|---|
| 部位 | ブーツ |
| スーツ | ナノ、または生体ナノインナーライニング付きの量子部位 |
| ベイ | 1 |
| 分野 | 動勢 |
| 消費電力 | 1 EU/t |
| 働くとき | 移動中 |

| 数値 | Mk.I | Mk.II | 共振段 |
|---|---|---|---|
| 登はん | 毎秒 4 ブロック | 毎秒 6 ブロック | 毎秒 7 ブロック |
| 落下防護の消費 | 30% | 15% | 8% |
| 反発ジャンプ | +50% | +80% | +110% |

## カップリング

- **着地回生** （マイクロエネルギー格子）：着地でブーツが使った電力の一部が戻る。落下 1 ブロックにつき 200 EU、使った分まで。

## 注意

- 2 ブロック以上から着地して 8 tick の間、反発できる。足元の青い輪がその時間を示す。
- ナノブーツは粉雪の上を歩ける。

## 見え方

- 登ると壁に緑の跡が残る。着地すると地面に青い波紋が広がる。

## 以前のユニット

このユニットは <ItemLink id="mio_icif:module/item_module_gecko_setae" /> の機能をすべて持つ。
古いアイテムはそのまま取り付けでき、このユニットになる。単体でクラフトすると新しいアイテムになる。

## レシピ

<RecipesFor id="mio_icif:module/item_module_shock_gel" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_shock_gel_mk2" fallbackText="-" />
