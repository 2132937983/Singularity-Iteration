---
navigation:
  title: "ツインターボ運動エネルギー発電機"
  icon: mio_icif:generator/block_twin_turbo_kinetic_generator
  parent: generators.md
  position: 34
item_ids:
  - mio_icif:generator/block_twin_turbo_kinetic_generator
---

# ツインターボ運動エネルギー発電機

<Row>
  <BlockImage id="mio_icif:generator/block_twin_turbo_kinetic_generator" scale="3" />
</Row>

## 機能

機械は正面のブロックからの運動エネルギー（KU）をEUに変換する。
何が軸を回しても 1 KU は同じ EU になる。風、水、蒸気、エンジン、電気モーターのどれでもよい。
画面はプラントの模擬盤：正面の KU 源、その回転で回る軸、発電機と EU 出力、入力負荷と KU あたりの EU。

## 技術データ

<SiSpecs id="mio_icif:generator/block_twin_turbo_kinetic_generator" />

| 項目 | 値 |
|---|---|
| 出力電圧Tier | EV (2,048 EU)、4,650 KU/t を超えると IV (8,192 EU) |

発電倍率（設定 GeneratorOutput）が 1.0 以外のとき、EU の値が変わる。

## 使用手順

1. 発電機の正面を風力運動エネルギー発生機の背面に接して置く。
2. IVケーブルを発電機に接続する（4,650 KU/t 以下、または風力・水力以外の発生源なら EVケーブルでもよい）。

## 注意

- 機械のKUからEUへの変換比はターボ運動エネルギー発電機より高い。
- パケットの大きさは KU 入力で変わる：風力または水力の KU が 4,650 KU/t を超えると IV パケットになり、EVケーブルは焼け、EV機械は爆発する。ほかの発生源は常に EV のまま。超えない間は、1 tick に EV パケットを複数送る。

## レシピ

<RecipesFor id="mio_icif:generator/block_twin_turbo_kinetic_generator" fallbackText="-" />
