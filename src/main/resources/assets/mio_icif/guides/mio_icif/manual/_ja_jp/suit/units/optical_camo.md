---
navigation:
  title: "光学迷彩"
  icon: mio_icif:module/item_module_optical_camo
  parent: suit/index.md
  position: 32
item_ids:
  - mio_icif:module/item_module_optical_camo
  - mio_icif:module/item_module_optical_camo_mk2
  - mio_icif:module/item_module_thermal_camo
  - mio_icif:module/item_module_thermal_camo_mk2
---

# 光学迷彩

<ItemImage id="mio_icif:module/item_module_optical_camo" scale="3" />

## 機能

常時：コートが外気温まで冷え、生物に気付かれにくい。
アクション：光を曲げ、熱が許す間 2.5 ブロックより遠い生物から見えなくなる。
攻撃・被弾・EMP・過熱で終わる。

## データ

| 項目 | 値 |
|---|---|
| 部位 | チェストプレート |
| スーツ | ナノ、または生体ナノインナーライニング付きの量子部位 |
| ベイ | 2 |
| 分野 | 潜影 |
| 消費電力 | 2 EU/t |
| 働くとき | 近くに敵対生物か爆発物があるとき |

| 数値 | Mk.I | Mk.II | 共振段 |
|---|---|---|---|
| 透明化 | 毎秒 熱 +6 | 毎秒 熱 +4.5 | 毎秒 熱 +3.5 |
| 発見距離（スニーク） | 40% | 25% | 15% |
| 発見距離（歩行） | 75% | 60% | 45% |

アクション **光学迷彩**：熱 10、クールダウン 3 秒。

## カップリング

- **冷放射** （熱制御システム）：光学迷彩の発熱が 30% 減る。
- **奇襲** （脅威センサー）：迷彩からの最初の一撃は、あなたを狙っていない生物に +40% のダメージ。

## 注意

- 迷彩は熱が許す間だけ続く。もう一度押すと終わる。
- 落下と炎では終わらない。硬化メッシュと同時には動かない。
- PvP がオンなら、他のプレイヤーの火器管制はロックできない。

## 見え方

- 地面の紫の破線の輪は、今気付かれる距離だ。スニークで縮む。自分にだけ見える。

## 以前のユニット

このユニットは <ItemLink id="mio_icif:module/item_module_thermal_camo" /> の機能をすべて持つ。
古いアイテムはそのまま取り付けでき、このユニットになる。単体でクラフトすると新しいアイテムになる。

## レシピ

<RecipesFor id="mio_icif:module/item_module_optical_camo" fallbackText="-" />

<RecipesFor id="mio_icif:module/item_module_optical_camo_mk2" fallbackText="-" />
