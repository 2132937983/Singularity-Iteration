---
navigation:
  title: "ターボ運動エネルギー発電機"
  icon: mio_icif:generator/block_turbo_kinetic_generator
  parent: generators.md
  position: 33
item_ids:
  - mio_icif:generator/block_turbo_kinetic_generator
---

# ターボ運動エネルギー発電機

<Row>
  <BlockImage id="mio_icif:generator/block_turbo_kinetic_generator" scale="3" />
</Row>

## 機能

機械は正面のブロックからの運動エネルギー（KU）をEUに変換する。
何が軸を回しても 1 KU は同じ EU になる。風、水、蒸気、エンジン、電気モーターのどれでもよい。
画面はプラントの模擬盤：正面の KU 源、その回転で回る軸、発電機と EU 出力、入力負荷と KU あたりの EU。

## 技術データ

<SiSpecs id="mio_icif:generator/block_turbo_kinetic_generator" />

| 項目 | 値 |
|---|---|
| 出力電圧Tier | HV (512 EU)、1,650 KU/t を超えると EV (2,048 EU) |

発電倍率（設定 GeneratorOutput）が 1.0 以外のとき、EU の値が変わる。

## 使用手順

1. 発電機の正面を風力運動エネルギー発生機の背面に接して置く。
2. EVケーブルを発電機に接続する（1,650 KU/t 以下、または風力・水力以外の発生源なら HVケーブルでもよい）。

## 注意

- パケットの大きさは KU 入力で変わる：風力または水力の KU が 1,650 KU/t を超えると EV パケットになり、HVケーブルは焼け、HV機械は爆発する。ほかの発生源は常に HV のまま。超えない間は、1 tick に HV パケットを複数送る。

## レシピ

<RecipesFor id="mio_icif:generator/block_turbo_kinetic_generator" fallbackText="-" />
