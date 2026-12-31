---
navigation:
  title: "高炉"
  icon: mio_icif:producer/block_blast_furnace
  parent: machines.md
  position: 13
item_ids:
  - mio_icif:producer/block_blast_furnace
  - mio_icif:normal/item_slag
  - mio_icif:resource/item_adviron_ingot
  - mio_icif:block_adviron
---

# 高炉

<Row>
  <BlockImage id="mio_icif:producer/block_blast_furnace" scale="3" />
</Row>

## 機能

高炉は熱（HU）と圧縮空気を使い、鉄鉱石、鉄の粉、鉄インゴットから精錬鉄インゴットを作る。
副産物はスラグだ。高炉は正面の熱源からだけ熱を受け取る。

## 技術データ

<SiSpecs id="mio_icif:producer/block_blast_furnace" />

このブロックはEUを使わない。

## 使用手順

1. 高炉の正面に熱発生機を置く。
2. 圧縮機で空セルから圧縮空気セルを作る。
3. 圧縮空気セルを空気スロットに入れる。
4. 鉄を入力スロットに入れ、高炉が熱くなるまで待つ。
5. 出力スロットからインゴット、スラグ、空セルを取り出す。

## 注意

- 入力スロットに有効なアイテムがある間だけ、高炉は熱を受け取る。
- 冷えた高炉は鉄インゴットから精錬鉄インゴットを 60 秒で、鉄鉱石や鉄の粉からは 25 秒で作る。圧縮空気は 1 tick に 1 mB 使う。
- 続けて運転すると最大 25 % 速くなり、1 個あたりの空気も減る。止めてもこの上乗せがゆっくり消えるだけである。
- レッドストーン信号は機械を止める。レッドストーン信号反転アップグレードはこの動作を逆にする。
- <ItemLink id="mio_icif:producer/block_centrifuge_elc" />（熱量 1,500）で<ItemLink id="mio_icif:normal/item_slag" /> 1 個から<ItemLink id="mio_icif:resource/item_coal_dust" /> 5 個と<ItemLink id="mio_icif:resource/item_golden_dust_small" /> 1 個ができる。

## 熱源の配置

ドラッグで視点を回せます。下のリストは必要なブロックとそのルールです。JEI のカテゴリ「マルチブロック構造」にも同じ建造図があります。

<GameScene zoom="5" interactive={true}>
  <SiStructure id="mio_icif:blast_furnace" />
</GameScene>

<SiStructureInfo id="mio_icif:blast_furnace" />

## レシピ

<RecipesFor id="mio_icif:producer/block_blast_furnace" fallbackText="-" />
