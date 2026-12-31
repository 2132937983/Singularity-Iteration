---
navigation:
  title: "電気熱発生器"
  icon: mio_icif:hugenerator/block_heat_generator_elc
  parent: generators.md
  position: 7
item_ids:
  - mio_icif:hugenerator/block_heat_generator_elc
---

# 電気熱発生器

<Row>
  <BlockImage id="mio_icif:hugenerator/block_heat_generator_elc" scale="3" />
</Row>

## 機能

機械はEUを熱（HU）に変換する。
コイルスロットのコイル1個ごとに熱出力が増える。1 EU は 1 HU になる。正面が高度スターリング発電機かスターリング運動エネルギー発生器に接していると、1 EU は 0.6 HU になる。正面が蒸気発生器に接していると、1 EU は 0.5 HU になる。
機械は正面だけから熱を出す。

## 技術データ

<SiSpecs id="mio_icif:hugenerator/block_heat_generator_elc" />

## 使用手順

1. 正面が熱を使う機械に接するように機械を置く。
2. コイルをコイルスロットに入れる。
3. ケーブルを機械に接続してEUを供給する。
4. 充電済みのバッテリーを予備電源としてバッテリースロットに入れる。

## 注意

- コイルがないと、機械は熱を作らない。

## レシピ

<RecipesFor id="mio_icif:hugenerator/block_heat_generator_elc" fallbackText="-" />
