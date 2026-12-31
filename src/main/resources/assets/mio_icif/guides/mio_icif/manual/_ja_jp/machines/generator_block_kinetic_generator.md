---
navigation:
  title: "運動エネルギー発電機"
  icon: mio_icif:generator/block_kinetic_generator
  parent: generators.md
  position: 18
item_ids:
  - mio_icif:generator/block_kinetic_generator
---

# 運動エネルギー発電機

<Row>
  <BlockImage id="mio_icif:generator/block_kinetic_generator" scale="3" />
</Row>

## 機能

機械は運動エネルギー（KU）をEUに変換する。
機械は正面に隣接するブロックからKUを受け取る。風力か水力の運動エネルギー発生機の KU は、ほかの発生源より多くの EU になる。電気運動エネルギー発生器の KU は常に 1 KU あたり 0.24 EU になる。
画面はプラントの模擬盤：正面の KU 源、その回転で回る軸、発電機と EU 出力、入力負荷と KU あたりの EU。

## 技術データ

<SiSpecs id="mio_icif:generator/block_kinetic_generator" />

| 項目 | 値 |
|---|---|
| 出力電圧Tier | MV (128 EU)、128 EU/t を超えると HV (512 EU) |

発電倍率（設定 GeneratorOutput）が 1.0 以外のとき、EU の値が変わる。

## 使用手順

1. 発電機の正面を風力運動エネルギー発生機の背面に接して置く。
2. HVケーブルを発電機に接続する（128 EU/t 以下なら MVケーブルでもよい）。

## 注意

- パケットの大きさは KU 入力で変わる：風力または水力の KU が 365 KU/t、ほかの発生源が 512 KU/t（128 EU/t）を超えると HV パケットになり、MVケーブルは焼け、MV機械は爆発する。

## レシピ

<RecipesFor id="mio_icif:generator/block_kinetic_generator" fallbackText="-" />
