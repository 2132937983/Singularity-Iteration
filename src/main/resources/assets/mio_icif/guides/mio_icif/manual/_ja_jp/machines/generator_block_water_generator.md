---
navigation:
  title: "水力発電機"
  icon: mio_icif:generator/block_water_generator
  parent: generators.md
  position: 37
item_ids:
  - mio_icif:generator/block_water_generator
---

# 水力発電機

<Row>
  <BlockImage id="mio_icif:generator/block_water_generator" scale="3" />
</Row>

## 機能

機械は水バケツの水をEUに変換する。
機械の正面に動く水があると、バケツなしでも EU を作る：流速に応じて最大 4 EU/t（川・潮流・流水・滝。水力運動エネルギー発生機と同じ規則）。川と海以外の静水では発電しない。
画面は前の水と流速、タンク、2 つの出力を表示する。

## 技術データ

<SiSpecs id="mio_icif:generator/block_water_generator" />

| 項目 | 値 |
|---|---|
| 正面の水 | 平均以上の流れで 4 EU/t、それより遅いと減る |

発電倍率（設定 GeneratorOutput）が 1.0 以外のとき、EU の値が変わる。燃料消費は変わらない。

## 使用手順

1. 正面が水に接するように発電機を置く。
2. 水バケツをバケツスロットに入れる。
3. バケツスロットから空のバケツを取り出す。
4. LVケーブルを発電機に接続する。

## レシピ

<RecipesFor id="mio_icif:generator/block_water_generator" fallbackText="-" />
