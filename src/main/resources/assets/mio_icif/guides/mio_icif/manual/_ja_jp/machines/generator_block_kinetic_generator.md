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
機械は正面に隣接するブロックからKUを受け取る。何が軸を回しても 1 KU は同じ EU になる。風、水、蒸気、エンジン、電気モーターのどれでもよい。
画面はプラントの模擬盤：正面の KU 源、その回転で回る軸、発電機と EU 出力、入力負荷と KU あたりの EU。

## 技術データ

<SiSpecs id="mio_icif:generator/block_kinetic_generator" />

| 項目 | 値 |
|---|---|
| 出力電圧Tier | MV (128 EU)、1,400 KU/t を超えると HV (512 EU) |

発電倍率（設定 GeneratorOutput）が 1.0 以外のとき、EU の値が変わる。

## 使用手順

1. 発電機の正面を風力運動エネルギー発生機の背面に接して置く。
2. HVケーブルを発電機に接続する（風力・水力で 1,400 KU/t 以下、ほかの発生源で 850 KU/t 以下なら MVケーブルでもよい）。

## 注意

- パケットの大きさは KU 入力で変わる：風力・水力の KU が 1,400 KU/t、ほかの発生源が 850 KU/t を超えると HV パケットになり、MVケーブルは焼け、MV機械は爆発する。超えない間は、1 tick に MV パケットを複数送る。

## レシピ

<RecipesFor id="mio_icif:generator/block_kinetic_generator" fallbackText="-" />
