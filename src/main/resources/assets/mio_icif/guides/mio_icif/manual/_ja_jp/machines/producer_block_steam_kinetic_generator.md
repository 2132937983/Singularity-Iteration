---
navigation:
  title: "蒸気運動エネルギー発生器"
  icon: mio_icif:producer/block_steam_kinetic_generator
  parent: machines.md
  position: 62
item_ids:
  - mio_icif:producer/block_steam_kinetic_generator
  - mio_icif:normal/item_steam_turbin
  - mio_icif:normal/item_steam_turbine_blade
---

# 蒸気運動エネルギー発生器

<Row>
  <BlockImage id="mio_icif:producer/block_steam_kinetic_generator" scale="3" />
</Row>

## 機能

蒸気運動エネルギー発生機は蒸気か過熱蒸気をKUに変える。機械は正面からKUを出す。
機械はタービンスロットに蒸気タービンが必要だ。タービンは運転中に耐久値を失う。
機械は排気蒸気を隣の凝縮器へ送り、凝縮した蒸留水をタンクにためる。
隣の凝縮器が排気をすべて受け取ると、タービンは 1 bar ではなく 0.1 bar まで膨張する：蒸気の KU は約 1.6 倍、過熱蒸気は約 1.3 倍。
画面はプラントの模擬盤：入口、翼の寿命付きタービン、軸、復水と排気の行き先。

## 技術データ

<SiSpecs id="mio_icif:producer/block_steam_kinetic_generator" />

| 項目 | 値 |
|---|---|
| 蒸気 | 1 mB あたり 2 KU、1,000 mB ごとに排蒸気 900 mB と蒸留水 1 mB |
| 過熱蒸気 | 1 mB あたり 4 KU、すべて排蒸気として出る |
| 出力制限 | KU × (1 − 蒸留水 ÷ 1,000 mB) |

このブロックはEUを使わない。

## 使用手順

1. 蒸気タービンをタービンスロットに入れる。
2. 機械の隣に凝縮器を置く。
3. KUを使うブロックを正面に置く。
4. 蒸気をパイプで機械に入れる。
5. パイプで蒸留水を抜く。

## 注意

> **警告：** 機械が排出できない蒸気は爆発を起こす。

- タンクの蒸留水は出力を下げる。水タンクが満杯になるとタービンは止まる。

## レシピ

<RecipesFor id="mio_icif:producer/block_steam_kinetic_generator" fallbackText="-" />

<RecipesFor id="mio_icif:normal/item_steam_turbin" fallbackText="-" />
