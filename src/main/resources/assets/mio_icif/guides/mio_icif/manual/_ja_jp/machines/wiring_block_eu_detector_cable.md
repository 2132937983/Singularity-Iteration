---
navigation:
  title: "EU 検出ケーブル"
  icon: mio_icif:wiring/block_eu_detector_cable
  parent: power.md
  position: 9
item_ids:
  - mio_icif:wiring/block_eu_detector_cable
---

# EU 検出ケーブル

<Row>
  <BlockImage id="mio_icif:wiring/block_eu_detector_cable" scale="3" />
</Row>

## 機能

EU検出ケーブルはIVケーブルで、通過するEUの流れを測る。
EUが流れる間、ケーブルが最大強度のレッドストーン信号を出す。
コンパレーターでは流量を読めない（出力は 0）。電気が流れているかはレッドストーンランプやレッドストーンダストで見る。

## 技術データ

<SiSpecs id="mio_icif:wiring/block_eu_detector_cable" />

このブロックはEUを使わない。

## 使用手順

1. 線路のケーブル1ブロックをEU検出ケーブルに置き換える。
2. 検出ケーブルの隣にレッドストーンランプを置く。

## 注意

- 信号の更新には短い遅れがある。

## レシピ

<RecipesFor id="mio_icif:wiring/block_eu_detector_cable" fallbackText="-" />
