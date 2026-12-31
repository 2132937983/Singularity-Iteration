---
navigation:
  title: "風力運動エネルギー発生器"
  icon: mio_icif:kugenerator/block_wind_kinetic_generator
  parent: generators.md
  position: 40
item_ids:
  - mio_icif:kugenerator/block_wind_kinetic_generator
---

# 風力運動エネルギー発生器

<Row>
  <BlockImage id="mio_icif:kugenerator/block_wind_kinetic_generator" scale="3" />
</Row>

## 機能

機械はローターで風を運動エネルギー（KU）に変換する。
風は高さと悪天候で強くなる。ローター前方のブロックは風を弱める。
機械は背面だけからKUを送る。

## 技術データ

<SiSpecs id="mio_icif:kugenerator/block_wind_kinetic_generator" />

このブロックはEUを使わない。

## 使用手順

1. ローターをローター用スロットに入れる。
2. ローター前方の範囲にあるブロックをすべて取り除く。
3. 運動エネルギー発電機の正面を機械の背面に接して置く。
4. 風のプローブにした<ItemLink id="mio_icif:item_tool_meter" />を機械に使って、有効な風の強さを読む。

## 注意

> **警告：** 暴風保護は入れておく。入っていれば、風がローターの上限を超えるとローターが止まり、出力も消耗もない。切ると、ローターの消耗が 4 倍になる。

- ローターは、機械が KU を受け取っている間だけ消耗する。壊れる前にローターを交換する。
- ローターの選び方は[ローター](kinetic_rotors.md)を参照。

## レシピ

<RecipesFor id="mio_icif:kugenerator/block_wind_kinetic_generator" fallbackText="-" />
