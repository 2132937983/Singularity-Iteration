---
navigation:
  title: "二重絶縁超高圧ケーブル"
  icon: mio_icif:wiring/cable/block_iron_cable_2
  parent: power.md
  position: 1
item_ids:
  - mio_icif:wiring/cable/block_iron_cable_2
---

# 二重絶縁超高圧ケーブル

<Row>
  <BlockImage id="mio_icif:wiring/cable/block_iron_cable_2" scale="3" />
</Row>

## 機能

二重絶縁超高圧ケーブルは2枚の絶縁層を持つEVケーブルだ。
絶縁 2 層で防げるのは 512 EU 以下のパケットだけで、それより大きいパケットでは感電する。
上限を超えるパケットがケーブルを焼き切る。

## 技術データ

<SiSpecs id="mio_icif:wiring/cable/block_iron_cable_2" />

## 使用手順

1. 二重絶縁超高圧ケーブルで発電機と機械を接続する。
2. ゴムでケーブルを右クリックし、絶縁層を1枚足す。
3. ケーブルカッターで右クリックし、絶縁層を1枚外す（ゴムが戻る）。
4. 染料でケーブルを右クリックし、ケーブルに色を付ける。

## 注意

> **警告：** 512 EU を超えるパケットが流れると、ケーブルが近くのプレイヤーを感電させる。ゴムで絶縁層を足す。

- 色の違うケーブルは接続しない。黒のケーブルはすべての色と接続する。
- 鉄の足場にケーブルを通し、足場にCFフォームを吹き付けることができる。<ItemLink id="mio_icif:build/block_construction_wall" />の中でもケーブルが導電する。

## レシピ

<RecipesFor id="mio_icif:wiring/cable/block_iron_cable_2" fallbackText="-" />
