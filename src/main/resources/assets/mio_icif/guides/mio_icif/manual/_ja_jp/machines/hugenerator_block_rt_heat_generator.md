---
navigation:
  title: "放射性同位体熱発生器"
  icon: mio_icif:hugenerator/block_rt_heat_generator
  parent: generators.md
  position: 25
item_ids:
  - mio_icif:hugenerator/block_rt_heat_generator
---

# 放射性同位体熱発生器

<Row>
  <BlockImage id="mio_icif:hugenerator/block_rt_heat_generator" scale="3" />
</Row>

## 機能

機械は放射性同位体燃料ペレットで熱（HU）を作る。
ペレットを1個足すごとに熱出力が2倍になる。ペレットは消耗しない。
機械は正面だけから熱を出す。

## 技術データ

<SiSpecs id="mio_icif:hugenerator/block_rt_heat_generator" />

| 項目 | 値 |
|---|---|
| 熱出力 | ペレット 1〜6 個：3、6、12、24、48、96 HU/t |
| ペレット消費 | なし、ペレットは消耗しない |

このブロックはEUを使わない。

## 使用手順

1. 正面が熱を使う機械に接するように機械を置く。
2. 最大6個の燃料ペレットをペレットスロットに入れる。

## レシピ

<RecipesFor id="mio_icif:hugenerator/block_rt_heat_generator" fallbackText="-" />
