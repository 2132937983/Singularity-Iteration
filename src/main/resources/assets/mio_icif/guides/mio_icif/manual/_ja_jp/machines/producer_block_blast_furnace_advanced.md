---
navigation:
  title: "高級チタン合金高炉"
  icon: mio_icif:producer/block_blast_furnace_advanced
  parent: machines.md
  position: 7
item_ids:
  - mio_icif:producer/block_blast_furnace_advanced
---

# 高級チタン合金高炉

<Row>
  <BlockImage id="mio_icif:producer/block_blast_furnace_advanced" scale="3" />
</Row>

## 機能

高級チタン合金高炉は熱（HU）と圧縮空気を使い、高炉のレシピを処理する。
この高炉は高炉より速い。この高炉は正面からだけ熱を受け取る。

## 技術データ

<SiSpecs id="mio_icif:producer/block_blast_furnace_advanced" />

このブロックはEUを使わない。

## 使用手順

1. 高炉の正面に熱発生機を置く。
2. 圧縮空気セルを空気スロットに入れる。
3. 入力アイテムを入力スロットに入れ、高炉が熱くなるまで待つ。
4. 出力スロットから成果物と空セルを取り出す。

## 注意

- レッドストーン信号は高炉を熱いまま保ち、処理を止める。
- この高炉は鉄インゴットから精錬鉄インゴットを 22.5 秒で、鉄鉱石や鉄の粉からは 9.4 秒で作る。圧縮空気は 1 tick に 1 mB 使う。
- 続けて運転すると最大 25 % 速くなり、1 個あたりの空気も減る。

## 熱源の配置

ドラッグで視点を回せます。下のリストは必要なブロックとそのルールです。JEI のカテゴリ「マルチブロック構造」にも同じ建造図があります。

<GameScene zoom="5" interactive={true}>
  <SiStructure id="mio_icif:blast_furnace" />
</GameScene>

<SiStructureInfo id="mio_icif:blast_furnace" />

## レシピ

<RecipesFor id="mio_icif:producer/block_blast_furnace_advanced" fallbackText="-" />
