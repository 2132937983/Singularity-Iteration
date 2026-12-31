---
navigation:
  title: "発酵槽"
  icon: mio_icif:producer/block_fermenter_elc
  parent: machines.md
  position: 26
item_ids:
  - mio_icif:producer/block_fermenter_elc
  - mio_icif:normal/item_biochaff
  - mio_icif:resource/item_fuel_plant_ball
---

# 発酵槽

<Row>
  <BlockImage id="mio_icif:producer/block_fermenter_elc" scale="3" />
</Row>

## 機能

発酵槽は熱（HU）を使い、バイオマスをバイオガスに変える。
機械は正面の熱源からだけ熱を受け取る。
機械は処理したバイオマスから肥料も作る。

バイオマスは、植物を粉砕機で<ItemLink id="mio_icif:normal/item_biochaff" />にし、<ItemLink id="mio_icif:producer/block_canner_elc" />で水 1,000 mB と混ぜて作る。

## 技術データ

<SiSpecs id="mio_icif:producer/block_fermenter_elc" />

このブロックはEUを使わない。

## 使用手順

1. 発酵槽の正面に熱発生機を置く。
2. バイオマスセルかパイプでバイオマスを供給する。
3. バイオガスを集めるため、セル入力スロットに空セルを入れる。
4. 肥料スロットから肥料を取り出す。

## 注意

- レッドストーン信号は発酵槽に影響しない。
- アップグレードスロットはアイテムと流体のエジェクターと吸入のアップグレードだけを受け付ける。
- 続けて運転すると 1 回分に必要な熱が最大 20 % 減り、その分速くなる。止めてもこの上乗せがゆっくり消えるだけである。
- 発酵槽は運転できるときだけ熱を受け取る。タンクに 1 回分のバイオマス（20 mB）があり、バイオガスのタンクに 1 回分（400 mB）の空きがあるときである。受け取る熱は 1 tick あたり最大 100 HU。熱量バーは現在の 1 回分の運転の熱（3000 HU）を示す。

## 熱源の配置

ドラッグで視点を回せます。下のリストは必要なブロックとそのルールです。JEI のカテゴリ「マルチブロック構造」にも同じ建造図があります。

<GameScene zoom="5" interactive={true}>
  <SiStructure id="mio_icif:fermenter" />
</GameScene>

<SiStructureInfo id="mio_icif:fermenter" />

## レシピ

<RecipesFor id="mio_icif:producer/block_fermenter_elc" fallbackText="-" />
