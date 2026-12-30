---
navigation:
  title: "汎用スーツ改造台"
  icon: mio_icif:producer/block_quantum_modification_station
  parent: suit/index.md
  position: 0
item_ids:
  - mio_icif:producer/block_quantum_modification_station
---

# 汎用スーツ改造台

<Row>
  <BlockImage id="mio_icif:producer/block_quantum_modification_station" scale="3" />
</Row>

## 機能

ナノスーツと量子スーツの部位に、ユニットとコアを取り付ける。取り付けのたびにEUを使う。
部位は、その場所に合うユニットをすべて持てる。同時に動く数はベイが決める。
ユニットのツールチップに、部位・スーツ・ベイの大きさが出る。[ナノスーツと量子スーツ](../suit/index.md)を参照。
古いバージョンの部位を入れると、改造台が新しい形に変える。余ったユニットは手元に戻る。

## 技術データ

<SiSpecs id="mio_icif:producer/block_quantum_modification_station" />

## 使用手順

1. HVケーブルを改造台に接続する。
2. 上のスロットに量子またはナノスーツの部位を入れる。
3. 下のスロットにユニット、コア、格子高密度化材のどれかを入れる。スーツの横の比較を読む。
4. 改造台が取り付けを終えるまで待つ。
5. 取り付け済みユニットの横の×を押し、ユニットを外す。
6. 管理パネルの「スーツ」ページで、稼働するユニットを選ぶ。

## 注意

- 画面は部位を3Dで映し、ユニットの位置を光らせる。ベイの行に、稼働する量と格納するユニットが出る。
- センサーユニットはスーツのバイザー越しにだけデータを表示する。
- ユニットを外す時、EUは使わず、ユニットは戻る。高密度化材は部位に残る。

## 入手

改造台には今レシピがない。その仕事は[武装庫](producer_block_armory.md)の「改装」ページが行う。古いワールドの改造台はそのまま使える。
