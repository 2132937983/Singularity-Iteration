---
navigation:
  title: "ポンプ"
  icon: mio_icif:producer/block_pump_elc
  parent: machines.md
  position: 53
item_ids:
  - mio_icif:producer/block_pump_elc
---

# ポンプ

<Row>
  <BlockImage id="mio_icif:producer/block_pump_elc" scale="3" />
</Row>

## 機能

ポンプは機械の前の流体源ブロックを取り除き、流体をタンクにためる。
汲み上げ範囲は高さ1層、長さ8ブロック、左右各8ブロックだ。
採掘機の隣では、ポンプは採掘機が見つけた流体も取り除く。

## 技術データ

<SiSpecs id="mio_icif:producer/block_pump_elc" />

## 使用手順

1. 正面を流体に向けてポンプを置く。
2. LVケーブルを機械に接続する。
3. 容器スロットに空のバケツか空セルを入れるか、パイプを接続する。
4. 出力スロットから満タンの容器を取り出す。

## 注意

- レッドストーン信号は機械を止める。レッドストーン信号反転アップグレードはこの動作を逆にする。

> **警告：** LVを超える過電圧で機械は爆発する。上位の電圧Tierには変圧アップグレードを入れる。

## レシピ

<RecipesFor id="mio_icif:producer/block_pump_elc" fallbackText="-" />
