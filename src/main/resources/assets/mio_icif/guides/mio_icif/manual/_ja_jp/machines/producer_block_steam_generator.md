---
navigation:
  title: "蒸気発生器"
  icon: mio_icif:producer/block_steam_generator
  parent: machines.md
  position: 61
item_ids:
  - mio_icif:producer/block_steam_generator
---

# 蒸気発生器

<Row>
  <BlockImage id="mio_icif:producer/block_steam_generator" scale="3" />
</Row>

## 機能

蒸気発生機は熱（HU）と水を使い、蒸気か過熱蒸気を作る。
機械は正面以外のすべての面から熱を受け取る。沸点より 20 °C 高くなると、サーモスタットが受熱を止める。水がないときも同じ。
GUIで水の流量と圧力弁を設定する。機械は蒸気を隣のタンクへ送る。
普通の水はボイラーに水あかを残し、100% になると機械が止まる。機械を壊して置き直すと水あかは消える。蒸留水なら水あかは付かない。
画面はプラントの模擬盤：給水タンク、熱源の上のドラム、蒸気出口、臨界点（374 °C、それ以上で過熱蒸気）と 500 °C 上限付きの温度計、スケール。左の 2 列のボタンで圧力弁と給水量を設定する。

## 技術データ

<SiSpecs id="mio_icif:producer/block_steam_generator" />

| 項目 | 値 |
|---|---|
| 水 → 蒸気 | 1 mB → 100 mB |

このブロックはEUを使わない。

## 使用手順

1. 蒸気発生機の隣に熱発生機を置く。
2. 蒸留水をパイプで機械に入れる。
3. GUIを開き、水の流量と圧力弁を設定する。
4. 蒸気を受け取るため、機械の隣にタンクか蒸気運動エネルギー発生機を置く。

## 注意

> **警告：** 500 °C を超えると、蒸気発生機は爆発して壊れる。サーモスタットが温度を上限より低く保つ。

> **警告：** 隣のブロックが受け取らない蒸気は小さな爆発を起こす。

## レシピ

<RecipesFor id="mio_icif:producer/block_steam_generator" fallbackText="-" />
