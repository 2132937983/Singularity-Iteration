---
navigation:
  title: "絶縁超高圧ケーブル"
  icon: siteration:wiring/cable/block_iron_cable_1
  parent: power.md
  position: 19
item_ids:
  - siteration:wiring/cable/block_iron_cable_1
---

# 絶縁超高圧ケーブル

<Row>
  <BlockImage id="siteration:wiring/cable/block_iron_cable_1" scale="3" />
</Row>

## 機能

絶縁超高圧ケーブルは1枚の絶縁層を持つEVケーブルだ。
絶縁 1 層で防げるのは 128 EU 以下のパケットだけで、それより大きいパケットでは感電する。
上限を超えるパケットがケーブルを焼き切る。

## 電力データ

| 項目 | 値 |
|---|---|
| 定格電圧Tier | EV (2,048 EU) |

この値は本バージョンのブロックエンティティから計測した。

## 使用手順

1. EV電源からEV機械まで鉄の足場を1列に置く。
2. 各鉄の足場に絶縁超高圧ケーブルを置く。
3. CFスプレーで足場の列にCFフォームを吹き付ける。
4. 砂で湿ったフォームを右クリックするか、フォームが固まるまで待つ。

## 注意


> **警告：** 128 EU を超えるパケットが流れると、ケーブルが近くのプレイヤーを感電させる。ゴムで絶縁層を足す。

- 色の違うケーブルは接続しない。黒のケーブルはすべての色と接続する。
- 鉄の足場にケーブルを通し、足場にCFフォームを吹き付けることができる。強化石の中でもケーブルが導電する。

## レシピ

<RecipesFor id="siteration:wiring/cable/block_iron_cable_1" fallbackText="-" />
